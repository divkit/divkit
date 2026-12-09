@testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import Serialization
import VGSL
import XCTest

final class DivBaseExtensionsTests: XCTestCase {
  private let timer = TestTimerScheduler()

  func test_WithId() {
    let block = makeBlock(
      divSeparator(
        id: "id1"
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        accessibilityElement: accessibility(identifier: "id1"),
        groupsAccessibilityChildren: true,
        path: .root + 0 + "id1"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithMarginsAndPaddings() {
    let block = makeBlock(
      divText(
        margins: DivEdgeInsets(bottom: .value(10), top: .value(10)),
        paddings: DivEdgeInsets(left: .value(20), right: .value(20)),
        text: "Hello!"
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: DecoratingBlock(
          child: textBlock(
            widthTrait: .weighted(.default, minSize: -40),
            text: "Hello!",
            path: .root + 0 + "text"
          ),
          paddings: EdgeInsets(horizontal: 20),
          accessibilityElement: accessibility(
            traits: .staticText,
            label: "Hello!"
          ),
          path: .root + 0 + "text"
        ),
        boundary: .noClip,
        paddings: EdgeInsets(vertical: 10)
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_MatchParentWithMaxSizeAndPaddings_honorsPaddingInMaxWidth() {
    let block = makeBlock(
      divText(
        paddings: DivEdgeInsets(left: .value(8), right: .value(8)),
        text: "x",
        width: .divMatchParentSize(
          DivMatchParentSize(maxSize: DivSizeUnitValue(value: .value(150)))
        )
      )
    )

    // Element max must include the paddings (134 content + 16 = 150), not the trimmed content max.
    XCTAssertEqual(block.maxWidth, 150)
    XCTAssertEqual(
      block.size(forResizableBlockSize: CGSize(width: 360, height: 100)).width,
      150
    )
  }

  func test_MatchParentWithMax_wrapsSameAsFixed() {
    let paddings = DivEdgeInsets(left: .value(8), right: .value(8))
    let text = "Max width = 150"

    let matchParentBlock = makeBlock(
      divText(
        fontSize: 16,
        paddings: paddings,
        text: text,
        width: .divMatchParentSize(
          DivMatchParentSize(maxSize: DivSizeUnitValue(value: .value(150)))
        )
      )
    )
    let fixedBlock = makeBlock(
      divText(
        fontSize: 16,
        paddings: paddings,
        text: text,
        width: .divFixedSize(DivFixedSize(value: .value(150)))
      )
    )

    let available = CGSize(width: 360, height: 1000)
    let matchParentHeight = matchParentBlock.size(forResizableBlockSize: available).height
    let fixedHeight = fixedBlock.size(forResizableBlockSize: available).height

    // match_parent(max:150) must wrap the same as fixed(150): the text gets the same content width.
    XCTAssertEqual(matchParentHeight, fixedHeight)
  }

  func test_WithAccessibility() {
    let block = makeBlock(
      divSeparator(
        accessibility: DivAccessibility(
          description: .value("Accessibility description"),
          type: .button
        ),
        id: "id1"
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        accessibilityElement: accessibility(
          traits: .button,
          label: "Accessibility description",
          identifier: "id1"
        ),
        path: .root + 0 + "id1"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_MarginsOverAccessibility() {
    let block = makeBlock(
      divSeparator(
        accessibility: DivAccessibility(
          description: .value("Accessibility description"),
          type: .button
        ),
        margins: DivEdgeInsets(bottom: .value(10), top: .value(10))
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: DecoratingBlock(
          child: separatorBlock(),
          accessibilityElement: accessibility(
            traits: .button,
            label: "Accessibility description"
          ),
          path: .root + 0 + "separator"
        ),
        boundary: .noClip,
        paddings: EdgeInsets(vertical: 10)
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithActions() throws {
    let context = DivBlockModelingContext.default
    let actions = [
      divAction(
        logId: "action1_log_id",
        url: "https://some.url"
      ),
      divAction(
        logId: "action2_log_id",
        typed: .divActionSetVariable(DivActionSetVariable(
          value: .integerValue(IntegerValue(value: .value(10))),
          variableName: .value("var1")
        ))
      ),
    ]

    let block = makeBlock(
      divContainer(actions: actions)
    )

    let expectedBlock = try StateBlock(
      child: DecoratingBlock(
        child: ContainerBlock(
          layoutDirection: .vertical,
          children: [],
          path: UIElementPath("test_card_id") + "0" + "container"
        ),
        actions: NonEmptyArray(actions.compactMap {
          $0.uiAction(
            context: context
              .modifying(pathSuffix: "0")
              .modifying(pathSuffix: "container")
          )
        }),
        actionAnimation: .default,
        accessibilityElement: .default,
        groupsAccessibilityChildren: true,
        path: .root + 0 + "container"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_MarginsOverActions() {
    let block = makeBlock(
      divSeparator(
        actions: [divAction(logId: "action_log_id")],
        margins: DivEdgeInsets(bottom: .value(10), top: .value(10))
      )
    )

    let marginsBlock = block.child as? DecoratingBlock
    let actionsBlock = marginsBlock?.child as? DecoratingBlock

    // Margins must stay outside the tappable area.
    XCTAssertEqual(marginsBlock?.paddings, EdgeInsets(vertical: 10))
    XCTAssertNil(marginsBlock?.actions)
    XCTAssertNotNil(actionsBlock?.actions)
    XCTAssertEqual(actionsBlock?.paddings, .zero)
  }

  func test_WithBorderAndActions() {
    let action = divAction(logId: "action_log_id")
    let block = makeBlock(
      divSeparator(
        actions: [action],
        border: DivBorder(
          cornerRadius: .value(20),
          stroke: DivStroke(
            color: .value(color("#112233")),
            width: .value(2)
          )
        )
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        actions: NonEmptyArray(action.uiAction(pathSuffix: "0/separator")!),
        actionAnimation: .default,
        boundary: .clipCorner(CornerRadii(20)),
        border: BlockBorder(
          color: color("#112233"),
          width: 2
        ),
        accessibilityElement: .default,
        groupsAccessibilityChildren: true,
        path: .root + 0 + "separator"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithShadowActionsAndMargins() {
    let action = divAction(
      logId: "action_log_id",
      url: "https://some.url"
    )
    let block = makeBlock(
      divSeparator(
        actions: [action],
        border: DivBorder(
          hasShadow: .value(true),
          shadow: DivShadow(
            blur: .value(5),
            color: .value(color("#112233")),
            offset: DivPoint(
              x: DivDimension(value: .value(10)),
              y: DivDimension(value: .value(20))
            )
          )
        ),
        margins: DivEdgeInsets(bottom: .value(10), top: .value(10))
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: DecoratingBlock(
          child: ShadedBlock(
            block: DecoratingBlock(
              child: separatorBlock(),
              accessibilityElement: .default,
              groupsAccessibilityChildren: true,
              path: .root + 0 + "separator"
            ),
            shadow: BlockShadow(
              cornerRadii: CornerRadii(0),
              blurRadius: 5,
              offset: CGPoint(x: 10, y: 20),
              color: color("#112233")
            )
          ),
          actions: NonEmptyArray(action.uiAction(pathSuffix: "0/separator")!),
          actionAnimation: .default,
          boundary: .noClip,
          path: .root + 0 + "separator"
        ),
        boundary: .noClip,
        paddings: EdgeInsets(vertical: 10),
        path: nil
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_InvalidCollectionVisibility_ReportsErrorOnce() throws {
    let child: [String: Any] = [
      "type": "text",
      "text": "Child",
      "width": ["type": "fixed", "value": 100],
      "height": ["type": "fixed", "value": 40],
    ]
    let content: [[String: Any]] = [
      ["items": [child]],
      ["item_builder": ["data": [[:]], "prototypes": [["div": child]]]],
    ]

    for type in ["container", "gallery", "pager"] {
      for items in content {
        var json = items
        json["type"] = type
        json["visibility"] = "@{'invalid'}"
        if type == "pager" {
          json["layout_mode"] = [
            "type": "percentage",
            "page_width": ["type": "percentage", "value": 100.0],
          ]
        }
        let div = try Div(dictionary: json, context: ParsingContext())
        let context = DivBlockModelingContext()

        _ = try div.value.makeBlock(context: context)

        XCTAssertEqual(
          context.errorsStorage.errors.map(\.message),
          ["Failed to initialize DivVisibility from string: invalid. Expression: @{'invalid'}"],
          "\(type): \(items.keys)"
        )
      }
    }
  }

  func test_InheritedInvisibility_LeavesCacheCleanupToParent() throws {
    let children: [(String, Div)] = [
      ("text", divText(id: "child", text: "Child")),
      ("gone", divText(id: "child", text: "Child", visibility: .value(.gone))),
      ("image without URL", .divImage(DivImage(id: "child"))),
      ("gif without URL", .divGifImage(DivGifImage(id: "child"))),
    ]
    for (name, child) in children {
      let context = DivBlockModelingContext(flagsInfo: DivFlagsInfo(hideImagesWithoutUrl: true))
      let childContext = context.modifying(
        pathSuffix: "parent",
        parentVisibility: .invisible
      ).modifying(pathSuffix: "0")
      let childPath = childContext.path + "child"
      let siblingPath = context.path + "sibling"
      let cache = context.lastVisibleBoundsCache
      let pendingTimer = PendingVisibilityTimer(
        timer: TestTimer(timeInterval: 1, block: {}, repeating: false),
        pause: nil
      )
      cache.updateLastVisibleArea(for: childPath, area: 100)
      cache.updateVisibilityTimer(for: childPath, timer: pendingTimer)
      cache.updateLastVisibleArea(for: siblingPath, area: 50)

      _ = try child.value.makeBlock(context: childContext)

      XCTAssertEqual(cache.lastVisibleArea(for: childPath), 100, name)
      XCTAssertNotNil(cache.visibilityTimer(for: childPath), name)

      _ = try divContainer(
        id: "parent",
        items: [child],
        visibility: .value(.invisible)
      ).value.makeBlock(context: context)

      XCTAssertEqual(cache.lastVisibleArea(for: childPath), 0, name)
      XCTAssertNil(cache.visibilityTimer(for: childPath), name)
      XCTAssertEqual(cache.lastVisibleArea(for: siblingPath), 50, name)
    }
  }

  func test_WithVisibility_Gone() {
    let block = makeBlock(
      divSeparator(
        visibility: .value(.gone)
      )
    )

    let expectedBlock = StateBlock(
      child: EmptyBlock.zeroSized,
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_ItemBuilderAnimatesAppearanceAfterBeingGone() throws {
    for divId in [nil, "template"] as [String?] {
      let context = DivBlockModelingContext()
      context.variablesStorage.set(
        cardId: context.cardId,
        variables: ["visibility": .string("gone")]
      )
      let div = divContainer(
        itemBuilder: DivCollectionItemBuilder(
          data: .value([[:]]),
          prototypes: [
            DivCollectionItemBuilder.Prototype(
              div: divSeparator(
                id: divId,
                transitionIn: .divFadeTransition(DivFadeTransition()),
                transitionTriggers: [.visibilityChange],
                visibility: expression("@{visibility}")
              ),
              id: expression("item_@{index}")
            ),
          ]
        )
      )
      _ = makeBlock(div, context: context)

      context.variablesStorage.update(
        cardId: context.cardId,
        name: "visibility",
        value: "visible"
      )
      let container: ContainerBlock = try makeBlock(div, context: context).child.unwrap()
      let animation = try XCTUnwrap(
        container.children.first?.content as? DetachableAnimationBlock,
        "Static id: \(divId ?? "nil")"
      )

      XCTAssertEqual(animation.animationIn?.count, 1, "Static id: \(divId ?? "nil")")
    }
  }

  func test_WithVisibility_Invisible() {
    let block = makeBlock(
      divSeparator(
        visibility: .value(.invisible)
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        childAlpha: 0.0
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithAlpha() {
    let block = makeBlock(divSeparator(alpha: 0.3))

    XCTAssertEqual((block.child as? DecoratingBlock)?.childAlpha, 0.3)
  }

  func test_WithBackground() {
    let block = makeBlock(
      divSeparator(
        background: solidBackground(RGBAColor.red)
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        backgroundColor: RGBAColor.red,
        accessibilityElement: .default,
        groupsAccessibilityChildren: true,
        path: .root + 0 + "separator"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithAlphaAndBackground() {
    let block = makeBlock(
      divSeparator(
        alpha: 0.3,
        background: solidBackground(RGBAColor.red)
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: DecoratingBlock(
          child: separatorBlock(),
          backgroundColor: RGBAColor.red,
          accessibilityElement: .default,
          groupsAccessibilityChildren: true,
          path: .root + 0 + "separator"
        ),
        childAlpha: 0.3
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithBackgroundAndActions() {
    let action = divAction(logId: "action_log_id")
    let block = makeBlock(
      divSeparator(
        actions: [action],
        background: solidBackground(color("#112233"))
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: separatorBlock(),
        backgroundColor: color("#112233"),
        actions: NonEmptyArray(action.uiAction(pathSuffix: "0/separator")!),
        actionAnimation: .default,
        accessibilityElement: .default,
        groupsAccessibilityChildren: true,
        path: .root + 0 + "separator"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithLocalVariables() {
    let block = makeBlock(
      divText(
        textExpression: "@{local_var}",
        variables: [variable("local_var", "Hello!")]
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: TextBlock(
          widthTrait: .resizable,
          text: "Hello!".withTypo(),
          verticalAlignment: .leading,
          accessibilityElement: nil,
          path: .root + 0 + "text"
        ),
        accessibilityElement: accessibility(
          traits: .staticText,
          label: "Hello!"
        ),
        path: .root + 0 + "text"
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WhenCreatesBlockAfterItBeingGone_ReportsVisibility() async throws {
    try await expectVisibilityActionsToRun(
      forVisibleBlockFile: "div-text-visibility-actions-visible",
      invisibleBlockFile: "div-text-visibility-actions-gone"
    )
  }

  func test_WhenCreatesBlockAfterItBeingInvisible_ReportsVisibility() async throws {
    try await expectVisibilityActionsToRun(
      forVisibleBlockFile: "div-text-visibility-actions-visible",
      invisibleBlockFile: "div-text-visibility-actions-invisible"
    )
  }

  func test_WhenReusesBlockWithAnotherDivCardID_ExpectToCancelPreviousBlockTimers() throws {
    let context = DivBlockModelingContext(scheduler: timer)

    let firstBlock = try makeBlock(
      fromFile: "div-text-visibility-actions-visible",
      context: context
    )

    // trigger visibility actions for first time
    let rect = CGRect(origin: .zero, size: CGSize(squareDimension: 20))
    let view = firstBlock.makeBlockView()
    view.frame = rect
    view.layoutIfNeeded()
    view.onVisibleBoundsChanged(from: rect, to: rect)

    let oldTimers = timer.timers

    let secondBlock = try makeBlock(
      fromFile: "div-text-visibility-actions-visible",
      context: DivBlockModelingContext(cardId: "another_card_id")
    )
    let view2 = secondBlock.reuse(
      view,
      observer: nil,
      overscrollDelegate: nil,
      renderingDelegate: nil,
      superview: nil
    )
    view2.frame = rect
    view2.layoutIfNeeded()
    view.onVisibleBoundsChanged(from: rect, to: rect)

    XCTAssertEqual(oldTimers.allSatisfy { !$0.isValid }, true)
  }

  @MainActor
  func test_WhenBlockViewIsRecreated_ResumesPendingVisibilityAction() async {
    let context = DivBlockModelingContext(scheduler: timer)
    let div = divText(
      text: "text",
      visibilityActions: [
        DivVisibilityAction(
          logId: .value("show"),
          visibilityDuration: .value(1000)
        ),
      ]
    )
    let performer = UIActionEventPerformerMock()

    var view: BlockView? = await showBlockView(makeBlock(div, context: context), in: performer)
    timer.timers.first?.fireDate = Date(timeIntervalSinceNow: 5)
    view?.removeFromSuperview()
    view = nil
    await skipMainRunLoopCycles(1)

    _ = await showBlockView(makeBlock(div, context: context), in: performer)

    XCTAssertEqual(timer.timers.count, 2)
    XCTAssertEqual(timer.timers.last?.timeInterval ?? 0, 5, accuracy: 1)

    timer.timers.filter(\.isValid).forEach { $0.fire() }

    XCTAssertEqual(performer.callCount, 1)
  }

  @MainActor
  func test_WhenBlockHasVisibilityAndDisappearAction_DoNotShareVisibilityCounter() async throws {
    let context = DivBlockModelingContext(scheduler: timer)

    let blockVisibleFirst = try makeBlock(
      fromFile: "div-text-visibility-and-disappear-action",
      context: context
    )

    let rect = CGRect(origin: .zero, size: CGSize(squareDimension: 20))
    let view = blockVisibleFirst.makeBlockView()
    var result = try await getViewVisibilityCallCount(
      view: view,
      rect: rect,
      timerScheduler: timer
    )

    XCTAssertEqual(result, 1)

    let invisibleRect: CGRect = .zero
    result = try await getViewVisibilityCallCount(
      view: view,
      rect: rect,
      visibilityRect: invisibleRect,
      timerScheduler: timer
    )

    XCTAssertEqual(result, 1)
  }

  @MainActor
  func test_WhenBlockHasVisibilityAndDisappearAction_WithCommonIds_DoNotShareVisibilityCounter(
  ) async throws {
    let context = DivBlockModelingContext(scheduler: timer)
    let commonLogId = "common_id"

    let block = makeBlock(
      divText(
        disappearActions: [
          DivDisappearAction(
            disappearDuration: .value(0),
            logId: .value(commonLogId),
            logLimit: .value(4)
          ),
        ],
        text: "arbitary text",
        visibilityActions: [
          DivVisibilityAction(
            logId: .value(commonLogId),
            logLimit: .value(2),
            visibilityDuration: .value(0)
          ),
        ]
      ),
      context: context
    )

    let visibilityTester = VisibilityTester(block: block, timer: timer)
    try await visibilityTester.setViewVisibleAndDisappear(repeatCount: 10)

    XCTAssertEqual(visibilityTester.callsCount, 6)
    XCTAssertEqual(visibilityTester.callsCount(type: .appear), 2)
    XCTAssertEqual(visibilityTester.callsCount(type: .disappear), 4)
  }

  @MainActor
  func test_WhenBlockHasVisibilityActions_WithCommonIds_ShareCounterAndAddWarning() async throws {
    let context = DivBlockModelingContext(scheduler: timer)
    let appearId = "appear_id"

    let block = makeBlock(
      divText(
        text: "arbitary text",
        visibilityActions: [
          DivVisibilityAction(
            logId: .value(appearId),
            logLimit: .value(1),
            visibilityDuration: .value(0)
          ),
          DivVisibilityAction(
            logId: .value(appearId),
            logLimit: .value(2),
            url: .value(testURL),
            visibilityDuration: .value(0)
          ),
          DivVisibilityAction(
            logId: .value(appearId),
            logLimit: .value(3),
            visibilityDuration: .value(0)
          ),
        ]
      ),
      context: context,
      ignoreErrors: true
    )

    let visibilityTester = VisibilityTester(block: block, timer: timer)
    try await visibilityTester.setViewVisibleAndDisappear(repeatCount: 20)

    XCTAssertEqual(visibilityTester.callsCount(type: .appear), 3)

    let appearTestURLActionsCount = visibilityTester.callsCount(
      type: .appear,
      url: testURL
    )
    XCTAssertEqual(appearTestURLActionsCount, 1)

    assertEqual(
      context.errorsStorage.errors,
      [
        DivBlockModelingWarning(
          "appear actions array contains non-unique log_id values: [Optional(\"appear_id\")]",
          path: .root + 0 + "text"
        ),
      ]
    )
  }

  @MainActor
  func test_WhenBlockHasDisappearActions_WithCommonIds_ShareCounterAndAddWarning() async throws {
    let context = DivBlockModelingContext(scheduler: timer)
    let disappearId = "dissappear_id"

    let block = makeBlock(
      divText(
        disappearActions: [
          DivDisappearAction(
            disappearDuration: .value(0),
            logId: .value(disappearId),
            logLimit: .value(3),
            url: .value(testURL)
          ),
          DivDisappearAction(
            disappearDuration: .value(0),
            logId: .value(disappearId),
            logLimit: .value(1)
          ),
        ],
        text: "arbitary text"
      ),
      context: context,
      ignoreErrors: true
    )

    let visibilityTester = VisibilityTester(block: block, timer: timer)
    try await visibilityTester.setViewVisibleAndDisappear(repeatCount: 20)

    XCTAssertEqual(visibilityTester.callsCount(type: .disappear), 3)

    let disappearTestURLActionsCount = visibilityTester.callsCount(
      type: .disappear,
      url: testURL
    )
    XCTAssertEqual(disappearTestURLActionsCount, 3)

    assertEqual(
      context.errorsStorage.errors,
      [
        DivBlockModelingWarning(
          "disappear actions array contains non-unique log_id values: [Optional(\"dissappear_id\")]",
          path: .root + 0 + "text"
        ),
      ]
    )
  }

  func test_WithBackroundReuseId() throws {
    let context = DivBlockModelingContext()
    let block = try makeBlock(fromFile: "div-reuse-id-background-wrapper", context: context)

    XCTAssertEqual(block.reuseId, testReuseId)
  }

  func test_WithLottieExtensionReuseId() throws {
    let block = try makeBlock(
      fromFile: "div-reuse-id-lottie-wrapper",
      context: DivBlockModelingContext()
    )

    XCTAssertEqual(block.reuseId, testReuseId)
  }

  func test_WithPagerItemsReuseIds() throws {
    let block = try DivPager.makeBlock(
      fromFile: "div-reuse-id-pager-items",
      context: DivBlockModelingContext()
    ) as! DecoratingBlock
    let pagerBlock = block.child as! PagerBlock

    let itemBlocks = pagerBlock.gallery.items.map(\.content)
    for (index, itemBlock) in itemBlocks.enumerated() {
      XCTAssertEqual(itemBlock.reuseId, testReuseId + String(index))
    }
  }

  @MainActor
  private func expectVisibilityActionsToRun(
    forVisibleBlockFile file: String,
    invisibleBlockFile: String
  ) async throws {
    let context = DivBlockModelingContext(scheduler: timer)

    let blockVisibleFirst = try makeBlock(fromFile: file, context: context)

    // trigger visibility actions for first time
    let rect = CGRect(origin: .zero, size: CGSize(squareDimension: 20))
    let view = blockVisibleFirst.makeBlockView()
    var result = try await getViewVisibilityCallCount(
      view: view,
      rect: rect,
      timerScheduler: timer
    )

    XCTAssertEqual(result, 1)

    // expect to drop lastVisibleBounds
    _ = try makeBlock(fromFile: invisibleBlockFile, context: context)
    let view2 = blockVisibleFirst.makeBlockView()
    result = try await getViewVisibilityCallCount(
      view: view2,
      rect: rect,
      timerScheduler: timer
    )

    XCTAssertEqual(result, 1)
  }
}

@MainActor
private func showBlockView(_ block: Block, in superview: UIView) async -> BlockView {
  let rect = CGRect(origin: .zero, size: CGSize(squareDimension: 20))
  let view = block.makeBlockView()
  superview.addSubview(view)
  view.frame = rect
  view.layoutIfNeeded()
  view.onVisibleBoundsChanged(from: rect, to: rect)
  await skipMainRunLoopCycles(view.visibilityHierarchyDepth())
  return view
}

private func makeBlock(
  fromFile filename: String,
  context: DivBlockModelingContext
) throws -> Block {
  try DivText.makeBlock(fromFile: filename, context: context)
}

private func assertEqual(_ actual: [DivError], _ expected: [DivError]) {
  assertEqual(
    actual.map(\.prettyMessage),
    expected.map(\.prettyMessage)
  )
}

extension ContextDeserializable where Self: DivBlockModeling {
  fileprivate static func makeBlock(
    fromFile filename: String,
    context: DivBlockModelingContext
  ) throws -> Block {
    try make(
      fromFile: filename,
      subdirectory: "div-base",
      context: context
    )
  }
}

private let testReuseId = "test_reuse_id"
private let testURL = URL(string: "https://ya.ru")!
