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
  func test_swipeActionUsesEnabledVariableAtGestureTime() throws {
    let context = DivBlockModelingContext()
    let variablesStorage = context.variablesStorage
    variablesStorage.set(
      cardId: context.cardId,
      variables: ["enabled": .bool(false)],
      triggerUpdate: false
    )
    let expectedURL = URL(string: "https://example.com/swipe")!
    let div = divState(
      divId: nil,
      id: "mystate",
      states: [
        makeSwipeState("first", actions: [
          DivAction(
            isEnabled: expression("@{enabled}"),
            logId: .value("swipe"),
            url: .value(expectedURL)
          ),
        ]),
      ]
    )
    let block = try div.value.makeBlock(context: context)
    let swipe = try XCTUnwrap(findSwipeContainerBlock(in: block))
    var handledURLs: [URL] = []
    let handler = DivActionHandler(
      urlHandler: DivUrlHandlerDelegate { url, _ in handledURLs.append(url) },
      variablesStorage: variablesStorage
    )
    let cases: [(name: String, isEnabled: Bool, expectedURLs: [URL])] = [
      ("initially disabled", false, []),
      ("enabled after configuration", true, [expectedURL]),
      ("disabled again", false, []),
    ]

    for testCase in cases {
      let (performer, scrollView) = try makeSwipeView(for: swipe, caseName: testCase.name)
      handledURLs.removeAll()
      variablesStorage.set(
        cardId: context.cardId,
        variables: ["enabled": .bool(testCase.isEnabled)],
        triggerUpdate: false
      )
      scrollView.setContentOffset(.zero, animated: false)
      let delegate = try XCTUnwrap(scrollView.delegate, testCase.name)
      delegate.scrollViewDidEndDecelerating?(scrollView)

      XCTAssertFalse(scrollView.isScrollEnabled, testCase.name)
      for event in performer.receivedEvents {
        try handler.handle(
          params: XCTUnwrap(event.payload.divActionParams, testCase.name),
          sender: nil
        )
      }
      XCTAssertEqual(handledURLs, testCase.expectedURLs, testCase.name)
    }
  }

  @MainActor
  func test_swipeMenuUsesEnabledVariablesAtGestureTime() throws {
    let context = DivBlockModelingContext()
    let variablesStorage = context.variablesStorage
    variablesStorage.set(
      cardId: context.cardId,
      variables: ["enabled": .bool(false), "item_enabled": .bool(false)],
      triggerUpdate: false
    )
    let div = divState(
      divId: nil,
      id: "mystate",
      states: [
        makeSwipeState("first", actions: [
          DivAction(
            isEnabled: expression("@{enabled}"),
            logId: .value("menu"),
            menuItems: [
              DivAction.MenuItem(action: divAction(logId: "always"), text: .value("Always")),
              DivAction.MenuItem(
                action: DivAction(
                  isEnabled: expression("@{item_enabled}"),
                  logId: .value("conditional")
                ),
                text: .value("Conditional")
              ),
            ]
          ),
        ]),
      ]
    )
    let block = try div.value.makeBlock(context: context)
    let swipe = try XCTUnwrap(findSwipeContainerBlock(in: block))
    let cases: [(name: String, enabled: Bool, itemEnabled: Bool, expectedItems: [String]?)] = [
      ("initially disabled", false, false, nil),
      ("menu enabled after configuration", true, false, ["Always"]),
      ("item enabled after configuration", true, true, ["Always", "Conditional"]),
      ("menu disabled again", false, true, nil),
    ]

    for testCase in cases {
      let (performer, scrollView) = try makeSwipeView(for: swipe, caseName: testCase.name)
      variablesStorage.set(
        cardId: context.cardId,
        variables: [
          "enabled": .bool(testCase.enabled),
          "item_enabled": .bool(testCase.itemEnabled),
        ],
        triggerUpdate: false
      )
      scrollView.setContentOffset(.zero, animated: false)
      let delegate = try XCTUnwrap(scrollView.delegate, testCase.name)
      delegate.scrollViewDidEndDecelerating?(scrollView)

      XCTAssertFalse(scrollView.isScrollEnabled, testCase.name)
      guard let expectedItems = testCase.expectedItems else {
        XCTAssertTrue(performer.receivedEvents.isEmpty, testCase.name)
        continue
      }
      XCTAssertEqual(performer.receivedEvents.count, 1, testCase.name)
      let event = try XCTUnwrap(performer.receivedEvents.first, testCase.name)
      guard case let .menu(menu) = event.payload else {
        XCTFail("Expected menu: \(testCase.name)")
        continue
      }
      XCTAssertEqual(menu.items.map(\.text), expectedItems, testCase.name)
    }
  }

  @MainActor
  func test_swipeActionsEvaluateEnabledAfterPreviousAction() throws {
    let cases: [(name: String, initial: Bool, updated: Bool, detachView: Bool, expectedMenus: Int)
    ] =
      [
        ("enable next action", false, true, false, 1),
        ("disable next action", true, false, false, 0),
        ("continue after view is removed", true, true, true, 1),
      ]

    for testCase in cases {
      let context = DivBlockModelingContext()
      let variablesStorage = context.variablesStorage
      variablesStorage.set(
        cardId: context.cardId,
        variables: ["enabled": .bool(testCase.initial)],
        triggerUpdate: false
      )
      let div = divState(
        divId: nil,
        id: "mystate",
        states: [
          makeSwipeState("first", actions: [
            DivAction(
              logId: .value("set_enabled"),
              typed: .divActionSetVariable(DivActionSetVariable(
                value: .booleanValue(BooleanValue(value: .value(testCase.updated))),
                variableName: .value("enabled")
              ))
            ),
            DivAction(
              isEnabled: expression("@{enabled}"),
              logId: .value("menu"),
              menuItems: [
                DivAction.MenuItem(action: divAction(logId: "item"), text: .value("Item")),
              ]
            ),
          ]),
        ]
      )
      let block = try div.value.makeBlock(context: context)
      let swipe = try XCTUnwrap(findSwipeContainerBlock(in: block), testCase.name)
      let handler = DivActionHandler(variablesStorage: variablesStorage)
      let (performer, scrollView) = try makeSwipeView(for: swipe, caseName: testCase.name)
      performer.onPerform = { event in
        if case let .divAction(params) = event.payload {
          handler.handle(params: params, sender: event.originalSender)
          if testCase.detachView {
            scrollView.superview?.removeFromSuperview()
          }
        }
      }
      scrollView.setContentOffset(.zero, animated: false)
      let delegate = try XCTUnwrap(scrollView.delegate, testCase.name)
      delegate.scrollViewDidEndDecelerating?(scrollView)

      let enabled: Bool? = variablesStorage.getVariableValue(
        cardId: context.cardId,
        name: "enabled"
      )
      XCTAssertEqual(enabled, testCase.updated, testCase.name)
      let menuEvents = performer.receivedEvents.filter {
        if case .menu = $0.payload { return true }
        return false
      }
      XCTAssertEqual(menuEvents.count, testCase.expectedMenus, testCase.name)
      XCTAssertEqual(performer.receivedEvents.count, 1 + testCase.expectedMenus, testCase.name)
      let expectedCallbacks = testCase.expectedMenus == 0
        ? ["analytics:set_enabled", "action:set_enabled"]
        : ["analytics:set_enabled", "action:set_enabled", "analytics:menu", "action:menu"]
      XCTAssertEqual(performer.receivedCallbacks, expectedCallbacks, testCase.name)
      XCTAssertFalse(scrollView.isScrollEnabled, testCase.name)
    }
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

@MainActor
private func makeSwipeView(
  for block: SwipeContainerBlock,
  caseName: String
) throws -> (UIActionEventPerformerMock, UIScrollView) {
  let performer = UIActionEventPerformerMock()
  let view = SwipeContainerBlock.makeBlockView()
  performer.addSubview(view)
  block.configureBlockView(
    view,
    observer: nil,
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
