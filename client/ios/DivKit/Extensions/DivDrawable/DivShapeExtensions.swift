import CoreGraphics
import LayoutKit
import VGSL

extension DivShapeDrawable {
  func makeBlock(
    context: DivBlockModelingContext,
    widthTrait: DivDrawableWidthTrait,
    corners: CGRect.Corners
  ) -> Block {
    let expressionResolver = context.expressionResolver
    let separatorBlock: Block
    let height: CGFloat
    let cornerRadius: CGFloat
    let backgroundColor: Color?
    let shapeStroke: DivStroke?

    switch shape {
    case let .divRoundedRectangleShape(roundedRectangle):
      switch widthTrait {
      case .fixed:
        separatorBlock = SeparatorBlock(size: resolveWidth(context))
      case .resizable:
        separatorBlock = SeparatorBlock()
      }
      height = roundedRectangle.itemHeight.resolveScaledValue(expressionResolver)
      cornerRadius = roundedRectangle.cornerRadius.resolveScaledValue(expressionResolver)
      backgroundColor = roundedRectangle.resolveBackgroundColor(expressionResolver)
      shapeStroke = roundedRectangle.stroke

    case let .divCircleShape(circle):
      cornerRadius = circle.radius.resolveScaledValue(expressionResolver)
      let sideSize = cornerRadius * 2
      separatorBlock = SeparatorBlock(size: sideSize)
      height = sideSize
      backgroundColor = circle.resolveBackgroundColor(expressionResolver)
      shapeStroke = circle.stroke
    }

    let border: BlockBorder? = if let stroke = shapeStroke ?? stroke {
      BlockBorder(
        color: stroke.resolveColor(expressionResolver) ?? .black,
        width: stroke.resolveScaledWidth(expressionResolver)
      )
    } else {
      nil
    }

    return separatorBlock
      .addingVerticalGaps(height / 2 - 0.5)
      .addingDecorations(
        boundary: .clipCorner(radius: cornerRadius, corners: corners),
        border: border,
        backgroundColor: backgroundColor ?? resolveColor(expressionResolver)
      )
  }

  func resolveWidth(_ context: DivBlockModelingContext) -> CGFloat {
    switch shape {
    case let .divRoundedRectangleShape(rectangle):
      rectangle.itemWidth.resolveScaledValue(context.expressionResolver)
    case let .divCircleShape(circle):
      circle.radius.resolveScaledValue(context.expressionResolver) * 2
    }
  }

  func resolveHeight(_ context: DivBlockModelingContext) -> CGFloat {
    switch shape {
    case let .divRoundedRectangleShape(rectangle):
      let strokeWidth = stroke?.resolveScaledWidth(context.expressionResolver) ?? 0
      return rectangle.itemHeight.resolveScaledValue(context.expressionResolver) + strokeWidth
    case .divCircleShape:
      return resolveWidth(context)
    }
  }
}
