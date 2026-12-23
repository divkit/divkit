package com.yandex.div.core.type

import com.yandex.div.core.annotations.InternalApi

public class Url private constructor(
    private val value: String,
    private val components: UrlComponents
) {

    /**
     * The scheme, or an empty string for a relative reference.
     */
    public val scheme: String
        get() = components.scheme

    /**
     * Percent-decoded authority, or `null` when the url has no `//` part.
     */
    public val authority: String?
        get() = components.authority

    /**
     * Returns the percent-decoded value of the first query parameter with the given name,
     * an empty string when the parameter has no value, or `null` when it's missing.
     * The parameter name is percent-encoded before matching, and `+` in the value is decoded as a space.
     * Malformed escapes in raw DivKit URLs are replaced with the Unicode replacement character.
     */
    public fun getQueryParameter(name: String): String? = components.getQueryParameter(name)

    /**
     * Returns `false` when the parameter value is `false` or `0` ignoring case,
     * [defaultValue] when the parameter is missing, and `true` otherwise.
     */
    public fun getBooleanQueryParameter(name: String, defaultValue: Boolean): Boolean {
        val flag = getQueryParameter(name)?.lowercase() ?: return defaultValue
        return flag != "false" && flag != "0"
    }

    override fun toString(): String = value

    override fun equals(other: Any?): Boolean = other is Url && value == other.value

    override fun hashCode(): Int = value.hashCode()

    public companion object {

        /**
         * Creates an absolute URL, preserving [urlString] as given.
         *
         * @throws IllegalArgumentException if the scheme is missing or the URL is malformed.
         */
        public fun absolute(urlString: String): Url {
            return create(urlString, allowRelative = false)
        }

        /**
         * Parses an absolute URL or a relative reference, including the empty string.
         * Preserves [urlString] without resolving it against a base URL.
         *
         * @throws IllegalArgumentException if the URL or reference is malformed.
         */
        public fun relative(urlString: String): Url {
            return create(urlString, allowRelative = true)
        }

        @Deprecated("Use Url.relative(urlString) instead.", replaceWith = ReplaceWith("relative(urlString)"))
        public fun parse(urlString: String): Url {
            return relative(urlString)
        }

        private fun create(urlString: String, allowRelative: Boolean): Url {
            val components = UrlComponents(urlString)
            UrlValidator.requireValid(components, allowRelative)
            return Url(urlString, components)
        }

        /**
         * Stores [urlString] as given without validating its syntax.
         * DivKit JSON may contain URLs with malformed escapes.
         */
        @InternalApi
        public fun wrap(urlString: String): Url = Url(urlString, UrlComponents(urlString))
    }
}
