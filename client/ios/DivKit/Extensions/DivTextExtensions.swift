import CoreFoundation
import Foundation
import LayoutKit
import VGSL

private struct TextBlockContent {
  let text: NSAttributedString
  let gradientModel: TextBlock.GradientModel?
  let images: [TextBlock.InlineImage]
  let truncationToken: NSAttributedString?
  let truncationPolicy: TextTruncationPolicy
  let truncationImages: [TextBlock.InlineImage]
  let additionalTextInsets: EdgeInsets
}

private struct BaseTextStyle {
  let typo: Typo
  let truncationPolicy: TextTruncationPolicy
}

private struct TruncationContent {
  let token: NSAttributedString?
  let images: [TextBlock.InlineImage]
}

extension DivText: DivBlockModeling {
  public func makeBlock(context: DivBlockModelingContext) throws -> Block {
    let context = modifiedContextParentPath(context)
    let expressionResolver = context.expressionResolver
    let lazyText = Lazy(getter: { [unowned self] in
      resolveText(expressionResolver) ?? ""
    })
    return try applyBaseProperties(
      to: { _ in try makeBaseBlock(context: context, text: lazyText) },
      context: context,
      actionsHolder: self,
      customAccessibilityParams: CustomAccessibilityParams(
        defaultTraits: .staticText
      ) { [unowned self] in
        accessibility?.resolveDescription(expressionResolver) ?? lazyText.value
      }
    )
  }

  private func makeBaseBlock(
    context: DivBlockModelingContext,
    text: Lazy<String>
  ) throws -> Block {
    let expressionResolver = context.expressionResolver
    let fontParams = resolveFontParams(expressionResolver)
    let isFocused = context.blockStateStorage.isFocused(path: context.path)
    let textStyle = makeBaseTextStyle(
      context: context,
      fontParams: fontParams,
      isFocused: isFocused
    )
    let content = makeTextBlockContent(
      context: context,
      text: text,
      typo: textStyle.typo,
      fontParams: fontParams,
      truncationPolicy: textStyle.truncationPolicy
    )

    if context.currentDivId != nil {
      context.blockStateStorage.setState(
        path: context.path,
        state: TextBlockViewState(text: content.text.string)
      )
    }

    return TextBlock(
      widthTrait: resolveContentWidthTrait(context),
      heightTrait: resolveContentHeightTrait(context),
      text: content.text,
      gradientModel: content.gradientModel,
      verticalAlignment: resolveTextAlignmentVertical(expressionResolver).alignment,
      maxIntrinsicNumberOfLines: resolveMaxLines(expressionResolver) ?? .max,
      minNumberOfHiddenLines: resolveMinHiddenLines(expressionResolver) ?? 0,
      images: content.images,
      accessibilityElement: nil,
      truncationToken: content.truncationToken,
      truncationPolicy: content.truncationPolicy,
      truncationImages: content.truncationImages,
      additionalTextInsets: content.additionalTextInsets,
      canSelect: resolveSelectable(expressionResolver),
      tightenWidth: resolveTightenWidth(expressionResolver),
      autoEllipsize: resolveAutoEllipsize(expressionResolver)
        ?? context.flagsInfo.defaultTextAutoEllipsize,
      path: context.path,
      isFocused: isFocused
    )
  }

  private func makeBaseTextStyle(
    context: DivBlockModelingContext,
    fontParams: FontParams,
    isFocused: Bool
  ) -> BaseTextStyle {
    let expressionResolver = context.expressionResolver
    let scale = context.fontScaleFactor(fontParams)
    var typo = Typo(font: context.font(fontParams))

    let alignment = resolveTextAlignmentHorizontal(expressionResolver)
      .makeTextAlignment(uiLayoutDirection: context.layoutDirection)
    if alignment != .left {
      typo = typo.with(alignment: alignment)
    }

    let kern = CGFloat(resolveLetterSpacing(expressionResolver)) * scale
    if !kern.isApproximatelyEqualTo(0) {
      typo = typo.kerned(kern)
    }

    let resolvedColor = if isFocused,
                           let focusedTextColor = resolveFocusedTextColor(expressionResolver) {
      focusedTextColor
    } else {
      resolveTextColor(expressionResolver)
    }

    if resolvedColor != .black {
      typo = typo.with(color: resolvedColor)
    }

    if let lineHeight = resolveLineHeight(expressionResolver) {
      typo = typo.with(height: CGFloat(lineHeight) * scale)
    }

    typo = applyDecorations(to: typo, resolver: expressionResolver)
    let truncation = resolveTruncation(resolver: expressionResolver)
    if let lineBreakMode = truncation.lineBreakMode {
      typo = typo.with(lineBreakMode: lineBreakMode)
    }

    return BaseTextStyle(typo: typo, truncationPolicy: truncation.policy)
  }

  private func applyDecorations(to baseTypo: Typo, resolver: ExpressionResolver) -> Typo {
    var typo = baseTypo
    switch resolveStrike(resolver) {
    case .none: break
    case .single: typo = typo.struckThrough(.single)
    }

    switch resolveUnderline(resolver) {
    case .none: break
    case .single: typo = typo.underlined(.single)
    }
    if let textShadow = textShadow?.resolve(resolver) {
      typo = typo.shaded(textShadow.typoShadow)
    }
    return typo
  }

  private func resolveTruncation(
    resolver: ExpressionResolver
  ) -> (lineBreakMode: LineBreakMode?, policy: TextTruncationPolicy) {
    let truncateMode = resolveTruncate(resolver)
    let lineBreakMode: LineBreakMode? = switch truncateMode {
    case .none:
      .byClipping
    case .start:
      .byTruncatingHead
    case .end:
      nil
    case .middle:
      .byTruncatingMiddle
    }
    let truncationPolicy: TextTruncationPolicy = if truncateMode == .end {
      switch resolveTruncatePolicy(resolver) {
      case .grapheme:
        .grapheme
      case .word:
        .word
      }
    } else {
      .grapheme
    }
    return (lineBreakMode, truncationPolicy)
  }

  private func makeTextBlockContent(
    context: DivBlockModelingContext,
    text: Lazy<String>,
    typo: Typo,
    fontParams: FontParams,
    truncationPolicy: TextTruncationPolicy
  ) -> TextBlockContent {
    let resolvedRanges = makeRanges(ranges, rangeBuilder: rangeBuilder, context: context)
    let makeAttributedStringWithTypo: (Typo) -> NSAttributedString = {
      self.makeAttributedString(
        text: text.value as CFString,
        typo: $0,
        ranges: resolvedRanges,
        actions: nil,
        fontParams: fontParams
      )
    }

    let attributedString = makeAttributedStringWithTypo(typo)
    let gradientModel = makeGradientModel(
      context: context,
      attributedString: attributedString,
      transparentString: { makeAttributedStringWithTypo(typo.with(color: .clear)) }
    )

    let images = makeInlineImages(
      images: makeImages(self.images, imageBuilder: imageBuilder, context: context),
      text: attributedString
    )
    let truncation = makeTruncationContent(
      context: context,
      typo: typo,
      fontParams: fontParams
    )

    return TextBlockContent(
      text: attributedString,
      gradientModel: gradientModel,
      images: images,
      truncationToken: truncation.token,
      truncationPolicy: truncationPolicy,
      truncationImages: truncation.images,
      additionalTextInsets: additionalTextInsets(ranges: resolvedRanges)
    )
  }

  private func makeTruncationContent(
    context: DivBlockModelingContext,
    typo: Typo,
    fontParams: FontParams
  ) -> TruncationContent {
    let expressionResolver = context.expressionResolver
    let token = ellipsis.map {
      makeAttributedString(
        text: ($0.resolveText(expressionResolver) ?? "") as CFString,
        typo: typo,
        ranges: makeRanges($0.ranges, rangeBuilder: $0.rangeBuilder, context: context),
        actions: $0.actions?.uiActions(context: context),
        fontParams: fontParams
      )
    }
    let images = makeInlineImages(
      images: makeImages(ellipsis?.images, imageBuilder: ellipsis?.imageBuilder, context: context),
      text: token
    )
    return TruncationContent(token: token, images: images)
  }

  private func makeGradientModel(
    context: DivBlockModelingContext,
    attributedString: NSAttributedString,
    transparentString: () -> NSAttributedString
  ) -> TextBlock.GradientModel? {
    guard let gradient = resolveGradient(context) else { return nil }
    if let animation = resolveGradientAnimation(context.expressionResolver) {
      return TextBlock.GradientModel(
        gradient: gradient,
        rangedTextWithColor: attributedString,
        animation: animation
      )
    }
    return TextBlock.GradientModel(
      gradient: gradient,
      rangedTextWithColor: transparentString()
    )
  }

  private func makeAttributedString(
    text: CFString,
    typo: Typo,
    ranges: [(Range, DivBlockModelingContext)],
    actions: [UserInterfaceAction]?,
    fontParams: FontParams
  ) -> NSAttributedString {
    let length = CFStringGetLength(text)
    let attributedString = CFAttributedStringCreateMutable(kCFAllocatorDefault, length)!
    CFAttributedStringBeginEditing(attributedString)
    CFAttributedStringReplaceString(attributedString, CFRange(), text)
    let fullRange = CFRange(location: 0, length: length)
    typo.apply(to: attributedString, at: fullRange)
    if case .divAnimatedTextGradient = textGradient {
      CFAttributedStringSetAttribute(
        attributedString, fullRange,
        NSAttributedString.Key.animatedTextGradient.rawValue as CFString,
        kCFBooleanTrue
      )
    }
    attributedString.apply(actions: actions, mask: nil, at: fullRange)
    for (range, rangeContext) in ranges {
      apply(range, to: attributedString, context: rangeContext, fontParams: fontParams)
    }
    CFAttributedStringEndEditing(attributedString)
    return attributedString
  }

  private func makeInlineImages(
    images: [(Image, DivBlockModelingContext)],
    text: NSAttributedString?
  ) -> [TextBlock.InlineImage] {
    guard let text else {
      return []
    }
    let textLength = CFAttributedStringGetLength(text)
    return images.compactMap { image, imageContext in
      image.makeImage(
        context: imageContext,
        textLength: textLength
      )
    }
  }

  private func apply(
    _ range: DivText.Range,
    to string: CFMutableAttributedString,
    context: DivBlockModelingContext,
    fontParams: FontParams
  ) {
    let expressionResolver = context.expressionResolver

    let stringLength = CFAttributedStringGetLength(string)
    let start = range.resolveStart(expressionResolver)
    let end = range.resolveEnd(expressionResolver) ?? stringLength
    guard end > start, start < stringLength else {
      return
    }

    let actualEnd = min(end, stringLength)
    let cfRange = CFRange(location: start, length: actualEnd - start)
    let mask = range.makeMask(range: cfRange, resolver: expressionResolver)

    let rangeColor = range.resolveTextColor(expressionResolver)
    if mask?.isEnabled == true || rangeColor != nil {
      CFAttributedStringRemoveAttribute(
        string, cfRange, NSAttributedString.Key.animatedTextGradient.rawValue as CFString
      )
    }
    let typos = makeRangeTypos(
      range,
      context: context,
      fontParams: fontParams,
      mask: mask,
      color: rangeColor
    )
    let actions = range.actions?.uiActions(context: context)
    if typos.isEmpty, actions == nil, range.background == nil, range.border == nil,
       range.mask == nil {
      return
    }

    typos.forEach { $0.apply(to: string, at: cfRange) }
    string.apply(actions: actions, mask: mask, at: cfRange)
    [
      range.makeBackground(context: context, range: cfRange),
      range.makeBorder(range: cfRange, resolver: expressionResolver),
      range.makeVerticalAlignment(range: cfRange, resolver: expressionResolver),
    ].forEach {
      $0?.apply(to: string, at: cfRange)
    }
  }

  private func makeRangeTypos(
    _ range: DivText.Range,
    context: DivBlockModelingContext,
    fontParams: FontParams,
    mask: TextMask?,
    color: Color?
  ) -> [Typo] {
    let resolver = context.expressionResolver
    let variationSettings = range.resolveFontVariationSettings(resolver)?
      .mapValues { $0 as? NSNumber }.filteringNilValues()
    let rangeFontSize = range.resolveFontSize(resolver).map { CGFloat($0) }
    let rangeUnit = range.resolveFontSizeUnit(resolver)
    let resolvedFont = FontParams(
      family: range.resolveFontFamily(resolver) ?? fontParams.family,
      weight: range.resolveFontWeightValue(resolver)
        ?? range.resolveFontWeight(resolver)?.toInt()
        ?? fontParams.weight,
      size: rangeFontSize ?? fontParams.size,
      unit: rangeFontSize == nil ? fontParams.unit : rangeUnit,
      featureSettings: range.resolveFontFeatureSettings(resolver) ?? fontParams.featureSettings,
      variationSettings: variationSettings ?? fontParams.variationSettings
    )
    let baselineOffset = resolver.scaledTextMetric(
      range.resolveBaselineOffset(resolver),
      unit: rangeUnit,
      font: resolvedFont
    )
    return [
      resolvedFont == fontParams ? nil : Typo(font: context.font(resolvedFont)),
      mask?.isEnabled == true ? Typo(color: .black.withAlphaComponent(0))
        : color.map { Typo(color: $0) },
      range.resolveLineHeight(resolver).map {
        Typo(height: resolver.scaledTextMetric(Double($0), unit: rangeUnit, font: resolvedFont))
      },
      range.resolveLetterSpacing(resolver).map {
        Typo(kern: resolver.scaledTextMetric($0, unit: resolvedFont.unit, font: resolvedFont))
      },
      range.resolveStrike(resolver).map { Typo(strikethrough: $0.underlineStyle) },
      range.resolveUnderline(resolver).map { Typo(underline: $0.underlineStyle) },
      Typo(baselineOffset: baselineOffset.isApproximatelyEqualTo(0) ? nil : baselineOffset),
      range.textShadow
        .flatMap { $0.resolve(resolver) }
        .map { Typo(shadow: $0.typoShadow) },
    ].compactMap { $0 }
  }

  private func resolveGradient(_ context: DivBlockModelingContext) -> Gradient? {
    guard let textGradient else {
      return nil
    }
    switch textGradient {
    case let .divLinearGradient(gradient):
      return gradient.makeBlockLinearGradient(context).map { .linear($0) }
    case let .divRadialGradient(gradient):
      return gradient.makeBlockRadialGradient(context).map { .radial($0) }
    case let .divAnimatedTextGradient(animated):
      switch animated.gradient {
      case let .divLinearGradient(gradient):
        return gradient.makeBlockLinearGradient(context).map { .linear($0) }
      case let .divRadialGradient(gradient):
        return gradient.makeBlockRadialGradient(context).map { .radial($0) }
      }
    }
  }

  private func resolveGradientAnimation(
    _ resolver: ExpressionResolver
  ) -> TextBlock.GradientModel.Animation? {
    guard case let .divAnimatedTextGradient(animated) = textGradient else {
      return nil
    }
    return .init(duration: animated.resolveDuration(resolver))
  }

  private func additionalTextInsets(
    ranges: [(Range, DivBlockModelingContext)]
  ) -> EdgeInsets {
    var additionalInsets: EdgeInsets = .zero
    for (range, rangeContext) in ranges {
      if case let .divCloudBackground(background) = range.background {
        let backgroundInsets = background.paddings?.resolve(rangeContext) ?? .zero
        additionalInsets = EdgeInsets(
          top: max(additionalInsets.top, backgroundInsets.top),
          left: max(additionalInsets.left, backgroundInsets.left),
          bottom: max(additionalInsets.bottom, backgroundInsets.bottom),
          right: max(additionalInsets.right, backgroundInsets.right)
        )
      }
    }
    return additionalInsets
  }
}

extension DivText: FontParamsProvider {}

extension CFMutableAttributedString {
  fileprivate func apply(
    actions: [UserInterfaceAction]?,
    mask: TextMask?,
    at range: CFRange
  ) {
    RunWithBoundsAttribute(
      actions: actions ?? [],
      mask: mask
    ).apply(to: self, at: range)
  }
}

extension DivAlignmentHorizontal {
  fileprivate func makeTextAlignment(
    uiLayoutDirection: UserInterfaceLayoutDirection =
      .system
  ) -> TextAlignment {
    switch self {
    case .start:
      uiLayoutDirection == .leftToRight ? .left : .right
    case .end:
      uiLayoutDirection == .leftToRight ? .right : .left
    case .left:
      .left
    case .center:
      .center
    case .right:
      .right
    }
  }
}

extension URLQueryItem {
  init(name: String, value: DivCardID?) {
    self.init(name: name, value: value?.rawValue)
  }
}

extension DivText.Image {
  fileprivate func makeImage(
    context: DivBlockModelingContext,
    textLength: Int
  ) -> TextBlock.InlineImage? {
    let expressionResolver = context.expressionResolver
    let start = resolveStart(expressionResolver) ?? 0

    guard start <= textLength else {
      return nil
    }

    let indexingDirection = resolveIndexingDirection(expressionResolver)
    let location = switch indexingDirection {
    case .normal:
      start
    case .reversed:
      textLength - start
    }

    return TextBlock.InlineImage(
      size: CGSize(
        width: width.resolveScaledValue(expressionResolver),
        height: height.resolveScaledValue(expressionResolver)
      ),
      holder: context.imageHolderFactory.make(resolveUrl(expressionResolver)),
      location: location,
      tintColor: resolveTintColor(expressionResolver),
      tintMode: resolveTintMode(expressionResolver).tintMode,
      verticalAlignment: resolveAlignmentVertical(expressionResolver).inlineImageAlignment
    )
  }
}

extension DivTextAlignmentVertical {
  fileprivate var inlineImageAlignment: TextBlock.InlineImage.VerticalAlignment {
    switch self {
    case .top: .top
    case .center: .center
    case .bottom: .bottom
    case .baseline: .baseline
    }
  }
}

extension DivText.Range {
  fileprivate func makeBorder(
    range: CFRange,
    resolver: ExpressionResolver
  ) -> BorderAttribute? {
    guard let border else { return nil }
    let color = border.stroke?.resolveColor(resolver)
    let width = border.stroke?.resolveScaledWidth(resolver)
    let cornerRadius = border.resolveCornerRadius(resolver)
    return BorderAttribute(
      color: color?.cgColor,
      width: width,
      cornerRadius:
      cornerRadius.flatMap(CGFloat.init),
      range: range
    )
  }

  fileprivate func makeVerticalAlignment(
    range: CFRange,
    resolver: ExpressionResolver
  ) -> RangeVerticalAlignmentAttribute? {
    switch resolveAlignmentVertical(resolver) {
    case .top:
      .init(verticalAlignment: .top, range: range)
    case .center:
      .init(verticalAlignment: .center, range: range)
    case .bottom:
      .init(verticalAlignment: .bottom, range: range)
    case .baseline:
      .init(verticalAlignment: .baseline, range: range)
    case .none:
      nil
    }
  }

  fileprivate func makeBackground(
    context: DivBlockModelingContext,
    range: CFRange
  ) -> StringAttribute? {
    guard let background else { return nil }
    let resolver = context.expressionResolver
    switch background {
    case let .divSolidBackground(solid):
      let color = solid.resolveColor(resolver) ?? .clear
      return BackgroundAttribute(color: color.cgColor, range: range)
    case let .divCloudBackground(cloud):
      guard let color = cloud.resolveColor(resolver),
            let cornerRadius = cloud.resolveCornerRadius(resolver)
      else { return nil }
      let insets = cloud.paddings?.resolve(context)
      return CloudBackgroundAttribute(
        color: color,
        cornerRadius: CGFloat(cornerRadius),
        range: range.location..<(range.location + range.length),
        insets: insets
      )
    }
  }

  fileprivate func makeMask(
    range: CFRange,
    resolver: ExpressionResolver
  ) -> TextMask? {
    guard let mask else { return nil }

    switch mask {
    case let .divTextRangeMaskSolid(solid):
      guard let color = solid.resolveColor(resolver) else {
        return nil
      }
      return TextMask(
        color: color.cgColor,
        range: range,
        isEnabled: solid.resolveIsEnabled(resolver)
      )

    case let .divTextRangeMaskParticles(particles):
      guard let color = particles.resolveColor(resolver) else {
        return nil
      }
      let isAnimated = particles.resolveIsAnimated(resolver)
      let density = particles.resolveDensity(resolver)
      let particleSize = particles.particleSize.resolveScaledValue(resolver, defaultValue: 1)

      return TextMask(
        color: color.cgColor,
        range: range,
        isAnimated: isAnimated,
        particleSize: particleSize,
        density: density,
        isEnabled: particles.resolveIsEnabled(resolver)
      )
    }
  }
}

extension DivLineStyle {
  fileprivate var underlineStyle: UnderlineStyle {
    switch self {
    case .none: []
    case .single: .single
    }
  }
}

extension BlockShadow {
  fileprivate var typoShadow: Shadow {
    Shadow(
      offset: CGSize(width: offset.x, height: -offset.y),
      blurRadius: blurRadius,
      color: color.withAlphaComponent(CGFloat(opacity))
    )
  }
}
