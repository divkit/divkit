import { vitePreprocess } from './tools/vite-svelte/preprocess.mjs';

export default {
    preprocess: vitePreprocess(),
    compilerOptions: {
        immutable: true
    }
};
