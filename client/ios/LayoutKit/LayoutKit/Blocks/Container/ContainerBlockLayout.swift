import CoreGraphics
import Foundation
import VGSL

struct ContainerBlockLayout {
  private enum ContentFitting {
    case fits
    case doesNotFit(notFittingPartSize: CGFloat)

    var insetValue: CGFloat {
      switch self {
      case .fits:
        0
      case let .doesNotFit(notFittingPartSize: inset):
        inset
      }
    }

    init(offsets: [CGFloat], margin: CGFloat) {
      let minOffset = (offsets.min() ?? 0) - margin
      if minOffset.isApproximatelyLessThan(0) {
        self = .doesNotFit(notFittingPartSize: -minOffset)
      } else {
        self = .fits
      }
    }
  }

  private(set) var childrenWithSeparators: [ContainerBlock.Child] = []
  private(set) var blockFrames: [CGRect] = []
  private(set) var ascent: CGFloat?
  private var logicalContentCrossSize: CGFloat?

  let gaps: [CGFloat]
  let blockLayoutDirection: UserInterfaceLayoutDirection
  let layoutDirection: ContainerBlock.LayoutDirection
  let layoutMode: ContainerBlock.LayoutMode
  let crossAlignment: ContainerBlock.CrossAlignment
  let size: CGSize
  let needCompressConstrainedBlocks: Bool
  /// When true, the container's cross-axis size was derived from `wrap_content` and is therefore
  /// indefinite (it equals the tallest/widest child). In that mode, a child whose cross-axis size
  /// is `match_parent` does NOT stretch to the parent's resolved cross size — it falls back to its
  /// own intrinsic content size (already clamped by the match_parent min/max).
  let crossAxisIsIndefinite: Bool
  let axialAlignmentManager: AxialAlignmentManager

  var leftInset: CGFloat {
    let leftMargin = layoutDirection == .horizontal ? gaps.first! : 0
    return ContentFitting(
      offsets: blockFrames.map(\.minX),
      margin: leftMargin
    ).insetValue
  }

  var topInset: CGFloat {
    let topMargin = layoutDirection == .vertical ? gaps.first! : 0
    return ContentFitting(
      offsets: blockFrames.map(\.minY),
      margin: topMargin
    ).insetValue
  }

  var bottomInset: CGFloat { layoutDirection == .vertical ? gaps.last! : 0 }
  var rightInset: CGFloat { layoutDirection == .horizontal ? gaps.last! : 0 }

  var contentSize: CGSize {
    var contentSize = CGSize(
      width: blockFrames.map(\.maxX).max() ?? 0,
      height: blockFrames.map(\.maxY).max() ?? 0
    )
    if let logicalContentCrossSize {
      switch layoutDirection {
      case .horizontal:
        contentSize.height = logicalContentCrossSize
      case .vertical:
        contentSize.width = logicalContentCrossSize
      }
    }
    return contentSize
  }

  private var sizeInDirection: CGFloat {
    switch layoutDirection {
    case .horizontal:
      size.width
    case .vertical:
      size.height
    }
  }

  init(
    children: [ContainerBlock.Child],
    separator: ContainerBlock.Separator? = nil,
    lineSeparator: ContainerBlock.Separator? = nil,
    gaps: [CGFloat],
    blockLayoutDirection: UserInterfaceLayoutDirection = .leftToRight,
    layoutDirection: ContainerBlock.LayoutDirection,
    layoutMode: ContainerBlock.LayoutMode,
    axialAlignment: ContainerBlock.AxialAlignment,
    crossAlignment: ContainerBlock.CrossAlignment,
    size: CGSize,
    needCompressConstrainedBlocks: Bool = true,
    crossAxisIsIndefinite: Bool = false
  ) {
    precondition(gaps.count == children.count + 1)
    self.blockLayoutDirection = blockLayoutDirection
    self.gaps = gaps
    self.layoutDirection = layoutDirection
    self.layoutMode = layoutMode
    self.crossAlignment = crossAlignment
    self.size = size
    self.crossAxisIsIndefinite = crossAxisIsIndefinite
    self.axialAlignmentManager = AxialAlignmentManager(
      layoutDirection: layoutDirection,
      axialAlignment: axialAlignment
    )
    self.needCompressConstrainedBlocks = needCompressConstrainedBlocks
    (
      self.childrenWithSeparators,
      self.blockFrames,
      self.ascent,
      self.logicalContentCrossSize
    ) = calculateBlockFrames(
      children: children,
      separator: separator,
      lineSeparator: lineSeparator
    )
  }

  private func calculateBlockFrames(
    children: [ContainerBlock.Child],
    separator: ContainerBlock.Separator? = nil,
    lineSeparator: ContainerBlock.Separator? = nil
  ) -> ([ContainerBlock.Child], [CGRect], CGFloat?, CGFloat?) {
    switch layoutMode {
    case .noWrap:
      let result = calculateNoWrapLayoutFrames(
        children: children
      )
      return (result.0, result.1, result.2, nil)
    case .wrap:
      return calculateWrapLayoutFrames(
        children: children,
        separator: separator,
        lineSeparator: lineSeparator
      )
    }
  }

  private func calculateNoWrapLayoutFrames(
    children: [ContainerBlock.Child]
  ) -> ([ContainerBlock.Child], [CGRect], CGFloat?) {
    typealias ResizableBlocksData = (
      blocksCount: Int,
      totalWeight: CGFloat,
      marginsSize: CGFloat
    )

    let children =
      (layoutDirection == .horizontal && blockLayoutDirection == .rightToLeft) ?
      children.reversed() : children

    let gapsSize = gaps.reduce(0, +)
    let blocks = children.map(\.content)

    let resizableBlocksData = blocks
      .filter { $0.isResizable(in: layoutDirection) }
      .reduce(into: ResizableBlocksData(0, 0.0, 0.0)) {
        $0.blocksCount += 1
        $0.totalWeight += $1.weightOfResizableBlock(in: layoutDirection)
        $0.marginsSize += ($1 as? PaddingProvidingBlock)?
          .margins(direction: layoutDirection.cast) ?? 0
      }

    let sizeOfNonResizableBlocks: CGFloat = switch layoutDirection {
    case .horizontal:
      widthsOfHorizontallyNonResizableBlocksIn(blocks).reduce(0, +)
    case .vertical:
      heightsOfVerticallyNonResizableBlocksIn(
        blocks, forSize: size
      ).reduce(0, +)
    }

    let spaceAvailableForResizableBlocks = (
      sizeInDirection
        - sizeOfNonResizableBlocks
        - gapsSize
        - resizableBlocksData.marginsSize
    )

    let measures: [ResizableBlockMeasure.Measure] = blocks.map {
      switch layoutDirection {
      case .horizontal: $0.horizontalMeasure
      case .vertical: $0.verticalMeasure
      }
    }
    let blockMeasure = ResizableBlockMeasure(
      measures: measures,
      lengthAvailableForResizableBlocks: spaceAvailableForResizableBlocks
    )
    let minSizeOfResizableBlocks = measures.reduce(into: CGFloat(0)) {
      if case let .resizable(_, minSize, _, _) = $1 {
        $0 += max(0, minSize)
      }
    }

    let constrainedBlocks = blocks
      .filter { $0.isConstrained(in: layoutDirection) }
    let constrainedBlockSizes = constrainedBlocks.map {
      ConstrainedBlockSize(
        size: $0.unconstrainedSizeOfNonResizableBlock(in: layoutDirection, layoutSize: size),
        minSize: $0.minSize(in: layoutDirection),
        maxSize: $0.maxSize(in: layoutDirection)
      )
    }
    let unconstrainedExcess = zip(constrainedBlockSizes, constrainedBlocks)
      .map { $0.size - $1.sizeOfNonResizableBlock(in: layoutDirection, layoutSize: size) }
      .reduce(0, +)
    let constrainedBlockSizesIterator = decreaseConstrainedBlockSizes(
      blockSizes: constrainedBlockSizes,
      lengthToDecrease: max(
        0,
        unconstrainedExcess - (spaceAvailableForResizableBlocks - minSizeOfResizableBlocks)
      )
    )

    switch layoutDirection {
    case .horizontal:
      return calculateHorizontalNoWrapLayoutFrames(
        children: children,
        blockMeasure: blockMeasure,
        constrainedBlockSizesIterator: constrainedBlockSizesIterator
      )
    case .vertical:
      return calculateVerticalNoWrapLayoutFrames(
        children: children,
        blockMeasure: blockMeasure,
        constrainedBlockSizesIterator: constrainedBlockSizesIterator
      )
    }
  }

  private func calculateWrapLayoutFrames(
    children: [ContainerBlock.Child],
    separator: ContainerBlock.Separator?,
    lineSeparator: ContainerBlock.Separator?
  ) -> ([ContainerBlock.Child], [CGRect], CGFloat?, CGFloat) {
    var frames = [CGRect]()
    var containerAscent: CGFloat?
    let buildingDirectionKeyPath = layoutDirection.buildingDirectionKeyPath
    let transferDirectionKeyPath = layoutDirection.transferDirectionKeyPath

    let wrapLayoutLines = WrapLayoutLines(
      blockLayoutDirection: blockLayoutDirection,
      children: children,
      separator: separator,
      lineSeparator: lineSeparator,
      size: size,
      layoutDirection: layoutDirection
    )

    var contentCrossSize: CGFloat = 0
    for line in wrapLayoutLines.lines {
      let children = line.childrenForCrossSize
      contentCrossSize += getLineHeight(items: children, lineAscent: getLineAscent(items: children))
    }

    var currentLineOffset = crossAlignment.offset(
      forAvailableSpace: size[keyPath: transferDirectionKeyPath],
      contentSize: contentCrossSize
    )
    if currentLineOffset < 0 {
      currentLineOffset = 0
    }

    // A line separator stands in for a whole line. Center it on the main axis regardless of
    // content_alignment_*. crossAlignment only shifts it across the line.
    let lineSeparatorAlignmentManager = AxialAlignmentManager(
      layoutDirection: layoutDirection,
      axialAlignment: .center
    )

    for line in wrapLayoutLines.lines {
      let childrenForCrossSize = line.childrenForCrossSize
      let lineAscent = getLineAscent(items: childrenForCrossSize)
      if containerAscent == nil {
        containerAscent = lineAscent
      }

      let lineHeight = getLineHeight(items: childrenForCrossSize, lineAscent: lineAscent)

      let contentLength = line.children.map(\.childSize).map(to: buildingDirectionKeyPath)
        .reduce(0, +)

      var lineFrames: [CGRect] = []
      for item in line.children {
        let alignmentSpace = lineHeight - item.childSize[keyPath: transferDirectionKeyPath]
        let alignedLineOffset = currentLineOffset + item.child.crossAlignment
          .offset(forAvailableSpace: alignmentSpace)

        switch layoutDirection {
        case .horizontal:
          let baselineOffset = item.child.baselineOffset(
            ascent: lineAscent,
            width: item.childSize.width
          )
          let origin = CGPoint(
            x: item.lineOffset,
            y: alignedLineOffset + baselineOffset
          )
          lineFrames.append(CGRect(origin: origin, size: item.childSize))
        case .vertical:
          let origin = CGPoint(
            x: alignedLineOffset,
            y: item.lineOffset
          )
          lineFrames.append(CGRect(origin: origin, size: item.childSize))
        }
      }

      let alignmentManager = switch line {
      case .content:
        axialAlignmentManager
      case .separator:
        lineSeparatorAlignmentManager
      }
      frames += alignmentManager.applyOffset(
        to: lineFrames,
        forAvailableSpace: size[keyPath: buildingDirectionKeyPath],
        contentSize: contentLength
      )
      currentLineOffset += lineHeight
    }
    return (
      wrapLayoutLines.childrenWithSeparators,
      frames,
      containerAscent,
      wrapLayoutLines.lines.isEmpty ? 0 : currentLineOffset
    )
  }

  private func calculateHorizontalNoWrapLayoutFrames(
    children: [ContainerBlock.Child],
    blockMeasure: ResizableBlockMeasure,
    constrainedBlockSizesIterator: IndexingIterator<[CGFloat]>
  ) -> ([ContainerBlock.Child], [CGRect], CGFloat?) {
    var x = gaps[0]
    var contentSize: CGFloat = 0
    var frames = [CGRect]()
    var containerAscent: CGFloat?
    var blockMeasure = blockMeasure
    var constrainedBlockSizesIterator = constrainedBlockSizesIterator

    for (child, gapAfterBlock) in zip(children, gaps.dropFirst()) {
      let block = child.content
      let widthIfResizable = blockMeasure.measureNext(block.horizontalMeasure)

      let widthIfConstrained = block
        .isHorizontallyConstrained ? (constrainedBlockSizesIterator.next() ?? 0) : 0

      var blockSize = block.sizeFor(
        widthOfHorizontallyResizableBlock: widthIfResizable,
        heightOfVerticallyResizableBlock: size.height,
        constrainedWidth: widthIfConstrained,
        constrainedHeight: needCompressConstrainedBlocks ? size.height : .infinity
      )

      if crossAxisIsIndefinite, block.isVerticallyResizable {
        blockSize.height = clamp(
          block.intrinsicContentHeight(forWidth: blockSize.width),
          min: block.minHeight,
          max: block.maxHeight
        )
      }

      if child.fillsCrossAxis {
        blockSize.height = clamp(
          max(blockSize.height, size.height),
          min: block.minHeight,
          max: block.maxHeight
        )
      }

      containerAscent = getMaxAscent(
        current: containerAscent, child: child, childSize: blockSize
      )
      let alignmentSpace = size.height - blockSize.height
      let y = child.crossAlignment.offset(forAvailableSpace: alignmentSpace)
      frames.append(CGRect(origin: CGPoint(x: x, y: y), size: blockSize))
      x += blockSize.width + gapAfterBlock
    }
    contentSize = x
    frames.addBaselineOffset(children: children, ascent: containerAscent)

    return (
      children,
      axialAlignmentManager.applyOffset(
        to: frames,
        forAvailableSpace: sizeInDirection,
        contentSize: contentSize
      ),
      containerAscent
    )
  }

  private func calculateVerticalNoWrapLayoutFrames(
    children: [ContainerBlock.Child],
    blockMeasure: ResizableBlockMeasure,
    constrainedBlockSizesIterator: IndexingIterator<[CGFloat]>
  ) -> ([ContainerBlock.Child], [CGRect], CGFloat?) {
    var y = gaps[0]
    var contentSize: CGFloat = 0
    var frames = [CGRect]()
    var blockMeasure = blockMeasure
    var constrainedBlockSizesIterator = constrainedBlockSizesIterator

    for (child, gapAfterBlock) in zip(children, gaps.dropFirst()) {
      let block = child.content
      var width: CGFloat
      if block.isHorizontallyResizable {
        // wrap_content cross-axis: match_parent width children fall back to their own
        // intrinsic content width (already clamped by the match_parent min/max).
        // Definite cross-axis: the child stretches to the container width, then clamps by its
        // own match_parent min/max (mirrors Block.sizeFor and the gallery/pager item clamps).
        let offered = crossAxisIsIndefinite ? block.intrinsicContentWidth : size.width
        width = clamp(offered, min: block.minWidth, max: block.maxWidth)
      } else {
        let intrinsicWidth = block.widthOfHorizontallyNonResizableBlock
        width = block.isHorizontallyConstrained
          ? max(min(intrinsicWidth, size.width), block.minWidth)
          : intrinsicWidth
      }

      if child.fillsCrossAxis {
        // Fill the wrap_content cross-axis, but stay within the child's own match_parent min/max:
        // a max_size-capped child holds its cap instead of stretching to the parent.
        width = clamp(max(width, size.width), min: block.minWidth, max: block.maxWidth)
      }

      let height: CGFloat = if block.isVerticallyResizable {
        blockMeasure.measureNext(block.verticalMeasure)
      } else if block.isVerticallyConstrained {
        constrainedBlockSizesIterator.next() ?? 0
      } else {
        block.heightOfVerticallyNonResizableBlock(forWidth: width)
      }

      let alignmentSpace = size.width - width
      let x = child.crossAlignment.offset(forAvailableSpace: alignmentSpace)
      frames.append(CGRect(x: x, y: y, width: width, height: height))
      y += height + gapAfterBlock
    }
    contentSize = y

    return (
      children,
      axialAlignmentManager.applyOffset(
        to: frames,
        forAvailableSpace: sizeInDirection,
        contentSize: contentSize
      ),
      nil
    )
  }

  private func getLineAscent(items: [WrapLayoutLines.ChildParameters]) -> CGFloat? {
    guard layoutDirection == .horizontal else {
      return nil
    }
    var lineAscent: CGFloat?
    for item in items {
      lineAscent = getMaxAscent(
        current: lineAscent, child: item.child, childSize: item.childSize
      )
    }
    return lineAscent
  }

  private func getLineHeight(
    items: [WrapLayoutLines.ChildParameters],
    lineAscent: CGFloat?
  ) -> CGFloat {
    switch layoutDirection {
    case .horizontal:
      items
        .map { item in item.childSize.height + item.child.baselineOffset(
          ascent: lineAscent,
          width: item.childSize.width
        ) }
        .max() ?? 0
    case .vertical:
      items.map { item in item.childSize.width }.max() ?? 0
    }
  }

  private func getMaxAscent(
    current containerAscent: CGFloat?,
    child: ContainerBlock.Child,
    childSize: CGSize
  ) -> CGFloat? {
    let childAscent = child.contentAscent(forWidth: childSize.width)
    guard let containerAscent else {
      return childAscent
    }
    guard let childAscent else {
      return containerAscent
    }
    return max(containerAscent, childAscent)
  }
}

private func heightsOfVerticallyNonResizableBlocksIn(
  _ blocks: [Block],
  forSize size: CGSize
) -> [CGFloat] {
  blocks.filter { !$0.isVerticallyResizable }
    .map {
      $0.sizeFor(
        widthOfHorizontallyResizableBlock: size.width,
        heightOfVerticallyResizableBlock: size.height,
        constrainedWidth: size.width,
        constrainedHeight: .infinity
      ).height
    }
}

func widthsOfHorizontallyNonResizableBlocksIn(_ blocks: [Block]) -> [CGFloat] {
  blocks.filter { !$0.isHorizontallyResizable }.map(\.widthOfHorizontallyNonResizableBlock)
}

extension Block {
  fileprivate var horizontalMeasure: ResizableBlockMeasure.Measure {
    guard isHorizontallyResizable else { return .nonResizable }
    // The margins are reserved separately and the distribution operates on the margin-excluded
    // space, so the min/max bounds it clamps must exclude the margins too. Otherwise the margins
    // are counted twice and the block is frozen at (content + margins).
    let reservedSpace = (self as? PaddingProvidingBlock)?.margins(direction: .horizontal) ?? 0.0
    return .resizable(
      weightOfHorizontallyResizableBlock,
      minSize: minWidth - reservedSpace,
      maxSize: maxWidth - reservedSpace,
      reservedSpace: reservedSpace
    )
  }

  fileprivate var verticalMeasure: ResizableBlockMeasure.Measure {
    guard isVerticallyResizable else { return .nonResizable }
    let reservedSpace = (self as? PaddingProvidingBlock)?.margins(direction: .vertical) ?? 0.0
    return .resizable(
      weightOfVerticallyResizableBlock,
      minSize: minHeight - reservedSpace,
      maxSize: maxHeight - reservedSpace,
      reservedSpace: reservedSpace
    )
  }
}

extension Block {
  fileprivate typealias Direction = ContainerBlock.LayoutDirection
  fileprivate func isResizable(in direction: Direction) -> Bool {
    direction == .horizontal ? isHorizontallyResizable : isVerticallyResizable
  }

  fileprivate func isConstrained(in direction: Direction) -> Bool {
    direction == .horizontal ? isHorizontallyConstrained : isVerticallyConstrained
  }

  fileprivate func weightOfResizableBlock(in direction: Direction) -> CGFloat {
    direction == .horizontal ?
      weightOfHorizontallyResizableBlock.rawValue :
      weightOfVerticallyResizableBlock.rawValue
  }

  fileprivate func sizeOfNonResizableBlock(
    in direction: Direction,
    layoutSize: CGSize
  ) -> CGFloat {
    direction == .horizontal ?
      widthOfHorizontallyNonResizableBlock :
      sizeFor(
        widthOfHorizontallyResizableBlock: layoutSize.width,
        heightOfVerticallyResizableBlock: layoutSize.height,
        constrainedWidth: layoutSize.width,
        constrainedHeight: .infinity
      ).height
  }

  fileprivate func minSize(in direction: Direction) -> CGFloat {
    direction == .horizontal ?
      minWidth :
      minHeight
  }

  fileprivate func maxSize(in direction: Direction) -> CGFloat {
    direction == .horizontal ?
      maxWidth :
      maxHeight
  }

  fileprivate func unconstrainedSizeOfNonResizableBlock(
    in direction: Direction,
    layoutSize: CGSize
  ) -> CGFloat {
    direction == .horizontal ?
      unconstrainedIntrinsicContentWidth :
      sizeOfNonResizableBlock(in: direction, layoutSize: layoutSize)
  }
}

extension [CGRect] {
  fileprivate mutating func addBaselineOffset(
    children: [ContainerBlock.Child],
    ascent: CGFloat?
  ) {
    guard let ascent, ascent > 0 else {
      return
    }
    var framesWithOffset = [CGRect]()
    for (child, frame) in zip(children, self) {
      let baselineOffset = child.baselineOffset(ascent: ascent, width: frame.size.width)
      let y = frame.origin.y + baselineOffset
      framesWithOffset.append(CGRect(origin: CGPoint(x: frame.origin.x, y: y), size: frame.size))
    }
    self = framesWithOffset
  }
}

extension ContainerBlock.Child {
  fileprivate func contentAscent(forWidth width: CGFloat) -> CGFloat? {
    guard crossAlignment == .baseline else {
      return nil
    }
    return content.ascent(forWidth: width)
  }

  fileprivate func baselineOffset(ascent: CGFloat?, width: CGFloat) -> CGFloat {
    guard let ascent, ascent > 0,
          let childAscent = contentAscent(forWidth: width) else {
      return 0
    }
    return ascent - childAscent
  }
}
