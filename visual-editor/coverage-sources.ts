import { join, posix } from 'node:path';

export const coverageInclude = ['src/**/*.{ts,svelte}'];
export const coverageExclude = [
    'src/**/*.d.ts',
    'src/**/*.test.ts',
    'src/**/*.pw.ts',
    'src/**/*.{story,fixture}.svelte',
    'src/dev.ts'
];

export function isCoverageSource(path: string) {
    return coverageInclude.some(pattern => posix.matchesGlob(path, pattern)) &&
        !coverageExclude.some(pattern => posix.matchesGlob(path, pattern));
}

export function coverageDataDir(outputDir: string, project: string) {
    return join(outputDir, 'code-coverage', project);
}
