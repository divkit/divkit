import CoreGraphics
import Foundation
import LayoutKit
import VGSL

extension Gradient.Linear {
  init?(points: [Gradient.Point], angle: Int) {
    guard points.count >= 2 else { return nil }
    let sortedPoints = points
      .stableSort(isLessOrEqual: { $0.location <= $1.location })
      .premultipliedSubdivided()

    guard let start = sortedPoints.first, let end = sortedPoints.last
    else { return nil }

    self.init(
      startColor: start.color,
      intermediatePoints: sortedPoints,
      endColor: end.color,
      direction: .angle(Double(angle))
    )
  }

  init?(colors: [Color], angle: Int) {
    guard colors.count >= 2 else {
      return nil
    }
    let step = 1 / CGFloat(colors.count - 1)
    let points = colors.enumerated().map {
      (color: $0.element, location: CGFloat($0.offset) * step)
    }
    self.init(points: points, angle: angle)
  }
}

extension Gradient.Radial {
  init?(
    points: [Gradient.Point],
    end: Gradient.Radial.Radius,
    centerX: Gradient.Radial.CenterPoint,
    centerY: Gradient.Radial.CenterPoint
  ) {
    guard points.count >= 2 else { return nil }
    let sortedPoints = points
      .stableSort(isLessOrEqual: { $0.location <= $1.location })
      .premultipliedSubdivided()

    guard let first = sortedPoints.first, let last = sortedPoints.last
    else { return nil }

    self.init(
      centerX: centerX,
      centerY: centerY,
      end: end,
      centerColor: first.color,
      intermediatePoints: sortedPoints,
      outerColor: last.color
    )
  }

  init?(
    colors: [Color],
    end: Gradient.Radial.Radius,
    centerX: Gradient.Radial.CenterPoint,
    centerY: Gradient.Radial.CenterPoint
  ) {
    guard colors.count >= 2 else {
      return nil
    }
    let step = 1 / CGFloat(colors.count - 1)
    let points = colors.enumerated().map {
      (color: $0.element, location: CGFloat($0.offset) * step)
    }
    self.init(points: points, end: end, centerX: centerX, centerY: centerY)
  }
}

extension DivLinearGradient {
  func makeBlockLinearGradient(
    _ context: DivBlockModelingContext
  ) -> Gradient.Linear? {
    let expressionResolver = context.expressionResolver

    if let colorMap {
      let points: [Gradient.Point] = colorMap.compactMap { positionedColor -> Gradient.Point? in
        if let color = positionedColor.resolveColor(expressionResolver),
           let position = positionedColor.resolvePosition(expressionResolver) {
          return (color: color, location: CGFloat(position))
        }
        return nil
      }

      return Gradient.Linear(
        points: points,
        angle: resolveAngle(expressionResolver)
      )
    } else if let colors = resolveColors(expressionResolver) {
      return Gradient.Linear(
        colors: colors,
        angle: resolveAngle(expressionResolver)
      )
    } else {
      context.addError(
        message: "No colors specified in the linear gradient in the `colors` or `color_map` fields"
      )
      return nil
    }
  }
}

extension DivRadialGradient {
  func makeBlockRadialGradient(
    _ context: DivBlockModelingContext
  ) -> Gradient.Radial? {
    let expressionResolver = context.expressionResolver

    if let colorMap {
      let points: [Gradient.Point] = colorMap.compactMap { positionedColor -> Gradient.Point? in
        if let color = positionedColor.resolveColor(expressionResolver),
           let position = positionedColor.resolvePosition(expressionResolver) {
          return (color: color, location: CGFloat(position))
        }
        return nil
      }

      return Gradient.Radial(
        points: points,
        end: resolveRadius(expressionResolver),
        centerX: centerX.resolve(expressionResolver),
        centerY: centerY.resolve(expressionResolver)
      )
    } else if let colors = resolveColors(expressionResolver) {
      return Gradient.Radial(
        colors: colors,
        end: resolveRadius(expressionResolver),
        centerX: centerX.resolve(expressionResolver),
        centerY: centerY.resolve(expressionResolver)
      )
    } else {
      context.addError(
        message: "No colors specified in the radial gradient in the `colors` or `color_map` fields"
      )
      return nil
    }
  }

  private func resolveRadius(_ resolver: ExpressionResolver) -> Gradient.Radial.Radius {
    switch radius {
    case let .divFixedSize(size):
      .absolute(size.resolveUnit(resolver).gradientLength(
        size.resolveValue(resolver) ?? 0,
        resolver: resolver
      ))
    case let .divRadialGradientRelativeRadius(radius):
      switch radius.resolveValue(resolver) ?? .farthestCorner {
      case .farthestCorner:
        .relativeToBorders(.farthestCorner)
      case .farthestSide:
        .relativeToBorders(.farthestSide)
      case .nearestCorner:
        .relativeToBorders(.nearestCorner)
      case .nearestSide:
        .relativeToBorders(.nearestSide)
      }
    }
  }
}

extension DivRadialGradientCenter {
  fileprivate func resolve(_ resolver: ExpressionResolver) -> Gradient.Radial.CenterPoint {
    switch self {
    case let .divRadialGradientRelativeCenter(center):
      .relative(center.resolveValue(resolver) ?? 0)
    case let .divRadialGradientFixedCenter(center):
      .absolute(center.resolveUnit(resolver).gradientLength(
        center.resolveValue(resolver) ?? 0,
        resolver: resolver
      ))
    }
  }
}

extension DivSizeUnit {
  fileprivate func gradientLength(_ value: Int, resolver: ExpressionResolver) -> Int {
    let scaled = resolver.scaledValue(value, unit: self)
    guard scaled != CGFloat(value) else { return value }
    // VGSL stores absolute radial gradient coordinates as whole points.
    return Int(exactly: scaled.rounded()) ?? (scaled < 0 ? .min : .max)
  }
}
