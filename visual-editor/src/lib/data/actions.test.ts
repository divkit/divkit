import { describe, test, expect } from 'vitest';
import type { ActionDesc } from '../../lib';
import { parseAction } from './actions';

describe('parseAction', () => {
    const open: ActionDesc = {
        baseUrl: 'div-screen://open',
        text: { en: 'Open' },
        args: [
            { type: 'string', name: 'page', text: { en: 'Page' } },
            { type: 'string', name: 'title', text: { en: 'Title' } }
        ]
    };

    test('a typed action takes precedence over a matching custom URL', () => {
        const typed = { type: 'set_state', state_id: '0/details/open' } as const;
        const action = { log_id: 'open', typed, url: open.baseUrl };

        expect(parseAction(action, [open])).toEqual({ type: 'typed:set_state', typedParams: typed });
    });

    test('decodes custom arguments in descriptor order and leaves missing values blank', () => {
        const url = 'div-screen://open?title=Terms+%26+conditions';
        const result = parseAction({ log_id: 'terms', url }, [open]);

        expect(result.type).toBe('custom:0');
        expect(result.args?.map(arg => [arg.desc.name, arg.value])).toEqual([
            ['page', ''],
            ['title', 'Terms & conditions']
        ]);
    });

    test.each(['https://example.org/?q=a%20b', 'not a URL'])('preserves the original URL "%s"', url => {
        expect(parseAction({ log_id: 'link', url }, [open])).toEqual({ type: 'url', url });
    });
});
