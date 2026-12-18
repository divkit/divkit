import { describe, test, expect } from 'vitest';
import { parseVariableValue } from './customVariables';

describe('parseVariableValue', () => {
    const variable = { id: '1', name: 'example' };

    test.each([
        { type: 'boolean', value: 'false', expected: false },
        { type: 'integer', value: '0', expected: 0 },
        { type: 'number', value: '1.5', expected: 1.5 },
        { type: 'string', value: '0', expected: '0' },
        { type: 'array', value: '[]', expected: [] },
        { type: 'dict', value: '{}', expected: {} }
    ])('parses "$value" as $type', ({ type, value, expected }) => {
        expect(parseVariableValue({ ...variable, type, value })).toEqual(expected);
    });

    test.each([
        ['integer', '1.5'],
        ['number', 'abc'],
        ['boolean', 'yes'],
        ['array', '{}'],
        ['dict', '[]'],
        ['dict', 'null']
    ])('rejects %s input "%s"', (type, value) => {
        expect(() => parseVariableValue({ ...variable, type, value })).toThrow();
    });
});
