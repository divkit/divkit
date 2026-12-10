@testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import UIKit
import XCTest

final class DivStateExtensionsTests: XCTestCase {
  private let timerScheduler = TestTimerScheduler()

  @MainActor
  func test_WhenVisibilityWasTriggeredAndStateChanges_ReportsVisibilityAgain() async throws {
    let context = DivBlockModelingContext(scheduler: timerScheduler)

    let block = try makeBlock(fromFile: "states_visibility", context: context)
    let rect = CGRect(
      origin: .zero,
      size: CGSize(width: 100, height: block.intrinsicContentHeight(forWidth: 100))
    )
    let view = block.makeBlockView()
    var result = try await getViewVisibilityCallCount(
      view: view,
      rect: rect,
      timerScheduler: timerScheduler
    )

    XCTAssertEqual(result, 1)

    context.stateManager.setState(stateBlockPath: "mystate", stateID: "second")

    let block2 = try makeBlock(fromFile: "states_visibility", context: context)
    let view2 = block2.reuse(
      view,
      observer: nil,
      overscrollDelegate: nil,
      renderingDelegate: nil,
      superview: nil
    )

    result = try await getViewVisibilityCallCount(
      view: view2,
      rect: rect,
      timerScheduler: timerScheduler
    )

    XCTAssertEqual(result, 1)
  }

  @MainActor
  func test_WhenVisibilityWasTriggeredAndStateDoesNotChange_DoesNotReportVisibilityAgain(
  ) async throws {
    let context = DivBlockModelingContext(scheduler: timerScheduler)

    let block = try makeBlock(fromFile: "states_visibility", context: context)
    let rect = CGRect(
      origin: .zero,
      size: CGSize(width: 100, height: block.intrinsicContentHeight(forWidth: 100))
    )
    let view = block.makeBlockView()

    var result = try await getViewVisibilityCallCount(
      view: view,
      rect: rect,
      timerScheduler: timerScheduler
    )

    XCTAssertEqual(result, 1)

    let block2 = try makeBlock(fromFile: "states_visibility", context: context)
    let view2 = block2.reuse(
      view,
      observer: nil,
      overscrollDelegate: nil,
      renderingDelegate: nil,
      superview: nil
    )

    result = try await getViewVisibilityCallCount(
      view: view2,
      rect: rect,
      timerScheduler: timerScheduler
    )

    XCTAssertEqual(result, 0)
  }

  func test_swipeActionsFollowActiveState() throws {
    let context = DivBlockModelingContext().modifying(cardLogId: "card_log")
    let div = divState(
      divId: nil,
      id: "mystate",
      defaultStateId: .value("second"),
      states: [
        makeSwipeState("first", actions: [divAction(logId: "first_swipe")]),
        makeSwipeState("second", actions: [
          divAction(logId: "second_swipe_1"),
          divAction(logId: "second_swipe_2"),
        ]),
      ]
    )

    let initialBlock = try div.value.makeBlock(context: context)
    let initialSwipe = try XCTUnwrap(findSwipeContainerBlock(in: initialBlock))
    XCTAssertEqual(initialSwipe.swipeOutActions.map(\.path), [
      UIElementPath("card_log") + "second_swipe_1",
      UIElementPath("card_log") + "second_swipe_2",
    ])

    context.stateManager.setStateWithHistory(path: "mystate", stateID: "first")

    let changedBlock = try div.value.makeBlock(context: context)
    let changedSwipe = try XCTUnwrap(findSwipeContainerBlock(in: changedBlock))
    XCTAssertEqual(changedSwipe.swipeOutActions.map(\.path), [
      UIElementPath("card_log") + "first_swipe",
    ])
  }

  @MainActor
  func test_swipeAndTapReportDistinctActionOriginsAndAnalytics() async throws {
    let action = divAction(logId: "action")
    let div = divState(divId: nil, id: "mystate", states: [
      makeSwipeState("active", actions: [action]),
    ])
    let reporter = MockReporter()
    let view = DivView(divKitComponents: DivKitComponents(reporter: reporter))
    let analytics = SwipeAnalyticsRecorder()
    analytics.addSubview(view)
    view.frame = CGRect(x: 0, y: 0, width: 100, height: 100)
    await view.setSource(.init(kind: .divData(divData(div, logId: "card")), cardId: "card"))
    view.layoutIfNeeded()

    let scroll = try XCTUnwrap(findScrollView(in: view))
    let delegate = try XCTUnwrap(scroll.delegate)
    delegate.scrollViewWillBeginDragging?(scroll)
    scroll.contentOffset = .zero
    delegate.scrollViewDidEndDragging?(scroll, willDecelerate: false)

    let path = UIElementPath("card") + "action"
    XCTAssertEqual(reporter.lastActionInfo?.source, .swipe)
    XCTAssertEqual(analytics.swipePaths, [path])
    XCTAssertTrue(analytics.touches.isEmpty)

    let context = DivBlockModelingContext().modifying(cardLogId: "card")
    [action].uiActions(context: context).perform(sendingFrom: scroll)

    XCTAssertEqual(reporter.lastActionInfo?.source, .tap)
    XCTAssertEqual(analytics.swipePaths, [path])
    XCTAssertEqual(analytics.touches.map(\.touchType), [.click])
    XCTAssertEqual(analytics.touches.map(\.path), [path])
  }

  @MainActor
  func test_swipeWithMenuItemsRunsStateURLOnlyIfEnabledAtDispatch() async throws {
    let cardId = DivBlockModelingContext.testCardId
    let statePath = DivStatePath.makeDivStatePath(from: "0/mystate")
    let card = divData(divState(divId: nil, id: "mystate", states: [
      makeSwipeState("shown", actions: [stateActionWithMenu()]),
      makeSwipeState("dismissed", actions: nil),
    ]))

    for enabledAtSwipe in [true, false] {
      let reporter = MenuActionReporter()
      let components = DivKitComponents(reporter: reporter)
      components.variablesStorage.set(cardId: cardId, variables: ["enabled": .bool(true)])
      let view = DivView(divKitComponents: components)
      let presenter = MenuPresentationRecorder()
      presenter.view = view
      view.frame = CGRect(x: 0, y: 0, width: 100, height: 100)
      await view.setSource(.init(kind: .divData(card), cardId: cardId))
      view.layoutIfNeeded()
      let scroll = try XCTUnwrap(findScrollView(in: view))
      let stateManager = components.stateManagement.getStateManagerForCard(cardId: cardId)
      XCTAssertEqual(stateManager.items[statePath]?.currentStateID, "shown")

      components.variablesStorage.set(
        cardId: cardId, variables: ["enabled": .bool(enabledAtSwipe)], triggerUpdate: false
      )
      let delegate = try XCTUnwrap(scroll.delegate)
      delegate.scrollViewWillBeginDragging?(scroll)
      scroll.contentOffset = .zero
      delegate.scrollViewDidEndDragging?(scroll, willDecelerate: false)

      XCTAssertNil(presenter.alert)
      XCTAssertEqual(
        stateManager.items[statePath]?.currentStateID, enabledAtSwipe ? "dismissed" : "shown"
      )
      XCTAssertEqual(reporter.actions.map(\.logId), enabledAtSwipe ? ["dismiss"] : [])
      XCTAssertEqual(reporter.actions.map(\.source), enabledAtSwipe ? [.swipe] : [])
    }
  }

  @MainActor
  func test_tappingTheSameActionPresentsItsMenu() throws {
    let cardId = DivBlockModelingContext.testCardId
    let components = DivKitComponents()
    components.variablesStorage.set(cardId: cardId, variables: ["enabled": .bool(true)])
    let context = components.makeContext(cardId: cardId, cachedImageHolders: [])
    let action = try XCTUnwrap(stateActionWithMenu().uiAction(context: context))
    let presenter = MenuPresentationRecorder()
    let view = DivView(divKitComponents: components)
    presenter.view = view
    let sender = UIView()
    view.addSubview(sender)

    action.perform(sendingFrom: sender)

    XCTAssertEqual(presenter.alert?.actions.map(\.title), ["Select"])
  }

  func test_swipeIsDisabledWhenActiveStateHasNoActions() throws {
    let noActions: [(name: String, actions: [DivAction]?)] = [("missing", nil), ("empty", [])]
    for (name, actions) in noActions {
      let context = DivBlockModelingContext()
      let div = divState(
        divId: nil,
        id: "mystate",
        states: [
          makeSwipeState("enabled", actions: [divAction(logId: "swipe")]),
          makeSwipeState("disabled", actions: actions),
        ]
      )

      let initialBlock = try div.value.makeBlock(context: context)
      XCTAssertNotNil(findSwipeContainerBlock(in: initialBlock), name)

      context.stateManager.setStateWithHistory(path: "mystate", stateID: "disabled")

      let disabledBlock = try div.value.makeBlock(context: context)
      XCTAssertNil(findSwipeContainerBlock(in: disabledBlock), name)

      context.stateManager.setStateWithHistory(path: "mystate", stateID: "enabled")

      let restoredBlock = try div.value.makeBlock(context: context)
      XCTAssertNotNil(findSwipeContainerBlock(in: restoredBlock), name)
    }
  }

  @MainActor
  func test_swipeViewportIncludesStatePaddingAndExcludesMargins() throws {
    let div = try DivTemplates.empty.parseValue(type: DivState.self, from: [
      "type": "state",
      "id": "mystate",
      "width": ["type": "fixed", "value": 100],
      "height": ["type": "fixed", "value": 100],
      "paddings": ["left": 10, "top": 10, "right": 10, "bottom": 10],
      "margins": ["left": 7, "top": 7, "right": 7, "bottom": 7],
      "background": [["type": "solid", "color": "#FFEEDD"]],
      "border": ["stroke": ["color": "#000000", "width": 1]],
      "states": [[
        "state_id": "active",
        "swipe_out_actions": [["log_id": "swipe"]],
        "div": [
          "type": "text",
          "text": "Content",
          "action": ["log_id": "tap_content"],
          "width": ["type": "fixed", "value": 40],
          "height": ["type": "fixed", "value": 20],
        ],
      ]],
    ]).unwrap()
    let block = try div.makeBlock(context: DivBlockModelingContext())
    let size = block.sizeFor(
      widthOfHorizontallyResizableBlock: 300,
      heightOfVerticallyResizableBlock: 300,
      constrainedWidth: 300,
      constrainedHeight: 300
    )
    let view = block.makeBlockView()
    view.frame = CGRect(origin: .zero, size: size)
    view.layoutIfNeeded()

    let scrollView = try XCTUnwrap(findScrollView(in: view))
    scrollView.layoutIfNeeded()

    XCTAssertEqual(size, CGSize(width: 114, height: 114))
    XCTAssertEqual(
      scrollView.convert(scrollView.bounds, to: view),
      CGRect(x: 7, y: 7, width: 100, height: 100)
    )
    let text = try XCTUnwrap(view.hitTest(CGPoint(x: 25, y: 25), with: nil))
    XCTAssertEqual(text.convert(text.bounds, to: view), CGRect(x: 17, y: 17, width: 40, height: 20))

    func hitsSwipeViewport(_ point: CGPoint) -> Bool {
      view.hitTest(point, with: nil)?.isDescendant(of: scrollView) == true
    }
    XCTAssertTrue(hitsSwipeViewport(CGPoint(x: 12, y: 12)))
    XCTAssertTrue(hitsSwipeViewport(CGPoint(x: 80, y: 60)))
    XCTAssertFalse(hitsSwipeViewport(CGPoint(x: 3, y: 3)))
    XCTAssertFalse(scrollView.clipsToBounds, "Child shadows must be visible outside the viewport.")
  }

  @MainActor
  func test_completedSwipeSurvivesRebuildAndStateUpdatesUntilActiveStateChanges() throws {
    let context = DivBlockModelingContext()
    let actions = [divAction(logId: "swipe")]
    let div = divState(divId: nil, id: "mystate", states: [
      makeSwipeState("first", actions: actions),
      makeSwipeState("second", actions: nil),
    ])
    func makeSwipe() throws -> SwipeContainerBlock {
      let block = try div.value.makeBlock(context: context)
      return try XCTUnwrap(findSwipeContainerBlock(in: block))
    }

    let initial = try makeSwipe()
    let height = initial.intrinsicContentHeight(forWidth: 100)
    XCTAssertGreaterThan(height, 0)
    let storage = context.blockStateStorage
    let (host, scroll) = try makeSwipeView(for: initial, caseName: "first", observer: storage)
    let view = try XCTUnwrap(scroll.superview as? BlockView)
    let delegate = try XCTUnwrap(scroll.delegate)
    delegate.scrollViewWillBeginDragging?(scroll)
    scroll.contentOffset.x = scroll.bounds.width * 2
    delegate.scrollViewDidEndDecelerating?(scroll)
    delegate.scrollViewDidEndDecelerating?(scroll)
    XCTAssertEqual(host.receivedEvents.count, 1)
    XCTAssertTrue(storage.states.isEmpty)

    let rebuilt = try makeSwipe()
    let updated = try rebuilt.updated(withStates: [
      rebuilt.path: SwipeContainerBlock.State.left,
      "gallery": GalleryViewState(contentOffset: 30, itemsCount: 2),
    ])
    XCTAssertEqual(updated.intrinsicContentHeight(forWidth: 100), height)
    updated.configureBlockView(
      view,
      observer: storage,
      overscrollDelegate: nil,
      renderingDelegate: nil
    )
    view.layoutIfNeeded()
    XCTAssertEqual(scroll.contentOffset.x, 2 * scroll.bounds.width)
    XCTAssertFalse(scroll.isScrollEnabled)
    XCTAssertEqual(host.receivedEvents.count, 1)
    let (newHost, newScroll) = try makeSwipeView(for: updated, caseName: "new view")
    XCTAssertEqual(newScroll.contentOffset.x, 2 * newScroll.bounds.width)
    XCTAssertTrue(newHost.receivedEvents.isEmpty)

    context.stateManager.setStateWithHistory(path: "mystate", stateID: "second")
    XCTAssertNil(try findSwipeContainerBlock(in: div.value.makeBlock(context: context)))
    context.stateManager.setStateWithHistory(path: "mystate", stateID: "first")
    try makeSwipe().configureBlockView(
      view,
      observer: storage,
      overscrollDelegate: nil,
      renderingDelegate: nil
    )
    view.layoutIfNeeded()
    XCTAssertTrue(scroll.isScrollEnabled)
    XCTAssertEqual(scroll.contentOffset.x, scroll.bounds.width)
    XCTAssertEqual(host.receivedEvents.count, 1)
  }

  @MainActor
  func test_animatedStateChangeKeepsOutgoingContentOffscreen() throws {
    let context = DivBlockModelingContext()
    let actions = [divAction(logId: "swipe")]
    let div = divState(divId: nil, id: "mystate", states: [
      DivState.State(
        animationIn: nil,
        animationOut: DivAnimation(name: .value(.fade)),
        div: divText(text: "First"),
        stateId: "first",
        swipeOutActions: actions
      ),
      makeSwipeState("second", actions: actions),
    ])
    let initial = try XCTUnwrap(findSwipeContainerBlock(in: div.value.makeBlock(context: context)))
    let (host, scroll) = try makeSwipeView(for: initial, caseName: "before transition")
    scroll.delegate?.scrollViewWillBeginDragging?(scroll)
    scroll.contentOffset = .zero
    scroll.delegate?.scrollViewDidEndDecelerating?(scroll)
    XCTAssertEqual(host.receivedEvents.count, 1)

    context.stateManager.setStateWithHistory(path: "mystate", stateID: "second")
    var content = try div.value.makeBlock(context: context)
    let incoming = try XCTUnwrap(findSwipeContainerBlock(in: content))
    while let wrapper = content as? WrapperBlock {
      content = wrapper.child
    }
    let layer = try XCTUnwrap(content as? LayeredBlock)
    let transition = try XCTUnwrap(layer.children.first?.content as? TransitioningBlock)
    let outgoing = try XCTUnwrap(transition.from as? SwipeContainerBlock)
    let (outgoingHost, outgoingScroll) = try makeSwipeView(for: outgoing, caseName: "outgoing")
    let (incomingHost, incomingScroll) = try makeSwipeView(for: incoming, caseName: "incoming")
    XCTAssertEqual(outgoingScroll.contentOffset.x, 0)
    XCTAssertFalse(outgoingScroll.isScrollEnabled)
    XCTAssertEqual(incomingScroll.contentOffset.x, incomingScroll.bounds.width)
    XCTAssertTrue(incomingScroll.isScrollEnabled)
    XCTAssertTrue(outgoingHost.receivedEvents.isEmpty)
    XCTAssertTrue(incomingHost.receivedEvents.isEmpty)
  }

  @MainActor
  func test_switchingActiveStateCancelsAnUnfinishedSwipe() throws {
    let context = DivBlockModelingContext()
    let div = divState(divId: nil, id: "mystate", states: [
      makeSwipeState("first", actions: [divAction(logId: "first")]),
      makeSwipeState("second", actions: [divAction(logId: "second")]),
    ])
    let first = try XCTUnwrap(findSwipeContainerBlock(in: div.value.makeBlock(context: context)))
    let (host, scroll) = try makeSwipeView(for: first, caseName: "first")
    let view = try XCTUnwrap(scroll.superview as? BlockView)
    let delegate = try XCTUnwrap(scroll.delegate)
    delegate.scrollViewWillBeginDragging?(scroll)

    context.stateManager.setStateWithHistory(path: "mystate", stateID: "second")
    let second = try XCTUnwrap(findSwipeContainerBlock(in: div.value.makeBlock(context: context)))
    second.configureBlockView(view, observer: nil, overscrollDelegate: nil, renderingDelegate: nil)
    scroll.contentOffset = .zero
    delegate.scrollViewDidEndDecelerating?(scroll)
    XCTAssertTrue(host.receivedEvents.isEmpty)
    XCTAssertTrue(scroll.isScrollEnabled)

    delegate.scrollViewWillBeginDragging?(scroll)
    scroll.contentOffset = .zero
    delegate.scrollViewDidEndDragging?(scroll, willDecelerate: false)
    XCTAssertFalse(scroll.isScrollEnabled)
    XCTAssertEqual(host.receivedEvents.map(\.uiAction.path.leaf), ["second"])
  }

  func test_Path_withDivId() throws {
    let block = makeBlock(
      divState(
        divId: "test_div_id",
        id: "test_id",
        states: defaultStates()
      )
    )

    let expectedPath = UIElementPath.root + 0 + "test_id" + "state_item_1" + "text"

    try assertEqual(
      block.firstStateElementPath(),
      expectedPath
    )
  }

  func test_Path_withId() throws {
    let block = makeBlock(
      divState(
        divId: nil,
        id: "test_id",
        states: defaultStates()
      )
    )

    try assertEqual(
      block.firstStateElementPath(),
      .root + 0 + "test_id" + "state_item_1" + "text"
    )
  }

  func test_Path_WithCustomContext() throws {
    let context = DivBlockModelingContext(
      cardId: "test_card_id"
    ).modifying(
      overridenId: "arbitrary_id"
    )

    let block = makeBlock(
      divState(
        divId: "test_div_id",
        id: "test_id",
        defaultStateId: .value("state_item_2"),
        states: defaultStates()
      ),
      context: context
    )

    try assertEqual(
      block.firstStateElementPath(),
      .root + 0 + "test_id" + "state_item_2" + "text"
    )
  }

  func test_Path_InsidePrototype() throws {
    let overridenPrototypeId = "test_prototype_id"
    let block = makeBlock(
      divContainer(
        itemBuilder: DivCollectionItemBuilder(
          data: .value([
            ["text": "Item 1"],
            ["text": "Item 2"],
          ]),
          prototypes: [
            DivCollectionItemBuilder.Prototype(
              div: divState(
                divId: "arbitrary_id",
                id: "arbitrary_id",
                states: defaultStates(textExpression: "@{getStringFromDict(it, 'text')}")
              ),
              id: .value(overridenPrototypeId)
            ),
          ]
        )
      )
    )
    let containerBlock: ContainerBlock = try block.child.unwrap()

    func getPathForText(index: Int) throws -> UIElementPath? {
      let wrapperBlock: StateBlock = try containerBlock.children[index].content.unwrap()
      let layeredBlock = try XCTUnwrap(wrapperBlock.child as? LayeredBlock)
      let textBlock: TextBlock = try layeredBlock.children[0].content.unwrap()
      return textBlock.path
    }

    let containerPath = UIElementPath.root + 0 + "container"
    let expectedPath0 = containerPath + 0 + "test_prototype_id" + "state_item_1" + "text"
    let expectedPath1 = containerPath + 1 + "test_prototype_id" + "state_item_1" + "text"

    try assertEqual(getPathForText(index: 0), expectedPath0)
    try assertEqual(getPathForText(index: 1), expectedPath1)
  }

  func test_accessibilityID_overridenId() throws {
    let context = DivBlockModelingContext().modifying(
      overridenId: "overriden_id"
    )
    let block = try divState(
      divId: "div_id",
      id: "id",
      states: defaultStates()
    ).value.makeBlock(context: context)

    XCTAssertEqual("overriden_id", block.accessibilityElement?.strings.identifier)
  }

  func test_accessibilityID_divId() throws {
    let context = DivBlockModelingContext().modifying(
      overridenId: nil
    )

    let block = try divState(
      divId: "div_id",
      id: "id",
      states: defaultStates()
    ).value.makeBlock(context: context)

    XCTAssertEqual("id", block.accessibilityElement?.strings.identifier)
  }

  func test_accessibiltyID_id() throws {
    let context = DivBlockModelingContext().modifying(
      overridenId: nil
    )

    let block = try divState(
      divId: nil,
      id: "id",
      states: defaultStates()
    ).value.makeBlock(context: context)

    XCTAssertEqual("id", block.accessibilityElement?.strings.identifier)
  }

  func test_stateManagerItems_divId() throws {
    let context = DivBlockModelingContext()

    _ = try divState(
      divId: "div_id",
      id: "id",
      states: defaultStates()
    ).value.makeBlock(context: context)

    let expectedItems = [
      DivStatePath(rawValue: .init("div_id")): DivStateManager.Item(
        currentStateID: .init(rawValue: "state_item_1"),
        previousState: .empty
      ),
    ]

    XCTAssertEqual(expectedItems, context.stateManager.items)
  }

  func test_stateManagerItems_id() throws {
    let context = DivBlockModelingContext()

    _ = try divState(
      divId: nil,
      id: "id",
      states: defaultStates()
    ).value.makeBlock(context: context)

    let expectedItems = [
      DivStatePath(rawValue: .init("id")): DivStateManager.Item(
        currentStateID: .init(rawValue: "state_item_1"),
        previousState: .empty
      ),
    ]

    XCTAssertEqual(expectedItems, context.stateManager.items)
  }
}

private func stateActionWithMenu() -> DivAction {
  DivAction(
    isEnabled: expression("@{enabled}"),
    logId: .value("dismiss"),
    menuItems: [.init(actions: [divAction(logId: "select_item")], text: .value("Select"))],
    url: .value(url("div-action://set_state?state_id=0/mystate/dismissed&temporary=true"))
  )
}

private final class MenuPresentationRecorder: UIViewController {
  var alert: UIAlertController?

  override func present(
    _ viewControllerToPresent: UIViewController,
    animated _: Bool,
    completion _: (() -> Void)? = nil
  ) {
    alert = viewControllerToPresent as? UIAlertController
  }
}

private final class MenuActionReporter: DivReporter {
  var actions: [DivActionInfo] = []

  func reportAction(cardId _: DivCardID, info: DivActionInfo) {
    actions.append(info)
  }

  func reportError(cardId _: DivCardID, error _: DivError) {}
}

private final class SwipeAnalyticsRecorder: UIView, AnalyticsTouchEventHandling,
  AnalyticsSwipeEventHandling {
  var swipePaths: [UIElementPath] = []
  var touches: [AnalyticsTouchEvent] = []

  func handle(swipeEvent: AnalyticsSwipeEvent, from _: AnyObject) {
    swipePaths.append(swipeEvent.path)
  }

  func handle(touchEvent: AnalyticsTouchEvent, from _: AnyObject) {
    touches.append(touchEvent)
  }
}

@MainActor
private func findScrollView(in view: UIView) -> UIScrollView? {
  if let scrollView = view as? UIScrollView {
    return scrollView
  }
  for child in view.subviews {
    if let scrollView = findScrollView(in: child) {
      return scrollView
    }
  }
  return nil
}

@MainActor
private func makeSwipeView(
  for block: SwipeContainerBlock,
  caseName: String,
  observer: ElementStateObserver? = nil
) throws -> (UIActionEventPerformerMock, UIScrollView) {
  let performer = UIActionEventPerformerMock()
  let view = SwipeContainerBlock.makeBlockView()
  performer.addSubview(view)
  block.configureBlockView(
    view,
    observer: observer,
    overscrollDelegate: nil,
    renderingDelegate: nil
  )
  view.frame = CGRect(x: 0, y: 0, width: 100, height: 100)
  view.layoutIfNeeded()
  let scrollView = try XCTUnwrap(view.subviews.first as? UIScrollView, caseName)
  scrollView.layoutIfNeeded()
  return (performer, scrollView)
}

private func makeSwipeState(_ stateId: String, actions: [DivAction]?) -> DivState.State {
  DivState.State(
    animationIn: nil,
    animationOut: nil,
    div: divText(text: stateId),
    stateId: stateId,
    swipeOutActions: actions
  )
}

private func findSwipeContainerBlock(in block: Block) -> SwipeContainerBlock? {
  if let swipe = block as? SwipeContainerBlock {
    return swipe
  }
  if let wrapper = block as? WrapperBlock {
    return findSwipeContainerBlock(in: wrapper.child)
  }
  if let layered = block as? LayeredBlock {
    return layered.children.lazy.compactMap { findSwipeContainerBlock(in: $0.content) }.first
  }
  return nil
}

private func defaultStates(
  textExpression: String? = nil
) -> [DivState.State] {
  [
    divStateState(
      div: divText(
        textExpression: textExpression,
        height: .divFixedSize(.init(value: .value(100)))
      ),
      stateId: "state_item_1"
    ),
    divStateState(
      div: divText(
        textExpression: textExpression
      ),
      stateId: "state_item_2"
    ),
  ]
}

extension StateBlock {
  fileprivate func firstStateElementPath() throws -> UIElementPath? {
    let stateBlock: StateBlock = try child.unwrap()
    let layeredBlock = try XCTUnwrap(stateBlock.child as? LayeredBlock)
    let textBlock: TextBlock = try layeredBlock.children[0].content.unwrap()
    return textBlock.path
  }
}

private func makeBlock(
  fromFile filename: String,
  context: DivBlockModelingContext = .default
) throws -> Block {
  try DivState.make(
    fromFile: filename,
    subdirectory: "div-state",
    context: context
  )
}
