package com.yandex.div.compose.di

import com.yandex.div.compose.actions.ActionBlockLocatorFactory
import com.yandex.div.core.state.DivStatePath
import com.yandex.div.runtime.action.DivBlock
import com.yandex.div.runtime.action.DivBlockLocator
import com.yandex.div.runtime.action.DivBlockSearchEnvironment
import com.yandex.div.runtime.expression.ExpressionResolver
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides

@BindingContainer
internal actual interface DivViewPlatformModule {

    companion object {
        // TODO(DIVKIT-11500): search the card tree. Until then actions report their targets as
        // missing.
        @Provides
        fun provideActionBlockLocatorFactory(): ActionBlockLocatorFactory {
            return ActionBlockLocatorFactory { _, _, _ -> DivBlockLocator(EmptyBlockSearchEnvironment) }
        }
    }
}

private object EmptyBlockSearchEnvironment : DivBlockSearchEnvironment {
    override fun rootBlock(): DivBlock? = null
    override fun findDescendants(root: DivBlock): Iterable<DivBlock> = emptyList()
    override fun activeStatesPaths(): Set<DivStatePath> = emptySet()
    override fun findPathsFor(resolver: ExpressionResolver): Collection<DivStatePath> = emptyList()
    override fun itemBuilderSegment(resolver: ExpressionResolver): String? = null
}
