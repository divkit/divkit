import CoreGraphics
import LayoutKit
import VGSL

extension ExpressionResolver {
  func scaledValue(_ value: Int, unit: DivSizeUnit) -> CGFloat {
    scaledValue(Double(value), unit: unit)
  }

  func scaledValue(_ value: Double, unit: DivSizeUnit) -> CGFloat {
    unit.makeScaledValue(value, textScale: textScale)
  }

  func scaledTextMetric(_ value: Double, unit: DivSizeUnit, font: FontParams) -> CGFloat {
    let baseSize = font.unit.makeScaledValue(Double(font.size), textScale: .disabled)
    return unit.makeScaledValue(value, textScale: textScale, relativeTo: baseSize)
  }

  func textScaleFactor(for fontSize: CGFloat, unit: DivSizeUnit) -> CGFloat {
    unit == .sp ? textScale.factor(for: fontSize) : 1
  }
}

extension DivSizeUnit {
  fileprivate func makeScaledValue(
    _ value: Double,
    textScale: DivTextScale,
    relativeTo baseSize: CGFloat? = nil
  ) -> CGFloat {
    let size = CGFloat(value)
    return switch self {
    case .dp:
      size
    case .px:
      size / PlatformDescription.screenScale()
    case .sp:
      textScale.scaledValue(size, relativeTo: baseSize)
    }
  }
}
