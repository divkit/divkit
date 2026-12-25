// @ts-expect-error The renderer exports its parser without a declaration.
import { parseExpression } from '@divkitframework/divkit/client-devtool';

const replacer: Record<string, string> = {
    '\\': '\\\\',
    '@{': '\\@{',
};

export function escapeExpression(str: string): string {
    return str.replace(/\\|(@{)/g, full => {
        return replacer[full];
    });
}

export function getExpressionLiteral(value: unknown): string | undefined {
    if (typeof value !== 'string' || !value) {
        return;
    }
    if (!value.includes('\\') && !value.includes('@{')) {
        return value;
    }

    try {
        const node = parseExpression(value, { type: 'json' });
        if (node.type === 'StringLiteral' && typeof node.value === 'string') {
            return node.value;
        }
    } catch {
        // An invalid expression does not name a state.
    }
}
