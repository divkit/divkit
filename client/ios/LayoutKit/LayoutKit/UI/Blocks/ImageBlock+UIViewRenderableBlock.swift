#if os(iOS)
import Foundation
import UIKit
import VGSL

extension ImageBlock {
  public static func makeBlockView() -> BlockView { RemoteImageViewContainer() }

  public func configureBlockView(
    _ view: BlockView,
    observer: ElementStateObserver?,
    overscrollDelegate _: ScrollDelegate?,
    renderingDelegate _: RenderingDelegate?
  ) {
    let remoteImageViewContainer = view as! RemoteImageViewContainer
    var contentView = remoteImageViewContainer.contentView
    let targetType = suitableTypeOfImageView()
    if !contentView.isKind(of: targetType) {
      contentView = targetType.init()
    }
    contentView.appearanceAnimation = appearanceAnimation?.cast()
    contentView.imageContentMode = contentMode
    contentView.imageRedrawingStyle = ImageRedrawingStyle(
      tintColor: tintColor,
      tintMode: tintMode,
      effects: effects
    )
    contentView.filter = filter
    contentView.isUserInteractionEnabled = false
    remoteImageViewContainer.contentView = contentView
    let updateSize: (ImageHolder) -> Void = { [weak self, weak observer] holder in
      self?.updateStateIfNeeded(observer: observer, using: holder)
    }
    remoteImageViewContainer.bind(imageHolder, updateSize: updateSize)
    remoteImageViewContainer.isUserInteractionEnabled = false
    remoteImageViewContainer.applyAccessibilityFromScratch(accessibilityElement)
  }

  public func canConfigureBlockView(_ view: BlockView) -> Bool {
    view is RemoteImageViewContainer
  }

  private func suitableTypeOfImageView() -> any RemoteImageViewContentProtocol.Type {
    let blurEffectUsingMetal = blurUsingMetal ?? true
    let tintEffectUsingMetal = tintUsingMetal ?? true
    let (hasBlur, hasTint) = usedEffects()
    let useMetal = (blurEffectUsingMetal && hasBlur || tintEffectUsingMetal && hasTint)
    return useMetal ? MetalImageView.self : RemoteImageView.self
  }

  private func usedEffects() -> (blur: Bool, tint: Bool) {
    var hasBlur = false
    var hasTint = tintMode != .sourceIn && tintColor != nil
    for effect in effects {
      switch effect {
      case .blur:
        hasBlur = true
      case .tint:
        hasTint = true
      }
    }
    return (blur: hasBlur, tint: hasTint)
  }
}

// Equal holders may share a request across several block configurations.
@MainActor
private final class ImageSizeBinding {
  let holder: ImageHolder
  var updateSize: (ImageHolder) -> Void

  init(holder: ImageHolder, updateSize: @escaping (ImageHolder) -> Void) {
    self.holder = holder
    self.updateSize = updateSize
  }
}

private extension RemoteImageViewContainer {
  private static var sizeBindingKey: UInt8 = 0

  var sizeBinding: ImageSizeBinding? {
    get { objc_getAssociatedObject(self, &Self.sizeBindingKey) as? ImageSizeBinding }
    set {
      objc_setAssociatedObject(
        self, &Self.sizeBindingKey, newValue, .OBJC_ASSOCIATION_RETAIN_NONATOMIC
      )
    }
  }

  func bind(_ holder: ImageHolder, updateSize: @escaping (ImageHolder) -> Void) {
    if let binding = sizeBinding, imageHolder === binding.holder, compare(binding.holder, holder) {
      binding.updateSize = updateSize
      updateSize(binding.holder)
      return
    }

    let binding = ImageSizeBinding(holder: holder, updateSize: updateSize)
    sizeBinding = binding
    updateSize(holder)
    guard sizeBinding === binding else { return }
    setImageHolder(holder) { [weak self, weak binding] in
      guard let self, let binding, sizeBinding === binding, imageHolder === binding.holder else {
        return
      }
      binding.updateSize(binding.holder)
    }
  }
}

extension RemoteImageViewContainer: @retroactive VisibleBoundsTracking {}

extension RemoteImageViewContainer: BlockViewProtocol {
  public var effectiveBackgroundColor: UIColor? { nil }
}

extension RemoteImageViewContainer: VGSLUI.VisibleBoundsTrackingLeaf {}

extension TransitioningAnimation {
  fileprivate func cast() -> ImageViewAnimation {
    ImageViewAnimation(
      duration: duration,
      delay: delay,
      startAlpha: start,
      endAlpha: end,
      options: [
        timingFunction.cast(),
        .allowUserInteraction,
        .transitionCrossDissolve,
      ]
    )
  }
}
#endif
