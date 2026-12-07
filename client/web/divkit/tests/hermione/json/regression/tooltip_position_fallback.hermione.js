const cases = [
    {
        name: 'right non-modal',
        ownerId: 'right-non-modal-owner',
        tooltipId: 'right-non-modal-tooltip',
        owner: { left: 320, top: 210 },
        tooltip: { left: 100, right: 320 },
        checksOwnerTap: true
    },
    {
        name: 'right modal',
        ownerId: 'right-modal-owner',
        tooltipId: 'right-modal-tooltip',
        owner: { left: 320, top: 210 },
        tooltip: { left: 100, right: 320 }
    },
    {
        name: 'left non-modal',
        ownerId: 'left-owner',
        tooltipId: 'left-tooltip',
        owner: { left: 100, top: 210 },
        tooltip: { left: 180, right: 400 },
        checksOwnerTap: true
    },
    {
        name: 'top non-modal',
        ownerId: 'top-owner',
        tooltipId: 'top-tooltip',
        owner: { left: 210, top: 100 },
        tooltip: { top: 180, bottom: 400 },
        checksOwnerTap: true
    },
    {
        name: 'bottom non-modal',
        ownerId: 'bottom-owner',
        tooltipId: 'bottom-tooltip',
        owner: { left: 210, top: 320 },
        tooltip: { top: 100, bottom: 320 },
        checksOwnerTap: true
    }
];

describe('regression', () => {
    describe('Tooltip chooses the opposite side before viewport clamping', () => {
        beforeEach(async function() {
            await this.browser.yaOpenRegressionJson('tooltips/tooltip-position-fallback');
        });

        for (const testCase of cases) {
            hermione.only.in('chromeMobile', 'The test sets the viewport through Chrome DevTools');
            it(`Places ${testCase.name} tooltip away from its owner`, async function() {
                const browser = this.browser;
                const deviceMetrics = await browser.execute(() => ({
                    width: window.innerWidth,
                    height: window.innerHeight,
                    deviceScaleFactor: window.devicePixelRatio,
                    mobile: true
                }));

                await browser.sendCommand('Emulation.setDeviceMetricsOverride', {
                    ...deviceMetrics,
                    width: 500,
                    height: 500,
                    mobile: false
                });

                try {
                    await browser.execute((ownerId, owner) => {
                        const node = document.querySelector(`[data-test-id="${ownerId}"]`);
                        Object.assign(node.style, {
                            position: 'fixed',
                            left: `${owner.left}px`,
                            top: `${owner.top}px`,
                            margin: '0'
                        });
                    }, testCase.ownerId, testCase.owner);

                    await browser.$(`[data-test-id="${testCase.ownerId}"]`).then(elem => elem.click());
                    await browser.$(`[data-test-id="${testCase.tooltipId}"]`).then(elem => elem.waitForDisplayed());

                    const layout = await browser.execute((ownerId, tooltipId) => {
                        const owner = document.querySelector(`[data-test-id="${ownerId}"]`).getBoundingClientRect();
                        const tooltip = document.querySelector(`[data-test-id="${tooltipId}"]`).getBoundingClientRect();
                        return {
                            owner: {
                                left: owner.left,
                                top: owner.top,
                                right: owner.right,
                                bottom: owner.bottom,
                                x: Math.round((owner.left + owner.right) / 2),
                                y: Math.round((owner.top + owner.bottom) / 2)
                            },
                            tooltip: {
                                left: tooltip.left,
                                top: tooltip.top,
                                right: tooltip.right,
                                bottom: tooltip.bottom
                            }
                        };
                    }, testCase.ownerId, testCase.tooltipId);

                    layout.owner.left.should.equal(testCase.owner.left);
                    layout.owner.top.should.equal(testCase.owner.top);
                    for (const [key, value] of Object.entries(testCase.tooltip)) {
                        layout.tooltip[key].should.equal(value);
                    }

                    if (testCase.checksOwnerTap) {
                        try {
                            await browser.performActions([{
                                type: 'pointer',
                                id: 'mouse',
                                parameters: { pointerType: 'mouse' },
                                actions: [
                                    {
                                        type: 'pointerMove',
                                        origin: 'viewport',
                                        x: layout.owner.x,
                                        y: layout.owner.y
                                    },
                                    { type: 'pointerDown', button: 0 },
                                    { type: 'pointerUp', button: 0 }
                                ]
                            }]);
                        } finally {
                            await browser.releaseActions();
                        }

                        const ownerCounter = await browser.$('[data-test-id="owner-taps"]');
                        const tooltipCounter = await browser.$('[data-test-id="tooltip-taps"]');
                        (await ownerCounter.getText()).should.equal('Owner taps: 2');
                        (await tooltipCounter.getText()).should.equal('Tooltip taps: 0');
                    }
                } finally {
                    await browser.sendCommand('Emulation.setDeviceMetricsOverride', deviceMetrics);
                }
            });
        }
    });
});
