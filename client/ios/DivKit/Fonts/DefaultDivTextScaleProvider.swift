#if os(iOS)
import UIKit
import VGSL

extension DivTextScaleProvider where Self == DefaultDivTextScaleProvider {
  /// Scales sizes using the application's preferred text size category, capped at XXXL.
  @available(
    iOSApplicationExtension,
    unavailable,
    message: "Use fixed(_:changes:) instead."
  )
  @MainActor
  public static var system: Self {
    let center = NotificationCenter.default
    let changes = center.makeSignal(
      forName: UIContentSizeCategory.didChangeNotification,
      queue: .main
    ) { notification in
      notification.userInfo?[UIContentSizeCategory.newValueUserInfoKey] as? UIContentSizeCategory
    }
    // UIKit may not have a preferred category until the first window appears.
    let activations = center.makeSignal(
      forName: UIApplication.didBecomeActiveNotification,
      queue: .main
    )
    .map { UIApplication.shared.preferredContentSizeCategory }
    return Self(
      category: UIApplication.shared.preferredContentSizeCategory,
      changes: .merge(changes, activations)
    )
  }

  /// Uses the host's category, including in app extensions. Send category changes on the main
  /// thread.
  @MainActor
  public static func fixed(
    _ category: UIContentSizeCategory,
    changes: Signal<UIContentSizeCategory> = .empty
  ) -> Self {
    Self(category: category, changes: changes)
  }
}

/// The built-in text scale provider for system and host-supplied categories.
/// For a given category, the scaled size never decreases as the input size grows.
public final class DefaultDivTextScaleProvider: DivTextScaleProvider {
  private let curve: AllocatedUnfairLock<SystemTextScale>
  @MainActor private let changesPipe = SignalPipe<Void>()
  @MainActor private var subscription: Disposable?

  @MainActor
  init(category: UIContentSizeCategory, changes: Signal<UIContentSizeCategory>) {
    let category = category.effectiveTextScaleCategory
    curve = AllocatedUnfairLock(initialState: SystemTextScale(category: category))
    let observation = changes.addObserver { [weak self] category in
      self?.update(category)
    }
    subscription = Disposable { onMainThreadAsync { observation.dispose() } }
  }

  public func scaledValue(for size: CGFloat) -> CGFloat {
    curve.withLock { $0.scaledMagnitude(size) }
  }

  @MainActor
  public func addObserver(_ onChange: @escaping @MainActor @Sendable () -> Void) -> Disposable {
    let observation = changesPipe.signal.addObserver { onChange() }
    return Disposable { onMainThread { observation.dispose() } }
  }

  @MainActor
  private func update(_ category: UIContentSizeCategory) {
    let category = category.effectiveTextScaleCategory
    guard curve.withLock({ $0.category }) != category else { return }
    let newCurve = SystemTextScale(category: category)
    curve.withLock { $0 = newCurve }
    changesPipe.send()
  }
}

extension UIContentSizeCategory {
  @MainActor
  fileprivate var effectiveTextScaleCategory: UIContentSizeCategory {
    let category = UITraitCollection(preferredContentSizeCategory: self)
      .preferredContentSizeCategory
    guard category != .unspecified else { return .large }
    return category > .extraExtraExtraLarge ? .extraExtraExtraLarge : category
  }
}
#endif
