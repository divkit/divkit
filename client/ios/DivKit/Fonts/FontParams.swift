import Foundation
import VGSL

public struct FontParams: Hashable {
  let family: String
  let weight: Int?
  var size: CGFloat
  let unit: DivSizeUnit
  let featureSettings: String?
  let variationSettings: [String: NSNumber]?
}

public protocol FontParamsProvider {
  func resolveFontFamily(_ expressionResolver: ExpressionResolver) -> String?
  func resolveFontWeight(_ expressionResolver: ExpressionResolver) -> DivFontWeight?
  func resolveFontWeightValue(_ expressionResolver: ExpressionResolver) -> Int?
  func resolveFontSize(_ resolver: ExpressionResolver) -> Int
  func resolveFontSizeUnit(_ resolver: ExpressionResolver) -> DivSizeUnit
  func resolveFontFeatureSettings(_ resolver: ExpressionResolver) -> String?
  func resolveFontVariationSettings(_ resolver: ExpressionResolver) -> [String: Any]?
}

extension FontParamsProvider {
  public func resolveFontParams(_ expressionResolver: ExpressionResolver) -> FontParams {
    FontParams(
      family: resolveFontFamily(expressionResolver) ?? "",
      weight: resolveFontWeightValue(expressionResolver)
        ?? resolveFontWeight(expressionResolver)?.toInt(),
      size: CGFloat(resolveFontSize(expressionResolver)),
      unit: resolveFontSizeUnit(expressionResolver),
      featureSettings: resolveFontFeatureSettings(expressionResolver),
      variationSettings: resolveFontVariationSettings(expressionResolver)?
        .mapValues { $0 as? NSNumber }.filteringNilValues()
    )
  }

  public func resolveFontFeatureSettings(_: ExpressionResolver) -> String? {
    nil
  }

  public func resolveFontVariationSettings(_: ExpressionResolver) -> [String: Any]? {
    nil
  }
}

extension DivBlockModelingContext {
  public func font(_ params: FontParams) -> Font {
    let resolvedParams = modified(params) {
      $0.size = expressionResolver.scaledValue(params.size, unit: params.unit)
    }
    if flagsInfo.fontCacheEnabled, let cached = fontCache.withLock({ $0[resolvedParams] }) {
      return cached
    }

    let font = makeFont(
      provider: fontProvider,
      params: resolvedParams,
      variationFontWeightOverrideEnabled: flagsInfo.variationFontWeightOverrideEnabled
    )
    if flagsInfo.fontCacheEnabled {
      fontCache.withLock { cache in
        if cache[resolvedParams] == nil {
          cache[resolvedParams] = font
        }
      }
    }
    return font
  }

  func fontScaleFactor(_ params: FontParams) -> CGFloat {
    expressionResolver.textScaleFactor(for: params.size, unit: params.unit)
  }
}

private func makeFont(
  provider: DivFontProvider,
  params: FontParams,
  variationFontWeightOverrideEnabled: Bool = true
) -> Font {
  var font = provider.font(
    family: params.family,
    weight: params.weight ?? DivFontWeight.regular.toInt(),
    size: params.size
  )
  var variationSettings = params.variationSettings ?? [:]
  if let weight = params.weight, variationSettings["wght"] == nil,
     variationFontWeightOverrideEnabled {
    variationSettings["wght"] = weight as NSNumber
  }
  font = font.withVariationSettings(axisTagToValue: variationSettings)

  #if os(iOS)
  if let featureSettings = params.featureSettings {
    return font.withFontFeatureSettings(featureSettings)
  }
  #endif
  return font
}

private let fontCache = AllocatedUnfairLock<[FontParams: Font]>(uncheckedState: [:])

func resetFontCache() {
  fontCache.withLock { $0.removeAll() }
}
