import CoreGraphics
import VGSL

public final class SwipeContainerBlock: WrapperBlock {
  public enum State: ElementState {
    case normal
    case right
    case left

    public static let `default` = State.normal
  }

  enum SwipeOutActions: Equatable {
    case actions([UserInterfaceAction])
    case deferred(Provider)

    final class Provider {
      let actions: [Variable<UserInterfaceAction?>]

      init(_ actions: [Variable<UserInterfaceAction?>]) {
        self.actions = actions
      }
    }

    static func ==(lhs: SwipeOutActions, rhs: SwipeOutActions) -> Bool {
      switch (lhs, rhs) {
      case let (.actions(lhs), .actions(rhs)):
        lhs == rhs
      case let (.deferred(lhs), .deferred(rhs)):
        lhs === rhs
      case (.actions, .deferred), (.deferred, .actions):
        false
      }
    }

    func resolve() -> [UserInterfaceAction] {
      switch self {
      case let .actions(actions):
        actions
      case let .deferred(provider):
        provider.actions.compactMap(\.value)
      }
    }
  }

  public let child: Block

  let swipeActions: SwipeOutActions
  let path: UIElementPath
  let state: State

  var swipeOutActions: [UserInterfaceAction] { swipeActions.resolve() }

  public init(
    child: Block,
    state: State,
    path: UIElementPath,
    swipeOutActions: [UserInterfaceAction]
  ) {
    self.child = child
    self.path = path
    self.state = state
    swipeActions = .actions(swipeOutActions)
  }

  public convenience init(
    child: Block,
    state: State,
    path: UIElementPath,
    swipeOutActionProviders: [Variable<UserInterfaceAction?>]
  ) {
    self.init(
      child: child,
      state: state,
      path: path,
      swipeActions: .deferred(SwipeOutActions.Provider(swipeOutActionProviders))
    )
  }

  private init(
    child: Block,
    state: State,
    path: UIElementPath,
    swipeActions: SwipeOutActions
  ) {
    self.child = child
    self.path = path
    self.state = state
    self.swipeActions = swipeActions
  }

  public static func ==(lhs: SwipeContainerBlock, rhs: SwipeContainerBlock) -> Bool {
    lhs.child == rhs.child
      && lhs.swipeActions == rhs.swipeActions
      && lhs.path == rhs.path
      && lhs.state == rhs.state
  }

  public func intrinsicContentHeight(forWidth: CGFloat) -> CGFloat {
    switch state {
    case .normal:
      child.intrinsicContentHeight(forWidth: forWidth)
    case .left, .right:
      0
    }
  }

  public func makeCopy(wrapping child: Block) -> SwipeContainerBlock {
    SwipeContainerBlock(
      child: child,
      state: state,
      path: path,
      swipeActions: swipeActions
    )
  }

  public func equals(_ other: Block) -> Bool {
    guard let other = other as? SwipeContainerBlock else {
      return false
    }

    return self == other
  }
}

extension SwipeContainerBlock: LayoutCaching {
  public func laidOut(for width: CGFloat) -> Block {
    makeCopy(wrapping: child.laidOut(for: width))
  }

  public func laidOut(for size: CGSize) -> Block {
    makeCopy(wrapping: child.laidOut(for: size))
  }
}

extension SwipeContainerBlock: ElementStateUpdating {
  public func updated(withStates states: BlocksState) throws -> SwipeContainerBlock {
    let newChild = try child.updated(withStates: states)
    let newState: State = states.getState(at: path) ?? state
    if newChild === child, newState == state {
      return self
    }

    return SwipeContainerBlock(
      child: newChild,
      state: newState,
      path: path,
      swipeActions: swipeActions
    )
  }
}

extension SwipeContainerBlock: ElementFocusUpdating {
  public func updated(path: UIElementPath, isFocused: Bool) throws -> SwipeContainerBlock {
    let newChild = try child.updated(path: path, isFocused: isFocused)
    if newChild === child {
      return self
    }

    return SwipeContainerBlock(
      child: newChild,
      state: state,
      path: self.path,
      swipeActions: swipeActions
    )
  }
}
