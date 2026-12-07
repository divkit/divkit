@_spi(Internal) @testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import UIKit
import VGSL
import XCTest

final class DivImageExtensionsTests: XCTestCase {
  @MainActor
  func test_reconfiguredViewReportsPendingImageSizeToCurrentBlock() async throws {
    let queue = OperationQueue(name: "test.image-processing", qos: .userInitiated)
    queue.isSuspended = true
    let image = UIGraphicsImageRenderer(size: CGSize(width: 2, height: 3)).image { _ in }
    let data = try XCTUnwrap(image.pngData())
    let imageData = ImageData(base64: data.base64EncodedString())
    let firstHolder = AsyncDataImageHolder(data: imageData, imageProcessingQueue: queue)
    let currentHolder = AsyncDataImageHolder(data: imageData, imageProcessingQueue: queue)
    let view = ImageBlock.makeBlockView()
    let loaded = expectation(description: "Current block received image dimensions")
    let observer = ImageSizeObserver(loaded: loaded)

    func bind(_ holder: ImageHolder, path: String, width: CGFloat) -> ImageBlock {
      let block = ImageBlock(
        imageHolder: holder, widthTrait: .fixed(width), heightTrait: .intrinsic,
        path: UIElementPath(path)
      )
      block.configureBlockView(
        view, observer: observer, overscrollDelegate: nil, renderingDelegate: nil
      )
      return block
    }

    _ = bind(firstHolder, path: "first", width: 20)
    let current = bind(currentHolder, path: "current", width: 40)
    queue.isSuspended = false
    await fulfillment(of: [loaded], timeout: 5)

    XCTAssertEqual(Array(observer.states.keys), [UIElementPath("current")])
    let updated = try current.updated(withStates: observer.states)
    XCTAssertEqual(updated.intrinsicContentHeight(forWidth: 40), 60)
  }

  @MainActor
  func test_AsyncImageProvidesIntrinsicHeightInCompletion() async throws {
    let image = UIGraphicsImageRenderer(size: CGSize(width: 2, height: 3)).image { _ in }
    let data = try XCTUnwrap(image.pngData())
    let holder = AsyncDataImageHolder(
      data: ImageData(base64: data.base64EncodedString()),
      imageProcessingQueue: OperationQueue(name: "test.image-processing", qos: .userInitiated)
    )
    let loaded = expectation(description: "Image decoded")
    _ = holder.requestImageWithCompletion { _ in
      let block = ImageBlock(imageHolder: holder, widthTrait: .fixed(20), heightTrait: .intrinsic)
      XCTAssertEqual(block.intrinsicContentHeight(forWidth: 20), 30, accuracy: 0.01)
      loaded.fulfill()
    }
    await fulfillment(of: [loaded], timeout: 5)
  }

  @MainActor
  func test_rebuiltImageKeepsLoadedPreviewHeightAndAcceptsChangedPreview() async throws {
    let factory = DefaultImageHolderFactory(
      requestPerformer: URLRequestPerformer(urlTransform: nil)
    )
    let displayedImage = UIImageView()

    func imageDiv(height: CGFloat) throws -> Div {
      let image = UIGraphicsImageRenderer(size: CGSize(width: 2, height: height)).image { _ in }
      let data = try XCTUnwrap(image.pngData())
      return .divImage(DivImage(
        height: wrapContentSize(),
        preview: .value(data.base64EncodedString()),
        width: fixedSize(20)
      ))
    }

    func rebuild(_ div: Div, reusing block: Block? = nil) -> Block {
      makeBlock(div, context: DivBlockModelingContext(
        cardId: DivBlockModelingContext.testCardId,
        imageHolderFactory: factory.withCache(block?.getImageHolders() ?? [])
      ))
    }

    func loadPreview(in block: Block) async throws {
      let holder = try XCTUnwrap(block.getImageHolders().first)
      let loaded = expectation(description: "Preview decoded")
      _ = holder.requestImageWithCompletion { image in
        displayedImage.image = image
        loaded.fulfill()
      }
      await fulfillment(of: [loaded], timeout: 5)
      XCTAssertNotNil(displayedImage.image)
    }

    let div = try imageDiv(height: 3)
    let firstBlock = rebuild(div)
    try await loadPreview(in: firstBlock)

    let rebuiltBlock = rebuild(div, reusing: firstBlock)
    XCTAssertEqual(rebuiltBlock.intrinsicContentHeight(forWidth: 20), 30, accuracy: 0.01)

    let changedDiv = try imageDiv(height: 1)
    let changedBlock = rebuild(changedDiv, reusing: rebuiltBlock)
    try await loadPreview(in: changedBlock)
    let rebuiltChangedBlock = rebuild(changedDiv, reusing: changedBlock)
    XCTAssertEqual(rebuiltChangedBlock.intrinsicContentHeight(forWidth: 20), 10, accuracy: 0.01)
  }

  func test_WithImageUrl() {
    let block = makeBlock(
      divImage(
        height: fixedSize(200),
        imageUrl: "https://image.url",
        width: fixedSize(100)
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: ImageBlock(
          imageHolder: FakeImageHolder(),
          widthTrait: .fixed(100),
          heightTrait: .fixed(200),
          contentMode: ImageContentMode(scale: .aspectFill),
          path: defaultPath
        ),
        accessibilityElement: accessibility(traits: .image),
        groupsAccessibilityChildren: true,
        path: defaultPath
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithAccessibilityAuto() {
    let block = makeBlock(
      divImage(
        accessibility: DivAccessibility(description: .value("Description")),
        height: fixedSize(200),
        imageUrl: "https://image.url",
        width: fixedSize(100)
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: ImageBlock(
          imageHolder: FakeImageHolder(),
          widthTrait: .fixed(100),
          heightTrait: .fixed(200),
          contentMode: ImageContentMode(scale: .aspectFill),
          path: defaultPath
        ),
        accessibilityElement: accessibility(
          traits: .image,
          label: "Description"
        ),
        path: defaultPath
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WhenWidthIsWrapContent_UsesIntrinsicContentSize() {
    let block = makeBlock(
      divImage(
        height: fixedSize(100),
        imageUrl: "https://image.url",
        width: wrapContentSize()
      )
    )

    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: ImageBlock(
          imageHolder: FakeImageHolder(),
          widthTrait: .intrinsic,
          heightTrait: .fixed(100),
          contentMode: ImageContentMode(scale: .aspectFill),
          path: defaultPath
        ),
        accessibilityElement: accessibility(traits: .image),
        groupsAccessibilityChildren: true,
        path: defaultPath
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WhenHeightIsWrapContent_UsesIntrinsicContentSize() {
    let block = makeBlock(
      divImage(
        height: wrapContentSize(),
        imageUrl: "https://image.url",
        width: fixedSize(100)
      )
    )
    let expectedBlock = StateBlock(
      child: DecoratingBlock(
        child: ImageBlock(
          imageHolder: FakeImageHolder(),
          widthTrait: .fixed(100),
          heightTrait: .intrinsic,
          contentMode: ImageContentMode(scale: .aspectFill),
          path: defaultPath
        ),
        accessibilityElement: accessibility(traits: .image),
        groupsAccessibilityChildren: true,
        path: defaultPath
      ),
      ids: []
    )

    assertEqual(block, expectedBlock)
  }

  func test_WithoutImageUrl_IsShown() throws {
    try assertEqual(makeBlock(parsedImage(nil)), shownBlock)
  }

  func test_WithNullImageUrl_IsShown() throws {
    try assertEqual(makeBlock(parsedImage(NSNull())), shownBlock)
  }

  func test_WithEmptySchemeImageUrl_IsShown() throws {
    try assertEqual(makeBlock(parsedImage("empty://")), shownBlock)
  }

  func test_WhenHideImagesWithoutUrl_WithoutImageUrl_IsGone() throws {
    try assertEqual(
      makeBlock(parsedImage(nil, json: marginsAndDisappearActions), context: hidingContext),
      goneBlock
    )
  }

  func test_WhenHideImagesWithoutUrl_WithNullImageUrl_IsGone() throws {
    try assertEqual(
      makeBlock(
        parsedImage(NSNull(), json: marginsAndDisappearActions),
        context: hidingContext
      ),
      goneBlock
    )
  }

  func test_WhenHideImagesWithoutUrl_WithEmptyStringImageUrl_IsGone() throws {
    try assertEqual(
      makeBlock(parsedImage("", json: marginsAndDisappearActions), context: hidingContext),
      goneBlock
    )
  }

  func test_WhenHideImagesWithoutUrl_WithEmptySchemeImageUrl_IsShown() throws {
    try assertEqual(makeBlock(parsedImage("empty://"), context: hidingContext), shownBlock)
  }

  func test_WhenHideImagesWithoutUrl_WithEmptyExpressionImageUrl_IsShown() throws {
    try assertEqual(
      makeBlock(parsedImage("@{''}"), context: hidingContext, ignoreErrors: true),
      shownBlock
    )
  }

  func test_WhenHideImagesWithoutUrl_WithoutImageUrl_ResetsLastVisibleArea() throws {
    let context = hidingContext
    context.lastVisibleBoundsCache.updateLastVisibleArea(for: defaultPath, area: 100)
    _ = try makeBlock(parsedImage(nil), context: context)
    XCTAssertEqual(context.lastVisibleBoundsCache.lastVisibleArea(for: defaultPath), 0)
  }
}

private let defaultPath = UIElementPath("test_card_id") + "0" + "image"

private final class ImageSizeObserver: ElementStateObserver {
  var states: BlocksState = [:]
  let loaded: XCTestExpectation

  init(loaded: XCTestExpectation) {
    self.loaded = loaded
  }

  func elementStateChanged(_ state: ElementState, forPath path: UIElementPath) {
    states[path] = state
    loaded.fulfill()
  }
}

private var shownBlock: StateBlock {
  StateBlock(
    child: DecoratingBlock(
      child: ImageBlock(
        imageHolder: FakeImageHolder(),
        widthTrait: .fixed(100),
        heightTrait: .fixed(200),
        contentMode: ImageContentMode(scale: .aspectFill),
        path: defaultPath
      ),
      accessibilityElement: accessibility(traits: .image),
      groupsAccessibilityChildren: true,
      path: defaultPath
    ),
    ids: []
  )
}

private var goneBlock: StateBlock {
  StateBlock(child: EmptyBlock.zeroSized, ids: [])
}

private var hidingContext: DivBlockModelingContext {
  DivBlockModelingContext(flagsInfo: DivFlagsInfo(hideImagesWithoutUrl: true))
}

private var marginsAndDisappearActions: [String: Any] {
  [
    "margins": ["left": 8],
    "disappear_actions": [["log_id": "disappear"]],
  ]
}

private func parsedImage(_ url: Any?, json: [String: Any] = [:]) throws -> Div {
  var json = json
  json["width"] = ["type": "fixed", "value": 100]
  json["height"] = ["type": "fixed", "value": 200]
  json["image_url"] = url
  let result = DivTemplates(dictionary: [:]).parseValue(type: DivImage.self, from: json)
  return try .divImage(XCTUnwrap(result.value))
}
