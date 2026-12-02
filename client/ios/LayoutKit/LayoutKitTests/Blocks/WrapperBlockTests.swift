import LayoutKit
import VGSL
import XCTest

final class WrapperBlockTests: XCTestCase {
  func test_WhenUpdatesState_SendsStatesToChildren() throws {
    let state = GalleryViewState(contentOffset: 1, itemsCount: 2)
    let states = [GalleryBlockTestModels.path: state]
    let block = wrapperBlock

    let updatedBlock = try block.updated(withStates: states)
    let updatedGalleryBlock = updatedBlock.child as? GalleryBlock
    XCTAssertEqual(updatedGalleryBlock?.state, state)
  }

  func test_swipeContainerUpdatesChildWithAndWithoutOwnState() throws {
    typealias SwipeState = SwipeContainerBlock.State
    let cases: [(initial: SwipeState, update: SwipeState?, expected: SwipeState)] = [
      (.right, nil, .right),
      (.normal, .normal, .normal),
      (.normal, .left, .left),
    ]
    let path: UIElementPath = "swipe_container"
    let child = GalleryBlockTestModels.base
    let childState = GalleryViewState(contentOffset: 1, itemsCount: 2)
    let expectedChild = try GalleryBlock(
      model: child.model,
      state: childState,
      widthTrait: child.widthTrait,
      heightTrait: child.heightTrait
    )

    for scenario in cases {
      var states: BlocksState = [GalleryBlockTestModels.path: childState]
      if let state = scenario.update {
        states[path] = state
      }
      let block = SwipeContainerBlock(
        child: child,
        state: scenario.initial,
        path: path,
        swipeOutActions: []
      )

      let updated = try block.updated(withStates: states)
      let expected = SwipeContainerBlock(
        child: expectedChild,
        state: scenario.expected,
        path: path,
        swipeOutActions: []
      )
      let message = "initial: \(scenario.initial), update: \(String(describing: scenario.update))"
      XCTAssertTrue(updated == expected, message)
    }
  }

  func test_swipeContainerCopiesPreserveDeferredActionsWithoutEvaluatingThem() {
    var providerCalls = 0
    let block = SwipeContainerBlock(
      child: GalleryBlockTestModels.base,
      state: .normal,
      path: "swipe_container",
      swipeOutActionProviders: [
        Variable {
          providerCalls += 1
          return nil
        },
      ]
    )

    let copy = block.makeCopy(wrapping: block.child)

    XCTAssertTrue(block.equals(block))
    XCTAssertTrue(copy == block)
    XCTAssertEqual(providerCalls, 0)
  }

  func test_DecoratingBlock_addsPaddingsToMinMaxBounds() {
    let child = TextBlock(
      widthTrait: .weighted(.default, minSize: -16, maxSize: 134),
      heightTrait: .fixed(50),
      text: NSAttributedString(string: "x"),
      accessibilityElement: nil
    )
    let decorated = child.addingEdgeInsets(
      EdgeInsets(top: 0, left: 8, bottom: 0, right: 8)
    )

    XCTAssertEqual(decorated.minWidth, 0)
    XCTAssertEqual(decorated.maxWidth, 150)
    XCTAssertEqual(
      decorated.size(forResizableBlockSize: CGSize(width: 360, height: 100)).width,
      150
    )
  }

  func test_DecoratingBlock_WithPaddingsLargerThanFixedWidth_DoesNotExpand() {
    let child = TextBlock(
      widthTrait: .fixed(-40),
      heightTrait: .fixed(28),
      text: NSAttributedString(string: "TEST"),
      accessibilityElement: nil
    )
    let decorated = child.addingEdgeInsets(
      EdgeInsets(top: 20, left: 20, bottom: 20, right: 20)
    )

    XCTAssertEqual(decorated.intrinsicContentWidth, 0)
    XCTAssertEqual(decorated.minWidth, 0)
    XCTAssertEqual(
      decorated.size(forResizableBlockSize: CGSize(width: 414, height: 68)).width,
      0
    )
  }

  func test_whenChildHasReuseId_hasSameReuseId() throws {
    let reuseId = "testReuseId"
    let childBlock = GalleryBlockTestModels.base.addingDecorations(
      reuseId: reuseId
    )

    let wrapperBlock: WrapperBlock = BackgroundBlock(
      background: .solidColor(.clear),
      child: childBlock
    )

    XCTAssertEqual(wrapperBlock.reuseId, reuseId)
  }
}

private let wrapperBlock: WrapperBlock = BackgroundBlock(
  background: .solidColor(.clear),
  child: GalleryBlockTestModels.base
)
