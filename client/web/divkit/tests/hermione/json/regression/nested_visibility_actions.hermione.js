describe('regression', () => {
    describe('Nested visibility actions', () => {
        beforeEach(async function() {
            await this.browser.execute(() => {
                window.divkitLogs = [];
            });
            await this.browser.yaOpenRegressionJson('visibility_actions/article');
        });

        it('Nested visibility actions logs', async function() {
            // Wait for visibility action logging
            await this.browser.pause(1000);
            await this.browser.$('span=EXPAND').then(elem => elem.click());

            await this.browser.assertView('collapse_nested_visibility_actions', '#root');
            await this.browser.$('button=SHOW COMMENTS').then(elem => elem.click());

            await this.browser.assertView('comments_nested_visibility_actions', '#root');
            const expectedLogIds = ['comment_01', 'comment_02', 'comment_03', 'comment_04'];
            await this.browser.waitUntil(async () => {
                const logs = await this.browser.execute(() => window.divkitLogs);
                const logIds = logs.map(log => log.action.log_id);
                return expectedLogIds.every(logId => logIds.includes(logId));
            }, {
                timeout: 5000,
                interval: 100,
                timeoutMsg: 'expected all nested comment visibility actions to be logged'
            });

            await this.browser.$('button=HIDE COMMENTS').then(elem => elem.click());
            const showCommentsButton = await this.browser.$('button=SHOW COMMENTS');
            (await showCommentsButton.isDisplayed()).should.equal(true);
        });
    });
});
