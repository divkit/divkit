import CoreGraphics

public final class SwipeContainerBlock: WrapperBlock {
  public enum State: ElementState {
    case normal
    case right
    case left

    public static let `default` = State.normal
  }

  /// Visual position shared by successive renderings of one active div-state.
  public final class Position {
    @MainActor var state = State.normal

    public init() {}
  }

  public let child: Block

  let swipeOutActions: [UserInterfaceAction]
  let path: UIElementPath
  let state: State
  let position: Position?

  public init(
    child: Block,
    state: State,
    path: UIElementPath,
    swipeOutActions: [UserInterfaceAction]
  ) {
    self.child = child
    self.path = path
    self.state = state
    position = nil
    self.swipeOutActions = swipeOutActions
  }

  public convenience init(
    child: Block,
    position: Position,
    path: UIElementPath,
    swipeOutActions: [UserInterfaceAction]
  ) {
    self.init(
      child: child,
      state: .normal,
      path: path,
      swipeOutActions: swipeOutActions,
      position: position
    )
  }

  private init(
    child: Block,
    state: State,
    path: UIElementPath,
    swipeOutActions: [UserInterfaceAction],
    position: Position? = nil
  ) {
    self.child = child
    self.path = path
    self.state = state
    self.position = position
    self.swipeOutActions = swipeOutActions
  }

  public static func ==(lhs: SwipeContainerBlock, rhs: SwipeContainerBlock) -> Bool {
    lhs.child == rhs.child
      && lhs.swipeOutActions == rhs.swipeOutActions
      && lhs.path == rhs.path
      && lhs.state == rhs.state
      && lhs.position === rhs.position
  }

  public func makeCopy(wrapping child: Block) -> SwipeContainerBlock {
    SwipeContainerBlock(
      child: child,
      state: state,
      path: path,
      swipeOutActions: swipeOutActions,
      position: position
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
    let newState: State = position == nil ? states.getState(at: path) ?? state : state
    if newChild === child, newState == state {
      return self
    }

    return SwipeContainerBlock(
      child: newChild,
      state: newState,
      path: path,
      swipeOutActions: swipeOutActions,
      position: position
    )
  }
}
