package com.yandex.div.compose.di

import com.yandex.div.compose.expressions.AndroidExpressionCacheResolver
import com.yandex.div.compose.expressions.DivComposeExpressionResolver
import com.yandex.div.compose.expressions.ExpressionCache
import com.yandex.div.runtime.expression.ExpressionResolver
import com.yandex.div.runtime.variable.VariableSource
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.Provides

@BindingContainer
internal interface DivLocalModule {

    @Binds
    fun bindExpressionResolver(impl: DivComposeExpressionResolver): ExpressionResolver

    @Binds
    fun bindExpressionCacheResolver(impl: AndroidExpressionCacheResolver): ExpressionCache.Resolver

    companion object {
        @Provides
        fun provideVariableSource(resolver: DivComposeExpressionResolver): VariableSource =
            resolver.variableSource
    }
}
