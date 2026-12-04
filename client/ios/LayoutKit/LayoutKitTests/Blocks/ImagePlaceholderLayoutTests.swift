import DivKitTestsSupport
@testable import LayoutKit
import UIKit
import VGSL
import XCTest

final class ImagePlaceholderLayoutTests: XCTestCase {
  @MainActor
  func test_nonBitmapPlaceholderUsesMinimumWidthUntilImageLoads() throws {
    let placeholders: [(String, ImagePlaceholder)] = [
      ("view", .view(PlaceholderViewProvider())),
      ("imageData", .imageData(ImageData(base64: ""))),
    ]
    for (name, placeholder) in placeholders {
      let holder = DeferredImageHolder(placeholder: placeholder)
      var block: ImageBlock? = makeBlock(holder: holder, path: "original")
      weak var originalBlock = block
      let view = ImageBlock.makeBlockView()
      let originalObserver = ImageStateObserver()
      block?.configureBlockView(
        view, observer: originalObserver, overscrollDelegate: nil, renderingDelegate: nil
      )
      XCTAssertEqual(block?.intrinsicContentWidth, 60, name)

      block = makeBlock(holder: holder, path: "replacement")
      let observer = ImageStateObserver()
      block?.configureBlockView(
        view, observer: observer, overscrollDelegate: nil, renderingDelegate: nil
      )
      XCTAssertNil(originalBlock, name)
      originalBlock = nil
      XCTAssertEqual(holder.requestCount, 1, name)

      holder.complete(with: makeImage())

      XCTAssertTrue(originalObserver.states.isEmpty, name)
      XCTAssertEqual(Set(observer.states.keys), Set([UIElementPath("replacement")]), name)
      let updatedBlock = try XCTUnwrap(block).updated(withStates: observer.states)
      XCTAssertEqual(updatedBlock.intrinsicContentWidth, 120, name)
      XCTAssertEqual(holder.requestCount, 1, name)
    }
  }

  @MainActor
  func test_loadedImageTakesPrecedenceOverViewPlaceholder() {
    let holder = FakeImageHolder(
      image: makeImage(),
      placeholder: .view(PlaceholderViewProvider())
    )
    let block = makeBlock(holder: holder, path: "image")

    XCTAssertEqual(block.intrinsicContentWidth, 120)
  }
}

private func makeBlock(holder: ImageHolder, path: UIElementPath) -> ImageBlock {
  ImageBlock(
    imageHolder: holder,
    widthTrait: .intrinsic(constrained: false, minSize: 60, maxSize: .infinity),
    height: .trait(.fixed(10)),
    contentMode: .default,
    tintColor: nil,
    tintMode: .sourceIn,
    path: path
  )
}

private func makeImage() -> UIImage {
  UIGraphicsImageRenderer(size: CGSize(width: 216, height: 18)).image { _ in }
}

private final class PlaceholderViewProvider: ViewProvider {
  func loadView() -> ViewType { UIView() }

  func equals(other: ViewProvider) -> Bool { (other as? PlaceholderViewProvider) === self }
}

private final class DeferredImageHolder: ImageHolder {
  let placeholder: ImagePlaceholder?
  var image: Image?
  private(set) var requestCount = 0

  private var completion: (@MainActor (Image?) -> Void)?

  var debugDescription: String { "DeferredImageHolder" }

  init(placeholder: ImagePlaceholder) {
    self.placeholder = placeholder
  }

  func requestImageWithCompletion(_ completion: @escaping @MainActor (Image?) -> Void)
    -> Cancellable? {
    requestCount += 1
    self.completion = completion
    return nil
  }

  @MainActor
  func complete(with image: Image) {
    self.image = image
    let callback = completion
    completion = nil
    callback?(image)
  }

  func reused(with _: ImagePlaceholder?, remoteImageURL _: URL?) -> ImageHolder? { self }

  func equals(_ other: ImageHolder) -> Bool { other === self }
}

private final class ImageStateObserver: ElementStateObserver {
  var states: BlocksState = [:]

  func elementStateChanged(_ state: ElementState, forPath path: UIElementPath) {
    states[path] = state
  }
}
