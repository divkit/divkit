import { tick } from 'svelte';

import type { RootCtxValue } from '../context/root';
import type { Variable } from '../expressions/variable';
import type { DivLayoutProvider } from '../types/base';
import type { ComponentContext } from '../types/componentContext';
import { wrapError } from '../utils/wrapError';

const MAX_VARIABLE_PASSES = 32;
const MAX_SHARED_VARIABLE_UPDATES = 2;

interface Dimension {
    axis: 'width' | 'height';
    name: string;
    value?: number;
    variable?: Variable;
    pending?: boolean;
    feedback?: boolean;
}

interface LayoutProvider {
    node: HTMLElement;
    context: ComponentContext;
    options: DivLayoutProvider;
    dimensions: Dimension[];
    observed: boolean;
    width?: number;
    height?: number;
}

interface Measurement {
    provider: LayoutProvider;
    dimension: Dimension;
    value: number;
    resized: boolean;
}

interface UpdateHistory {
    values: Set<number>;
    writes: number;
    passes: number;
    checkedForFeedback: boolean;
    warned: boolean;
}

class LayoutProviderObserver {
    private readonly providers = new Map<Element, LayoutProvider>();
    private readonly delivered = new Set<LayoutProvider>();
    private readonly observer = new ResizeObserver(entries => {
        for (const { target } of entries) {
            const provider = this.providers.get(target);
            if (provider) {
                provider.observed = true;
                this.delivered.add(provider);
            }
        }

        return this.update();
    });
    private updating = false;

    observe(node: HTMLElement, context: ComponentContext, options: DivLayoutProvider): () => void {
        const dimensions: Dimension[] = [];
        if (options.width_variable_name) {
            dimensions.push({ axis: 'width', name: options.width_variable_name });
        }
        if (options.height_variable_name) {
            dimensions.push({ axis: 'height', name: options.height_variable_name });
        }

        const provider: LayoutProvider = { node, context, options, dimensions, observed: false };
        this.providers.set(node, provider);
        this.observer.observe(node);

        return () => {
            if (this.providers.get(node) === provider) {
                this.providers.delete(node);
                this.delivered.delete(provider);
                this.observer.unobserve(node);
            }
        };
    }

    private measure(deliveredOnly: boolean): Map<Variable, Measurement[]> {
        const measurements = new Map<Variable, Measurement[]>();
        const providers = deliveredOnly ? this.delivered : this.providers.values();

        for (const provider of providers) {
            if (!provider.observed) {
                continue;
            }

            const rect = provider.node.getBoundingClientRect();
            const sizeChanged = provider.width !== rect.width || provider.height !== rect.height;
            provider.width = rect.width;
            provider.height = rect.height;

            for (const dimension of provider.dimensions) {
                const value = Math.round(rect[dimension.axis]);
                const variable = provider.context.getVariable(dimension.name, 'integer');
                const measurementChanged = dimension.value !== value || dimension.variable !== variable;
                const changed = sizeChanged || measurementChanged;
                const resized = dimension.value !== undefined && dimension.value !== value &&
                    dimension.variable === variable;
                if (measurementChanged) {
                    dimension.feedback = false;
                }
                dimension.value = value;
                dimension.variable = variable;

                if (!variable) {
                    if (changed) {
                        provider.context.logError(wrapError(new Error('Missing variable'), {
                            additional: { variableName: dimension.name }
                        }));
                    }
                    continue;
                }

                dimension.pending ||= changed;
                const reports = measurements.get(variable) || [];
                reports.push({ provider, dimension, value, resized });
                measurements.set(variable, reports);
            }
        }

        this.delivered.clear();
        return measurements;
    }

    private publishVariable(
        variable: Variable,
        measurements: Measurement[],
        histories: Map<Variable, UpdateHistory>
    ): boolean {
        const history = histories.get(variable) || {
            values: new Set<number>(),
            writes: 0,
            passes: 0,
            checkedForFeedback: false,
            warned: false
        };
        histories.set(variable, history);

        const firstValue = measurements[0].value;
        const competingSizes = measurements.some(({ value }) => value !== firstValue);

        let updated = false;
        for (const { provider, dimension, value } of measurements) {
            if (!dimension.pending || this.providers.get(provider.node) !== provider ||
                provider.context.getVariable(dimension.name, 'integer') !== variable) {
                continue;
            }

            if (Number(variable.getValue()) === value || dimension.feedback && history.values.has(value)) {
                dimension.pending = false;
                continue;
            }

            const sharedLimitReached = competingSizes && history.writes >= MAX_SHARED_VARIABLE_UPDATES;
            if (sharedLimitReached && !history.checkedForFeedback) {
                // Check how the initial writes affect layout before publishing more sizes.
                continue;
            }

            dimension.pending = false;
            if (history.passes >= MAX_VARIABLE_PASSES || sharedLimitReached && dimension.feedback) {
                if (!history.warned) {
                    history.warned = true;
                    provider.context.logError(wrapError(new Error('Recursive layout in size_provider'), {
                        level: 'warn',
                        additional: {
                            widthVariableName: provider.options.width_variable_name,
                            heightVariableName: provider.options.height_variable_name
                        }
                    }));
                }
                continue;
            }

            try {
                variable.setValue(value);
            } catch (error) {
                provider.context.logError(wrapError(error instanceof Error ? error : new Error(String(error)), {
                    additional: { variableName: dimension.name }
                }));
                continue;
            }

            history.writes += 1;
            history.values.add(value);
            updated = true;
        }

        if (updated) {
            history.passes += 1;
        }
        return updated;
    }

    private publishPass(
        measurements: Map<Variable, Measurement[]>,
        histories: Map<Variable, UpdateHistory>
    ): Variable[] {
        const updated: Variable[] = [];

        for (const [variable, reports] of measurements) {
            if (reports.length === 1 && this.publishVariable(variable, reports, histories)) {
                updated.push(variable);
            }
        }

        if (updated.length > 0) {
            return updated;
        }

        // Publish shared variables separately so a resize caused by another variable
        // does not count as feedback from the variable being measured.
        for (const [variable, reports] of measurements) {
            if (reports.length > 1 && this.publishVariable(variable, reports, histories)) {
                return [variable];
            }
        }

        return [];
    }

    private async update(): Promise<void> {
        if (this.updating) {
            return;
        }

        this.updating = true;
        const histories = new Map<Variable, UpdateHistory>();

        try {
            let updated: Variable[] = [];
            let deliveredOnly = true;
            for (;;) {
                const measurements = this.measure(deliveredOnly);
                deliveredOnly = false;

                if (updated.length === 1) {
                    const [variable] = updated;
                    const history = histories.get(variable);
                    if (history) {
                        history.checkedForFeedback = true;
                    }
                    for (const { dimension, resized } of measurements.get(variable) || []) {
                        if (resized) {
                            dimension.feedback = true;
                        }
                    }
                }

                updated = this.publishPass(measurements, histories);
                if (updated.length === 0) {
                    return;
                }

                // Account for the layout caused by our writes before ResizeObserver delivers it.
                await tick();
            }
        } finally {
            this.updating = false;
        }
    }
}

const layoutProviderObservers = new WeakMap<RootCtxValue, LayoutProviderObserver>();

export function layoutProvider(
    root: RootCtxValue,
    node: HTMLElement,
    context: ComponentContext,
    options: DivLayoutProvider | undefined
): (() => void) | undefined {
    if ((!options?.width_variable_name && !options?.height_variable_name) || typeof ResizeObserver === 'undefined') {
        return undefined;
    }

    let observer = layoutProviderObservers.get(root);
    if (!observer) {
        observer = new LayoutProviderObserver();
        layoutProviderObservers.set(root, observer);
    }

    return observer.observe(node, context, options);
}
