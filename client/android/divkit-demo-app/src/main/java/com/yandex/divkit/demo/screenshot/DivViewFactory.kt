package com.yandex.divkit.demo.screenshot

import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.view2.Div2View
import com.yandex.div2.DivData
import com.yandex.divkit.demo.utils.setDataByConfig

internal class Div2ViewFactory(private val context: Div2Context) {

    fun createAndBindViewSync(divData: DivData): Div2View {
        val div2View = Div2View(context)
        div2View.setData(divData, DivDataTag("div2"))
        return div2View
    }

    fun createAndBindViewByConfig(divData: DivData, onBound: (Div2View) -> Unit) {
        val div2View = Div2View(context)
        bindViewByConfig(div2View, divData, onBound)
    }

    fun bindViewByConfig(divView: Div2View, divData: DivData, onBound: (Div2View) -> Unit) {
        divView.setDataByConfig(divData, DivDataTag("div2")) {
            onBound(divView)
        }
    }
}
