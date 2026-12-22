package com.yandex.divkit.demo.div

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.yandex.div.DivDataTag
import com.yandex.div.core.Div2Context
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.core.view2.Div2View
import com.yandex.div2.DivData

class DivViewAdapter(
    val context: Div2Context
) : RecyclerView.Adapter<DivViewHolder>() {

    private val items = mutableListOf<DivItem>()

    private var resetCount = 0
    private var startAnimationCount = 0
    private var stopAnimationCount = 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        DivViewHolder(
            Div2View(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        )

    override fun onBindViewHolder(holder: DivViewHolder, position: Int) {
        with(items[position]) {
            holder.view.prepareForRecycleOrCleanup(newData = this.data, newDataTag = DivDataTag(this.id))
            holder.setData(this)
        }
        if (resetCount >= 0) {
            resetCount--
            holder.view.resetToInitialState()
        }
        if (startAnimationCount >= 0) {
            startAnimationCount--
            holder.view.startDivAnimation()
        }
        if (stopAnimationCount >= 0) {
            stopAnimationCount--
            holder.view.stopDivAnimation()
        }
    }

    override fun getItemCount() = items.size

    fun addFromJson(json: JsonObject) {
        add(json.parseToDiv2())
    }

    fun add(divData: DivData) {
        items.addFirstItem(DivItem(divData))
        notifyItemInserted(0)
    }

    fun remove(itemId: Int) {
        items.removeAt(itemId)
        notifyItemRemoved(itemId)
    }

    fun removeAll() {
        val itemCount = items.size
        items.clear()
        notifyItemRangeRemoved(0, itemCount)
    }

    fun resetAll() {
        resetCount = items.size
        notifyDataSetChanged()
    }

    fun startAllAnimation() {
        startAnimationCount = items.size
        notifyDataSetChanged()
    }

    fun stopAllAnimation() {
        stopAnimationCount = items.size
        notifyDataSetChanged()
    }

    fun clear() {
        items.clear()
    }

    fun toJson() = JsonArray {
        items.forEach { add(it.data.writeToJSON().asJsonObject()) }
    }

    fun fromJson(array: JsonArray) {
        items.clear()
        addArrayFromJson(array)
        notifyDataSetChanged()
    }

    fun addArrayFromJson(array: JsonArray) {
        items.addAll(List(array.size) { DivItem(array.getObject(it).parseToDiv2()) })
    }

    private fun <T> MutableList<T>.addFirstItem(t: T) = add(0, t)
}
