#if os(iOS)
import CoreGraphics
import Foundation
import UIKit
import VGSL

protocol DecoratingViewProtocol {}

extension DecoratingBlock {
  static func makeBlockView() -> BlockView {
    DecoratingView()
  }

  func isBestViewForReuse(_ view: BlockView) -> Bool {
    guard let view = view as? DecoratingView,
          let sourceBlock = view.model.source.value as? DecoratingBlock else {
      return false
    }

    return isPreceded(by: sourceBlock) || sourceBlock == self
  }

  func canConfigureBlockView(_ view: BlockView) -> Bool {
    guard let view = view as? DecoratingView else { return false }
    return view.childView.map(child.canConfigureBlockView) ?? false
  }

  func configureBlockView(
    _ view: BlockView,
    observer: ElementStateObserver?,
    overscrollDelegate: ScrollDelegate?,
    renderingDelegate: RenderingDelegate?
  ) {
    let view = view as! DecoratingView
    let model = DecoratingView.Model(
      child: child,
      backgroundColor: backgroundColor,
      highlightedBackgroundColor: highlightedBackgroundColor,
      actions: actions,
      actionAnimation: actionAnimation,
      doubleTapActions: doubleTapActions,
      longTapActions: longTapActions,
      pressStartActions: pressStartActions,
      pressEndActions: pressEndActions,
      hoverStartActions: hoverStartActions,
      hoverEndActions: hoverEndActions,
      boundary: boundary,
      border: border,
      childAlpha: childAlpha,
      blurEffect: blurEffect,
      blurIntensity: blurIntensity,
      paddings: paddings,
      source: Variable { [weak self] in self },
      visibilityParams: visibilityParams,
      tooltips: tooltips,
      accessibility: accessibilityElement,
      groupsAccessibilityChildren: groupsAccessibilityChildren,
      accessibilityCustomActions: accessibilityCustomActions,
      reuseId: reuseId,
      path: path,
      isFocused: isFocused,
      captureFocusOnAction: captureFocusOnAction
    )
    view.configure(
      model: model,
      observer: observer,
      overscrollDelegate: overscrollDelegate,
      renderingDelegate: renderingDelegate
    )
  }
}

extension DecoratingBlock {
  private func isPreceded(by block: DecoratingBlock) -> Bool {
    guard let selfPath = self.childPath,
          let blockPath = block.childPath else { return false }

    return selfPath == blockPath
  }
}

extension NonEmpty<[UserInterfaceAction]>? {
  fileprivate var hasPayload: Bool {
    switch self {
    case let .some(actions):
      !actions.filter { $0.payload != .empty }.isEmpty
    case .none:
      false
    }
  }
}

extension LongTapActions? {
  fileprivate var hasPayload: Bool {
    self?.hasPayload ?? false
  }
}

extension LongTapActions {
  fileprivate var hasPayload: Bool {
    switch self {
    case let .actions(actions):
      !actions.filter { $0.payload != .empty }.isEmpty
    case .contextMenu:
      false
    }
  }
}

private final class DecoratingView: UIControl, BlockViewProtocol, VisibleBoundsTrackingContainer,
  DecoratingViewProtocol {
  enum HighlightState {
    case normal
    case highlighted
  }

  struct Model: ReferenceEquatable {
    private final class Box {
      let child: UIViewRenderable & AnyObject
      let backgroundColor: Color
      let highlightedBackgroundColor: Color?
      let actions: NonEmptyArray<UserInterfaceAction>?
      let actionAnimation: ActionAnimation?
      let doubleTapActions: NonEmptyArray<UserInterfaceAction>?
      let longTapActions: LongTapActions?
      let pressStartActions: NonEmptyArray<UserInterfaceAction>?
      let pressEndActions: NonEmptyArray<UserInterfaceAction>?
      let hoverStartActions: NonEmptyArray<UserInterfaceAction>?
      let hoverEndActions: NonEmptyArray<UserInterfaceAction>?
      let boundary: BoundaryTrait
      let border: BlockBorder?
      let childAlpha: CGFloat
      let blurEffect: BlurEffect?
      let blurIntensity: CGFloat
      let paddings: EdgeInsets
      let source: Variable<AnyObject?>
      let visibilityParams: VisibilityParams?
      let tooltips: [BlockTooltip]
      let accessibility: AccessibilityElement?
      let groupsAccessibilityChildren: Bool
      let accessibilityCustomActions: [AccessibilityCustomAction]
      let reuseId: String?
      let path: UIElementPath?
      let isFocused: Bool?
      let captureFocusOnAction: Bool

      init(
        child: UIViewRenderable & AnyObject,
        backgroundColor: Color,
        highlightedBackgroundColor: Color?,
        actions: NonEmptyArray<UserInterfaceAction>?,
        actionAnimation: ActionAnimation?,
        doubleTapActions: NonEmptyArray<UserInterfaceAction>?,
        longTapActions: LongTapActions?,
        pressStartActions: NonEmptyArray<UserInterfaceAction>?,
        pressEndActions: NonEmptyArray<UserInterfaceAction>?,
        hoverStartActions: NonEmptyArray<UserInterfaceAction>?,
        hoverEndActions: NonEmptyArray<UserInterfaceAction>?,
        boundary: BoundaryTrait,
        border: BlockBorder?,
        childAlpha: CGFloat,
        blurEffect: BlurEffect?,
        blurIntensity: CGFloat,
        paddings: EdgeInsets,
        source: Variable<AnyObject?>,
        visibilityParams: VisibilityParams?,
        tooltips: [BlockTooltip],
        accessibility: AccessibilityElement?,
        groupsAccessibilityChildren: Bool,
        accessibilityCustomActions: [AccessibilityCustomAction],
        reuseId: String?,
        path: UIElementPath?,
        isFocused: Bool?,
        captureFocusOnAction: Bool
      ) {
        self.child = child
        self.backgroundColor = backgroundColor
        self.highlightedBackgroundColor = highlightedBackgroundColor
        self.actions = actions
        self.actionAnimation = actionAnimation
        self.doubleTapActions = doubleTapActions
        self.longTapActions = longTapActions
        self.pressStartActions = pressStartActions
        self.pressEndActions = pressEndActions
        self.hoverStartActions = hoverStartActions
        self.hoverEndActions = hoverEndActions
        self.boundary = boundary
        self.border = border
        self.childAlpha = childAlpha
        self.blurEffect = blurEffect
        self.blurIntensity = blurIntensity
        self.paddings = paddings
        self.source = source
        self.visibilityParams = visibilityParams
        self.tooltips = tooltips
        self.accessibility = accessibility
        self.groupsAccessibilityChildren = groupsAccessibilityChildren
        self.accessibilityCustomActions = accessibilityCustomActions
        self.reuseId = reuseId
        self.path = path
        self.isFocused = isFocused
        self.captureFocusOnAction = captureFocusOnAction
      }
    }

    private let box: Box

    var child: UIViewRenderable & AnyObject { box.child }
    var backgroundColor: Color { box.backgroundColor }
    var highlightedBackgroundColor: Color? { box.highlightedBackgroundColor }
    var actions: NonEmptyArray<UserInterfaceAction>? { box.actions }
    var actionAnimation: ActionAnimation? { box.actionAnimation }
    var doubleTapActions: NonEmptyArray<UserInterfaceAction>? { box.doubleTapActions }
    var longTapActions: LongTapActions? { box.longTapActions }
    var pressStartActions: NonEmptyArray<UserInterfaceAction>? { box.pressStartActions }
    var pressEndActions: NonEmptyArray<UserInterfaceAction>? { box.pressEndActions }
    var hoverStartActions: NonEmptyArray<UserInterfaceAction>? { box.hoverStartActions }
    var hoverEndActions: NonEmptyArray<UserInterfaceAction>? { box.hoverEndActions }
    var boundary: BoundaryTrait { box.boundary }
    var border: BlockBorder? { box.border }
    var childAlpha: CGFloat { box.childAlpha }
    var blurEffect: BlurEffect? { box.blurEffect }
    var blurIntensity: CGFloat { box.blurIntensity }
    var paddings: EdgeInsets { box.paddings }
    var source: Variable<AnyObject?> { box.source }
    var visibilityParams: VisibilityParams? { box.visibilityParams }
    var tooltips: [BlockTooltip] { box.tooltips }
    var accessibility: AccessibilityElement? { box.accessibility }
    var groupsAccessibilityChildren: Bool { box.groupsAccessibilityChildren }
    var accessibilityCustomActions: [AccessibilityCustomAction] { box.accessibilityCustomActions }
    var reuseId: String? { box.reuseId }
    var path: UIElementPath? { box.path }
    var isFocused: Bool? { box.isFocused }
    var captureFocusOnAction: Bool { box.captureFocusOnAction }

    var hasResponsiveUI: Bool {
      actions.hasPayload || longTapActions.hasPayload || doubleTapActions.hasPayload
    }

    var shouldHandleTap: Bool {
      actions != nil || longTapActions != nil || doubleTapActions != nil
    }

    var shouldHandleLongTap: Bool {
      longTapActions != nil
    }

    var shouldHandleDoubleTap: Bool {
      doubleTapActions != nil
    }

    var shouldHandlePress: Bool {
      pressStartActions != nil || pressEndActions != nil
    }

    var shouldHandleHover: Bool {
      hoverStartActions != nil || hoverEndActions != nil
    }

    var shouldHandleAnyAction: Bool {
      shouldHandleTap ||
        shouldHandleLongTap ||
        shouldHandleDoubleTap ||
        shouldHandlePress ||
        shouldHandleHover
    }

    init(
      child: UIViewRenderable & AnyObject,
      backgroundColor: Color,
      highlightedBackgroundColor: Color?,
      actions: NonEmptyArray<UserInterfaceAction>?,
      actionAnimation: ActionAnimation?,
      doubleTapActions: NonEmptyArray<UserInterfaceAction>?,
      longTapActions: LongTapActions?,
      pressStartActions: NonEmptyArray<UserInterfaceAction>?,
      pressEndActions: NonEmptyArray<UserInterfaceAction>?,
      hoverStartActions: NonEmptyArray<UserInterfaceAction>?,
      hoverEndActions: NonEmptyArray<UserInterfaceAction>?,
      boundary: BoundaryTrait,
      border: BlockBorder?,
      childAlpha: CGFloat,
      blurEffect: BlurEffect?,
      blurIntensity: CGFloat,
      paddings: EdgeInsets,
      source: Variable<AnyObject?>,
      visibilityParams: VisibilityParams?,
      tooltips: [BlockTooltip],
      accessibility: AccessibilityElement?,
      groupsAccessibilityChildren: Bool,
      accessibilityCustomActions: [AccessibilityCustomAction],
      reuseId: String?,
      path: UIElementPath?,
      isFocused: Bool?,
      captureFocusOnAction: Bool
    ) {
      self.box = Box(
        child: child,
        backgroundColor: backgroundColor,
        highlightedBackgroundColor: highlightedBackgroundColor,
        actions: actions,
        actionAnimation: actionAnimation,
        doubleTapActions: doubleTapActions,
        longTapActions: longTapActions,
        pressStartActions: pressStartActions,
        pressEndActions: pressEndActions,
        hoverStartActions: hoverStartActions,
        hoverEndActions: hoverEndActions,
        boundary: boundary,
        border: border,
        childAlpha: childAlpha,
        blurEffect: blurEffect,
        blurIntensity: blurIntensity,
        paddings: paddings,
        source: source,
        visibilityParams: visibilityParams,
        tooltips: tooltips,
        accessibility: accessibility,
        groupsAccessibilityChildren: groupsAccessibilityChildren,
        accessibilityCustomActions: accessibilityCustomActions,
        reuseId: reuseId,
        path: path,
        isFocused: isFocused,
        captureFocusOnAction: captureFocusOnAction
      )
    }
  }

  private struct BorderLayerConfig: Equatable {
    let size: CGSize
    let border: BlockBorder
    let boundary: BoundaryTrait
  }

  override var isHighlighted: Bool {
    didSet {
      guard oldValue != isHighlighted else {
        return
      }

      updateHighlightState(animated: true)
    }
  }

  override var isEnabled: Bool {
    didSet {
      guard oldValue != isEnabled else {
        return
      }

      updateHighlightState(animated: false)
    }
  }

  override class var layerClass: AnyClass { VisibilityTrackingLayer.self }

  private(set) var childView: BlockView?

  fileprivate var model: Model!

  private weak var observer: ElementStateObserver?
  private weak var renderingDelegate: RenderingDelegate?

  private var contextMenuDelegate: NSObjectProtocol?

  private var animationStartTime: Date?
  private let animationMinimalDuration: TimeInterval = 0.125
  private var pendingAnimationWorkItem: DispatchWorkItem?

  private var visibilityActionPerformers: VisibilityActionPerformers?

  private var isForwardingTouches = false
  private var hasFocused = false
  private var tapRecognizer: UITapGestureRecognizer? {
    didSet {
      oldValue.flatMap(removeGestureRecognizer(_:))
      tapRecognizer.flatMap(addGestureRecognizer(_:))
    }
  }

  private var doubleTapRecognizer: UITapGestureRecognizer? {
    didSet {
      oldValue.flatMap(removeGestureRecognizer(_:))
      doubleTapRecognizer.flatMap(addGestureRecognizer(_:))
    }
  }

  private var longPressRecognizer: UILongPressGestureRecognizer? {
    didSet {
      oldValue.flatMap(removeGestureRecognizer(_:))
      longPressRecognizer.flatMap(addGestureRecognizer(_:))
    }
  }

  private var hoverRecognizer: UIHoverGestureRecognizer? {
    didSet {
      oldValue.flatMap(removeGestureRecognizer(_:))
      hoverRecognizer.flatMap(addGestureRecognizer(_:))
    }
  }

  private var borderLayerConfig: BorderLayerConfig?

  private var borderLayer: CAShapeLayer? {
    didSet {
      guard oldValue !== borderLayer else { return }
      oldValue?.removeFromSuperlayer()
      if let borderLayer {
        borderLayer.zPosition = 1000
        layer.addSublayer(borderLayer)
      }
    }
  }

  private var blurView: BlurEffectView? {
    didSet {
      oldValue?.removeFromSuperview()
      if let blurView {
        blurView.isUserInteractionEnabled = false
        if let childView {
          insertSubview(blurView, belowSubview: childView)
        } else {
          addSubview(blurView)
        }

        if let oldValue {
          blurView.frame = oldValue.frame
        }
      }
    }
  }

  var isPendingLayout: Bool {
    (layer as? VisibilityTrackingLayer)?.isLayoutPending ?? false
  }

  var visibleBoundsTrackingSubviews: [VisibleBoundsTrackingView] { childView.asArray() }
  var effectiveBackgroundColor: UIColor? { backgroundColor }

  private var isViewOnWindow: Bool { window != nil }

  private var handlesTouches: Bool {
    model.shouldHandleAnyAction || model.actionAnimation != nil
  }

  private var highlightState: HighlightState {
    (isHighlighted || !isEnabled) && model.hasResponsiveUI
      ? .highlighted
      : .normal
  }

  private var hostResizeAnimation: CAAnimation? {
    ["position", "bounds.size", "bounds"]
      .lazy
      .compactMap { self.layer.animation(forKey: $0) }
      .first { $0.duration > 0 }
  }

  init() {
    super.init(frame: .zero)
    isExclusiveTouch = true
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) { fatalError("init(coder:) has not been implemented") }

  deinit {
    if model?.tooltips.isEmpty == false {
      renderingDelegate?.tooltipAnchorViewRemoved(anchorView: self)
    }
  }

  override func accessibilityActivate() -> Bool {
    guard let actions = model.actions?.asArray() else {
      // This view has no actions: forward activation to the child view.
      // This is necessary when this DecoratingView acts as a pure layout wrapper
      // (e.g., for margins) around an inner DecoratingView that holds the actual
      // actions. VoiceOver may probe accessibilityActivate() on a parent UIControl
      // to determine whether to announce "Double tap to activate" for its subtree.
      return childView?.accessibilityActivate() ?? false
    }
    captureFocusIfNeeded()
    actions.perform(sendingFrom: self)
    return true
  }

  override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
    let result = super.hitTest(point, with: event)
    if result === self {
      return model.shouldHandleAnyAction ? self : nil
    } else {
      return result
    }
  }

  override func layoutSubviews() {
    super.layoutSubviews()

    let boundary = model.boundary.makeInfo(for: bounds.size)
    let shouldMakeBorderLayer = boundary.layer != nil ||
      model.border?.shouldMakeBorderLayer(cornerRadius: boundary.radius) == true

    if let border = model.border, shouldMakeBorderLayer,
       updateBorderLayerIfNeeded(for: border) {
      // Clipping is done by the mask set in updateBorderLayerIfNeeded;
      // cornerRadius must not clip here.
      layer.cornerRadius = 0
      layer.borderColor = nil
      layer.borderWidth = 0
    } else {
      borderLayerConfig = nil
      borderLayer = nil
      layer.cornerRadius = boundary.radius
      layer.maskedCorners = boundary.corners
      layer.mask = boundary.layer
      addCornerRadiusAnimation()
      layer.borderColor = model.border?.color.cgColor
      layer.borderWidth = model.border?.width ?? 0
    }

    blurView?.frame = bounds

    checkTouchableArea()

    guard let view = childView else { return }

    var childFrame = bounds.inset(by: model.paddings)
    childFrame.size.width = max(0, childFrame.size.width)
    childFrame.size.height = max(0, childFrame.size.height)

    let currentTransform = view.transform
    view.transform = .identity
    view.frame = childFrame
    view.transform = currentTransform
  }

  override func didMoveToWindow() {
    updateVoiceOverFocus()
  }

  override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
    isForwardingTouches = !handlesTouches
    guard !isForwardingTouches else {
      next?.touchesBegan(touches, with: event)
      return
    }
    super.touchesBegan(touches, with: event)
    applyActionAnimation(state: .highlighted)
    model.pressStartActions?.asArray().perform(sendingFrom: self)
  }

  override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
    guard !isForwardingTouches else {
      next?.touchesMoved(touches, with: event)
      return
    }
    super.touchesMoved(touches, with: event)
  }

  override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
    guard !isForwardingTouches else {
      isForwardingTouches = false
      next?.touchesEnded(touches, with: event)
      return
    }
    super.touchesEnded(touches, with: event)
    applyActionAnimation(state: .normal)
    model.pressEndActions?.asArray().perform(sendingFrom: self)
  }

  override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
    guard !isForwardingTouches else {
      isForwardingTouches = false
      next?.touchesCancelled(touches, with: event)
      return
    }
    super.touchesCancelled(touches, with: event)
    applyActionAnimation(state: .normal)
    model.pressEndActions?.asArray().perform(sendingFrom: self)
  }

  func configure(
    model: Model,
    observer: ElementStateObserver?,
    overscrollDelegate: ScrollDelegate?,
    renderingDelegate: RenderingDelegate?
  ) {
    guard model != self.model
      || observer !== self.observer
      || self.renderingDelegate !== renderingDelegate else {
      return
    }
    let oldModel = self.model

    let shouldUpdateChildView = model.child !== self.model?.child
      || self.observer !== observer
      || self.renderingDelegate !== renderingDelegate

    if oldModel?.tooltips.isEmpty == false, model.tooltips.isEmpty {
      renderingDelegate?.tooltipAnchorViewRemoved(anchorView: self)
    }

    self.model = model
    self.observer = observer
    self.renderingDelegate = renderingDelegate

    if oldModel?.tooltips.isEmpty ?? true, !model.tooltips.isEmpty {
      renderingDelegate?.tooltipAnchorViewAdded(anchorView: self)
    }

    if oldModel?.blurEffect != model.blurEffect {
      blurView = model.blurEffect.map {
        BlurEffectView(
          effect: UIBlurEffect(style: $0.cast()),
          intensity: model.blurIntensity
        )
      }
    } else if oldModel?.blurIntensity != model.blurIntensity {
      blurView?.updateIntensity(model.blurIntensity)
    }

    backgroundColor = model.backgroundColor.systemColor
    if shouldUpdateChildView {
      childView = model.child.reuse(
        childView,
        observer: observer,
        overscrollDelegate: overscrollDelegate,
        renderingDelegate: renderingDelegate,
        superview: self
      )
    }

    updateContentBackgroundColor(animated: false)
    updateContentAlpha(animated: false)

    applyAccessibilityFromScratch(model.accessibility)
    model.actions?
      .forEach { applyAccessibility($0.accessibilityElement) }
    shouldGroupAccessibilityChildren = model.groupsAccessibilityChildren
    accessibilityCustomActions = model.accessibilityCustomActions.isEmpty
      ? nil
      : model.accessibilityCustomActions.map(makeUIAccessibilityCustomAction)

    if #available(iOS 17.0, *), EnvironmentVars.isUITesting {
      // Expose the child to XCTest without changing the wrapper's VoiceOver semantics.
      automationElements = accessibilityElementsHidden
        ? nil
        : childView.asArray()
    }

    hasFocused = oldModel?.isFocused == false && model.isFocused == true
    updateVoiceOverFocus()

    if oldModel?.visibilityParams != model.visibilityParams {
      if let visibilityParams = model.visibilityParams {
        visibilityActionPerformers = VisibilityActionPerformers(
          visibilityParams: visibilityParams,
          actionSender: self
        )
      } else {
        visibilityActionPerformers = nil
      }
    }

    configureRecognizers()

    interactions.forEach(removeInteraction)
    contextMenuDelegate = nil
    if let longTapActions = model.longTapActions,
       case let .contextMenu(contextMenu) = longTapActions {
      let delegate = ContextMenuDelegate(contextMenu: contextMenu, view: self)
      contextMenuDelegate = delegate
      addInteraction(UIContextMenuInteraction(delegate: delegate))
    }

    layer.masksToBounds = model.boundary.clipsToBounds

    setNeedsLayout()
  }

  func onVisibleBoundsChanged(from: CGRect, to: CGRect) {
    if let child = childView as? DelayedVisibilityActionView {
      child.visibilityAction = { [weak self] in
        guard let self else { return }
        onVisibleBoundsChangedInternal(from: from, to: to)
      }
    } else {
      onVisibleBoundsChangedInternal(from: from, to: to)
    }
  }

  /// Reuses the border layer and its clip mask across layout passes, updating
  /// them in place only when the size, border or boundary has changed. The
  /// mask shares the stroke's path: `cornerRadius` clips with a slightly
  /// different corner geometry and would trim the overflowing stroke to an
  /// uneven width.
  private func updateBorderLayerIfNeeded(for border: BlockBorder) -> Bool {
    let config = BorderLayerConfig(
      size: bounds.size,
      border: border,
      boundary: model.boundary
    )
    if config == borderLayerConfig {
      return borderLayer != nil
    }

    guard let params = model.boundary.makeBorderLayerParams(
      for: bounds.size,
      border: border
    ), let outlinePath = model.boundary.makeOutlinePath(for: bounds.size) else {
      borderLayerConfig = nil
      borderLayer = nil
      return false
    }

    borderLayerConfig = config

    let maskLayer = layer.mask as? CAShapeLayer ?? CAShapeLayer()
    let oldMaskPath = maskLayer.path
    CATransaction.begin()
    CATransaction.setDisableActions(true)
    maskLayer.path = outlinePath
    CATransaction.commit()
    if layer.mask !== maskLayer {
      layer.mask = maskLayer
    } else {
      addPathAnimation(to: maskLayer, from: oldMaskPath, to: outlinePath)
    }

    if let borderLayer {
      let oldPath = borderLayer.path
      CATransaction.begin()
      CATransaction.setDisableActions(true)
      params.apply(to: borderLayer)
      CATransaction.commit()
      addPathAnimation(to: borderLayer, from: oldPath, to: params.path)
    } else {
      borderLayer = params.makeLayer()
    }
    return true
  }

  /// `cornerRadius` isn't interpolated by UIView block animations
  private func addCornerRadiusAnimation() {
    guard let presentation = layer.presentation(),
          presentation.cornerRadius != layer.cornerRadius,
          let hostAnimation = hostResizeAnimation else {
      return
    }

    let animation = CABasicAnimation(keyPath: "cornerRadius")
    animation.fromValue = presentation.cornerRadius
    animation.toValue = layer.cornerRadius
    animation.duration = hostAnimation.duration
    animation.timingFunction = hostAnimation.timingFunction
    layer.add(animation, forKey: "cornerRadius")
  }

  /// `path` of a standalone shape layer isn't interpolated by UIView block
  /// animations
  private func addPathAnimation(
    to shapeLayer: CAShapeLayer,
    from oldPath: CGPath?,
    to newPath: CGPath
  ) {
    guard let oldPath,
          let hostAnimation = hostResizeAnimation else {
      return
    }

    let animation = CABasicAnimation(keyPath: "path")
    animation.fromValue = shapeLayer.presentation()?.path ?? oldPath
    animation.toValue = newPath
    animation.duration = hostAnimation.duration
    animation.timingFunction = hostAnimation.timingFunction
    shapeLayer.add(animation, forKey: "path")
  }

  private func configureRecognizers() {
    guard model.shouldHandleAnyAction else {
      tapRecognizer?.isEnabled = false
      doubleTapRecognizer?.isEnabled = false
      longPressRecognizer?.isEnabled = false
      hoverRecognizer?.isEnabled = false
      return
    }

    if tapRecognizer == nil {
      tapRecognizer = UITapGestureRecognizer(target: self, action: #selector(handleTap))
    }
    tapRecognizer?.cancelsTouchesInView = false
    tapRecognizer?.delegate = self

    if model.shouldHandleDoubleTap, doubleTapRecognizer == nil {
      let doubleTapRecognizer = UITapGestureRecognizer(target: self, action: #selector(handleTap))
      doubleTapRecognizer.numberOfTapsRequired = 2
      self.doubleTapRecognizer = doubleTapRecognizer
      tapRecognizer?.require(toFail: doubleTapRecognizer)
    }

    if model.shouldHandleLongTap, longPressRecognizer == nil {
      longPressRecognizer = UILongPressGestureRecognizer(
        target: self,
        action: #selector(handleLongPress)
      )
    }

    if model.shouldHandleHover, hoverRecognizer == nil {
      hoverRecognizer = UIHoverGestureRecognizer(
        target: self,
        action: #selector(handleHover)
      )
    }

    tapRecognizer?.isEnabled = model.shouldHandleTap
    doubleTapRecognizer?.isEnabled = model.shouldHandleDoubleTap
    longPressRecognizer?.isEnabled = model.shouldHandleLongTap
    hoverRecognizer?.isEnabled = model.shouldHandleHover
  }

  private func checkTouchableArea() {
    guard tapRecognizer != nil || doubleTapRecognizer != nil || longPressRecognizer != nil else {
      return
    }
    guard bounds.width > 0 && bounds.height > 0 else { return }
    if bounds.width < 44 || bounds.height < 44 {
      renderingDelegate?.reportRenderingError(
        message: "Touchable view is too small: \(bounds.size)",
        isWarning: true,
        path: model.path ?? UIElementPath("")
      )
    }
  }

  @objc private func handleTap(recognizer: UITapGestureRecognizer) {
    // Sometimes there are late touches that were performed before layout.
    // This breaks UX due to UIView reusing, so just skip them here.
    guard bounds.contains(recognizer.location(in: self)) else { return }
    captureFocusIfNeeded()
    let actions: [UserInterfaceAction]? = if recognizer === doubleTapRecognizer {
      model.doubleTapActions?.asArray()
    } else if recognizer === tapRecognizer {
      model.actions?.asArray()
    } else {
      []
    }
    actions?.perform(sendingFrom: self)
  }

  private func updateHighlightState(animated: Bool) {
    updateContentBackgroundColor(animated: animated)
  }

  private func applyActionAnimation(state: HighlightState) {
    let animated = true
    guard let actionAnimation = model.actionAnimation(for: state) else {
      return updateContentAlpha(animated: animated)
    }

    pendingAnimationWorkItem?.cancel()

    let startAnimation = DispatchWorkItem { [weak self] in
      self?.perform(actionAnimation, animated: animated) {
        self?.animationStartTime = nil
      }
      self?.animationStartTime = Date()
      self?.pendingAnimationWorkItem = nil
    }
    pendingAnimationWorkItem = startAnimation

    if let animationStartTime {
      let remainingTime: TimeInterval = max(
        0.0, animationMinimalDuration - Date().timeIntervalSince(animationStartTime)
      )

      DispatchQueue.main.asyncAfter(
        deadline: DispatchTime.now() + remainingTime,
        execute: startAnimation
      )

    } else {
      startAnimation.perform()
    }
  }

  private func updateContentAlpha(animated: Bool) {
    let alpha = highlightState.alpha
    let childAlpha = model.childAlpha
    let animations: Action = {
      self.childView?.alpha = alpha * childAlpha
    }

    if animated {
      UIView.animate(
        withDuration: contentAnimationDuration,
        animations: animations
      )
    } else {
      animations()
    }
  }

  private func updateContentBackgroundColor(animated: Bool) {
    let backgroundColor = model.backgroundColor(for: highlightState)

    let animations: Action = {
      self.backgroundColor = backgroundColor.systemColor
    }

    if animated {
      UIView.animate(
        withDuration: contentAnimationDuration,
        animations: animations
      )
    } else {
      animations()
    }
  }

  private func onVisibleBoundsChangedInternal(from: CGRect, to: CGRect) {
    passVisibleBoundsChanged(from: from, to: to)

    if model.visibilityParams != nil {
      visibilityActionPerformers?.onVisibleBoundsChanged(to: to, bounds: bounds)
    }
  }

  private func updateVoiceOverFocus() {
    guard hasFocused, isViewOnWindow else { return }

    UIAccessibility.post(notification: .layoutChanged, argument: self)
  }

  private func captureFocusIfNeeded() {
    if model.captureFocusOnAction {
      observer?.clearFocus()
    }
  }

  private func makeUIAccessibilityCustomAction(
    _ action: AccessibilityCustomAction
  ) -> UIAccessibilityCustomAction {
    UIAccessibilityCustomAction(name: action.name) { [weak self] _ in
      guard let self else { return false }
      captureFocusIfNeeded()
      action.actions.asArray().perform(sendingFrom: self)
      return true
    }
  }

  @objc private func handleHover(recognizer: UIHoverGestureRecognizer) {
    switch recognizer.state {
    case .began:
      model.hoverStartActions?.asArray().perform(sendingFrom: self)
    case .ended, .cancelled, .failed:
      model.hoverEndActions?.asArray().perform(sendingFrom: self)
    default:
      break
    }
  }
}

extension DecoratingView {
  @objc func handleLongPress(recognizer: UIGestureRecognizer) {
    guard recognizer.state == .began else {
      return
    }

    captureFocusIfNeeded()

    if let longTapActions = model.longTapActions {
      cancelTracking(with: nil)
      switch longTapActions {
      case let .actions(actions):
        actions.forEach { $0.perform(sendingFrom: self) }
      case .contextMenu:
        break
      }
    }
  }
}

extension DecoratingView {
  override func setOpacity(_ alpha: CGFloat) {
    guard let child = childView as? Self,
          model.childAlpha != 1 else {
      super.setOpacity(alpha)
      return
    }

    child.setOpacity(alpha)
  }
}

extension DecoratingView: TooltipAnchorView {
  var tooltips: [BlockTooltip] { model.tooltips }
  var path: UIElementPath? { model.path }
}

extension DecoratingView: UIGestureRecognizerDelegate {
  func gestureRecognizer(
    _ gestureRecognizer: UIGestureRecognizer,
    shouldRecognizeSimultaneouslyWith otherGestureRecognizer: UIGestureRecognizer
  ) -> Bool {
    gestureRecognizer === tapRecognizer &&
      otherGestureRecognizer is UIPanGestureRecognizer &&
      (otherGestureRecognizer.view as? TapControlScrollView)?.allowTapWhileScroll == true
  }
}

extension DecoratingView.HighlightState {
  var alpha: CGFloat {
    switch self {
    case .normal: 1
    case .highlighted: 0.5
    }
  }
}

extension DecoratingView.Model {
  fileprivate func backgroundColor(
    for highlightState: DecoratingView.HighlightState
  ) -> Color {
    switch highlightState {
    case .normal: backgroundColor
    case .highlighted: highlightedBackgroundColor ?? backgroundColor
    }
  }

  fileprivate func actionAnimation(
    for highlightState: DecoratingView.HighlightState
  ) -> [TransitioningAnimation]? {
    switch highlightState {
    case .normal:
      actionAnimation?.touchUp
    case .highlighted:
      actionAnimation?.touchDown
    }
  }
}

private let contentAnimationDuration = UIStyles.AnimationDuration.touchHighlighting

extension BlurEffect {
  fileprivate func cast() -> UIBlurEffect.Style {
    switch self {
    case .extraLight: .extraLight
    case .light: .light
    case .dark: .dark
    case .regular: .regular
    case .prominent: .prominent
    case .systemUltraThinMaterial: .systemUltraThinMaterial
    case .systemThinMaterial: .systemThinMaterial
    case .systemMaterial: .systemMaterial
    case .systemThickMaterial: .systemThickMaterial
    case .systemChromeMaterial: .systemChromeMaterial
    case .systemUltraThinMaterialLight: .systemUltraThinMaterialLight
    case .systemThinMaterialLight: .systemThinMaterialLight
    case .systemMaterialLight: .systemMaterialLight
    case .systemThickMaterialLight: .systemThickMaterialLight
    case .systemChromeMaterialLight: .systemChromeMaterialLight
    case .systemUltraThinMaterialDark: .systemUltraThinMaterialDark
    case .systemThinMaterialDark: .systemThinMaterialDark
    case .systemMaterialDark: .systemMaterialDark
    case .systemThickMaterialDark: .systemThickMaterialDark
    case .systemChromeMaterialDark: .systemChromeMaterialDark
    }
  }
}

private final class BlurEffectView: UIVisualEffectView {
  private let blurEffect: UIBlurEffect
  private var effectInterpolator: UIViewPropertyAnimator?

  init(effect: UIBlurEffect, intensity: CGFloat) {
    blurEffect = effect
    let intensity = Self.normalizeIntensity(intensity)
    super.init(effect: intensity == 1 ? effect : nil)

    guard intensity > 0, intensity < 1 else { return }
    updateIntensity(intensity)
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) { fatalError("init(coder:) has not been implemented") }

  deinit {
    if effectInterpolator?.state == .active {
      effectInterpolator?.stopAnimation(true)
    }
  }

  private static func normalizeIntensity(_ intensity: CGFloat) -> CGFloat {
    guard intensity.isFinite else { return 1 }
    return clamp(intensity, min: 0, max: 1)
  }

  func updateIntensity(_ intensity: CGFloat) {
    let intensity = Self.normalizeIntensity(intensity)
    if effectInterpolator == nil {
      effect = nil
      let blurEffect = self.blurEffect
      let animator = UIViewPropertyAnimator(duration: 1, curve: .linear) { [weak self] in
        self?.effect = blurEffect
      }
      effectInterpolator = animator
    }
    effectInterpolator?.fractionComplete = intensity
  }
}

// Keep requests pending until the delegate returns from this view's layoutSubviews.
// Descendant layout may still be pending: their parents assign their geometry.
// Core Animation may clear its own flag before invoking this view's delegate.
private final class VisibilityTrackingLayer: CALayer {
  private var pendingLayoutRequests: UInt = 0

  var isLayoutPending: Bool {
    pendingLayoutRequests > 0
  }

  override func setNeedsLayout() {
    pendingLayoutRequests += 1
    super.setNeedsLayout()
  }

  override func layoutSublayers() {
    let requestsToComplete = pendingLayoutRequests
    super.layoutSublayers()
    // Preserve requests made by the delegate during this layout pass.
    if pendingLayoutRequests == requestsToComplete {
      pendingLayoutRequests = 0
    }
  }
}

extension BlockBorder {
  // An opaque solid stroke on rounded corners is drawn via a border layer to
  // avoid a background-colored halo (see BoundaryTrait.makeBorderLayerParams).
  fileprivate func shouldMakeBorderLayer(cornerRadius: CGFloat) -> Bool {
    switch style {
    case .dashed: true
    case .solid: isSolidOpaque && cornerRadius > 0
    }
  }
}
#endif
