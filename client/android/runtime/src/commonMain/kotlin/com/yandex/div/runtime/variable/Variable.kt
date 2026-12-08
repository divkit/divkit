package com.yandex.div.runtime.variable

import com.yandex.div.core.ObserverList
import com.yandex.div.core.annotations.InternalApi
import com.yandex.div.core.json.JsonArray
import com.yandex.div.core.json.JsonObject
import com.yandex.div.core.type.Color
import com.yandex.div.core.type.Url
import com.yandex.div.model.DivEvaluableType
import com.yandex.div.model.expression.Expression
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlin.concurrent.Volatile

/**
 * Mutable value that expressions refer to by name. Change it on the thread that owns its observers.
 */
public sealed class Variable {

    internal val lock = SynchronizedObject()
    public abstract val name: String
    protected val observers: ObserverList<(Variable) -> Unit> = ObserverList()

    public class StringVariable(
        override val name: String,
        public val defaultValue: String,
    ) : Variable() {

        @Volatile
        internal var value: String = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }
    }

    public class IntegerVariable(
        override val name: String,
        public val defaultValue: Long,
    ) : Variable() {

        @Volatile
        internal var value: Long = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: Long) {
            value = newValue
        }
    }

    public class BooleanVariable(
        override val name: String,
        public val defaultValue: Boolean,
    ) : Variable() {

        @Volatile
        internal var value: Boolean = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: Boolean) {
            value = newValue
        }
    }

    public class DoubleVariable(
        override val name: String,
        public val defaultValue: Double,
    ) : Variable() {

        @Volatile
        internal var value: Double = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: Double) {
            value = newValue
        }
    }

    public class ColorVariable(
        override val name: String,
        public val defaultValue: Color,
    ) : Variable() {

        @Volatile
        internal var value: Color = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: Color) {
            value = newValue
        }
    }

    public class UrlVariable internal constructor(
        override val name: String,
        public val defaultValue: Url,
        internal val acceptsRawUrlReferences: Boolean,
    ) : Variable() {

        public constructor(name: String, defaultValue: Url) : this(name, defaultValue, false)

        @Volatile
        internal var value: Url = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field == value) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: Url) {
            value = newValue
        }
    }

    public class DictVariable(
        override val name: String,
        public val defaultValue: JsonObject,
    ) : Variable() {

        @Volatile
        internal var value: JsonObject = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field.isStructurallyEqualTo(value)) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: JsonObject) {
            value = newValue
        }
    }

    public class ArrayVariable(
        override val name: String,
        public val defaultValue: JsonArray,
    ) : Variable() {

        @Volatile
        internal var value: JsonArray = defaultValue
            set(value) {
                synchronized(lock) {
                    if (field.isStructurallyEqualTo(value)) {
                        return
                    }
                    field = value
                }
                notifyVariableChanged(this)
            }

        public fun set(newValue: JsonArray) {
            value = newValue
        }
    }

    public class PropertyVariable @InternalApi constructor(
        override val name: String,
        @property:InternalApi public val valueType: DivEvaluableType,
        delegate: PropertyDelegate,
    ) : Variable() {

        @InternalApi
        @Volatile
        public var delegate: PropertyDelegate = delegate
            set(value) {
                synchronized(lock) {
                    field.release()
                    field = value
                    if (!observers.isEmpty) {
                        field.observe { notifyVariableChanged(this) }
                    }
                }
            }

        internal var value: Any
            get() = synchronized(lock) { delegate.get() }
            set(value) = synchronized(lock) { delegate.set(value) }

        @InternalApi
        public val getExpression: Expression<*>
            get() = synchronized(lock) { delegate.getExpression }

        override fun addObserver(observer: (Variable) -> Unit): Unit = synchronized(lock) {
            if (observers.isEmpty) {
                delegate.observe { notifyVariableChanged(this) }
            }
            super.addObserver(observer)
        }

        override fun removeObserver(observer: (Variable) -> Unit): Unit = synchronized(lock) {
            super.removeObserver(observer)
            if (observers.isEmpty) {
                delegate.release()
            }
        }

        @InternalApi
        public fun set(newValue: Any) {
            value = newValue
        }
    }

    public fun getValue(): Any {
        return when (this) {
            is StringVariable -> value
            is IntegerVariable -> value
            is BooleanVariable -> value
            is DoubleVariable -> value
            is ColorVariable -> value
            is UrlVariable -> value
            is DictVariable -> value
            is ArrayVariable -> value
            is PropertyVariable -> value
        }
    }

    public fun getDefaultValue(): Any {
        return when (this) {
            is StringVariable -> defaultValue
            is IntegerVariable -> defaultValue
            is BooleanVariable -> defaultValue
            is DoubleVariable -> defaultValue
            is ColorVariable -> defaultValue
            is UrlVariable -> defaultValue
            is DictVariable -> defaultValue
            is ArrayVariable -> defaultValue
            is PropertyVariable -> throw UnsupportedOperationException(
                "PropertyVariable '$name' has no default value"
            )
        }
    }

    public open fun addObserver(observer: (Variable) -> Unit): Unit = synchronized(lock) {
        observers.addObserver(observer)
    }

    public open fun removeObserver(observer: (Variable) -> Unit): Unit = synchronized(lock) {
        observers.removeObserver(observer)
    }

    protected fun notifyVariableChanged(v: Variable) {
        val observers = synchronized(lock) {
            observers.toList()
        }
        observers.forEach { it.invoke(v) }
    }

    @Throws(VariableMutationException::class)
    public fun set(newValue: String) {
        return when (this) {
            is StringVariable -> value = newValue
            is IntegerVariable -> value = newValue.parseAsLong()
            is BooleanVariable -> value = newValue.parseAsBoolean()
            is DoubleVariable -> value = newValue.parseAsDouble()
            is ColorVariable -> value = newValue.parseAsColor()
            is UrlVariable -> value = if (acceptsRawUrlReferences) {
                Url.createUnchecked(newValue)
            } else {
                newValue.parseAsUrl()
            }
            is DictVariable -> value = newValue.parseAsJsonObject()
            is ArrayVariable -> value = newValue.parseAsJsonArray()
            is PropertyVariable -> delegate.set(newValue)
        }
    }

    @Throws(VariableMutationException::class)
    public fun setValue(from: Variable) {
        when {
            this is StringVariable && from is StringVariable -> this.value = from.value
            this is IntegerVariable && from is IntegerVariable -> this.value = from.value
            this is BooleanVariable && from is BooleanVariable -> this.value = from.value
            this is DoubleVariable && from is DoubleVariable -> this.value = from.value
            this is ColorVariable && from is ColorVariable -> this.value = from.value
            this is UrlVariable && from is UrlVariable -> this.value = from.value
            this is DictVariable && from is DictVariable -> this.value = from.value
            this is ArrayVariable && from is ArrayVariable -> this.value = from.value
            this is PropertyVariable && from is PropertyVariable -> this.value = from.value
            else -> throw VariableMutationException(
                "Setting value to ${describeVariable(this)} " +
                    "from ${describeVariable(from)} not supported!"
            )
        }
    }

    private fun describeVariable(variable: Variable): String {
        val type = when (variable) {
            is ArrayVariable -> "ArrayVariable"
            is BooleanVariable -> "BooleanVariable"
            is ColorVariable -> "ColorVariable"
            is DictVariable -> "DictVariable"
            is DoubleVariable -> "DoubleVariable"
            is IntegerVariable -> "IntegerVariable"
            is PropertyVariable -> "PropertyVariable"
            is StringVariable -> "StringVariable"
            is UrlVariable -> "UrlVariable"
        }

        return "$type(name: '${variable.name}')"
    }

    @InternalApi
    @Throws(VariableMutationException::class)
    public fun setValueDirectly(newValue: Any) {
        try {
            return when (this) {
                is StringVariable -> value = newValue as String
                is IntegerVariable -> value = (newValue as Number).toLong()
                is BooleanVariable -> value = newValue as Boolean
                is DoubleVariable -> value = (newValue as Number).toDouble()
                is ColorVariable -> value = newValue as Color
                is UrlVariable -> value = newValue as Url
                is DictVariable -> value = newValue as JsonObject
                is ArrayVariable -> value = newValue as JsonArray
                is PropertyVariable -> value = newValue
            }
        } catch (_: ClassCastException) {
            throw VariableMutationException(
                "Unable to set value with type ${newValue::class.simpleName} " +
                    "to ${describeVariable(this)}"
            )
        }
    }
}
