@testable import LayoutKit
import UIKit
import VGSL
import XCTest

final class DecoratingViewLayoutTests: XCTestCase {
  private var view: UIView!

  override func setUp() {
    super.setUp()
    view = DecoratingBlock(
      child: EmptyBlock.zeroSized,
      paddings: EdgeInsets(top: 4, left: 4, bottom: 4, right: 4)
    ).makeBlockView()
  }

  func test_childFrameWhenPaddingExceedsBounds() throws {
    let child = try XCTUnwrap(view.subviews.first)
    let cases: [(parent: CGSize, child: CGSize)] = [
      (CGSize(width: 0, height: 24), CGSize(width: 0, height: 16)),
      (CGSize(width: 4, height: 24), CGSize(width: 0, height: 16)),
      (CGSize(width: 24, height: 0), CGSize(width: 16, height: 0)),
      (CGSize(width: 24, height: 4), CGSize(width: 16, height: 0)),
    ]

    for (parentSize, childSize) in cases {
      view.bounds.size = parentSize
      view.setNeedsLayout()
      view.layoutIfNeeded()

      XCTAssertEqual(child.frame, CGRect(origin: CGPoint(x: 4, y: 4), size: childSize))
    }
  }
}
