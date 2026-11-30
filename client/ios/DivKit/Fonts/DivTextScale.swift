import CoreGraphics

struct DivTextScale: Sendable {
  static let disabled = Self(provider: nil)

  let provider: DivTextScaleProvider?

  func factor(for baseFontSize: CGFloat) -> CGFloat {
    guard baseFontSize != 0, let provider else { return 1 }
    let size = abs(baseFontSize)
    return provider.scaledValue(for: size) / size
  }

  func scaledValue(_ value: CGFloat, relativeTo baseSize: CGFloat? = nil) -> CGFloat {
    guard value != 0, let provider else { return value }
    if let baseSize {
      return value * factor(for: baseSize)
    }
    let magnitude = provider.scaledValue(for: abs(value))
    return value < 0 ? -magnitude : magnitude
  }
}
