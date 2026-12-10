#if os(iOS)
import CoreGraphics
import Foundation
import UIKit
import UIKit.UIGestureRecognizerSubclass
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

  private var position: SwipeContainerBlock.Position?

  var visibleBoundsTrackingSubviews: [VisibleBoundsTrackingView] {
    swipeContainerView.child.asArray()
  }

  var effectiveBackgroundColor: UIColor? { swipeContainerView.child?.effectiveBackgroundColor }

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

    swipeContainerView.child = model.child.reuse(
      swipeContainerView.child,
      observer: observer,
      overscrollDelegate: overscrollDelegate,
      renderingDelegate: renderingDelegate,
      superview: swipeContainerView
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
      model.swipeOutActions.performSwipe(sendingFrom: self)
    }

    setNeedsLayout()
  }
}

private final class SwipeContainerView: UIScrollView, UIScrollViewDelegate {
  var swipeOutAction: ((SwipeContainerBlock.State) -> Void)?

  var child: BlockView?

  var state = SwipeContainerBlock.State.normal {
    didSet {
      guard state != oldValue else { return }
      isScrollEnabled = state == .normal
      clipsToBounds = state != .normal
      setNeedsLayout()
    }
  }

  private let swipePriority = SwipePriorityPan()
  private var hasActiveGesture = false

  override init(frame: CGRect) {
    super.init(frame: frame)
    swipePriority.delegate = swipePriority
    swipePriority.cancelsTouchesInView = false
    addGestureRecognizer(swipePriority)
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

  override func gestureRecognizerShouldBegin(_ gestureRecognizer: UIGestureRecognizer) -> Bool {
    guard super.gestureRecognizerShouldBegin(gestureRecognizer) else { return false }
    guard gestureRecognizer === panGestureRecognizer else { return true }
    return swipePriority.shouldSwipe(using: panGestureRecognizer)
  }

  override func touchesShouldCancel(in view: UIView) -> Bool {
    // A tappable gallery cell can yield a drag to its scroll view even after tracking the touch.
    if let nested = nestedScroll(from: view) {
      return nested.touchesShouldCancel(in: view)
    }
    return super.touchesShouldCancel(in: view)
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

  fileprivate func nestedScroll(
    from view: UIView?,
    where matches: (UIScrollView) -> Bool = { _ in true }
  ) -> UIScrollView? {
    var candidate = view
    while let child = candidate, child !== self {
      if let scroll = child as? UIScrollView, matches(scroll) { return scroll }
      candidate = child.superview
    }
    return nil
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

/// Nested scroll views wait for this pan. When they can scroll, it fails and lets them begin.
/// The scroll view's own pan handles paging when this pan succeeds.
private final class SwipePriorityPan: UIPanGestureRecognizer, UIGestureRecognizerDelegate {
  private weak var startScroll: UIScrollView?
  private var shouldSwipeAtStart: Bool?

  override func reset() {
    super.reset()
    startScroll = nil
    shouldSwipeAtStart = nil
  }

  func gestureRecognizer(_: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
    guard numberOfTouches == 0 else { return false }
    let container = view as? SwipeContainerView
    startScroll = container?.nestedScroll(from: touch.view)
    return container?.isScrollEnabled == true && startScroll != nil
  }

  func gestureRecognizerShouldBegin(_: UIGestureRecognizer) -> Bool {
    shouldSwipe(using: self)
  }

  func gestureRecognizer(
    _: UIGestureRecognizer,
    shouldBeRequiredToFailBy other: UIGestureRecognizer
  ) -> Bool {
    isNestedPan(other)
  }

  func gestureRecognizer(
    _: UIGestureRecognizer,
    shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer
  ) -> Bool {
    !isNestedPan(other)
  }

  func shouldSwipe(using pan: UIPanGestureRecognizer) -> Bool {
    if let shouldSwipeAtStart { return shouldSwipeAtStart }
    guard let container = view as? SwipeContainerView,
          container.isScrollEnabled else { return false }
    guard let startScroll else { return true }
    let motion = pan.initialMotion(in: container)
    guard motion != .zero else { return false }
    let horizontal = abs(motion.x) > abs(motion.y)
    let shouldSwipe = horizontal && container.nestedScroll(from: startScroll) { scroll in
      scroll.canScrollHorizontally(with: pan.initialMotion(in: scroll).x)
    } == nil
    shouldSwipeAtStart = shouldSwipe
    return shouldSwipe
  }

  private func isNestedPan(_ other: UIGestureRecognizer) -> Bool {
    guard let container = view, let scroll = other.view as? UIScrollView else { return false }
    return other === scroll.panGestureRecognizer && scroll !== container &&
      scroll.isDescendant(of: container)
  }
}

extension UIScrollView {
  fileprivate func canScrollHorizontally(with fingerMotion: CGFloat) -> Bool {
    guard isScrollEnabled, panGestureRecognizer.isEnabled else { return false }
    var minX = -adjustedContentInset.left
    var maxX = contentSize.width - bounds.width + adjustedContentInset.right
    if let pageOffsets = (superview as? GalleryView)?.horizontalPageOffsetRange(for: self) {
      minX = max(minX, pageOffsets.lowerBound)
      maxX = min(maxX, pageOffsets.upperBound)
    }
    guard (maxX - minX).roundedToScreenScale > 0 else { return false }
    let remaining = fingerMotion > 0 ? contentOffset.x - minX : maxX - contentOffset.x
    return remaining.roundedToScreenScale > 0
  }
}

extension UIPanGestureRecognizer {
  fileprivate func initialMotion(in view: UIView) -> CGPoint {
    let displacement = translation(in: view)
    return displacement == .zero ? velocity(in: view) : displacement
  }
}
#endif
