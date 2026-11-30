import CoreGraphics
import LayoutKit

extension DivPivot {
  func resolveAnchorValue(_ expressionResolver: ExpressionResolver) -> AnchorValue {
    switch self {
    case let .divPivotPercentage(value):
      .relative(value: value.resolveValue(expressionResolver) ?? 50)
    case let .divPivotFixed(value):
      .absolute(value: expressionResolver.scaledValue(
        value.resolveValue(expressionResolver) ?? 0,
        unit: value.resolveUnit(expressionResolver)
      ))
    }
  }
}
