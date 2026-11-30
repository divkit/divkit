import Foundation
import LayoutKit
import VGSL

protocol DivImageProtocol: DivBase, DivImageContentMode {
  var aspect: DivAspect? { get }

  func resolvePreview(_ expressionResolver: ExpressionResolver) -> String?
  func resolvePlaceholderColor(_ expressionResolver: ExpressionResolver) -> Color
}

extension DivImageProtocol {
  func resolveHeight(_ context: DivBlockModelingContext) -> ImageBlockHeight {
    if let aspect {
      return .ratio(aspect.resolveRatio(context.expressionResolver) ?? 0)
    }
    return .trait(resolveContentHeightTrait(context))
  }

  func makeImageHolder(
    url: URL?,
    previewURL: URL? = nil,
    highPriority: Bool = false,
    context: DivBlockModelingContext
  ) -> ImageHolder {
    let expressionResolver = context.expressionResolver
    let preview = resolvePreview(expressionResolver)
    let previewImageURL = preview.flatMap(makePreviewImageURL)
    let placeholder: ImagePlaceholder = if let preview, previewImageURL == nil {
      .imageData(ImageData(base64: preview, highPriority: highPriority))
    } else {
      .color(resolvePlaceholderColor(expressionResolver))
    }

    let imageHolder = context.imageHolderFactory.make(url, placeholder)
    let reusedHolder = imageHolder as? ImageWithPreviewHolder
    let mainHolder = reusedHolder?.mainHolder ?? imageHolder
    guard let previewURL = preview == nil ? previewURL : previewImageURL else {
      return mainHolder
    }
    if let reusedHolder, reusedHolder.previewURL == previewURL {
      return reusedHolder
    }
    return ImageWithPreviewHolder(
      mainHolder: mainHolder,
      previewURL: previewURL,
      previewHolder: context.imageHolderFactory.make(previewURL)
    )
  }

  private var typeName: String {
    guard let typeName = String(describing: self).split(separator: ".").last else {
      return "DivImage"
    }
    return String(typeName)
  }
}

func makePreviewImageURL(_ preview: String) -> URL? {
  guard let url = URL(string: preview),
        let scheme = url.scheme,
        scheme.caseInsensitiveCompare("data") != .orderedSame else {
    return nil
  }
  return url
}
