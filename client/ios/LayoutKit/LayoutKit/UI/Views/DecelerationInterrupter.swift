#if os(iOS)
import UIKit
import UIKit.UIGestureRecognizerSubclass
import VGSL

@MainActor
protocol DecelerationInterrupterDelegate: AnyObject {
  var scrollSnapshot: DecelerationInterrupter.Snapshot { get }
  func settleInterruptedScroll(_ snapshot: DecelerationInterrupter.Snapshot)
}

@MainActor
final class DecelerationInterrupter {
  struct Snapshot: Equatable {
    let path: UIElementPath
    let offset: CGFloat
    let pagingTarget: CGFloat?
  }

  typealias Completion = @MainActor () -> Void
  typealias Scheduler = (@escaping Completion) -> Void

  weak var delegate: DecelerationInterrupterDelegate?

  private weak var scrollView: (UIScrollView & TapControlScrollView)?
  private let touchRecognizer = DecelerationTouchRecognizer()
  private let schedule: Scheduler

  init(
    scrollView: UIScrollView & TapControlScrollView,
    schedule: @escaping Scheduler = { completion in
      DispatchQueue.main.async { completion() }
    }
  ) {
    self.scrollView = scrollView
    self.schedule = schedule
    touchRecognizer.delaysTouchesBegan = true
    scrollView.addGestureRecognizer(touchRecognizer)
  }

  func interrupt(at timestamp: TimeInterval) {
    guard let scrollView, scrollView.isDecelerating,
          let snapshot = delegate?.scrollSnapshot else { return }

    // UIKit can claim a new touch immediately while its scroll view is decelerating.
    scrollView.performWithDetachedDelegate {
      scrollView.setContentOffset(scrollView.contentOffset, animated: false)
    }

    guard !scrollView.isDecelerating else { return }

    if !scrollView.allowTapWhileScroll {
      touchRecognizer.touchTimestamp = timestamp
    }

    // Complete the scroll after UIKit finishes delivering the new touch.
    schedule { [weak self] in
      guard let self, let scrollView = self.scrollView, !scrollView.isDragging,
            let delegate, delegate.scrollSnapshot == snapshot else { return }
      delegate.settleInterruptedScroll(snapshot)
    }
  }
}

final class DecelerationTouchRecognizer: UIGestureRecognizer {
  var touchTimestamp: TimeInterval?

  override func touchesBegan(_: Set<UITouch>, with event: UIEvent) {
    if event.timestamp != touchTimestamp {
      state = .failed
    }
  }

  override func touchesEnded(_: Set<UITouch>, with _: UIEvent) {
    state = .recognized
  }

  override func touchesCancelled(_: Set<UITouch>, with _: UIEvent) {
    state = .cancelled
  }

  override func canPrevent(_ preventedGestureRecognizer: UIGestureRecognizer) -> Bool {
    // Native pans can take over the touch as soon as it becomes a drag.
    isPressRecognizer(preventedGestureRecognizer)
      && super.canPrevent(preventedGestureRecognizer)
  }

  override func shouldBeRequiredToFail(by otherGestureRecognizer: UIGestureRecognizer) -> Bool {
    guard let view, let otherView = otherGestureRecognizer.view else { return false }
    return isPressRecognizer(otherGestureRecognizer) && otherView.isDescendant(of: view)
  }

  private func isPressRecognizer(_ recognizer: UIGestureRecognizer) -> Bool {
    recognizer is UITapGestureRecognizer || recognizer is UILongPressGestureRecognizer
  }
}
#endif
