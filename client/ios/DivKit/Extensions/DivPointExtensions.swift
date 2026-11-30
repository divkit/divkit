import Foundation

extension DivPoint {
  func resolve(_ resolver: ExpressionResolver) -> CGPoint {
    CGPoint(
      x: x.resolveScaledValue(resolver) ?? 0,
      y: y.resolveScaledValue(resolver) ?? 0
    )
  }
}
