@_spi(Internal) @testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import Testing
import UIKit
import VGSL

@Suite
@MainActor
struct ImageWithPreviewHolderTests {
  private let mainHolder = ControlledImageHolder()
  private let previewHolder = ControlledImageHolder()
  private let mainImage = UIImage()
  private let previewImage = UIImage()
  private let recorder = DeliveryRecorder()

  @Test
  func previewIsDeliveredAsCachedUntilMainImageLoads() {
    _ = makeHolder().requestImageWithSource(recorder.record)

    previewHolder.finish(with: previewImage, source: .network)
    mainHolder.finish(with: mainImage, source: .network)

    #expect(recorder.images == [ObjectIdentifier(previewImage), ObjectIdentifier(mainImage)])
    #expect(recorder.sources == [.cache, .network])
  }

  @Test
  func previewLoadedAfterMainImageIsDropped() {
    _ = makeHolder().requestImageWithSource(recorder.record)

    mainHolder.finish(with: mainImage, source: .cache)
    previewHolder.finish(with: previewImage, source: .network)

    #expect(previewHolder.isCancelled)
    #expect(recorder.images == [ObjectIdentifier(mainImage)])
  }

  @Test
  func failedMainImageKeepsPreview() {
    _ = makeHolder().requestImageWithSource(recorder.record)

    previewHolder.finish(with: previewImage, source: .network)
    mainHolder.fail()

    #expect(recorder.images == [ObjectIdentifier(previewImage)])
    #expect(recorder.failureCount == 0)
  }

  @Test
  func cancellingRequestCancelsMainAndPreview() {
    makeHolder().requestImageWithSource(recorder.record)?.cancel()

    #expect(mainHolder.isCancelled)
    #expect(previewHolder.isCancelled)
  }

  @Test
  func mainImageInMemorySkipsPreviewRequest() {
    mainHolder.imageInMemory = mainImage

    _ = makeHolder().requestImageWithSource(recorder.record)

    #expect(previewHolder.requestCount == 0)
    #expect(recorder.images == [ObjectIdentifier(mainImage)])
  }

  @Test
  func displaySizeIsTakenFromShownImage() {
    let holder = makeHolder()

    previewHolder.displaySize = CGSize(width: 30, height: 30)
    #expect(holder.displaySize == CGSize(width: 30, height: 30))

    mainHolder.displaySize = CGSize(width: 300, height: 200)
    #expect(holder.displaySize == CGSize(width: 300, height: 200))
  }

  private func makeHolder() -> ImageWithPreviewHolder {
    ImageWithPreviewHolder(
      mainHolder: mainHolder,
      previewURL: url("https://preview.url"),
      previewHolder: previewHolder
    )
  }
}

@Suite
@MainActor
struct DivImagePreviewModelingTests {
  private let factory = DefaultImageHolderFactory(
    requestPerformer: URLRequestPerformer(urlTransform: nil)
  )

  @Test(arguments: [base64Preview, "data:image/png;base64,\(base64Preview)"])
  func dataPreviewIsMainImagePlaceholder(preview: String) throws {
    let holder = try makeImageHolder(preview: preview, factory: factory)

    let expectedHolder = factory.make(
      url("https://image.url"),
      .imageData(ImageData(base64: preview))
    )
    #expect(compare(holder, expectedHolder))
  }

  @Test(arguments: [false, true])
  func urlPreviewIsLoadedByImageHolderFactory(highPriorityPreviewShow: Bool) throws {
    let holder = try makeImageHolder(
      preview: "https://preview.url",
      highPriorityPreviewShow: highPriorityPreviewShow,
      factory: factory
    )

    let expectedHolder = ImageWithPreviewHolder(
      mainHolder: factory.make(url("https://image.url"), .color(color("#FF00FF"))),
      previewURL: url("https://preview.url"),
      previewHolder: factory.make(url("https://preview.url"))
    )
    #expect(compare(holder, expectedHolder))
  }

  @Test
  func rebuildWithSamePreviewReusesHolder() throws {
    let holder = try makeImageHolder(preview: "https://preview.url", factory: factory)

    let rebuiltHolder = try makeImageHolder(
      preview: "https://preview.url",
      factory: factory.withCache([holder])
    )

    #expect(rebuiltHolder === holder)
  }

  @Test
  func rebuildWithChangedPreviewReplacesOnlyPreview() throws {
    let holder = try #require(
      makeImageHolder(preview: "https://preview.url", factory: factory) as? ImageWithPreviewHolder
    )

    let rebuiltHolder = try #require(
      makeImageHolder(
        preview: "https://other-preview.url",
        factory: factory.withCache([holder])
      ) as? ImageWithPreviewHolder
    )

    #expect(rebuiltHolder.previewURL == url("https://other-preview.url"))
    #expect(rebuiltHolder.mainHolder === holder.mainHolder)
  }

  @Test
  func rebuildWithoutPreviewDropsPreview() throws {
    let holder = try #require(
      makeImageHolder(preview: "https://preview.url", factory: factory) as? ImageWithPreviewHolder
    )

    let rebuiltHolder = try makeImageHolder(preview: nil, factory: factory.withCache([holder]))

    #expect(rebuiltHolder === holder.mainHolder)
  }
}

@Suite
@MainActor
struct DivGifImagePreviewModelingTests {
  private let factory = DefaultImageHolderFactory(
    requestPerformer: URLRequestPerformer(urlTransform: nil)
  )

  @Test
  func urlPreviewTakesPrecedenceOverPreviewUrl() throws {
    let holder = try makeGifImageHolder(
      preview: "https://preview.url",
      previewUrl: "https://preview-url.url",
      factory: factory
    )

    let expectedHolder = ImageWithPreviewHolder(
      mainHolder: factory.make(url("https://gif.url"), .color(color("#FF00FF"))),
      previewURL: url("https://preview.url"),
      previewHolder: factory.make(url("https://preview.url"))
    )
    #expect(compare(holder, expectedHolder))
  }

  @Test
  func dataPreviewTakesPrecedenceOverPreviewUrl() throws {
    let holder = try makeGifImageHolder(
      preview: base64Preview,
      previewUrl: "https://preview-url.url",
      factory: factory
    )

    let expectedHolder = factory.make(
      url("https://gif.url"),
      .imageData(ImageData(base64: base64Preview))
    )
    #expect(compare(holder, expectedHolder))
  }
}

@Suite
@MainActor
struct DivVideoPreviewModelingTests {
  private let factory = DefaultImageHolderFactory(
    requestPerformer: URLRequestPerformer(urlTransform: nil)
  )

  @Test(arguments: [base64Preview, "data:image/png;base64,\(base64Preview)"])
  func dataPreviewIsDecodedFromImageData(preview: String) throws {
    let holder = try makeVideoPreview(preview: preview, factory: factory)

    #expect(compare(holder, factory.make(nil, .imageData(ImageData(base64: preview)))))
  }

  @Test
  func urlPreviewIsLoadedByImageHolderFactory() throws {
    let holder = try makeVideoPreview(preview: "https://preview.url", factory: factory)

    #expect(compare(holder, factory.make(url("https://preview.url"))))
  }
}

@MainActor
private final class ControlledImageHolder: ImageHolder {
  private(set) var image: Image?
  private(set) var requestCount = 0
  var displaySize: CGSize?
  var imageInMemory: Image?

  private var completion: CompletionHandlerWithSource?
  private let cancellable = TestCancellable()

  var placeholder: ImagePlaceholder? { nil }
  var isCancelled: Bool { cancellable.isCancelled }

  nonisolated var debugDescription: String { "ControlledImageHolder" }

  func requestImageWithCompletion(_ completion: @escaping @MainActor (Image?) -> Void)
    -> Cancellable? {
    requestImageWithSource { completion($0?.0) }
  }

  func requestImageWithSource(_ completion: @escaping CompletionHandlerWithSource)
    -> Cancellable? {
    requestCount += 1
    self.completion = completion
    if let imageInMemory {
      finish(with: imageInMemory, source: .cache)
    }
    return cancellable
  }

  func finish(with image: Image, source: URLRequestResult.Source) {
    self.image = image
    completion?((image, source))
  }

  func fail() {
    completion?(nil)
  }

  func reused(with _: ImagePlaceholder?, remoteImageURL _: URL?) -> ImageHolder? {
    nil
  }

  func equals(_ other: ImageHolder) -> Bool {
    other === self
  }
}

private final class TestCancellable: Cancellable, @unchecked Sendable {
  private(set) var isCancelled = false

  func cancel() {
    isCancelled = true
  }
}

@MainActor
private final class DeliveryRecorder {
  private(set) var images: [ObjectIdentifier] = []
  private(set) var sources: [URLRequestResult.Source] = []
  private(set) var failureCount = 0

  func record(_ result: (Image, URLRequestResult.Source)?) {
    guard let result else {
      failureCount += 1
      return
    }
    images.append(ObjectIdentifier(result.0))
    sources.append(result.1)
  }
}

@MainActor
private func makeImageHolder(
  preview: String?,
  highPriorityPreviewShow: Bool = false,
  factory: DivImageHolderFactory
) throws -> ImageHolder {
  var json: [String: Any] = [
    "image_url": "https://image.url",
    "placeholder_color": "#FF00FF",
    "high_priority_preview_show": highPriorityPreviewShow,
    "width": ["type": "fixed", "value": 100],
    "height": ["type": "fixed", "value": 100],
  ]
  json["preview"] = preview
  let image = try #require(
    DivTemplates(dictionary: [:]).parseValue(type: DivImage.self, from: json).value
  )
  return try firstImageHolder(of: .divImage(image), factory: factory)
}

@MainActor
private func makeGifImageHolder(
  preview: String,
  previewUrl: String,
  factory: DivImageHolderFactory
) throws -> ImageHolder {
  let json: [String: Any] = [
    "gif_url": "https://gif.url",
    "placeholder_color": "#FF00FF",
    "preview": preview,
    "preview_url": previewUrl,
    "width": ["type": "fixed", "value": 100],
    "height": ["type": "fixed", "value": 100],
  ]
  let gifImage = try #require(
    DivTemplates(dictionary: [:]).parseValue(type: DivGifImage.self, from: json).value
  )
  return try firstImageHolder(of: .divGifImage(gifImage), factory: factory)
}

@MainActor
private func firstImageHolder(of div: Div, factory: DivImageHolderFactory) throws -> ImageHolder {
  let context = DivBlockModelingContext(
    cardId: DivBlockModelingContext.testCardId,
    imageHolderFactory: factory
  )
  return try #require(makeBlock(div, context: context).getImageHolders().first)
}

@MainActor
private func makeVideoPreview(
  preview: String,
  factory: DivImageHolderFactory
) throws -> ImageHolder? {
  let json: [String: Any] = [
    "video_sources": [["url": "https://video.url", "mime_type": "video/mp4"]],
    "preview": preview,
  ]
  let video = try #require(
    DivTemplates(dictionary: [:]).parseValue(type: DivVideo.self, from: json).value
  )
  let context = DivKitComponents(imageHolderFactory: factory).makeContext(
    cardId: DivBlockModelingContext.testCardId,
    cachedImageHolders: []
  )
  let block = makeBlock(.divVideo(video), context: context)
  return try #require(findVideoBlock(in: block)).model.preview
}

private func findVideoBlock(in block: Block) -> VideoBlock? {
  if let videoBlock = block as? VideoBlock {
    return videoBlock
  }
  return (block as? WrapperBlock).flatMap { findVideoBlock(in: $0.child) }
}

private let base64Preview =
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
