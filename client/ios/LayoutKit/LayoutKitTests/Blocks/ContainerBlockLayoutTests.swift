@testable import LayoutKit
import VGSL
import XCTest

extension ContainerBlockLayout {
  fileprivate init(
    blocks: [Block],
    gaps: [CGFloat],
    layoutDirection: ContainerBlock.LayoutDirection,
    layoutMode: ContainerBlock.LayoutMode = .noWrap,
    crossAlignment: ContainerBlock.CrossAlignment = .leading,
    axialAlignment: ContainerBlock.AxialAlignment = .leading,
    size: CGSize
  ) {
    self.init(
      children: blocks.map { .init(content: $0, crossAlignment: crossAlignment) },
      gaps: gaps,
      layoutDirection: layoutDirection,
      layoutMode: layoutMode,
      axialAlignment: axialAlignment,
      crossAlignment: crossAlignment,
      size: size
    )
  }
}

final class ContainerBlockLayoutTests: XCTestCase {
  func test_WeightedItemsWithMargins_distributeContentEqually() {
    let margin: CGFloat = 100

    func item(margin: CGFloat) -> Block {
      let text = TextBlock(
        widthTrait: .resizable,
        heightTrait: .fixed(93),
        text: NSAttributedString(string: "x"),
        accessibilityElement: nil
      )
      // Background wrapper makes the inner block a PaddingProvidingBlock, so the outer block's
      // paddings are recognised as margins (reservedSpace) — same structure as the real card.
      let inner = DecoratingBlock(child: text)
      return margin > 0
        ? DecoratingBlock(
          child: inner,
          paddings: EdgeInsets(top: 0, left: 0, bottom: 0, right: margin)
        )
        : inner
    }

    let layout = ContainerBlockLayout(
      blocks: [item(margin: margin), item(margin: margin), item(margin: 0)],
      gaps: [0, 0, 0, 0],
      layoutDirection: .horizontal,
      size: CGSize(width: 314, height: 93)
    )

    let frames = layout.blockFrames
    // Content width = frame width minus the item's own margin; all three must be equal.
    XCTAssertEqual(frames[0].width - margin, frames[2].width)
    XCTAssertEqual(frames[1].width - margin, frames[2].width)
  }

  func test_VerticalContainer_clampsResizableCrossAxisWidthToConstraints() {
    func item(minWidth: CGFloat, maxWidth: CGFloat) -> Block {
      TextBlock(
        widthTrait: .weighted(.default, minSize: minWidth, maxSize: maxWidth),
        heightTrait: .fixed(20),
        text: NSAttributedString(string: "x"),
        accessibilityElement: nil
      )
    }

    let layout = ContainerBlockLayout(
      blocks: [
        item(minWidth: 0, maxWidth: .infinity),
        item(minWidth: 0, maxWidth: 300),
        item(minWidth: 400, maxWidth: .infinity),
      ],
      gaps: [0, 0, 0, 0],
      layoutDirection: .vertical,
      size: CGSize(width: 360, height: 100)
    )

    // match_parent width children fill the 360pt cross size, each clamped to its own min/max:
    // unbounded stays 360, max:300 shrinks, min:400 overflows.
    XCTAssertEqual(layout.blockFrames.map(\.width), [360, 300, 400])
  }

  func test_VerticalWrapContainer_fillsCrossAxisRespectsChildMaxWidth() {
    func child(maxWidth: CGFloat) -> ContainerBlock.Child {
      ContainerBlock.Child(
        content: TextBlock(
          widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: maxWidth),
          heightTrait: .fixed(20),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
        crossAlignment: .leading,
        fillsCrossAxis: true
      )
    }

    let layout = ContainerBlockLayout(
      children: [child(maxWidth: 300), child(maxWidth: .infinity)],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 320, height: 100)
    )

    // Both match_parent children fill the wrap_content cross size (320), but the max_size:300
    // child holds its cap instead of stretching.
    XCTAssertEqual(layout.blockFrames.map(\.width), [300, 320])
  }

  func test_HorizontalWrapContainer_fillsCrossAxisRespectsChildMaxHeight() {
    func child(maxHeight: CGFloat) -> ContainerBlock.Child {
      ContainerBlock.Child(
        content: TextBlock(
          widthTrait: .fixed(50),
          heightTrait: .intrinsic(constrained: true, minSize: 0, maxSize: maxHeight),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
        crossAlignment: .leading,
        fillsCrossAxis: true
      )
    }

    let layout = ContainerBlockLayout(
      children: [child(maxHeight: 60), child(maxHeight: .infinity)],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 320, height: 100)
    )

    XCTAssertEqual(layout.blockFrames.map(\.height), [60, 100])
  }

  func test_VerticalContainer_ConstrainedChildWidth_DoesNotShrinkBelowMinWidth() {
    let layout = ContainerBlockLayout(
      blocks: [
        TextBlock(
          widthTrait: .intrinsic(constrained: true, minSize: 100, maxSize: .infinity),
          heightTrait: .fixed(20),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
      ],
      gaps: [0, 0],
      layoutDirection: .vertical,
      size: CGSize(width: 80, height: 100)
    )

    XCTAssertEqual(layout.blockFrames.map(\.width), [100])
  }

  func test_WidthOfHorizontallyResizableBlockInVerticalContainer_EqualsWidthOfContainer() {
    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      size: imageSize
    )

    let textBlockFrame = layout.blockFrames[1]
    XCTAssertEqual(textBlockFrame.width, imageSize.width)
  }

  func test_InVerticalContainerWithLeadingChildrenAlignment_BlocksAreLaidOutOneBelowAnotherStartingFromTopShiftedByGaps(
  ) {
    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      size: imageSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    XCTAssertEqual(
      blockOriginYs,
      [
        ContainerBlockTestModels.threeGaps[0],
        ContainerBlockTestModels.threeGaps[0] + imageSize.height + ContainerBlockTestModels
          .threeGaps[1],
      ]
    )
  }

  func test_InVerticalContainerWithCenterChildrenAlignment_BlocksAreLaidOutOneBelowAnotherInCenter(
  ) {
    let containerSize = CGSize(width: imageSize.width, height: 200)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      axialAlignment: .center,
      size: containerSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    let firstBlockOrigin =
      floor(
        ContainerBlockTestModels.threeGaps[0] +
          (
            containerSize
              .height -
              (imageSize.height + multilineTextSize.height + ContainerBlockTestModels.threeGapsSize)
          ) /
          2
      )
    let expectedBlockOrigins = [
      firstBlockOrigin,
      firstBlockOrigin + imageSize.height + ContainerBlockTestModels.threeGaps[1],
    ]
    zip(blockOriginYs, expectedBlockOrigins).forEach { XCTAssertEqual($0.0, $0.1, accuracy: 1e-4) }
  }

  func test_InVerticalContainerWithTrailingChildrenAlignment_BlocksAreLaidOutOneBelowAnotherAtBottom(
  ) {
    let containerSize = CGSize(width: imageSize.width, height: 200)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      axialAlignment: .trailing,
      size: containerSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    let firstBlockOrigin = floor(
      ContainerBlockTestModels.threeGaps[0] + containerSize
        .height -
        (imageSize.height + multilineTextSize.height + ContainerBlockTestModels.threeGapsSize)
    )
    let expectedBlockOrigins = [
      firstBlockOrigin,
      firstBlockOrigin + imageSize.height + ContainerBlockTestModels.threeGaps[1],
    ]
    zip(blockOriginYs, expectedBlockOrigins).forEach { XCTAssertEqual($0.0, $0.1, accuracy: 1e-4) }
  }

  func test_InHorizontalContainerWithLeadingChildrenAlignment_BlocksAreLaidOutStartingFromTop() {
    let containerSize = CGSize(width: imageSize.width, height: 200)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      size: containerSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    XCTAssertEqual(blockOriginYs, [0, 0])
  }

  func test_InHorizontalContainerWithCenterChidlrenAlignment_BlocksAreCeneteredVertically() {
    let containerSize = CGSize(width: 300, height: 200)
    let textBlock = TextBlock(widthTrait: .resizable, text: text)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), textBlock],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      crossAlignment: .center,
      size: containerSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    let textBlockWidth = containerSize
      .width - (imageSize.width + ContainerBlockTestModels.threeGapsSize)
    let textBlockHeight = textBlock.heightOfVerticallyNonResizableBlock(forWidth: textBlockWidth)
    let expectedBlockOrigins = [
      (containerSize.height - imageSize.height) / 2,
      (containerSize.height - textBlockHeight) / 2,
    ].map { floor($0) }
    zip(blockOriginYs, expectedBlockOrigins).forEach { XCTAssertEqual($0.0, $0.1, accuracy: 1e-4) }
  }

  func test_InHorizontalContainerWithTrailingChidlrenAlignment_BlocksAreLaidOutAtBottom() {
    let containerSize = CGSize(width: 300, height: 200)
    let textBlock = TextBlock(widthTrait: .resizable, text: text)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), textBlock],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      crossAlignment: .trailing,
      size: containerSize
    )

    let blockOriginYs = layout.blockFrames.map(\.origin.y)
    let textBlockWidth = containerSize
      .width - (imageSize.width + ContainerBlockTestModels.threeGapsSize)
    let textBlockHeight = textBlock.heightOfVerticallyNonResizableBlock(forWidth: textBlockWidth)
    let expectedBlockOrigins = [
      containerSize.height - imageSize.height,
      containerSize.height - textBlockHeight,
    ].map { floor($0) }
    zip(blockOriginYs, expectedBlockOrigins).forEach { XCTAssertEqual($0.0, $0.1, accuracy: 1e-4) }
  }

  func test_InVerticalContainerVerticallyNonResizableChildrenHaveIntrinsicHeight() {
    let containerSize = CGSize(width: imageSize.width, height: 200)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image), TextBlock(widthTrait: .resizable, text: text)],
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      size: containerSize
    )

    let blockHeights = layout.blockFrames.map(\.height)
    XCTAssertEqual(blockHeights, [imageSize.height, multilineTextSize.height])
  }

  func test_InVerticalContainerHorizontallyNonResizableChildrenHaveIntrinsicWidth() {
    let containerSize = CGSize(width: 100, height: imageSize.height)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: [0, 20],
      layoutDirection: .vertical,
      size: containerSize
    )

    XCTAssertEqual(layout.blockFrames[0].width, imageSize.width)
  }

  func test_InHorizontalContainer_WithHorizontalChildrenAlignmentInCenter_HorizontallyNonResizableChildrenAreLaidOutInCenter(
  ) {
    let containerSize = CGSize(width: 200, height: imageSize.height)
    let gaps = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: gaps.asArray(),
      layoutDirection: .horizontal,
      axialAlignment: .center,
      size: containerSize
    )

    XCTAssertEqual(
      layout.blockFrames[0].origin.x,
      gaps.leading + (containerSize.width - imageSize.width - gaps.sum) / 2
    )
  }

  func test_InHorizontalContainer_WithLeadingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtLeftShiftedByLeftGap(
  ) {
    let containerSize = CGSize(width: 200, height: imageSize.height)
    let gaps = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: gaps.asArray(),
      layoutDirection: .horizontal,
      size: containerSize
    )

    XCTAssertEqual(layout.blockFrames[0].origin.x, gaps.leading)
  }

  func test_InHorizontalContainer_WithTrailingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtRightShiftedByRightGap(
  ) {
    let containerSize = CGSize(width: 200, height: imageSize.height)
    let gaps = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: gaps.asArray(),
      layoutDirection: .horizontal,
      axialAlignment: .trailing,
      size: containerSize
    )

    XCTAssertEqual(
      layout.blockFrames[0].origin.x,
      containerSize.width - imageSize.width - gaps.trailing
    )
  }

  func test_InVerticalContainer_WithHorizontalChildrenAlignmentInCenter_HorizontallyNonResizableChildrenAreLaidOutInCenter(
  ) {
    let containerSize = CGSize(width: 100, height: imageSize.height)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: [10, 20],
      layoutDirection: .vertical,
      crossAlignment: .center,
      size: containerSize
    )

    XCTAssertEqual(layout.blockFrames[0].origin.x, (containerSize.width - imageSize.width) / 2)
  }

  func test_InVerticalContainer_WithLeadingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtLeft(
  ) {
    let containerSize = CGSize(width: 100, height: imageSize.height)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: [10, 20],
      layoutDirection: .vertical,
      size: containerSize
    )

    XCTAssertEqual(layout.blockFrames[0].origin.x, 0)
  }

  func test_InVerticalContainer_WithTrailingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtRight(
  ) {
    let containerSize = CGSize(width: 100, height: imageSize.height)

    let layout = ContainerBlockLayout(
      blocks: [ImageBlock(imageHolder: image)],
      gaps: [10, 20],
      layoutDirection: .vertical,
      crossAlignment: .trailing,
      size: containerSize
    )

    XCTAssertEqual(layout.blockFrames[0].origin.x, containerSize.width - imageSize.width)
  }

  func test_InVerticalContainerWithVerticallyResizableChildren_AllResizableChildrenOccupyAllRemainingSpaceAndHaveHeightsAccordingToWeights(
  ) {
    let containerSize = CGSize(width: imageSize.width, height: 1000)

    let verticallyResizableChildren: [Block] = [
      try! ContainerBlock(
        layoutDirection: .vertical,
        widthTrait: .intrinsic,
        heightTrait: .resizable,
        children: [ImageBlock(imageHolder: image)]
      ),
      try! ContainerBlock(
        layoutDirection: .vertical,
        widthTrait: .resizable,
        heightTrait: .weighted(3),
        children: [ImageBlock(imageHolder: image)]
      ),
    ]
    let children: [Block] = [ImageBlock(imageHolder: image)] + verticallyResizableChildren
    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: [0, 0, 0, 0],
      layoutDirection: .vertical,
      axialAlignment: .center,
      size: containerSize
    )

    let expectedWeightUnit = (containerSize.height - imageSize.height) / 4
    XCTAssertEqual(layout.blockFrames[1].height, expectedWeightUnit)
    XCTAssertEqual(
      layout.blockFrames[2].height,
      containerSize.height - imageSize.height - layout.blockFrames[1].height
    )
  }

  func test_InHorizontalContainerWithHorizontallyResizableChildren_AllResizableChildrenOccupyAllRemainingSpaceAndHaveWidthsAccordingToWeights(
  ) {
    let containerSize = CGSize(width: 1000, height: imageSize.height)

    let horizontallyResizableChildren: [Block] = [
      try! ContainerBlock(
        layoutDirection: .horizontal,
        widthTrait: .weighted(3),
        heightTrait: .intrinsic,
        children: [ImageBlock(imageHolder: image)]
      ),
      try! ContainerBlock(
        layoutDirection: .horizontal,
        widthTrait: .resizable,
        heightTrait: .resizable,
        children: [ImageBlock(imageHolder: image)]
      ),
    ]
    let children: [Block] = [ImageBlock(imageHolder: image)] + horizontallyResizableChildren
    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: [0, 0, 0, 0],
      layoutDirection: .horizontal,
      crossAlignment: .center,
      size: containerSize
    )

    let expectedWeightUnit = (containerSize.width - imageSize.width) / 4
    XCTAssertEqual(layout.blockFrames[1].width, expectedWeightUnit * 3)
    XCTAssertEqual(
      layout.blockFrames[2].width,
      containerSize.width - imageSize.width - layout.blockFrames[1].width
    )
  }

  func test_InHorizontalContainer_ResizableBlockOccupiesAllRemainingWidthWithoutGapsAfterLayingOutNonResizableBlocks(
  ) {
    let containerSize = CGSize(width: 200, height: imageSize.height)
    let children: [Block] = [
      ImageBlock(imageHolder: image),
      try! ContainerBlock(
        layoutDirection: .vertical,
        gaps: [0, 0],
        children: [ImageBlock(imageHolder: image)]
      ),
    ]

    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      size: containerSize
    )

    let resizableBlockFrame = layout.blockFrames[1]
    XCTAssertEqual(
      resizableBlockFrame.width,
      containerSize.width - imageSize.width - ContainerBlockTestModels.threeGapsSize
    )
  }

  func test_InVerticalContainer_ResizableBlockOccupiesAllRemainingHeightWithoutGapsAfterLayingOutNonResizableBlocks(
  ) {
    let containerSize = CGSize(width: imageSize.width, height: 1000)
    let children: [Block] = [
      ImageBlock(imageHolder: image),
      try! ContainerBlock(
        layoutDirection: .horizontal,
        widthTrait: .intrinsic,
        heightTrait: .resizable,
        gaps: [0, 0],
        children: [ImageBlock(imageHolder: image)]
      ),
    ]

    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .vertical,
      size: containerSize
    )

    let resizableBlockFrame = layout.blockFrames[1]
    XCTAssertEqual(
      resizableBlockFrame.height,
      containerSize.height - imageSize.height - ContainerBlockTestModels.threeGapsSize
    )
  }

  func test_InHorizontalContainer_BlocksAreLaidOutOneAfterAnotherShiftedByGaps() {
    let containerSize = CGSize(width: 100, height: imageSize.height)
    let children: [Block] = [
      ImageBlock(imageHolder: image),
      try! ContainerBlock(
        layoutDirection: .vertical,
        gaps: [0, 0],
        children: [ImageBlock(imageHolder: image)]
      ),
    ]

    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      size: containerSize
    )

    let blockOriginXs = layout.blockFrames.map(\.origin.x)
    XCTAssertEqual(
      blockOriginXs,
      [
        ContainerBlockTestModels.threeGaps[0],
        ContainerBlockTestModels.threeGaps[0] + imageSize.width + ContainerBlockTestModels
          .threeGaps[1],
      ]
    )
  }

  func test_WhenThereIsNoSpaceForResizableChildInHorizontalContainer_FrameWidthIsZero() {
    let containerSize = CGSize(width: 100, height: imageSize.height)
    // free space: 100, used space: gaps 10 + 20 + 30 + image 80 = 140
    let children: [Block] = [
      ImageBlock(imageHolder: image),
      try! ContainerBlock(
        layoutDirection: .vertical,
        gaps: [0, 0],
        children: [ImageBlock(imageHolder: image)]
      ),
    ]

    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      size: containerSize
    )
    let resizableChildWidth = layout.blockFrames.last!.width
    XCTAssertEqual(resizableChildWidth, 0)
  }

  func test_HeightOfVerticallyResizableBlockInHorizontalContainer_EqualsHeightOfContainer() {
    let containerSize = CGSize(width: 100, height: imageSize.height)
    let children: [Block] = [
      ImageBlock(imageHolder: image),
      try! ContainerBlock(
        layoutDirection: .vertical,
        heightTrait: .resizable,
        gaps: [0, 0],
        children: [ImageBlock(imageHolder: image)]
      ),
    ]

    let layout = ContainerBlockLayout(
      blocks: children,
      gaps: ContainerBlockTestModels.threeGaps,
      layoutDirection: .horizontal,
      size: containerSize
    )

    let resizableBlockFrame = layout.blockFrames[1]
    XCTAssertEqual(resizableBlockFrame.height, containerSize.height)
  }

  func test_WhenItemDoesNotFitHeightInVerticalContainer_TopInsetEqualsNonFittingSizePlusFirstGap() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 5, height: 102))],
      gaps: [10, 10],
      layoutDirection: .vertical,
      axialAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    // 1 from non-fitting content and 10 from top gap
    XCTAssertEqual(layout.topInset, 11)
  }

  func test_WhenItemDoesNotFitHeightInHorizontalContainer_TopInsetEqualsNonFittingSize() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 5, height: 102))],
      gaps: [10, 10],
      layoutDirection: .horizontal,
      crossAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.topInset, 1)
  }

  func test_WhenItemFitsHeightContainer_TopInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 5, height: 40))],
      gaps: [10, 10],
      layoutDirection: .vertical,
      axialAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.topInset, 0)
  }

  func test_WhenItemDoesNotFitHeightInContainerWithVerticallyLeadingChildren_TopInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 5, height: 102))],
      gaps: [10, 10],
      layoutDirection: .vertical,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.topInset, 0)
  }

  func test_WhenItemDoesNotFitWidthInVerticalContainer_LeftInsetEqualsNonFittingSize() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 102, height: 5))],
      gaps: [10, 10],
      layoutDirection: .vertical,
      crossAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.leftInset, 1)
  }

  func test_WhenItemsDoNotFit_InHorizontalContainer_WithHorizontalChildrenAlignmentInCenter_HorizontallyNonResizableChildrenAreLaidOutInCenter(
  ) {
    let containerWidth: CGFloat = 100
    let gap: CGFloat = 8
    let insets = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [
        ImageBlock(imageHolder: image),
        ImageBlock(imageHolder: image),
      ],
      gaps: [insets.leading, gap, insets.trailing],
      layoutDirection: .horizontal,
      axialAlignment: .center,
      size: CGSize(width: containerWidth, height: imageSize.height)
    )

    let totalContentWidth = imageSize.width * 2 + gap
    let expectedContentOrigin = insets
      .leading + (containerWidth - insets.sum - totalContentWidth) / 2
    XCTAssertEqual(layout.blockFrames.first!.origin.x, expectedContentOrigin)
  }

  func test_WhenItemsDoNotFit_InHorizontalContainer_WithLeadingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtLeftShiftedByLeftGap(
  ) {
    let containerWidth: CGFloat = 100
    let gap: CGFloat = 8
    let insets = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [
        ImageBlock(imageHolder: image),
        ImageBlock(imageHolder: image),
      ],
      gaps: [insets.leading, gap, insets.trailing],
      layoutDirection: .horizontal,
      size: CGSize(width: containerWidth, height: imageSize.width)
    )

    XCTAssertEqual(layout.blockFrames.first!.origin.x, insets.leading)
  }

  func test_WhenItemsDoNotFit_InHorizontalContainer_WithTrailingHorizontalChildrenAlignment_HorizontallyNonResizableChildrenAreLaidOutAtRightShiftedByRightGap(
  ) {
    let containerWidth: CGFloat = 100
    let gap: CGFloat = 8
    let insets = SideInsets(leading: 10, trailing: 20)

    let layout = ContainerBlockLayout(
      blocks: [
        ImageBlock(imageHolder: image),
        ImageBlock(imageHolder: image),
      ],
      gaps: [insets.leading, gap, insets.trailing],
      layoutDirection: .horizontal,
      axialAlignment: .trailing,
      size: CGSize(width: containerWidth, height: imageSize.width)
    )

    let totalContentWidth = imageSize.width * 2 + gap
    let expectedContentOrigin = containerWidth - totalContentWidth - insets.trailing
    XCTAssertEqual(layout.blockFrames.first!.origin.x, expectedContentOrigin)
  }

  func test_WhenItemFitsWidth_LeftInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 10, height: 5))],
      gaps: [10, 10],
      layoutDirection: .vertical,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.leftInset, 0)
  }

  func test_InVerticalContainer_BottomInsetEqualsLastGap() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 10, height: 5))],
      gaps: [5, 10],
      layoutDirection: .vertical,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.bottomInset, 10)
  }

  func test_InVerticalContainer_RightInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 10, height: 5))],
      gaps: [5, 10],
      layoutDirection: .vertical,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.rightInset, 0)
  }

  func test_InHorizontalContainer_BottomInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 10, height: 5))],
      gaps: [5, 10],
      layoutDirection: .horizontal,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.bottomInset, 0)
  }

  func test_InHorizontalContainer_RightInsetEqualsLastGap() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 10, height: 5))],
      gaps: [5, 10],
      layoutDirection: .horizontal,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.rightInset, 10)
  }

  func test_HorizontalWrapContainer_OneLine() {
    let block = BlockTestsModels.block(withSize: blockSize)
    let layout = ContainerBlockLayout(
      blocks: [block, block],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .wrap,
      size: CGSize(width: blockSize.width * 3, height: blockSize.height * 3)
    )

    XCTAssertEqual(layout.contentSize.height, blockSize.height)
  }

  func test_HorizontalWrapContainer_TwoLine() {
    let block = BlockTestsModels.block(withSize: blockSize)
    let layout = ContainerBlockLayout(
      blocks: [block, block],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .wrap,
      size: CGSize(width: blockSize.width, height: blockSize.height * 3)
    )

    XCTAssertEqual(layout.contentSize.height, blockSize.height * 2)
  }

  func test_HorizontalWrapContainer_SeparatorDoesNotAffectLineHeight() {
    let item = ContainerBlock.Child(
      content: BlockTestsModels.block(withSize: CGSize(width: 60, height: 10))
    )
    let separator = ContainerBlock.Child(
      content: BlockTestsModels.block(withSize: CGSize(width: 12, height: 30)),
      crossAlignment: .center
    )
    let layout = ContainerBlockLayout(
      children: [item, item],
      separator: ContainerBlock.Separator(between: separator),
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .wrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 132, height: 10)
    )

    XCTAssertEqual(layout.contentSize.height, 10)
    XCTAssertEqual(layout.blockFrames.map(\.minY), [0, -10, 0])
    XCTAssertEqual(layout.blockFrames.map(\.height), [10, 30, 10])
  }

  func test_VerticalWrapContainer_OneLine() {
    let block = BlockTestsModels.block(withSize: blockSize)
    let layout = ContainerBlockLayout(
      blocks: [block, block],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      layoutMode: .wrap,
      size: CGSize(width: blockSize.width * 3, height: blockSize.height * 3)
    )

    XCTAssertEqual(layout.contentSize.width, blockSize.width)
  }

  func test_VerticalWrapContainer_TwoLine() {
    let block = BlockTestsModels.block(withSize: blockSize)
    let layout = ContainerBlockLayout(
      blocks: [block, block],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      layoutMode: .wrap,
      size: CGSize(width: blockSize.width * 3, height: blockSize.height)
    )

    XCTAssertEqual(layout.contentSize.width, blockSize.width * 2)
  }

  func test_ContentWidthEqualsRightmostMaxXOfAllFrames() {
    let layout = ContainerBlockLayout(
      blocks: [
        BlockTestsModels.block(withSize: CGSize(width: 10, height: 15)),
        BlockTestsModels.block(withSize: CGSize(width: 10, height: 5)),
      ],
      gaps: [5, 0, 10],
      layoutDirection: .horizontal,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.contentSize.width, 25)
  }

  func test_InVerticalContainer_ContentHeightEqualsMaxOfMaxXOfAllFrames() {
    let layout = ContainerBlockLayout(
      blocks: [
        BlockTestsModels.block(withSize: CGSize(width: 10, height: 15)),
        BlockTestsModels.block(withSize: CGSize(width: 10, height: 5)),
      ],
      gaps: [5, 0, 10],
      layoutDirection: .vertical,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.contentSize.height, 25)
  }

  func test_InHorizontalContainer_LeftInsetEqualsZero() {
    let layout = ContainerBlockLayout(
      blocks: [BlockTestsModels.block(withSize: CGSize(width: 110, height: 15))],
      gaps: [5, 10],
      layoutDirection: .horizontal,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.leftInset, 0)
  }

  func test_CenteredConstrainedElementLayout() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )
    XCTAssertEqual(block.widthOfHorizontallyNonResizableBlock, intrinsicTextSize.width)

    let layout = ContainerBlockLayout(
      blocks: [
        block,
      ],
      gaps: [0, 0],
      layoutDirection: .horizontal,
      axialAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.blockFrames[0].minX, 0)
  }

  func test_CenteredIntrinsicElementWithFixedBlockLayout() {
    let block1 = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )
    let block2 = TextBlock(widthTrait: .fixed(40), text: text)

    let layout = ContainerBlockLayout(
      blocks: [
        block1,
        block2,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      axialAlignment: .center,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.blockFrames[0].minX, 0)
    XCTAssertEqual(layout.blockFrames[1].minX, 60)
  }

  func test_TrailingConstrainedElementLayout() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
      ],
      gaps: [0, 0],
      layoutDirection: .horizontal,
      axialAlignment: .trailing,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.blockFrames[0].minX, 0)
  }

  func test_TrailingIntrinsicElementWithFixedBlockLayout() {
    let block1 = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )
    let block2 = TextBlock(widthTrait: .fixed(40), text: text)

    let layout = ContainerBlockLayout(
      blocks: [
        block1,
        block2,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      axialAlignment: .trailing,
      size: CGSize(width: 100, height: 100)
    )

    XCTAssertEqual(layout.blockFrames[0].minX, 0)
    XCTAssertEqual(layout.blockFrames[1].minX, 60)
  }

  func test_VerticallyConstrainedElementInHorizontalLayout() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      heightTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
      ],
      gaps: [0, 0],
      layoutDirection: .horizontal,
      axialAlignment: .center,
      size: CGSize(width: 10, height: 10)
    )

    XCTAssertEqual(layout.blockFrames[0], CGRect(x: 0, y: 0, width: 10, height: 10))
  }

  func test_HorizontallyConstrainedElementInVerticalLayout() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      heightTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
      ],
      gaps: [0, 0],
      layoutDirection: .vertical,
      axialAlignment: .center,
      size: CGSize(width: 10, height: 10)
    )

    XCTAssertEqual(layout.blockFrames[0], CGRect(x: 0, y: 0, width: 10, height: 10))
  }

  func test_HorizontallyConstrainedElementInVerticalTrailingLayout() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      heightTrait: .intrinsic(constrained: true, minSize: 0, maxSize: .infinity),
      text: text
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
      ],
      gaps: [0, 0],
      layoutDirection: .vertical,
      axialAlignment: .trailing,
      size: CGSize(width: 10, height: 10)
    )

    XCTAssertEqual(layout.blockFrames[0], CGRect(x: 0, y: 0, width: 10, height: 10))
  }

  // MARK: Constrained elements layout tests

  func test_WhenConstrainedItemsWithZeroSize_ProducedZeroSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 0, minSize: 0),
          ConstrainedBlockSize(size: 0, minSize: 0),
        ],
        lengthToDecrease: 10000
      ))

    XCTAssertEqual(blockSizes, [0, 0])
  }

  func test_WhenTwoConstrainedElementsWithEqualMinSizesDecreasedToMinSizes() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 50),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
        ],
        lengthToDecrease: 10000
      ))

    XCTAssertEqual(blockSizes, [50, 50])
  }

  func test_WhenTwoConstrainedElementsWithEqualMinSizesDecreasedProportionally() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 50),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
        ],
        lengthToDecrease: 50
      ))

    XCTAssertEqual(blockSizes, [75, 75])
  }

  func test_WhenTwoConstrainedElementsWithDifferentMinSizesDecreasedToMinSizes() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 75),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
        ],
        lengthToDecrease: 10000
      ))

    XCTAssertEqual(blockSizes, [75, 50])
  }

  func test_WhenFirstConstrainedElementDecreasedToMinSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 75),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
        ],
        lengthToDecrease: 60
      ))

    XCTAssertEqual(blockSizes, [75, 65])
  }

  func test_WhenFirstConstrainedElementDecreasedToMinSizeAndOtherDecreasedProportionally() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 75),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
          ConstrainedBlockSize(
            size: 100,
            minSize: 60
          ),
        ],
        lengthToDecrease: 85
      ))

    XCTAssertEqual(blockSizes, [75, 70, 70])
  }

  func test_WhenElementsUnsortedByDecreaseSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 60),
          ConstrainedBlockSize(
            size: 100,
            minSize: 50
          ),
          ConstrainedBlockSize(
            size: 100,
            minSize: 75
          ),
        ],
        lengthToDecrease: 85
      ))

    XCTAssertEqual(blockSizes, [70, 70, 75])
  }

  func test_WhenConstrainedElementsHaveDifferentSizes() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 0),
          ConstrainedBlockSize(size: 200, minSize: 0),
        ],
        lengthToDecrease: 60
      ))

    XCTAssertEqual(blockSizes, [80, 160])
  }

  func test_WhenConstrainedElementsHaveDifferentSizesAndFirstElementDecreasedToMinSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 99),
          ConstrainedBlockSize(size: 200, minSize: 0),
          ConstrainedBlockSize(size: 400, minSize: 0),
        ],
        lengthToDecrease: 7 + 30
      ))
    // at first iteration block sizes: [100 - 1, 198 - 2, 396 - 4]
    XCTAssertEqual(blockSizes, [99, 188, 376])
  }

  func test_WhenNothingToDecrease_ElementsAreCappedByMaxSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 120, minSize: 0, maxSize: 80),
          ConstrainedBlockSize(size: 50, minSize: 0),
        ],
        lengthToDecrease: 0
      ))

    XCTAssertEqual(blockSizes, [80, 50])
  }

  func test_ElementWithMaxSize_SharesDecreaseFromItsUnconstrainedSize() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 120, minSize: 0, maxSize: 80),
          ConstrainedBlockSize(size: 180, minSize: 0),
          ConstrainedBlockSize(size: 100, minSize: 100),
        ],
        lengthToDecrease: 160
      ))

    XCTAssertEqual(blockSizes, [56, 84, 100])
  }

  func test_WhenMaxSizeBinds_CutOffSizeIsRedistributed() {
    let blockSizes =
      Array(decreaseConstrainedBlockSizes(
        blockSizes: [
          ConstrainedBlockSize(size: 100, minSize: 0, maxSize: 30),
          ConstrainedBlockSize(size: 100, minSize: 0),
        ],
        lengthToDecrease: 40
      ))

    XCTAssertEqual(blockSizes, [30, 130])
  }

  func test_TextBlock_UnconstrainedIntrinsicContentWidth_IgnoresMaxSize() {
    let block = TextBlock(
      widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: 50),
      text: NSAttributedString(string: "some sufficiently long text"),
      accessibilityElement: nil
    )

    XCTAssertEqual(block.intrinsicContentWidth, 50)
    XCTAssertGreaterThan(block.unconstrainedIntrinsicContentWidth, 50)
  }

  func test_TwoHorizontallyConstrainedElementsInHorizontalLayout() {
    let blockWidth: CGFloat = 100
    let block = BlockWithFixedWrapContent(
      width: blockWidth,
      constrainedHorizontally: true
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
        block,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      size: CGSize(width: 150, height: 10)
    )

    XCTAssertEqual(layout.blockFrames.map(\.width), [75, 75])
  }

  func test_TwoHorizontallyConstrainedElementsInHorizontalLayoutDecreasedProportionally() {
    let blockA = BlockWithFixedWrapContent(
      width: 100,
      constrainedHorizontally: true
    )

    let blockB = BlockWithFixedWrapContent(
      width: 200,
      constrainedHorizontally: true
    )

    let layout = ContainerBlockLayout(
      blocks: [
        blockA,
        blockB,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      size: CGSize(width: 270, height: 0)
    )
    XCTAssertEqual(layout.blockFrames[0].width / layout.blockFrames[1].width, 0.5, accuracy: 1e-5)
  }

  func test_TwoVerticallyConstrainedElementsInVerticalLayout() {
    let blockHeight: CGFloat = 100
    let block = BlockWithFixedWrapContent(
      height: blockHeight,
      constrainedVertically: true
    )

    let layout = ContainerBlockLayout(
      blocks: [
        block,
        block,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      size: CGSize(width: 0, height: 150)
    )

    XCTAssertEqual(layout.blockFrames.map(\.height), [75, 75])
  }

  func test_TwoVerticallyConstrainedElementsInVerticalLayoutDecreasedProportionally() {
    let blockA = BlockWithFixedWrapContent(
      height: 100,
      constrainedVertically: true
    )

    let blockB = BlockWithFixedWrapContent(
      height: 200,
      constrainedVertically: true
    )

    let layout = ContainerBlockLayout(
      blocks: [
        blockA,
        blockB,
      ],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      size: CGSize(width: 0, height: 270)
    )
    XCTAssertEqual(layout.blockFrames[0].height / layout.blockFrames[1].height, 0.5, accuracy: 1e-5)
  }

  func test_HorizontalContainer_ConstrainedChildShrinksToFitMatchParentMinWidth() {
    let layout = ContainerBlockLayout(
      blocks: [
        BlockWithFixedWrapContent(width: 351, height: 20, constrainedHorizontally: true),
        TextBlock(
          widthTrait: .weighted(.default, minSize: 90, maxSize: .infinity),
          heightTrait: .fixed(20),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
      ],
      gaps: [16, 4, 16],
      layoutDirection: .horizontal,
      size: CGSize(width: 414, height: 20)
    )

    // The constrained child yields the match_parent min width: 414 - 16 - 4 - 16 - 90 = 288.
    XCTAssertEqual(layout.blockFrames.map(\.width), [288, 90])
    XCTAssertEqual(layout.blockFrames.last?.maxX, 398)
  }

  func test_VerticalContainer_ConstrainedChildShrinksToFitMatchParentMinHeight() {
    let layout = ContainerBlockLayout(
      blocks: [
        BlockWithFixedWrapContent(width: 20, height: 100, constrainedVertically: true),
        TextBlock(
          widthTrait: .fixed(20),
          heightTrait: .weighted(.default, minSize: 40, maxSize: .infinity),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
      ],
      gaps: [16, 4, 16],
      layoutDirection: .vertical,
      size: CGSize(width: 20, height: 120)
    )

    // The constrained child yields the match_parent min height: 120 - 16 - 4 - 16 - 40 = 44.
    XCTAssertEqual(layout.blockFrames.map(\.height), [44, 40])
    XCTAssertEqual(layout.blockFrames.last?.maxY, 104)
  }

  func test_HorizontalContainer_MatchParentMinWidthWithMargins_IsReservedOnce() {
    let text = TextBlock(
      widthTrait: .weighted(.default, minSize: 90, maxSize: .infinity),
      heightTrait: .fixed(20),
      text: NSAttributedString(string: "x"),
      accessibilityElement: nil
    )
    // Background wrapper makes the inner block a PaddingProvidingBlock, so the outer block's
    // paddings are recognised as margins.
    let matchParent = DecoratingBlock(
      child: DecoratingBlock(child: text),
      paddings: EdgeInsets(top: 0, left: 10, bottom: 0, right: 0)
    )

    let layout = ContainerBlockLayout(
      blocks: [
        BlockWithFixedWrapContent(width: 351, height: 20, constrainedHorizontally: true),
        matchParent,
      ],
      gaps: [16, 4, 16],
      layoutDirection: .horizontal,
      size: CGSize(width: 414, height: 20)
    )

    // The 10pt margin is reserved once, next to the 90pt min width: 382 - 4 - 10 - 90 = 278.
    XCTAssertEqual(layout.blockFrames.map(\.width), [278, 100])
    XCTAssertEqual(layout.blockFrames.last?.maxX, 398)
  }

  func test_HorizontalContainer_RedistributedMaxSizeCutOff_KeepsMatchParentWidth() {
    let layout = ContainerBlockLayout(
      blocks: [
        TextBlock(
          widthTrait: .intrinsic(constrained: true, minSize: 0, maxSize: 50),
          heightTrait: .fixed(20),
          text: NSAttributedString(string: "some sufficiently long text"),
          accessibilityElement: nil
        ),
        BlockWithFixedWrapContent(width: 60, height: 20, constrainedHorizontally: true),
        TextBlock(
          widthTrait: .resizable,
          heightTrait: .fixed(20),
          text: NSAttributedString(string: "x"),
          accessibilityElement: nil
        ),
      ],
      gaps: [0, 0, 0, 0],
      layoutDirection: .horizontal,
      size: CGSize(width: 150, height: 20)
    )

    // The max_size cut-off of the first child raises the shrink cap of the second one above its
    // natural width; the match_parent child keeps the remaining 40pt.
    XCTAssertEqual(layout.blockFrames.map(\.width), [50, 60, 40])
  }

  func test_HorizontalContainer_FillingChildren_AreStretchedToContainerHeight() {
    let layout = ContainerBlockLayout(
      children: [
        .init(
          content: TextBlock(widthTrait: .intrinsic, heightTrait: .fixed(100), text: text),
          fillsCrossAxis: true
        ),
        .init(
          content: TextBlock(widthTrait: .intrinsic, heightTrait: .fixed(30), text: text),
          fillsCrossAxis: true
        ),
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 200, height: 100)
    )

    XCTAssertEqual(layout.blockFrames.map(\.height), [100, 100])
  }

  func test_HorizontalContainer_NonFillingChildren_KeepTheirOwnHeight() {
    let layout = ContainerBlockLayout(
      children: [
        .init(content: TextBlock(widthTrait: .intrinsic, heightTrait: .fixed(100), text: text)),
        .init(content: TextBlock(widthTrait: .intrinsic, heightTrait: .fixed(30), text: text)),
      ],
      gaps: [0, 0, 0],
      layoutDirection: .horizontal,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 200, height: 100)
    )

    XCTAssertEqual(layout.blockFrames.map(\.height), [100, 30])
  }

  func test_VerticalContainer_FillingChildren_AreStretchedToContainerWidth() {
    let layout = ContainerBlockLayout(
      children: [
        .init(
          content: TextBlock(widthTrait: .fixed(100), heightTrait: .fixed(40), text: text),
          fillsCrossAxis: true
        ),
        .init(
          content: TextBlock(widthTrait: .fixed(30), heightTrait: .fixed(40), text: text),
          fillsCrossAxis: true
        ),
      ],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 100, height: 200)
    )

    XCTAssertEqual(layout.blockFrames.map(\.width), [100, 100])
  }

  func test_VerticalContainer_NonFillingChildren_KeepTheirOwnWidth() {
    let layout = ContainerBlockLayout(
      children: [
        .init(content: TextBlock(widthTrait: .fixed(100), heightTrait: .fixed(40), text: text)),
        .init(content: TextBlock(widthTrait: .fixed(30), heightTrait: .fixed(40), text: text)),
      ],
      gaps: [0, 0, 0],
      layoutDirection: .vertical,
      layoutMode: .noWrap,
      axialAlignment: .leading,
      crossAlignment: .leading,
      size: CGSize(width: 100, height: 200)
    )

    XCTAssertEqual(layout.blockFrames.map(\.width), [100, 30])
  }
}

private let containerBlock = try! ContainerBlock(
  layoutDirection: .horizontal,
  children: [GalleryBlockTestModels.base]
)

private let blockSize = CGSize(width: 10, height: 5)
private let imageSize = ImageBlockTestModels.imageSize
private let image = ImageBlockTestModels.image
private let text = TextBlockTestModels.text
private let intrinsicTextSize = TextBlockTestModels.intrinsicTextSize
private let multilineTextSize = text.sizeForWidth(imageSize.width)
