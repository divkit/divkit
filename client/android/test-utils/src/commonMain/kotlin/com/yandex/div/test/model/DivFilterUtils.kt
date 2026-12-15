package com.yandex.div.test.model

import com.yandex.div.model.DivBlur
import com.yandex.div.model.DivFilter
import com.yandex.div.model.DivFilterRtlMirror

public fun blurFilter(radius: Int): DivFilter {
    return DivFilter.Blur(DivBlur(radius = constant(radius.toLong())))
}

public fun rtlMirrorFilter(): DivFilter {
    return DivFilter.RtlMirror(DivFilterRtlMirror())
}
