import CoreGraphics
import LayoutKit
import VGSL

extension DivEdgeInsets? {
  func resolve(_ context: DivBlockModelingContext) -> EdgeInsets {
    self?.resolve(context) ?? EdgeInsets.zero
  }
}

extension DivEdgeInsets {
  func resolve(_ context: DivBlockModelingContext) -> EdgeInsets {
    let expressionResolver = context.expressionResolver
    let unit = resolveUnit(expressionResolver)
    func scaled(_ value: Int) -> CGFloat {
      expressionResolver.scaledValue(value, unit: unit)
    }

    let top = scaled(resolveTop(expressionResolver))
    let bottom = scaled(resolveBottom(expressionResolver))
    var left = scaled(resolveLeft(expressionResolver))
    var right = scaled(resolveRight(expressionResolver))
    let start = resolveStart(expressionResolver).map(scaled)
    let end = resolveEnd(expressionResolver).map(scaled)

    if start != nil || end != nil {
      switch context.layoutDirection {
      case .rightToLeft:
        right = start ?? 0
        left = end ?? 0
      case .leftToRight:
        left = start ?? 0
        right = end ?? 0
      @unknown default:
        assertionFailure("uiLayoutDirection (UIUserInterfaceLayoutDirection) value is incorrect")
      }
    }

    return EdgeInsets(top: top, left: left, bottom: bottom, right: right)
  }
}
