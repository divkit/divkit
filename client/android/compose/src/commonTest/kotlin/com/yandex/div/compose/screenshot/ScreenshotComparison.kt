@file:OptIn(ExperimentalRoborazziApi::class)

package com.yandex.div.compose.screenshot

import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions

/**
 * Tolerances for comparing a screenshot with its golden, the same on all platforms.
 */
internal val screenshotCompareOptions = RoborazziOptions.CompareOptions(
    changeThreshold = 0.001f,
    imageComparator = SimpleImageComparator(maxDistance = 0.015f),
)
