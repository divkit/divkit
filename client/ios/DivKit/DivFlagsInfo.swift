/// The `DivFlagsInfo` structure provides information about new features added under specific flags
/// within the `DivKit` framework.
///
/// These features may be experimental or in a testing phase and are not guaranteed to be free from
/// performance issues, crashes, or other problems. By default, only features that have testing are
/// included in the framework.
/// You can access the default `DivFlagsInfo` instance using the static property `default`.
public struct DivFlagsInfo: Encodable, Equatable, Sendable {
  /// The default instance of `DivFlagsInfo`.
  public static let `default` = DivFlagsInfo()

  /// Defines the behavior of the visibility/disappear actions.
  ///
  /// `true` - visibility action URLs will be handled by `DivUrlHandler` the same way regular
  /// actions do.
  ///
  /// `false` - visibility action URLs will be ignored by `DivUrlHandler`.
  ///
  /// Default value is `false` for the backward compatibility reasons.
  public let useUrlHandlerForVisibilityActions: Bool

  /// Experimental tint/blur effect renderer
  public let imageBlurPreferMetal: Bool
  public let imageTintPreferMetal: Bool

  /// Indicates if legacy (pre 31.0) behavior should be applied to measure the tooltip width.
  ///
  /// `true` - `match_parent` width is interpreted as `wrap_content`. No way to achieve
  /// `match_parent` behavior.
  ///
  /// `false` - tooltips with `match_parent` width (default value for `DivBase.width`) will be
  /// streched to the full width of the window.
  public let useTooltipLegacyWidth: Bool

  /// Defines the default value for `DivText.autoEllipsize` property.
  /// Default value is `true`. It differs from other platforms where it is `false`.
  public let defaultTextAutoEllipsize: Bool

  /// Allows the usage of delayed trigger initialization in case the target div requires
  /// existence of nested objects (timers, tooltips, etc)
  ///
  /// `true` - `DivTriggerStorage.set` call initializes the triggers automatically,
  /// however this is **legacy** behaviour
  ///
  /// `false` - `DivTriggerStorage` requires you to call `set` and `initialize`
  /// methods before expecing it's correct functioning
  public let initializeTriggerOnSet: Bool

  /// Use cache for fonts adjusted by `font_feature_settings` property
  public let fontCacheEnabled: Bool

  /// Defines the `wght` value in font variation settings when either `font_weight` or
  /// `font_weight_value` is specified.
  public let variationFontWeightOverrideEnabled: Bool

  /// No effect: templates are always resolved by the untyped resolver.
  /// Kept for source compatibility.
  public let useUntypedTemplateResolver: Bool

  public let hideImagesWithoutUrl: Bool

  /// Groups child elements within their containers during VoiceOver traversal by default.
  /// Set to `false` to use the previous traversal order.
  public let groupAccessibilityChildren: Bool

  /// Creates an instance of `DivFlagsInfo` with VoiceOver grouping enabled.
  public init(
    useUrlHandlerForVisibilityActions: Bool = false,
    imageBlurPreferMetal: Bool = true,
    imageTintPreferMetal: Bool = true,
    useTooltipLegacyWidth: Bool = false,
    initializeTriggerOnSet: Bool = true,
    defaultTextAutoEllipsize: Bool = true,
    fontCacheEnabled: Bool = true,
    variationFontWeightOverrideEnabled: Bool = true,
    useUntypedTemplateResolver: Bool = false,
    hideImagesWithoutUrl: Bool = false
  ) {
    self.init(
      useUrlHandlerForVisibilityActions: useUrlHandlerForVisibilityActions,
      imageBlurPreferMetal: imageBlurPreferMetal,
      imageTintPreferMetal: imageTintPreferMetal,
      useTooltipLegacyWidth: useTooltipLegacyWidth,
      initializeTriggerOnSet: initializeTriggerOnSet,
      defaultTextAutoEllipsize: defaultTextAutoEllipsize,
      fontCacheEnabled: fontCacheEnabled,
      variationFontWeightOverrideEnabled: variationFontWeightOverrideEnabled,
      useUntypedTemplateResolver: useUntypedTemplateResolver,
      hideImagesWithoutUrl: hideImagesWithoutUrl,
      groupAccessibilityChildren: true
    )
  }

  /// Creates an instance of `DivFlagsInfo` with an explicit VoiceOver grouping setting.
  public init(
    useUrlHandlerForVisibilityActions: Bool = false,
    imageBlurPreferMetal: Bool = true,
    imageTintPreferMetal: Bool = true,
    useTooltipLegacyWidth: Bool = false,
    initializeTriggerOnSet: Bool = true,
    defaultTextAutoEllipsize: Bool = true,
    fontCacheEnabled: Bool = true,
    variationFontWeightOverrideEnabled: Bool = true,
    useUntypedTemplateResolver: Bool = false,
    hideImagesWithoutUrl: Bool = false,
    groupAccessibilityChildren: Bool
  ) {
    self.useUrlHandlerForVisibilityActions = useUrlHandlerForVisibilityActions
    self.imageBlurPreferMetal = imageBlurPreferMetal
    self.imageTintPreferMetal = imageTintPreferMetal
    self.useTooltipLegacyWidth = useTooltipLegacyWidth
    self.initializeTriggerOnSet = initializeTriggerOnSet
    self.defaultTextAutoEllipsize = defaultTextAutoEllipsize
    self.fontCacheEnabled = fontCacheEnabled
    self.variationFontWeightOverrideEnabled = variationFontWeightOverrideEnabled
    self.useUntypedTemplateResolver = useUntypedTemplateResolver
    self.hideImagesWithoutUrl = hideImagesWithoutUrl
    self.groupAccessibilityChildren = groupAccessibilityChildren
  }
}

extension DivFlagsInfo: Decodable {
  fileprivate enum CodingKeys: String, CodingKey {
    case useUrlHandlerForVisibilityActions
    case imageBlurPreferMetal
    case imageTintPreferMetal
    case useTooltipLegacyWidth
    case initializeTriggerOnSet
    case defaultTextAutoEllipsize
    case fontCacheEnabled
    case variationFontWeightOverrideEnabled
    case useUntypedTemplateResolver
    case hideImagesWithoutUrl
    case groupAccessibilityChildren
  }

  public init(from decoder: Decoder) throws {
    let container = try decoder.container(keyedBy: CodingKeys.self)

    self.useUrlHandlerForVisibilityActions = try container.decodeIfPresent(
      Bool.self,
      forKey: .useUrlHandlerForVisibilityActions
    ) ?? Self.default.useUrlHandlerForVisibilityActions

    self.imageBlurPreferMetal = try container.decodeIfPresent(
      Bool.self,
      forKey: .imageBlurPreferMetal
    ) ?? Self.default.imageBlurPreferMetal

    self.imageTintPreferMetal = try container.decodeIfPresent(
      Bool.self,
      forKey: .imageTintPreferMetal
    ) ?? Self.default.imageTintPreferMetal

    self.useTooltipLegacyWidth = try container.decodeIfPresent(
      Bool.self,
      forKey: .useTooltipLegacyWidth
    ) ?? Self.default.useTooltipLegacyWidth

    self.initializeTriggerOnSet = try container.decodeIfPresent(
      Bool.self,
      forKey: .initializeTriggerOnSet
    ) ?? Self.default.initializeTriggerOnSet

    self.defaultTextAutoEllipsize = try container.decodeIfPresent(
      Bool.self,
      forKey: .defaultTextAutoEllipsize
    ) ?? Self.default.defaultTextAutoEllipsize

    self.fontCacheEnabled = try container.decodeIfPresent(
      Bool.self,
      forKey: .fontCacheEnabled
    ) ?? Self.default.fontCacheEnabled

    self.variationFontWeightOverrideEnabled = try container.decodeIfPresent(
      Bool.self,
      forKey: .variationFontWeightOverrideEnabled
    ) ?? Self.default.variationFontWeightOverrideEnabled

    self.useUntypedTemplateResolver = try container.decodeIfPresent(
      Bool.self,
      forKey: .useUntypedTemplateResolver
    ) ?? Self.default.useUntypedTemplateResolver

    self.hideImagesWithoutUrl = try container.decodeIfPresent(
      Bool.self,
      forKey: .hideImagesWithoutUrl
    ) ?? Self.default.hideImagesWithoutUrl

    self.groupAccessibilityChildren = try container.decodeIfPresent(
      Bool.self,
      forKey: .groupAccessibilityChildren
    ) ?? Self.default.groupAccessibilityChildren
  }
}
