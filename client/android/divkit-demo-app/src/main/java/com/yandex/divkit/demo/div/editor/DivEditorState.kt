package com.yandex.divkit.demo.div.editor

import com.yandex.div.core.json.JsonObject
import com.yandex.div.data.Variable
import com.yandex.div2.DivData
import com.yandex.divkit.demo.div.isDiv2Data

sealed class DivEditorState {

    data object InitialState : DivEditorState()

    data object LoadingState : DivEditorState()

    data class FailedState(
        val message: String
    ) : DivEditorState()

    data class DivReceivedState(
        val divDataList: List<DivData>,
        val rawDiv: JsonObject,
        val variables: List<Variable>,
    ) : DivEditorState() {
        val isSingleCard: Boolean = rawDiv.isDiv2Data()
    }
}
