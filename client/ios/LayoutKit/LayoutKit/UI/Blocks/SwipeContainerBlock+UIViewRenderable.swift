#if os(iOS)
import CoreGraphics
import Foundation
import UIKit
import VGSL

extension SwipeContainerBlock {
  public static func makeBlockView() -> BlockView { SwipeContainerBlockView() }

  public func canConfigureBlockView(_ view: BlockView) -> Bool {
    view is SwipeContainerBlockView
  }

  public func configureBlockView(
    _ view: BlockView,
    observer: ElementStateObserver?,
    overscrollDelegate: ScrollDelegate?,
    renderingDelegate: RenderingDelegate?
  ) {
    let view = view as! SwipeContainerBlockView
    view.configure(
      model: SwipeContainerBlockView.Model(
        child: child,
        state: state,
        position: position,
        path: path,
        swipeOutActions: swipeOutActions
      ),
      observer: observer,
      overscrollDelegate: overscrollDelegate,
      renderingDelegate: renderingDelegate
    )
  }
}

private final class SwipeContainerBlockView: BlockView, VisibleBoundsTrackingContainer {
  struct Model {
    let child: Block
    let state: SwipeContainerBlock.State
    let position: SwipeContainerBlock.Position?
    let path: UIElementPath
    let swipeOutActions: [UserInterfaceAction]
  }

  private let swipeContainerView = SwipeContainerView()

  private var view: BlockView? {
    didSet {
      swipeContainerView.child = view
    }
  }

  private var position: SwipeContainerBlock.Position?

  var visibleBoundsTrackingSubviews: [VisibleBoundsTrackingView] { view.asArray() }
  var effectiveBackgroundColor: UIColor? { view?.effectiveBackgroundColor }

  override init(frame: CGRect) {
    super.init(frame: frame)
    addSubview(swipeContainerView)
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) {
    fatalError("init(coder:) has not been implemented")
  }

  override func layoutSubviews() {
    super.layoutSubviews()
    swipeContainerView.frame = CGRect(origin: .zero, size: frame.size)
  }

  func configure(
    model: Model,
    observer: ElementStateObserver?,
    overscrollDelegate: ScrollDelegate?,
    renderingDelegate: RenderingDelegate?
  ) {
    if position !== model.position {
      swipeContainerView.cancelSwipe()
    }
    position = model.position

    view = model.child.reuse(
      view,
      observer: observer,
      overscrollDelegate: overscrollDelegate,
      renderingDelegate: renderingDelegate,
      superview: self
    )
    swipeContainerView.state = model.position?.state ?? model.state
    swipeContainerView.swipeOutAction = { [weak self, weak observer] state in
      guard let self else { return }
      if let position = model.position {
        guard position.state == .normal else { return }
        position.state = state
      } else {
        observer?.elementStateChanged(state, forPath: model.path)
      }
      model.swipeOutActions.perform(sendingFrom: self)
    }

    setNeedsLayout()
  }
}

private final class SwipeContainerView: UIScrollView, UIScrollViewDelegate {
  var swipeOutAction: ((SwipeContainerBlock.State) -> Void)?

  var child: UIView? {
    didSet {
      oldValue?.removeFromSuperview()
      maybeAddSubview(child)
    }
  }

  var state = SwipeContainerBlock.State.normal {
    didSet {
      guard state != oldValue else { return }
      isScrollEnabled = state == .normal
      clipsToBounds = state != .normal
      setNeedsLayout()
    }
  }

  private var hasActiveGesture = false

  override init(frame: CGRect) {
    super.init(frame: frame)
    isPagingEnabled = true
    showsHorizontalScrollIndicator = false
    clipsToBounds = false
    delegate = self
    disableContentInsetAdjustmentBehavior()
    scrollsToTop = false
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) {
    fatalError("init(coder:) has not been implemented")
  }

  override func layoutSubviews() {
    super.layoutSubviews()
    contentSize = CGSize(width: bounds.width * 3, height: bounds.height)
    layoutChild()
  }

  func cancelSwipe() {
    hasActiveGesture = false
    if isDragging || isDecelerating {
      isScrollEnabled = false
      isScrollEnabled = state == .normal
    }
    setNeedsLayout()
  }

  func scrollViewWillBeginDragging(_: UIScrollView) {
    hasActiveGesture = true
  }

  func scrollViewDidEndDragging(_: UIScrollView, willDecelerate decelerate: Bool) {
    if !decelerate { finishSwipe() }
  }

  func scrollViewDidEndDecelerating(_: UIScrollView) {
    finishSwipe()
  }

  private func finishSwipe() {
    guard hasActiveGesture, state == .normal else { return }
    hasActiveGesture = false
    guard bounds.width > 0 else { return }
    if bounds.minX < bounds.width * 0.5 {
      state = .left
    } else if bounds.minX > bounds.width * 1.5 {
      state = .right
    } else {
      return
    }
    swipeOutAction?(state)
  }

  private func updateContentOffset() {
    let x: CGFloat = switch state {
    case .left:
      0
    case .normal:
      bounds.width
    case .right:
      bounds.width * 2
    }
    contentOffset = CGPoint(x: x, y: 0)
  }

  private func layoutChild() {
    child?.frame = CGRect(
      x: bounds.width,
      y: 0,
      width: bounds.width,
      height: bounds.height
    )
    if !isDragging, !isDecelerating {
      updateContentOffset()
    }
  }
}
#endif
