package com.yandex.div.compose.demo.regression

internal data class RegressionScenario(
    val title: String,
    /**
     * The path of the card JSON relative to `regression_test_data`.
     */
    val file: String,
    val steps: List<String> = emptyList(),
    val expectedResults: List<String> = emptyList(),
)
