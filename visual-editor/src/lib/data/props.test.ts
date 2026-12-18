import { describe, test, expect } from 'vitest';
import { evalCondition, type ConditionObject } from './props';

describe('evalCondition', () => {
    const condition: ConditionObject = {
        and: [
            { prop: 'width.type', equal: 'fixed' },
            { or: [
                { prop: '$parent.type', equal: 'gallery' },
                { not: { prop: '$fontFamily', isEmpty: true } }
            ] }
        ]
    };

    test.each([
        { width: 'fixed', parent: 'gallery', context: {}, expected: true },
        { width: 'fixed', parent: 'container', context: { $fontFamily: 'Arial' }, expected: true },
        { width: 'fixed', parent: 'container', context: {}, expected: false },
        { width: 'match_parent', parent: 'gallery', context: {}, expected: false }
    ])('combines nested, parent and context conditions for $width in $parent with $context', ({
        width, parent, context, expected
    }) => {
        expect(evalCondition({ width: { type: width } }, { type: parent }, condition, context)).toBe(expected);
    });

    test.each([false, 0, ''])('distinguishes %j from a missing property', value => {
        expect(evalCondition({ value }, null, { prop: 'value', isEmpty: true })).toBe(false);
        expect(evalCondition({ value }, null, { prop: 'value', equal: value })).toBe(true);
        expect(evalCondition({}, null, { prop: 'value', equal: value })).toBe(false);
    });
});
