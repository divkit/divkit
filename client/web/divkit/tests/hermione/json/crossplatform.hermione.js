const path = require('path');
const fs = require('fs');
const { isDeepStrictEqual } = require('util');

const queryInteractiveTarget = require('../commands/helpers/queryInteractiveTarget');

const testPaths = new Set(hermione.ctx.screenshotTestPaths);
const filterTests = testPaths.size > 0;
// Explicit CI mode: no changed file matches a Web test (e.g. only JSONs of
// other platforms are touched), so no crossplatform test runs at all.
const skipAllTests = process.env.CROSSPLATFORM_SKIP === '1';
// Unmatched paths are only tolerated when the list was computed by CI
// (ci/web.sh). Manual runs, including direct screenshot updates, stay strict.
const lenientUnmatchedPaths = process.env.CROSSPLATFORM_SELECTIVITY_CI === '1';

function read(dir, createTestCase, skipTests = [], skipFirefox = []) {
    function append(dir, prefix) {
        if (skipAllTests) {
            return;
        }

        const fulldir = path.join(__dirname, dir);
        const items = fs.readdirSync(fulldir);

        for (const item of items) {
            if (skipTests.some(test => item.includes(test))) {
                continue;
            }

            if (item.endsWith('.json')) {
                if (item === 'templates.json') {
                    continue;
                }

                const relativePath = path.relative(path.resolve(__dirname, crossplatformPath), path.join(fulldir, item));
                if (filterTests && !testPaths.has(relativePath)) {
                    continue;
                }

                const testCase = item.replace('.json', '');
                const testPath = '/' + path.relative(path.resolve(__dirname, '../../..'), path.resolve(__dirname, prefix + item));

                const platforms = require(path.join(fulldir, item)).platforms;
                if (platforms && !platforms.includes('web')) {
                    console.log('skip', path.join(fulldir, item));
                    continue;
                }

                let only;
                if (skipFirefox.some(test => item.includes(test))) {
                    only = 'chromeMobile';
                }
                createTestCase(testCase, testPath, only);
                testPaths.delete(relativePath);
            } else {
                describe(item, function() {
                    append(path.join(dir, item), prefix + item + '/');
                });
            }
        }
    }

    append(dir, dir);
}

function createSimpleTestCase(testCase, testPath, only) {
    if (only) {
        hermione.only.in(only, 'Unstable test');
    }
    it(`${testCase}`, async function() {
        await this.browser.yaOpenCrossplatformJson(testPath);
        await this.browser.assertView(testCase, '#root');
    });
}

async function trySelectNativeOption(browser, steps, index) {
    const opener = steps[index];
    if (opener.type !== 'tap' || opener.target?.type !== 'div_id' || opener.point !== undefined) {
        return index;
    }

    // The browser's native menu is outside the document. Handle an option
    // choice as one sequence, leaving any other gestures to the usual runner.
    let choiceIndex = index + 1;
    while (steps[choiceIndex]?.type === 'verify_text' && steps[choiceIndex].target?.type === 'text') {
        choiceIndex++;
    }
    const choice = steps[choiceIndex];
    if (choice?.type !== 'tap' || choice.target?.type !== 'text' || choice.point !== undefined) {
        return index;
    }

    const select = await browser.execute(queryInteractiveTarget, opener.target, 'nativeSelect');
    if (!select) {
        return index;
    }

    const options = await browser.execute(element => Array.from(element.options, option => ({
        label: option.label,
        disabled: option.matches(':disabled')
    })), select);
    const labels = options.map(option => option.label);
    const optionIndex = labels.indexOf(choice.target.text);
    const checks = steps.slice(index + 1, choiceIndex);
    if (optionIndex < 0 || checks.some(step => !labels.includes(step.target.text))) {
        return index;
    }

    for (const step of checks) {
        const matchingLabels = labels.filter(label => label === step.target.text);
        if (matchingLabels.length !== 1 || matchingLabels[0] !== step.text) {
            throw new Error(`Expected text '${step.text}' for option '${step.target.text}' in select '${opener.target.id}'`);
        }
    }

    if (optionIndex !== labels.lastIndexOf(choice.target.text) || options[optionIndex].disabled) {
        throw new Error(`Expected one enabled option '${choice.target.text}' in select '${opener.target.id}'`);
    }
    await browser.$(select).then(element => element.selectByIndex(optionIndex));
    return choiceIndex;
}

function createInteractiveTestCase(testCase, testPath) {
    const { steps } = JSON.parse(fs.readFileSync(path.join(path.resolve(__dirname, '../../..'), testPath), 'utf8'));
    it(`${testCase}`, async function() {
        await this.browser.yaOpenCrossplatformJson(testPath);

        let snapshotIndex = 0;
        for (let index = 0; index < steps.length; ++index) {
            const step = steps[index];
            if (['tap', 'long_tap', 'double_tap', 'swipe'].includes(step.type)) {
                const choiceIndex = await trySelectNativeOption(this.browser, steps, index);
                if (choiceIndex !== index) {
                    index = choiceIndex;
                    continue;
                }
                await this.browser.yaInteractiveGesture(step);
            } else if (step.type === 'scroll_to') {
                await this.browser.yaInteractiveScrollTo(step);
            } else if (step.type === 'edit_text') {
                await this.browser.yaInteractiveEditText(step);
            } else if (step.type === 'div_action') {
                if (step.action.typed?.type === 'focus_element') {
                    // Switch to keyboard focus without moving focus or activating the current element.
                    await this.browser.keys('Shift');
                }
                await this.browser.execute(action => {
                    window.divkitRoot.execAction(action);
                }, step.action);
            } else if (step.type === 'wait') {
                await this.browser.pause(step.duration_ms);
            } else if (step.type === 'verify_text') {
                if (!['div_id', 'text'].includes(step.target?.type)) {
                    throw new Error(`Unsupported verify_text target type: ${step.target?.type}`);
                }
                await this.browser.waitUntil(async () => {
                    if (step.target.type === 'text') {
                        return await this.browser.execute(queryInteractiveTarget, step.target, 'text') === step.text;
                    }
                    const actualText = await this.browser.execute(id => {
                        const element = [...document.querySelectorAll('[data-test-id]')]
                            .find(candidate => candidate.getAttribute('data-test-id') === id);
                        if (!element) {
                            return null;
                        }
                        if (element.querySelector(':scope > select')) {
                            // DivSelect paints the label next to its transparent native control.
                            return element.querySelector(':scope > span[aria-hidden="true"]')?.innerText ?? null;
                        }
                        const selector = 'input, textarea, [contenteditable]';
                        const input = element.matches(selector) ? element : element.querySelector(selector);
                        if (input instanceof HTMLInputElement || input instanceof HTMLTextAreaElement) {
                            return input.type === 'password' ? '' : input.value;
                        }
                        return (input || element).innerText;
                    }, step.target.id);
                    return actualText === step.text;
                }, {
                    timeout: 3000,
                    timeoutMsg: `Expected text '${step.text}' for target ${JSON.stringify(step.target)}`,
                });
            } else if (step.type === 'verify_focus') {
                if (!step.target || step.target.type !== 'div_id') {
                    throw new Error(`Unsupported verify_focus target type: ${step.target?.type}`);
                }
                await this.browser.waitUntil(async () => {
                    const focused = await this.browser.execute(id => {
                        const elements = document.querySelectorAll(`[data-test-id="${CSS.escape(id)}"]`);
                        return elements.length === 1 ? elements[0].contains(document.activeElement) : null;
                    }, step.target.id);
                    return focused === step.focused;
                }, {
                    timeout: 3000,
                    timeoutMsg: `Expected focused=${step.focused} for id '${step.target.id}'`,
                });
            } else if (step.type === 'verify_log') {
                const actualCount = await this.browser.execute(id => {
                    return window.divkitLogs.filter(log =>
                        (log.type === 'visible' || log.type === 'disappear') && log.action.log_id === id
                    ).length;
                }, step.id);
                const matches = step.count === undefined ? actualCount > 0 : actualCount === step.count;
                if (!matches) {
                    const expected = step.count === undefined ? 'at least one' : `exactly ${step.count}`;
                    throw new Error(`Expected ${expected} events for log '${step.id}', found ${actualCount}`);
                }
            } else if (step.type === 'verify_snapshot') {
                await this.browser.pause(300);
                let selector = '#root';
                if (step.target) {
                    if (step.target.type !== 'div_id') {
                        throw new Error(`Unsupported verify_snapshot target type: ${step.target.type}`);
                    }
                    selector = await this.browser.execute(id => `[data-test-id="${CSS.escape(id)}"]`, step.target.id);
                }
                await this.browser.assertView(`step${snapshotIndex}`, selector);
                snapshotIndex++;
            } else {
                throw new Error(`Unsupported interactive step type: ${step.type}`);
            }
        }
    });
}

function readIntegrationVariable(browser, variableName) {
    return browser.execute(name => {
        const inst = window.divkitRoot.getDebugAllVariables().get(name);
        if (!inst) {
            return null;
        }

        const type = inst.getType();
        let value = inst.getValue();
        if (typeof value === 'bigint') {
            value = Number(value);
        } else if (type === 'boolean') {
            value = Boolean(value);
        }

        return { type, value };
    }, variableName);
}

async function verifyIntegrationVariable(browser, step) {
    const { variable_name: name, value: expected } = step;
    let actual;
    try {
        await browser.waitUntil(async () => {
            actual = await readIntegrationVariable(browser, name);
            return actual !== null && actual.type === expected.type && isDeepStrictEqual(actual.value, expected.value);
        }, {
            timeout: 3000,
            interval: 100,
            timeoutMsg: `Expected integration variable '${name}' to reach ${JSON.stringify(expected)}`,
        });
    } catch (error) {
        if (actual !== undefined) {
            console.error({ name, expected, actual });
        }
        throw error;
    }
}

function createIntegrationTestCase(testCase, testPath) {
    const testData = JSON.parse(fs.readFileSync(path.join(path.resolve(__dirname, '../../..'), testPath), 'utf8'));
    const cases = testData.steps ? [testData] : testData.cases;

    for (let i = 0; i < cases.length; ++i) {
        const item = cases[i];

        if (item.platforms && !item.platforms.includes('web')) {
            continue;
        }

        const actions = [];
        const expectedVariables = [];
        const expectedErrors = [];
        let verificationFound = false;

        for (const step of item.steps) {
            if (step.type === 'div_action') {
                if (verificationFound) {
                    throw new Error('div_action after verification is not supported by the Web integration runner');
                }
                actions.push(step.action);
            } else if (step.type === 'verify_variable') {
                verificationFound = true;
                expectedVariables.push(step);
            } else if (step.type === 'verify_errors') {
                verificationFound = true;
                expectedErrors.push(...step.errors);
            } else {
                throw new Error(`Unsupported integration step type: ${step.type}`);
            }
        }

        const resultType = expectedVariables.find(it => it.variable_name === 'result')?.value?.type;

        describe(testData.description, () => {
            it(`Case [${i}]`, async function() {
                await this.browser.yaOpenCrossplatformJson(testPath, {
                    result_type: resultType
                });
                await this.browser.execute(() => {
                    localStorage.clear();
                });

                for (const action of actions) {
                    await this.browser.execute(action => {
                        window.divkitRoot.execAction(action);
                    }, action);
                }

                for (const step of expectedVariables) {
                    await verifyIntegrationVariable(this.browser, step);
                }

                const errors = await this.browser.execute(() => {
                    return (window.errors || []).filter(error => {
                        // Filter video errors
                        return error.message !== 'Video playing error';
                    }).map(error => {
                        const additionalMessage = error.additional ?
                            error.additional.message :
                            undefined;

                        return additionalMessage || error.message;
                    });
                });

                if (errors.length !== expectedErrors.length) {
                    console.error({ errors, expectedErrors });
                }

                errors.length.should.equal(expectedErrors.length);

                for (let j = 0; j < expectedErrors.length; ++j) {
                    if (errors[j] !== expectedErrors[j]) {
                        console.error({ actual: errors[j], expected: expectedErrors[j] });
                    }

                    errors[j].should.equal(expectedErrors[j]);
                }
            });
        });
    }
}

const crossplatformPath = '../../../../../../test_data';
describe('crossplatform', () => {
    describe('samples', () => {
        const skipTests = [];
        read(`${crossplatformPath}/samples/`, createSimpleTestCase, skipTests);
    });

    describe('components', () => {
        const skipTests = [];
        const skipFirefox = [
            'radial-positions'
        ];
        read(`${crossplatformPath}/snapshot_test_data/`, createSimpleTestCase, skipTests, skipFirefox);
    });

    describe('interactions', () => {
        const skipTests = [];
        read(`${crossplatformPath}/interactive_snapshot_test_data/`, createInteractiveTestCase, skipTests);
    });

    describe('integration', () => {
        const skipTests = [];
        read(`${crossplatformPath}/integration_test_data/`, createIntegrationTestCase, skipTests);
    });

    describe('unit', () => {
        const skipTests = [
            'patches',
            // animated images
            'div-gif-image',
            'new_state_incompatible'
        ];
        read(`${crossplatformPath}/unit_test_data/`, createSimpleTestCase, skipTests);
    });
});

if (testPaths.size > 0) {
    const message = `No Web tests found for paths relative to divkit/public/test_data: ${[...testPaths].join(', ')}`;
    if (!lenientUnmatchedPaths) {
        // Manual runs (including direct screenshot updates) must never
        // silently skip a requested test.
        throw new Error(message);
    }
    // A changed JSON may belong to another platform (filtered by `platforms`)
    // or be skipped on Web; do not fail the whole CI run for it.
    console.warn(`[WARN] ${message}`);
}
