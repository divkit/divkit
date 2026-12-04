#if os(iOS)
@testable import DivKit
import DivKitTestsSupport
@testable import LayoutKit
import UIKit
import VGSL
import XCTest

final class DivTextScaleTests: XCTestCase {
  @MainActor
  private var xxxlBodySize: CGFloat {
    let traits = UITraitCollection(preferredContentSizeCategory: .extraExtraExtraLarge)
    return UIFont.preferredFont(forTextStyle: .body, compatibleWith: traits).pointSize
  }

  @MainActor
  func test_DefaultCategoryPreservesSizes() {
    let provider: DefaultDivTextScaleProvider = .fixed(.large)

    for size: CGFloat in [8, 11, 12.5, 17, 34, 48] {
      XCTAssertEqual(provider.scaledValue(for: size), size, "Size: \(size)")
    }
  }

  func test_OnlyPassesPositiveSizesToTextScaleProvider() {
    let provider = RecordingTextScaleProvider()
    let scale = DivTextScale(provider: provider)

    XCTAssertEqual(scale.scaledValue(0), 0)
    XCTAssertEqual(scale.factor(for: 0), 1)
    XCTAssertEqual(scale.scaledValue(-20), -40)
    XCTAssertEqual(provider.receivedSizes, [20])
  }

  @MainActor
  func test_SizeGrowsWithCategory() {
    let categories: [UIContentSizeCategory] = [
      .extraSmall, .small, .medium, .large, .extraLarge, .extraExtraLarge, .extraExtraExtraLarge,
    ]
    let sizes = categories.map { DefaultDivTextScaleProvider.fixed($0).scaledValue(for: 17) }

    for (smaller, larger) in zip(sizes, sizes.dropFirst()) {
      XCTAssertLessThan(smaller, larger)
    }
  }

  @MainActor
  func test_AccessibilityCategoriesUseXXXLScale() {
    let categories: [UIContentSizeCategory] = [
      .accessibilityMedium, .accessibilityLarge, .accessibilityExtraLarge,
      .accessibilityExtraExtraLarge, .accessibilityExtraExtraExtraLarge,
    ]
    let maxScale: DefaultDivTextScaleProvider = .fixed(.extraExtraExtraLarge)

    for category in categories {
      let provider: DefaultDivTextScaleProvider = .fixed(category)
      for size: CGFloat in [8, 12.5, 17, 34, 48] {
        XCTAssertEqual(
          provider.scaledValue(for: size),
          maxScale.scaledValue(for: size),
          "Category: \(category.rawValue); size: \(size)"
        )
      }
    }
  }

  @MainActor
  func test_LargerSizesGrowByASmallerFactorWithoutReversingSizeOrder() {
    let provider: DefaultDivTextScaleProvider = .fixed(.extraExtraExtraLarge)
    let sizes = (8...48).map { provider.scaledValue(for: CGFloat($0)) }

    for (smaller, larger) in zip(sizes, sizes.dropFirst()) {
      XCTAssertLessThanOrEqual(smaller, larger)
    }
    XCTAssertGreaterThan(provider.scaledValue(for: 12) / 12, provider.scaledValue(for: 34) / 34)
  }

  @MainActor
  func test_TextAndFixedWidthRespectSizeUnits() throws {
    let context = makeContext(with: .fixed(.extraExtraExtraLarge))
    let pointSizeForPixels = 17 / PlatformDescription.screenScale()
    let cases: [(unit: DivSizeUnit, expectedSize: CGFloat, metricScale: CGFloat)] = [
      (.sp, xxxlBodySize, xxxlBodySize / 17),
      (.dp, 17, 1),
      (.px, pointSizeForPixels, 1),
    ]

    for (unit, expectedSize, metricScale) in cases {
      let block = try makeTextBlock(unit: unit, context: context)
      let font = try XCTUnwrap(block.text.attribute(.font, at: 0, effectiveRange: nil) as? Font)
      let paragraph = try XCTUnwrap(
        block.text.attribute(.paragraphStyle, at: 0, effectiveRange: nil) as? NSParagraphStyle
      )
      let kern = try XCTUnwrap(block.text.attribute(.kern, at: 0, effectiveRange: nil) as? NSNumber)

      XCTAssertEqual(font.pointSize, expectedSize, accuracy: 0.001, "Font in \(unit)")
      XCTAssertEqual(block.widthTrait, .fixed(expectedSize), "Width in \(unit)")
      XCTAssertEqual(
        paragraph.minimumLineHeight, 26 * metricScale, accuracy: 0.001, "Line height in \(unit)"
      )
      XCTAssertEqual(
        kern.doubleValue, 2 * Double(metricScale), accuracy: 0.001, "Letter spacing in \(unit)"
      )
    }
  }

  @MainActor
  func test_LineHeightPreservesItsRatioToFontSize() throws {
    let context = makeContext(with: .fixed(.extraExtraExtraLarge))
    let block = try makeTextBlock(unit: .sp, context: context)
    let font = try XCTUnwrap(block.text.attribute(.font, at: 0, effectiveRange: nil) as? Font)
    let paragraph = try XCTUnwrap(
      block.text.attribute(.paragraphStyle, at: 0, effectiveRange: nil) as? NSParagraphStyle
    )

    XCTAssertGreaterThan(font.pointSize, 17)
    XCTAssertEqual(paragraph.minimumLineHeight / font.pointSize, 26.0 / 17, accuracy: 0.001)
    XCTAssertEqual(paragraph.maximumLineHeight / font.pointSize, 26.0 / 17, accuracy: 0.001)
  }

  @MainActor
  func test_FontCacheKeepsSizesFromDifferentScalesSeparate() {
    let largeContext = makeContext(with: .fixed(.large))
    let xxxlContext = makeContext(with: .fixed(.extraExtraExtraLarge))
    let text = DivText(fontSize: .value(17), text: .value("Text"))
    let params = text.resolveFontParams(largeContext.expressionResolver)

    XCTAssertEqual(largeContext.font(params).pointSize, 17)
    XCTAssertEqual(xxxlContext.font(params).pointSize, xxxlBodySize)
    XCTAssertEqual(largeContext.font(params).pointSize, 17)
  }

  @MainActor
  func test_WithoutAProviderTextAndFixedWidthInSpKeepTheirBaseSizes() throws {
    let context = makeContext()
    let block = try makeTextBlock(unit: .sp, context: context)
    let font = try XCTUnwrap(block.text.attribute(.font, at: 0, effectiveRange: nil) as? Font)
    let paragraph = try XCTUnwrap(
      block.text.attribute(.paragraphStyle, at: 0, effectiveRange: nil) as? NSParagraphStyle
    )

    XCTAssertEqual(font.pointSize, 17)
    XCTAssertEqual(paragraph.minimumLineHeight, 26)
    XCTAssertEqual(block.widthTrait, .fixed(17))
  }

  private func makeContext(
    with provider: DivTextScaleProvider? = nil
  ) -> DivBlockModelingContext {
    let components = DivKitComponents(
      flagsInfo: DivFlagsInfo(fontCacheEnabled: true),
      textScaleProvider: provider
    )
    return components.makeContext(cardId: DivCardID(rawValue: "text_scale"), cachedImageHolders: [])
  }

  private func makeTextBlock(
    unit: DivSizeUnit,
    context: DivBlockModelingContext
  ) throws -> TextBlock {
    let div = Div.divText(DivText(
      fontSize: .value(17),
      fontSizeUnit: .value(unit),
      letterSpacing: .value(2),
      lineHeight: .value(26),
      text: .value("Text"),
      width: .divFixedSize(DivFixedSize(unit: .value(unit), value: .value(17)))
    ))
    return try makeBlock(div, context: context).child.unwrap()
  }
}

private final class RecordingTextScaleProvider: DivTextScaleProvider {
  private let sizes = AllocatedUnfairLock(initialState: [CGFloat]())

  var receivedSizes: [CGFloat] {
    sizes.withLock { $0 }
  }

  func scaledValue(for size: CGFloat) -> CGFloat {
    sizes.withLock { $0.append(size) }
    return size * 2
  }

  @MainActor
  func addObserver(_: @escaping @MainActor @Sendable () -> Void) -> Disposable {
    .empty
  }
}
#endif
