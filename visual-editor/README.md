## DivKit Visual Editor

### Install

```sh
npm i @divkitframework/visual-editor
```

### Render editor

```ts
import '@divkitframework/visual-editor/dist/divkit-editor.css';
import { DivProEditor } from '@divkitframework/visual-editor';

const instance = DivProEditor.init({
    renderTo: document.body,
    value: JSON.stringify({
        "card": {
            "log_id": "test",
            "states": [{
                "state_id": 0,
                "div": {
                    "type": "container",
                    "orientation": "overlap",
                    "items": [{
                        "type": "text",
                        "text": "Hello world"
                    }]
                }
            }]
        }
    })
});

// ...

instance.getValue();
```

### End-to-end tests

Run `npm ci`, then `npx playwright install chromium --only-shell`. Run
`npm run test:e2e` to start the editor and test it in headless Chromium.

### Component tests

Run `npm ci`, then `npx playwright install chromium --only-shell`. Open the
component gallery with `npm run storybook` or run `npm run test:components`
to start the gallery and check it in headless Chromium.

Each `*.story.svelte` next to a control defines one isolated, interactive
example. The gallery exposes these examples to Playwright's `mount` fixture.
Place each `<Component>.pw.ts` test file beside its component. Store its Linux
screenshot baselines in the `__screenshots__/` subdirectory of that same folder.
After an intentional visual change, run
`npm run test:components -- --update-snapshots` on Linux and review the image diff.
