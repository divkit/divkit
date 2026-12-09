'use strict';

const queryInteractiveTarget = require('./helpers/queryInteractiveTarget');

module.exports = async function(step) {
    // scroll_direction points towards the destination. The finger moves the opposite way.
    const direction = { right: 'left', left: 'right', up: 'down', down: 'up' }[step.scroll_direction];
    if (!direction) {
        throw new Error(`Unsupported scroll_to direction: ${step.scroll_direction}`);
    }
    await this.waitUntil(() => this.execute(queryInteractiveTarget, step.container, 'visible'), {
        timeout: 3000,
        timeoutMsg: `Scroll container did not become visible: ${JSON.stringify(step.container)}`,
    });
    const container = await this.execute(queryInteractiveTarget, step.container, 'get');
    const maxSwipes = 10;
    for (let attempt = 0; attempt <= maxSwipes; attempt++) {
        if (await this.execute(queryInteractiveTarget, step.destination, 'reached', container)) {
            return;
        }
        if (attempt < maxSwipes) {
            await this.yaInteractiveGesture({ type: 'swipe', target: step.container, direction }, { clipToVisible: true });
            // Let the pager snap or the gallery finish scrolling before looking again.
            await this.pause(300);
        }
    }
    throw new Error(`Scroll destination not reached after ${maxSwipes} swipes: ${JSON.stringify(step)}`);
};
