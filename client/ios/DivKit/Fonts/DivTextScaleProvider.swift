import CoreGraphics
import VGSL

/// Supplies text scales for modeling DivKit cards.
public protocol DivTextScaleProvider: AnyObject, Sendable {
  /// Returns the scaled size in points for a positive font or layout size in `sp`.
  /// DivKit can call this method from any thread. It handles zero and signs.
  func scaledValue(for size: CGFloat) -> CGFloat

  /// Notifies the observer after a new scale is available.
  /// The subscription can be disposed on any thread.
  @MainActor
  func addObserver(_ onChange: @escaping @MainActor @Sendable () -> Void) -> Disposable
}
