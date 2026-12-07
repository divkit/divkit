describe('regression', () => {
    describe('Non-modal tooltip is not closed by tap outside', () => {
        beforeEach(async function() {
            await this.browser.yaOpenRegressionJson('tooltips/tooltip-non-modal-keep-on-tap-outside');
        });

        it('Keeps the tooltip inside the viewport and open after a card tap', async function() {
            await this.browser.$('span=Without substrate').then(elem => elem.click());

            const tooltip = await this.browser.$('dialog, [role="dialog"]');
            await tooltip.waitForDisplayed();

            const bounds = await this.browser.execute(() => {
                const node = document.querySelector('dialog, [role="dialog"]');
                const rect = node.getBoundingClientRect();

                return {
                    left: rect.left,
                    top: rect.top,
                    right: rect.right,
                    bottom: rect.bottom,
                    viewportWidth: window.innerWidth,
                    viewportHeight: window.innerHeight
                };
            });

            bounds.left.should.be.at.least(0);
            bounds.top.should.be.at.least(0);
            bounds.right.should.be.at.most(bounds.viewportWidth);
            bounds.bottom.should.be.at.most(bounds.viewportHeight);

            await this.browser.$('span=Card button').then(elem => elem.click());

            const counter = await this.browser.$('span=Card button taps: 1');
            (await counter.getText()).should.equal('Card button taps: 1');
            (await tooltip.isDisplayed()).should.equal(true);
        });

        hermione.only.in('chromeMobile', 'The test sets the viewport through Chrome DevTools');
        it('Keeps a right tooltip away from its owner when it fits on the left', async function() {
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
                mobile: false
            });

            try {
                await browser.$('[data-test-id="right-tooltip-owner"]').then(elem => elem.click());
                await browser.$('[data-test-id="right-tooltip-content"]').then(elem => elem.waitForDisplayed());

                const layout = await browser.execute(() => {
                    const owner = document.querySelector('[data-test-id="right-tooltip-owner"]').getBoundingClientRect();
                    const tooltip = document.querySelector('[data-test-id="right-tooltip-content"]').getBoundingClientRect();
                    return {
                        viewportWidth: window.innerWidth,
                        ownerLeft: owner.left,
                        ownerRight: owner.right,
                        x: Math.round((owner.left + owner.right) / 2),
                        y: Math.round((owner.top + owner.bottom) / 2),
                        tooltipLeft: tooltip.left,
                        tooltipRight: tooltip.right
                    };
                });

                layout.viewportWidth.should.equal(500);
                layout.ownerLeft.should.equal(320);
                layout.ownerRight.should.equal(400);

                try {
                    await browser.performActions([{
                        type: 'pointer',
                        id: 'mouse',
                        parameters: { pointerType: 'mouse' },
                        actions: [
                            { type: 'pointerMove', origin: 'viewport', x: layout.x, y: layout.y },
                            { type: 'pointerDown', button: 0 },
                            { type: 'pointerUp', button: 0 }
                        ]
                    }]);
                } finally {
                    await browser.releaseActions();
                }

                const ownerCounter = await browser.$('[data-test-id="right-tooltip-owner-taps"]');
                const tooltipCounter = await browser.$('[data-test-id="right-tooltip-content-taps"]');
                (await tooltipCounter.getText()).should.equal('Tooltip action taps: 0');
                (await ownerCounter.getText()).should.equal('Right tooltip owner taps: 2');
                layout.tooltipLeft.should.equal(100);
                layout.tooltipRight.should.equal(layout.ownerLeft);
            } finally {
                await browser.sendCommand('Emulation.setDeviceMetricsOverride', deviceMetrics);
            }
        });
    });
});
