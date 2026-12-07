@testable import LayoutKit
import Testing

struct NestedTouchPolicyTests {
  struct Scenario {
    let name: String
    let direction: ScrollDirection
    let ancestor: NestedTouchPolicy.Ancestor
    let expected: NestedTouchPolicy.Decision?

    init(
      _ name: String,
      direction: ScrollDirection = .horizontal,
      vertical: Bool = false,
      horizontal: Bool = false,
      galleryDirection: ScrollDirection? = nil,
      expected: NestedTouchPolicy.Decision? = nil
    ) {
      self.name = name
      self.direction = direction
      ancestor = .init(
        scrollsVertically: vertical,
        scrollsHorizontally: horizontal,
        galleryDirection: galleryDirection
      )
      self.expected = expected
    }
  }

  @Test(arguments: [
    Scenario(
      "vertical DivKit feed",
      vertical: true,
      galleryDirection: .vertical,
      expected: .galleryAndAncestor
    ),
    Scenario("vertical host feed", vertical: true, expected: .gallery),
    Scenario(
      "horizontal DivKit parent",
      direction: .vertical,
      horizontal: true,
      galleryDirection: .horizontal,
      expected: .galleryAndAncestor
    ),
    Scenario("horizontal host or tabs", direction: .vertical, horizontal: true),
    Scenario(
      "same-axis DivKit parent",
      vertical: true,
      horizontal: true,
      galleryDirection: .horizontal
    ),
    Scenario("nearest ancestor is a horizontal scroller", horizontal: true),
  ])
  func choosesWhichScrollsToInterrupt(_ scenario: Scenario) {
    #expect(NestedTouchPolicy.decision(
      direction: scenario.direction,
      canScrollAlongAxis: true,
      ancestor: scenario.ancestor
    ) == scenario.expected, Comment(rawValue: scenario.name))
  }

  @Test
  func galleryWithoutScrollableContentDoesNotInterrupt() {
    #expect(NestedTouchPolicy.decision(
      direction: .horizontal,
      canScrollAlongAxis: false,
      ancestor: .init(scrollsVertically: true, scrollsHorizontally: false, galleryDirection: nil)
    ) == nil)
  }
}
