#if os(iOS)
@testable import LayoutKit
import Testing
import UIKit

@MainActor
struct DecelerationInterrupterTests {
  enum Intervention: CaseIterable {
    case drag, rebind, offsetChange, targetChange
  }

  @Test(arguments: [false, true])
  func stopsDecelerationBeforeSettlingAndHonorsTapPolicy(allowTapWhileScroll: Bool) {
    let harness = Harness()
    harness.scrollView.allowTapWhileScroll = allowTapWhileScroll
    harness.scrollView.isCoasting = true
    harness.scrollView.contentOffset = CGPoint(x: 24, y: 0)

    harness.interrupter.interrupt(at: 42)
    harness.interrupter.interrupt(at: 43)

    #expect(harness.scrollView.offsetChanges == [
      .init(offset: CGPoint(x: 24, y: 0), animated: false),
    ])
    #expect(harness.scrollView.didStopWithDelegateDetached)
    #expect(harness.scrollView.delegate === harness)
    #expect(harness.touchRecognizer?.touchTimestamp == (allowTapWhileScroll ? nil : 42))
    #expect(harness.settled.isEmpty)
    #expect(harness.pending.count == 1)

    harness.pending.first?()

    #expect(harness.settled == [harness.scrollSnapshot])
  }

  @Test
  func idleScrollDoesNotArmOrSchedule() {
    let harness = Harness()

    harness.interrupter.interrupt(at: 42)

    #expect(harness.scrollView.offsetChanges.isEmpty)
    #expect(harness.touchRecognizer?.touchTimestamp == nil)
    #expect(harness.pending.isEmpty)
  }

  @Test
  func scrollThatKeepsDeceleratingDoesNotArmOrSchedule() {
    let harness = Harness()
    harness.scrollView.isCoasting = true
    harness.scrollView.stopsOnOffsetChange = false

    harness.interrupter.interrupt(at: 42)

    #expect(harness.scrollView.offsetChanges.count == 1)
    #expect(harness.touchRecognizer?.touchTimestamp == nil)
    #expect(harness.pending.isEmpty)
  }

  @Test(arguments: Intervention.allCases)
  func skipsSettlingAfterScrollStateChanges(_ intervention: Intervention) {
    let harness = Harness()
    harness.scrollView.isCoasting = true
    harness.interrupter.interrupt(at: 42)
    #expect(harness.pending.count == 1)

    switch intervention {
    case .drag:
      harness.scrollView.isBeingDragged = true
    case .rebind:
      harness.path = UIElementPath("reused-gallery")
    case .offsetChange:
      harness.scrollView.contentOffset.x += 1
    case .targetChange:
      harness.pagingTarget = 200
    }
    harness.pending.first?()

    #expect(harness.settled.isEmpty)
  }
}

@MainActor
private final class Harness: NSObject, DecelerationInterrupterDelegate, UIScrollViewDelegate {
  let scrollView = ScrollViewSpy()
  var path = UIElementPath("gallery")
  var pagingTarget: CGFloat? = 100
  var pending: [DecelerationInterrupter.Completion] = []
  var settled: [DecelerationInterrupter.Snapshot] = []

  lazy var interrupter: DecelerationInterrupter = {
    let interrupter = DecelerationInterrupter(scrollView: scrollView) { [weak self] completion in
      self?.pending.append(completion)
    }
    interrupter.delegate = self
    return interrupter
  }()

  var touchRecognizer: DecelerationTouchRecognizer? {
    scrollView.gestureRecognizers?.compactMap { $0 as? DecelerationTouchRecognizer }.first
  }

  var scrollSnapshot: DecelerationInterrupter.Snapshot {
    .init(path: path, offset: scrollView.contentOffset.x, pagingTarget: pagingTarget)
  }

  override init() {
    super.init()
    scrollView.delegate = self
  }

  func settleInterruptedScroll(_ snapshot: DecelerationInterrupter.Snapshot) {
    settled.append(snapshot)
  }
}

private final class ScrollViewSpy: UIScrollView, TapControlScrollView {
  struct OffsetChange: Equatable {
    let offset: CGPoint
    let animated: Bool
  }

  override var isDecelerating: Bool { isCoasting }
  override var isDragging: Bool { isBeingDragged }

  var isCoasting = false
  var isBeingDragged = false
  var allowTapWhileScroll = false
  var stopsOnOffsetChange = true
  private(set) var offsetChanges: [OffsetChange] = []
  private(set) var didStopWithDelegateDetached = false

  override func setContentOffset(_ contentOffset: CGPoint, animated: Bool) {
    offsetChanges.append(.init(offset: contentOffset, animated: animated))
    didStopWithDelegateDetached = delegate == nil
    if stopsOnOffsetChange {
      isCoasting = false
    }
  }
}
#endif
