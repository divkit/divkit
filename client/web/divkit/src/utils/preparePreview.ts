import { prepareBase64 } from './prepareBase64';

const URL_SCHEME = /^(?!data:)[a-z][a-z\d+.-]*:/i;

export function preparePreview(preview: string | undefined): string | undefined {
    if (typeof preview !== 'string' || !preview) {
        return undefined;
    }
    return URL_SCHEME.test(preview) ? preview : prepareBase64(preview);
}
