import Foundation
import VGSL

final class ImageWithPreviewHolder: ImageHolder {
  let mainHolder: ImageHolder
  let previewURL: URL

  private let previewHolder: ImageHolder

  var image: Image? { mainHolder.image ?? previewHolder.image?.firstFrame }
  var placeholder: ImagePlaceholder? { mainHolder.placeholder }
  var displaySize: CGSize? { mainHolder.displaySize ?? previewHolder.displaySize }

  var debugDescription: String {
    "ImageWithPreviewHolder(main: \(mainHolder), preview: \(previewHolder))"
  }

  init(mainHolder: ImageHolder, previewURL: URL, previewHolder: ImageHolder) {
    self.mainHolder = mainHolder
    self.previewURL = previewURL
    self.previewHolder = previewHolder
  }

  func requestImageWithCompletion(_ completion: @escaping @MainActor (Image?) -> Void)
    -> Cancellable? {
    requestImageWithSource { completion($0?.0) }
  }

  func requestImageWithSource(_ completion: @escaping CompletionHandlerWithSource)
    -> Cancellable? {
    var mainLoaded = false
    var previewCancellable: Cancellable?

    let mainCancellable = mainHolder.requestImageWithSource { result in
      guard let result else { return }
      mainLoaded = true
      previewCancellable?.cancel()
      completion(result)
    }

    if !mainLoaded {
      previewCancellable = previewHolder.requestImageWithCompletion { image in
        if !mainLoaded, let image {
          completion((image.firstFrame, .cache))
        }
      }
    }

    return CompositeCancellable([previewCancellable, mainCancellable])
  }

  func reused(with placeholder: ImagePlaceholder?, remoteImageURL: URL?) -> ImageHolder? {
    mainHolder.reused(with: placeholder, remoteImageURL: remoteImageURL) != nil ? self : nil
  }

  func equals(_ other: ImageHolder) -> Bool {
    guard let other = other as? ImageWithPreviewHolder else { return false }
    return previewURL == other.previewURL
      && mainHolder.equals(other.mainHolder)
      && previewHolder.equals(other.previewHolder)
  }
}

#if os(iOS)
extension Image {
  fileprivate var firstFrame: Image {
    images?.first ?? self
  }
}
#else
extension Image {
  fileprivate var firstFrame: Image { self }
}
#endif

private final class CompositeCancellable: Cancellable {
  private let cancellables: [Cancellable]

  init(_ cancellables: [Cancellable?]) {
    self.cancellables = cancellables.compactMap { $0 }
  }

  func cancel() {
    cancellables.forEach { $0.cancel() }
  }
}
