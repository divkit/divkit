'use strict';

const queryInteractiveTarget = require('./helpers/queryInteractiveTarget');

module.exports = async function(step, { clipToVisible = false } = {}) {
    const directions = {
        up: [{ x: 0.5, y: 0.9 }, { x: 0.5, y: 0.1 }],
        down: [{ x: 0.5, y: 0.1 }, { x: 0.5, y: 0.9 }],
        left: [{ x: 0.9, y: 0.5 }, { x: 0.1, y: 0.5 }],
        right: [{ x: 0.1, y: 0.5 }, { x: 0.9, y: 0.5 }],
    };
    const { type } = step;
    const holdDurationMs = step.hold_duration_ms ?? 0;
    let points;
    if (type === 'tap' || type === 'long_tap' || type === 'double_tap') {
        points = [step.point === undefined ? { x: 0.5, y: 0.5 } : step.point];
    } else if (type === 'swipe') {
        if (!Number.isSafeInteger(holdDurationMs) || holdDurationMs < 0) {
            throw new Error(`Invalid swipe hold_duration_ms: ${holdDurationMs}`);
        }
        if (step.direction !== undefined && step.from === undefined && step.to === undefined) {
            points = directions[step.direction];
        } else if (step.direction === undefined && step.from && step.to) {
            points = [step.from, step.to];
        }
    }
    if (!points || points.some(point => !point ||
        !Number.isFinite(point.x) || !Number.isFinite(point.y) ||
        point.x < 0 || point.x > 1 || point.y < 0 || point.y > 1)) {
        throw new Error(`Invalid ${step.type} coordinates: ${JSON.stringify(step)}`);
    }
    if (points.length === 2 && points[0].x === points[1].x && points[0].y === points[1].y) {
        throw new Error('Swipe points must be different');
    }

    await this.waitUntil(() => this.execute(queryInteractiveTarget, step.target, 'exists'), {
        timeout: 3000,
        timeoutMsg: `Gesture target did not appear within 3s: ${JSON.stringify(step.target)}`,
    });
    await this.waitUntil(() => this.execute(queryInteractiveTarget, step.target, 'visible'), {
        timeout: 3000,
        timeoutMsg: `Gesture target did not become visible within 3s: ${JSON.stringify(step.target)}`,
    });
    const target = await this.execute(queryInteractiveTarget, step.target, 'get');

    const coordinates = await this.execute(async (element, points, clipToVisible) => {
        let rect = element.getBoundingClientRect();
        if (clipToVisible) {
            rect = await new Promise(resolve => {
                const observer = new IntersectionObserver(([entry]) => {
                    observer.disconnect();
                    resolve(entry.intersectionRect);
                });
                observer.observe(element);
            });
            if (rect.width === 0 || rect.height === 0) {
                throw new Error('Scroll container is outside the visible area');
            }
        }
        return points.map(point => {
            const x = Math.round(rect.left + rect.width * point.x);
            const y = Math.round(rect.top + rect.height * point.y);
            if (x < 0 || x >= innerWidth || y < 0 || y >= innerHeight) {
                throw new Error(`Gesture point outside viewport: ${x}, ${y}`);
            }
            return { x, y };
        });
    }, target, points, clipToVisible);

    const pointerDown = { type: 'pointerDown', button: 0 };
    const pointerUp = { type: 'pointerUp', button: 0 };
    const actions = [
        { type: 'pointerMove', duration: 0, origin: 'viewport', ...coordinates[0] },
        pointerDown,
    ];
    if (type === 'swipe') {
        actions.push(
            { type: 'pause', duration: 200 },
            { type: 'pointerMove', duration: 500, origin: 'viewport', ...coordinates[1] },
        );
        if (holdDurationMs > 0) {
            actions.push({ type: 'pause', duration: holdDurationMs });
        }
    } else if (type === 'long_tap') {
        actions.push({ type: 'pause', duration: 500 });
    }
    actions.push(pointerUp);
    if (type === 'double_tap') {
        actions.push({ type: 'pause', duration: 50 }, pointerDown, pointerUp);
    }
    try {
        await this.performActions([{ type: 'pointer', id: 'finger', parameters: { pointerType: 'touch' }, actions }]);
    } finally {
        await this.releaseActions();
    }
};
