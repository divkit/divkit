package com.yandex.divkit.demo.div

import android.net.Uri
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.json.asJsonArray
import com.yandex.div.core.json.asJsonObject
import com.yandex.div.core.json.asOrgJsonArray
import com.yandex.div.core.json.asOrgJsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.core.type.toAndroidUri
import com.yandex.div.internal.variables.DeclarationObserver
import com.yandex.div.runtime.variable.DivVariableController
import com.yandex.div.runtime.variable.Variable
import org.json.JSONArray
import org.json.JSONObject
import com.yandex.div.core.expression.variables.DivVariableController as HostController
import com.yandex.div.data.Variable as HostVariable

/**
 * Keeps the demo's shared host variables in sync while the Compose renderer is active.
 */
internal class ComposeHostVariables(private val host: HostController) : DeclarationObserver {
    val controller = DivVariableController()
    private val observed = mutableMapOf<String, HostVariable>()
    private var bound = false
    private var updating = false
    private val fromHost: (HostVariable) -> Unit = { variable ->
        sync { controller.get(variable.name)?.setValueDirectly(variable.runtimeValue()) }
    }
    private val fromCompose: (Variable) -> Unit = { variable ->
        sync {
            val value = when (val current = variable.getValue()) {
                is Url -> current.toAndroidUri()
                is JsonArray -> current.asOrgJsonArray()
                is JsonObject -> current.asOrgJsonObject()
                else -> current
            }
            host.get(variable.name)?.setValueDirectly(value)
        }
    }

    fun bind() {
        if (bound) return
        bound = true
        host.variableSource.observeDeclaration(this)
        host.captureAllVariables().forEach { refresh(it.name) }
    }

    fun unbind() {
        if (!bound) return
        bound = false
        host.variableSource.removeDeclarationObserver(this)
        observed.forEach { (name, variable) ->
            variable.removeObserver(fromHost)
            controller.get(name)?.removeObserver(fromCompose)
        }
        observed.clear()
        controller.replaceAll()
    }

    override fun onDeclared(variable: HostVariable) = refresh(variable.name)

    override fun onUndeclared(variable: HostVariable) = refresh(variable.name)

    private fun refresh(name: String) {
        val variable = host.get(name)
        if (observed[name] === variable) return
        observed.remove(name)?.removeObserver(fromHost)
        controller.get(name)?.removeObserver(fromCompose)
        if (variable == null) {
            controller.removeAll(name)
            return
        }
        observed[name] = variable
        variable.addObserver(fromHost)
        controller.putOrUpdate(variable.toRuntimeVariable())
        controller.get(name)?.addObserver(fromCompose)
    }

    private inline fun sync(block: () -> Unit) {
        if (updating) return
        updating = true
        try {
            block()
        } finally {
            updating = false
        }
    }

    private fun HostVariable.runtimeValue(): Any = when (val value = getValue()) {
        is Uri -> Url.createUnchecked(value.toString())
        is JSONArray -> value.asJsonArray()
        is JSONObject -> value.asJsonObject()
        else -> value
    }

    private fun HostVariable.toRuntimeVariable(): Variable = when (val value = runtimeValue()) {
        is String -> Variable.StringVariable(name, value)
        is Long -> Variable.IntegerVariable(name, value)
        is Boolean -> Variable.BooleanVariable(name, value)
        is Double -> Variable.DoubleVariable(name, value)
        is Color -> Variable.ColorVariable(name, value)
        is Url -> Variable.UrlVariable(name, value)
        is JsonArray -> Variable.ArrayVariable(name, value)
        is JsonObject -> Variable.DictVariable(name, value)
        else -> error("Unsupported host variable '$name'")
    }
}
