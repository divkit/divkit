@testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import UIKit
import XCTest

final class DivContainerAccessibilityDescriptionTests: XCTestCase {
  private struct NativeBlockFactory: DivCustomBlockFactory {
    let block: Block

    func makeBlock(data _: DivCustomData, context _: DivBlockModelingContext) -> Block {
      block
    }
  }

  func test_Nil_ForContainerWithoutAccessibility() throws {
    let label = try resolveLabel(
      divContainer()
    )

    XCTAssertNil(label)
  }

  func test_Hidden_ForExcludeMode() throws {
    let block = try makeBlock(
      divContainer(
        accessibility: DivAccessibility(
          description: .value("Container description"),
          mode: .value(.exclude)
        )
      )
    )

    XCTAssertEqual(block.accessibilityElement?.hideElementWithChildren, true)
  }

  func test_Description_ForContainerWithDescription() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(
          description: .value("Container description")
        )
      )
    )

    XCTAssertEqual(label, "Container description")
  }

  func test_MergedDescription_ForMergeMode() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(mode: .value(.merge)),
        items: [
          divText(text: "Hello!"),
          divContainer(
            accessibility: DivAccessibility(
              description: .value("Nested container description")
            )
          ),
        ]
      )
    )

    XCTAssertEqual(label, "Hello! Nested container description")
  }

  func test_MergedDescription_NotContainsExcludedItem() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(mode: .value(.merge)),
        items: [
          divText(text: "Hello!"),
          divText(
            accessibility: DivAccessibility(mode: .value(.exclude)),
            text: "Excluded"
          ),
        ]
      )
    )

    XCTAssertEqual(label, "Hello!")
  }

  func test_MergedDescription_ContainsTextFromNestedContainer() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(mode: .value(.merge)),
        items: [
          divText(text: "Hello!"),
          divContainer(
            items: [
              divText(text: "Nested item"),
            ]
          ),
        ]
      )
    )

    XCTAssertEqual(label, "Hello! Nested item")
  }

  func test_Description_HasHigherPriorityThanMergedDescription() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(
          description: .value("Container description"),
          mode: .value(.merge)
        ),
        items: [
          divText(text: "Hello!"),
          divContainer(
            accessibility: DivAccessibility(
              description: .value("Nested container description")
            )
          ),
        ]
      )
    )

    XCTAssertEqual(label, "Container description")
  }

  func test_MergedDescription_OnlyContainsVisibleContent() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(mode: .value(.merge)),
        items: [
          divText(text: "One"),
          divText(text: "Two"),
          divText(text: "Three", visibility: .value(.gone)),
          divText(text: "Four", visibility: .value(.invisible)),
        ]
      )
    )

    XCTAssertEqual(label, "One Two")
  }

  func test_MergedDescription_OnlyContainsActiveStateContent() throws {
    let label = try resolveLabel(
      divContainer(
        accessibility: DivAccessibility(mode: .value(.merge)),
        items: [
          divState(
            divId: "switcher",
            states: [
              divStateState(div: divText(text: "Active"), stateId: "a"),
              divStateState(div: divText(text: "Inactive"), stateId: "b"),
            ]
          ),
        ]
      )
    )

    XCTAssertEqual(label, "Active")
  }

  @MainActor
  func test_GroupingFollowsAccessibilityMode() throws {
    let cases: [(mode: DivAccessibility.Mode, grouped: Bool, focused: Bool, hidden: Bool)] = [
      (.default, true, false, false),
      (.merge, false, true, false),
      (.exclude, false, false, true),
    ]

    for (mode, grouped, focused, hidden) in cases {
      let accessibility = DivAccessibility(mode: .value(mode))
      let view = try makeBlock(divContainer(
        accessibility: accessibility,
        items: [divText(text: "Body"), divText(text: "Menu")]
      )).makeBlockView()

      XCTAssertEqual(view.shouldGroupAccessibilityChildren, grouped, mode.rawValue)
      XCTAssertEqual(view.isAccessibilityElement, focused, mode.rawValue)
      XCTAssertEqual(view.accessibilityElementsHidden, hidden, mode.rawValue)
    }
  }

  @MainActor
  func test_DefaultGroupingPreservesContainersWithTheirOwnLabel() throws {
    let view = try makeBlock(divContainer(
      accessibility: DivAccessibility(description: .value("Card")),
      items: [divText(text: "Child")]
    )).makeBlockView()

    XCTAssertFalse(view.shouldGroupAccessibilityChildren)
    XCTAssertTrue(view.isAccessibilityElement)
    XCTAssertEqual(view.accessibilityLabel, "Card")
  }

  @MainActor
  func test_GroupingPreservesLeafFocusAndLabel() throws {
    let cases = [
      (
        "Offer",
        divText(
          paddings: DivEdgeInsets(top: .value(8)),
          text: "Offer"
        )
      ),
      (
        "Image",
        divImage(
          accessibility: DivAccessibility(
            description: .value("Image"), type: .image
          ),
          imageUrl: "https://example.test/image.png"
        )
      ),
    ]

    for (label, div) in cases {
      let view = try makeBlock(div).makeBlockView()
      XCTAssertFalse(view.shouldGroupAccessibilityChildren, label)
      XCTAssertTrue(view.isAccessibilityElement, label)
      XCTAssertEqual(view.accessibilityLabel, label)
    }
  }

  @MainActor
  func test_GroupingPreservesTapActivationOnUnlabeledContainer() throws {
    let view = try makeBlock(divContainer(
      actions: [divAction(logId: "activate")],
      items: [divText(text: "Child")]
    )).makeBlockView()

    XCTAssertTrue(view.shouldGroupAccessibilityChildren)
    XCTAssertFalse(view.isAccessibilityElement)
    XCTAssertTrue(view.accessibilityActivate())
  }

  @MainActor
  func test_GroupingWithAccessibilityMenuFollowsContainerLabel() throws {
    let action = divAction(logId: "activate")

    for label in [nil, "Menu"] as [String?] {
      let view = try makeBlock(divContainer(
        accessibility: DivAccessibility(
          description: label.map { .value($0) },
          menu: [DivAccessibilityMenuItem(actions: [action], label: .value("Share"))]
        ),
        items: [divText(text: "Child")]
      )).makeBlockView()

      XCTAssertEqual(view.shouldGroupAccessibilityChildren, label == nil)
      XCTAssertEqual(view.isAccessibilityElement, label != nil)
      XCTAssertEqual(view.accessibilityCustomActions?.map(\.name), ["Share"])
    }
  }

  @MainActor
  func test_GroupingIncludesNativeChildrenOfCustomDivWithoutItems() throws {
    let nativeView = UIView()
    let first = UIButton(frame: CGRect(x: 0, y: 0, width: 100, height: 44))
    first.setTitle("First", for: .normal)
    first.isAccessibilityElement = true
    let second = UIButton(frame: CGRect(x: 0, y: 50, width: 100, height: 44))
    second.setTitle("Second", for: .normal)
    second.isAccessibilityElement = true
    nativeView.addSubview(first)
    nativeView.addSubview(second)
    let components = DivKitComponents(
      divCustomBlockFactory: NativeBlockFactory(block: GenericViewBlock(
        view: nativeView,
        width: 100,
        height: 100
      ))
    )
    let context = components.makeContext(cardId: "card", cachedImageHolders: [])
    let view = try DivCustom(customType: "native_controls").makeBlock(context: context)
      .makeBlockView()
    view.frame = CGRect(x: 0, y: 0, width: 100, height: 100)
    view.layoutIfNeeded()

    XCTAssertTrue(view.shouldGroupAccessibilityChildren)
    XCTAssertFalse(view.isAccessibilityElement)
    XCTAssertTrue(first.isAccessibilityElement)
    XCTAssertTrue(second.isAccessibilityElement)
    XCTAssertTrue(first.isDescendant(of: view))
    XCTAssertTrue(second.isDescendant(of: view))
  }

  @MainActor
  func test_GroupingFlagUpdatesReusedView() throws {
    let items = [divText(text: "Body"), divText(text: "Menu")]
    let card = divContainer(items: items)
    let grouped = try makeBlock(card)
    let view = grouped.makeBlockView()
    XCTAssertTrue(view.shouldGroupAccessibilityChildren)

    let context = DivBlockModelingContext(
      flagsInfo: DivFlagsInfo(groupAccessibilityChildren: false)
    )
    let ungrouped = try card.value.makeBlock(context: context)
    XCTAssertFalse(grouped.equals(ungrouped))
    XCTAssertTrue(ungrouped.reusePreservingSuperview(view) === view)
    XCTAssertFalse(view.shouldGroupAccessibilityChildren)

    XCTAssertTrue(grouped.reusePreservingSuperview(view) === view)
    XCTAssertTrue(view.shouldGroupAccessibilityChildren)

    for label in [nil, "List"] as [String?] {
      let list = divContainer(
        accessibility: DivAccessibility(description: label.map { .value($0) }, type: .list),
        items: items
      )
      let groupedList = try makeBlock(list)
      XCTAssertTrue(groupedList.reusePreservingSuperview(view) === view)
      XCTAssertTrue(view.shouldGroupAccessibilityChildren)
      XCTAssertFalse(view.isAccessibilityElement)
      XCTAssertEqual(view.accessibilityContainerType, .semanticGroup)

      let ungroupedList = try list.value.makeBlock(context: context)
      XCTAssertTrue(ungroupedList.reusePreservingSuperview(view) === view)
      XCTAssertFalse(view.shouldGroupAccessibilityChildren)
      XCTAssertEqual(view.accessibilityContainerType, .semanticGroup)
    }

    XCTAssertTrue(grouped.reusePreservingSuperview(view) === view)
    XCTAssertTrue(view.shouldGroupAccessibilityChildren)
    XCTAssertEqual(view.accessibilityContainerType, .none)
  }

  private func makeBlock(_ div: Div) throws -> Block {
    try div.value.makeBlock(context: DivBlockModelingContext())
  }

  private func resolveLabel(_ div: Div) throws -> String? {
    try makeBlock(div).accessibilityElement?.strings.label.flatMap {
      $0.isEmpty ? nil : $0
    }
  }
}
