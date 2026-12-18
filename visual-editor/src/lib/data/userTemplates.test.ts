import { describe, test, expect } from 'vitest';
import { State } from './state';
import { getTemplateProps, isUserTemplateWithoutChilds, parseItems } from './userTemplates';

describe('user templates', () => {
    const items = [
        { type: 'text', text: 'First' },
        { type: 'text', text: 'Second' }
    ];

    test('exposes children supplied by the instance in their original order and remembers their field', () => {
        const state = new State({ locale: 'en', fileLimits: undefined, getTranslationKey: undefined });
        state.userTemplates.set('section', { type: 'container', $items: 'content' });
        const section = { type: 'section', content: items };

        const parsed = parseItems(state, section);

        expect(parsed.fromDataField).toBe('content');
        expect(parsed.childs).toEqual(items);
        expect(isUserTemplateWithoutChilds(state, section)).toBe(false);
    });

    test('children defined inside a template are not editable on its instances', () => {
        const state = new State({ locale: 'en', fileLimits: undefined, getTranslationKey: undefined });
        state.userTemplates.set('section', { type: 'container', items });

        expect(isUserTemplateWithoutChilds(state, { type: 'section' })).toBe(true);
    });

    test('uses the nested action schema to choose the editor for a template parameter', () => {
        const state = new State({ locale: 'en', fileLimits: undefined, getTranslationKey: undefined });
        state.userTemplates.set('link', {
            type: 'text',
            text: 'Open',
            actions: [{ log_id: 'open', url: 'https://example.org/', $target: 'link_target' }]
        });

        expect(getTemplateProps(state, 'link')).toEqual([{
            templatePropertyName: 'link_target',
            editor: {
                type: 'select',
                options: [
                    { rawName: '_self', value: '_self' },
                    { rawName: '_blank', value: '_blank' }
                ]
            }
        }]);
    });
});
