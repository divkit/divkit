import { describe, test, expect } from 'vitest';
import { parseControls } from './schemaTypedActions';

describe('parseControls', () => {
    test('scroll_to requires both the inherited id and the destination', () => {
        const controls = parseControls('div-action-scroll-to');

        expect(controls.filter(control => control.required).map(control => control.name).sort())
            .toEqual(['destination', 'id']);
    });

    test('scroll_to offers a typed value only for destinations that need one', () => {
        const destination = parseControls('div-action-scroll-to').find(control => control.name === 'destination');

        expect(destination).toMatchObject({
            type: 'select',
            options: [
                { value: 'offset' },
                { value: 'index' },
                { value: 'start' },
                { value: 'end' },
                { value: 'item_id' }
            ],
            subcontrols: {
                index: [{ name: 'value', type: 'integer', required: true }],
                start: [],
                item_id: [{ name: 'value', type: 'string', required: true }]
            }
        });
    });

    test('unknown actions have no controls', () => {
        expect(parseControls('div-action-unknown')).toEqual([]);
    });
});
