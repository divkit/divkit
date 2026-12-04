import CoreGraphics
import Foundation
import VGSL

public protocol ImageBaseBlock: BlockWithWidthTrait {
  var path: UIElementPath? { get }
  var widthTrait: LayoutTrait { get }
  var height: ImageBlockHeight { get }
  var imageHolder: ImageHolder { get }
  var state: ImageBaseBlockState { get }

  func makeCopy(withState state: ImageBaseBlockState) -> Self
}

public enum ImageBlockHeight: Equatable {
  case trait(LayoutTrait)
  case ratio(Double)
}

public struct ImageBaseBlockState: ElementState, Equatable {
  public let intrinsicContentSize: CGSize?

  public init(widthTrait: LayoutTrait, height: ImageBlockHeight, imageHolder: ImageHolder) {
    let hasIntrinsicSize = if case .intrinsic = widthTrait {
      true
    } else if case .trait(.intrinsic) = height {
      true
    } else {
      false
    }
    self.intrinsicContentSize = hasIntrinsicSize ? imageHolder.currentImageSize : nil
  }
}

extension ImageHolder {
  fileprivate var currentImageSize: CGSize {
    displaySize ?? placeholder?.size ?? .zero
  }
}

extension ImageBaseBlock {
  public var intrinsicContentWidth: CGFloat {
    let imageSize = state.intrinsicContentSize ?? .zero
    switch widthTrait {
    case let .fixed(value):
      return value
    case let .intrinsic(_, minWidth, maxWidth):
      let intrinsicWidth: CGFloat
      switch height {
      case let .trait(.fixed(height)):
        let aspectRatio = imageSize.aspectRatio ?? 0
        intrinsicWidth = aspectRatio * height
      case .trait(let .intrinsic(_, minHeight, maxHeight)):
        let size = AspectRatioConstrainedSize.calculate(
          imageSize: imageSize,
          widthConstraints: (minWidth, maxWidth),
          heightConstraints: (minHeight, maxHeight)
        )
        intrinsicWidth = size.width
      case .trait(.weighted), .ratio:
        intrinsicWidth = imageSize.width
      }

      return clamp(intrinsicWidth, min: minWidth, max: maxWidth)
    case let .weighted(_, minSize, _):
      return minSize
    }
  }

  public func intrinsicContentHeight(forWidth width: CGFloat) -> CGFloat {
    switch height {
    case let .trait(.fixed(value)):
      return value
    case .trait(let .intrinsic(_, minHeight, maxHeight)):
      let imageSize = state.intrinsicContentSize ?? .zero
      let intrinsicHeight: CGFloat
      switch widthTrait {
      case let .fixed(width):
        if let aspectRatio = imageSize.aspectRatio {
          intrinsicHeight = width / aspectRatio
        } else {
          intrinsicHeight = 0
        }
      case let .intrinsic(_, minWidth, maxWidth):
        let size = AspectRatioConstrainedSize.calculate(
          imageSize: imageSize,
          widthConstraints: (minWidth, maxWidth),
          heightConstraints: (minHeight, maxHeight)
        )
        intrinsicHeight = size.height
      case .weighted:
        intrinsicHeight = imageSize.height
      }

      return clamp(intrinsicHeight, min: minHeight, max: maxHeight)
    case let .trait(.weighted(_, minHeight, _)):
      return minHeight
    case let .ratio(ratio):
      return width / CGFloat(ratio)
    }
  }

  public var isVerticallyResizable: Bool {
    switch height {
    case let .trait(trait):
      trait.isResizable
    case .ratio:
      false
    }
  }

  public var isVerticallyConstrained: Bool {
    switch height {
    case let .trait(trait):
      trait.isConstrained
    case .ratio:
      false
    }
  }

  public func heightOfVerticallyNonResizableBlock(forWidth width: CGFloat) -> CGFloat {
    if case .trait(.weighted) = height {
      assertionFailure("cannot get heightOfVerticallyNonResizableBlock for resizable block")
      return 0
    }
    return intrinsicContentHeight(forWidth: width)
  }

  func updateStateIfNeeded(
    observer: ElementStateObserver?,
    using displayedHolder: ImageHolder? = nil
  ) {
    guard let observer, let path else { return }
    let updatedState = ImageBaseBlockState(
      widthTrait: widthTrait,
      height: height,
      imageHolder: displayedHolder ?? imageHolder
    )
    guard updatedState != state else { return }
    observer.elementStateChanged(updatedState, forPath: path)
  }

  public func updated(withStates states: BlocksState) throws -> Self {
    guard let path, let newState: ImageBaseBlockState = states.getState(at: path),
          newState != self.state else {
      return self
    }
    return self.makeCopy(withState: newState)
  }

  public var weightOfVerticallyResizableBlock: LayoutTrait.Weight {
    guard case let .trait(.weighted(value, _, _)) = height else {
      assertionFailure("cannot get weightOfVerticallyResizableBlock for non resizable block")
      return .default
    }
    return value
  }

  public func getImageHolders() -> [ImageHolder] {
    [imageHolder]
  }
}

extension ImagePlaceholder {
  fileprivate var size: CGSize {
    switch self {
    case let .image(image):
      image.size
    case .color:
      .zero
    case .view, .imageData:
      // These placeholders have no intrinsic image size until an image is loaded or decoded.
      .zero
    }
  }
}
