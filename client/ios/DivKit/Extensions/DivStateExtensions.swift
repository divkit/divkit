import CoreFoundation
import CoreGraphics
import Foundation
import LayoutKit
import VGSL

extension DivState: DivBlockModeling {
  public func makeBlock(context parentContext: DivBlockModelingContext) throws -> Block {
    let stateId = parentContext.overridenId ?? divId ?? id ?? ""
    let context = modifiedContextParentPath(parentContext)
    var swipeOutActions: [DivAction] = []
    let block = try applyBaseProperties(
      to: {
        let result = try makeBaseBlock(context: context, id: stateId)
        swipeOutActions = result.swipeOutActions
        return result.block
      },
      context: context,
      actionsHolder: self,
      clipToBounds: resolveClipToBounds(context.expressionResolver)
    )
    return addSwipeHandling(to: block, swipeOutActions: swipeOutActions, context: context)
  }

  private func makeBaseBlock(
    context: DivBlockModelingContext,
    id: String
  ) throws -> (block: Block, swipeOutActions: [DivAction]) {
    if id == "" {
      context.addWarning(message: "DivState has no id")
    }

    let divStatePath = context.parentDivStatePath + id
    let defaultStateId = resolveDefaultStateId(context.expressionResolver)
    let stateManager = context.stateManager
    if let stateIdVariable {
      let stateBinding = context.makeBinding(
        variableName: stateIdVariable,
        defaultValue: defaultStateId ?? states[0].stateId
      )
      stateManager.setState(stateBlockPath: divStatePath, stateBinding: stateBinding)
    } else {
      stateManager.resetBinding(for: divStatePath)
    }
    let stateManagerItem = stateManager.get(stateBlockPath: divStatePath)

    let expressionResolver = context.expressionResolver
    let activeState = states.first { $0.stateId == stateManagerItem?.currentStateID.rawValue }
      ?? states.first { $0.stateId == defaultStateId }
      ?? states[0]
    let activeStateID = DivStateID(rawValue: activeState.stateId)
    let activeStatePath = divStatePath + activeStateID

    var previousBlock: Block?
    var animationIn: [TransitioningAnimation]?
    var animationOut: [TransitioningAnimation]?
    let activeStateId = activeState.stateId
    if let stateManagerItem,
       let previousState = getPreviousState(stateManagerItem: stateManagerItem),
       previousState.stateId != activeStateId,
       let previousDiv = previousState.div {
      context.triggersStorage?
        .disableTriggers(path: context.path + previousState.stateId)
      context.triggersStorage?.enableTriggers(path: context.path + activeStateId)

      // state changed -> drop visibility cache for all children
      if let parentPrefix = context.path.parent {
        context.lastVisibleBoundsCache.dropVisibleBounds(prefix: parentPrefix)
      }
      var previousContext = context.makeContextForState(id: id, stateId: previousState.stateId)
      // The outgoing subtree exists only for the transition, not for action addressing.
      previousContext.isOutgoingState = true
      previousBlock = try previousDiv.value.makeBlock(context: previousContext)
      animationOut = previousState.animationOut?
        .makeTransitioningAnimations(for: .disappearing, with: expressionResolver)
      animationIn = activeState.animationIn?
        .makeTransitioningAnimations(for: .appearing, with: expressionResolver)
    }

    if let div = activeState.div {
      stateManager.updateBlockIdsWithStateChangeTransition(
        statePath: activeStatePath,
        div: div
      )
    }

    let activeStateDiv = activeState.div?.value
    let activeBlock = try activeStateDiv?.makeBlock(
      context: context.makeContextForState(
        id: id,
        stateId: activeStateId
      )
    ) ?? stub

    // state is being applied, updating DivStateManager
    stateManager.setState(stateBlockPath: divStatePath, stateID: activeStateID)

    let defaultStateAlignment = BlockAlignment2D(
      horizontal: .leading,
      vertical: .leading
    )
    let stateAlignment = activeStateDiv?
      .resolveAlignment(context, defaultAlignment: defaultStateAlignment)
      ?? defaultStateAlignment
    let hasAnimation = animationOut != nil || animationIn != nil || activeState.animationOut != nil
    let child = if hasAnimation {
      LayeredBlock.Child(
        content: TransitioningBlock(
          from: previousBlock,
          to: activeBlock,
          animationOut: animationOut,
          animationIn: animationIn
        ),
        alignment: stateAlignment
      )
    } else {
      LayeredBlock.Child(
        content: activeBlock,
        alignment: stateAlignment
      )
    }

    let block = LayeredBlock(
      widthTrait: resolveContentWidthTrait(context),
      heightTrait: resolveContentHeightTrait(context),
      children: [child]
    ).addingStateBlock(
      ids: stateManager.getVisibleIds(statePath: activeStatePath)
    )
    return (block: block, swipeOutActions: activeState.swipeOutActions ?? [])
  }

  private func addSwipeHandling(
    to child: Block,
    swipeOutActions: [DivAction],
    context: DivBlockModelingContext
  ) -> Block {
    guard !swipeOutActions.isEmpty else { return child }

    return SwipeContainerBlock(
      child: child,
      state: .default,
      path: context.path,
      swipeOutActionProviders: swipeOutActions.map { action in
        Variable { action.uiAction(context: context) }
      }
    )
  }

  private func getPreviousState(
    stateManagerItem: DivStateManager.Item
  ) -> DivState.State? {
    switch stateManagerItem.previousState {
    case .empty:
      nil
    case .initial:
      states[0]
    case let .withID(stateId):
      states.first(where: { $0.stateId == stateId.rawValue })
    }
  }
}

private let stub: Block = EmptyBlock.zeroSized

extension DivBlockModelingContext {
  fileprivate func makeContextForState(
    id: String,
    stateId: String
  ) -> DivBlockModelingContext {
    modifying(
      pathSuffix: stateId,
      parentDivStatePath: parentDivStatePath + id + stateId
    )
  }
}
