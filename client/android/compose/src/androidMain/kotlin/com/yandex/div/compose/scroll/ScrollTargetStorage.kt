package com.yandex.div.compose.scroll

import com.yandex.div.compose.di.DivViewScope
import dev.zacsweers.metro.Inject

@DivViewScope
@Inject
internal class ScrollTargetStorage : ScrollTargetRegistry<ScrollTarget>()
