// Adapted from @sveltejs/vite-plugin-svelte 7.3.3. See the MIT notice in index.mjs.
import { basename, dirname, isAbsolute, relative } from 'node:path';
import { isCSSRequest, preprocessCSS, resolveConfig, transformWithOxc } from 'vite';

export function vitePreprocess(config) {
    return {
        async script({ attributes, content, filename }) {
            if (attributes.lang !== 'ts') {
                return;
            }
            const { code, map } = await transformWithOxc(content, filename, {
                lang: 'ts',
                target: 'esnext',
                // Value imports may only be referenced from the Svelte template.
                typescript: { onlyRemoveTypeImports: true }
            });
            map.sources = [basename(filename)];
            return { code, map };
        },
        async style({ attributes, content, filename }) {
            const extension = '.' + (attributes.lang || 'css');
            if (!isCSSRequest(extension)) {
                return;
            }
            // svelte-check calls the preprocessor outside the Vite plugin lifecycle.
            config ??= resolveConfig({}, 'build');
            const suffix = '.vite-preprocess' + extension;
            const id = filename + suffix;
            const { code, map, deps } = await preprocessCSS(content, id, await config);
            if (map?.sources) {
                map.sources = map.sources.map(source => {
                    const path = source.endsWith(suffix) ? source.slice(0, -suffix.length) : source;
                    return isAbsolute(path) ? relative(dirname(filename), path) : path;
                });
            }
            return {
                code,
                map: map?.sources ? map : undefined,
                dependencies: Array.from(deps || []).filter(path => path !== id)
            };
        }
    };
}
