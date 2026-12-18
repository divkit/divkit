import { describe, test, expect } from 'vitest';
import { getPropsList, resolveObject } from './schema';

describe('getPropsList', () => {
    test('merges inherited properties and resolves local constraints while leaving children to the tree', () => {
        const schema = resolveObject({
            definitions: {
                size: { type: 'integer', constraint: 'number >= 0' }
            },
            allOf: [{
                properties: {
                    left: { $ref: '#/definitions/size' }
                }
            }, {
                properties: {
                    right: { $ref: '#/definitions/size', constraint: 'number > 0' },
                    items: { type: 'array', items: { $ref: 'div.json' } }
                }
            }]
        });

        const properties = getPropsList(schema, { left: 0, right: 12 }, '', true);

        expect(properties).toMatchObject([
            { prop: 'left', value: 0, flags: { subtype: 'integer', constraint: 'number >= 0' } },
            { prop: 'right', value: 12, flags: { subtype: 'integer', constraint: 'number > 0' } }
        ]);
    });
});
