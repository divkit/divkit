#if os(iOS)
import UIKit

final class MarksLayer: CALayer {
  var firstThumbProgress: CGFloat = 0
  var secondThumbProgress: CGFloat = 0
  var configuration = MarksConfiguration.empty

  private var maxValue: CGFloat {
    configuration.modelConfiguration.maxValue
  }

  private var minValue: CGFloat {
    configuration.modelConfiguration.minValue
  }

  private var activeMark: MarksConfigurationModel.RoundedRectangle {
    configuration.modelConfiguration.activeMark
  }

  private var inactiveMark: MarksConfigurationModel.RoundedRectangle {
    configuration.modelConfiguration.inactiveMark
  }

  override init() {
    super.init()
    setProperties()
  }

  override init(layer: Any) {
    super.init(layer: layer)
    guard let markLayer = layer as? MarksLayer else {
      assertionFailure("unknown layer inside init(layer: Any)")
      return
    }
    configuration = markLayer.configuration
    setProperties()
  }

  @available(*, unavailable)
  required init?(coder _: NSCoder) {
    fatalError("init(coder:) has not been implemented")
  }

  override func draw(in ctx: CGContext) {
    renderMarks(in: ctx)

    if configuration.modelConfiguration.layoutDirection == .rightToLeft {
      self.transform = CATransform3DMakeScale(-1, 1, 1)
    } else {
      self.transform = CATransform3DMakeScale(1, 1, 1)
    }
  }

  private func setProperties() {
    needsDisplayOnBoundsChange = true
  }

  private func renderMarks(in ctx: CGContext) {
    let layout = SliderMarkLayout(
      minValue: minValue,
      maxValue: maxValue,
      marksStep: configuration.marksStep,
      availableWidth: bounds.width - configuration.horizontalInset,
      horizontalInset: configuration.horizontalInset,
      scale: max(contentsScale, 1),
      firstThumb: firstThumbProgress,
      secondThumb: secondThumbProgress,
      activeMarkWidth: activeMark == .empty ? nil : activeMark.size.width,
      inactiveMarkWidth: inactiveMark == .empty ? nil : inactiveMark.size.width
    )
    for position in layout.positions() {
      let mark = position.style == .active ? activeMark : inactiveMark
      mark.render(in: ctx, with: CGPoint(x: position.x, y: bounds.midY - mark.size.height / 2))
    }
  }
}

struct SliderMarkLayout {
  enum Style {
    case active
    case inactive
  }

  struct Position {
    let x: CGFloat
    let style: Style
    fileprivate let width: CGFloat
  }

  let minValue: CGFloat
  let maxValue: CGFloat
  let marksStep: CGFloat
  let availableWidth: CGFloat
  let horizontalInset: CGFloat
  let scale: CGFloat
  let firstThumb: CGFloat
  let secondThumb: CGFloat
  let activeMarkWidth: CGFloat?
  let inactiveMarkWidth: CGFloat?

  private var range: CGFloat {
    maxValue - minValue
  }

  private var activeOffsets: ClosedRange<CGFloat>? {
    let leftThumb = min(firstThumb, secondThumb).rounded(.up)
    let rightThumb = max(firstThumb, secondThumb).rounded(.down)
    let lower = secondThumb == minValue ? 0 : max(0, leftThumb - minValue)
    let upper = min(range, rightThumb - minValue)
    return lower <= upper ? lower...upper : nil
  }

  func positions() -> [Position] {
    var maxMarkWidth = max(activeMarkWidth ?? 0, inactiveMarkWidth ?? 0)
    guard range.isFinite, range > 0,
          availableWidth.isFinite, availableWidth >= 0,
          marksStep.isFinite, marksStep > 0,
          scale.isFinite, scale > 0,
          maxMarkWidth.isFinite, maxMarkWidth > 0 else {
      return []
    }

    if range / marksStep <= SliderModel.marksCountLimit {
      let regular = regularPositions(step: marksStep, pixelAligned: false)
      if zip(regular, regular.dropFirst()).allSatisfy({ hasClearPixel(between: $0.0, and: $0.1) }) {
        return appendingMaximum(to: regular, pixelAligned: false)
      }
      let maximumWidth = position(at: range, pixelAligned: false)?.width ?? 0
      maxMarkWidth = max(regular.lazy.map(\.width).max() ?? 0, maximumWidth)
    }

    let minimumSpacing = ((maxMarkWidth * scale).rounded(.up) + 1) / scale
    let spacing = availableWidth / range * marksStep
    let stepsPerMark = (minimumSpacing / spacing).rounded(.up)
    let displayStep = min(range, max(marksStep, stepsPerMark * marksStep))
    let aligned = regularPositions(step: displayStep, pixelAligned: true)
    var separated: [Position] = []
    for mark in aligned {
      if let previous = separated.last, !hasClearPixel(between: previous, and: mark) {
        continue
      }
      separated.append(mark)
    }

    let positions = appendingMaximum(to: separated, pixelAligned: true)
    if positions.isEmpty, inactiveMarkWidth == nil, let active = firstActivePosition() {
      return [active]
    }
    return positions
  }

  private func regularPositions(step: CGFloat, pixelAligned: Bool) -> [Position] {
    guard let lastIndex = Int(exactly: (range / step).rounded(.down)) else {
      return []
    }

    return (0...lastIndex).compactMap { index in
      let offset = CGFloat(index) * step
      return offset < range ? position(at: offset, pixelAligned: pixelAligned) : nil
    }
  }

  private func appendingMaximum(to positions: [Position], pixelAligned: Bool) -> [Position] {
    guard let maximum = position(at: range, pixelAligned: pixelAligned) else {
      return positions
    }

    // Keep the maximum even when it falls between regular ticks.
    var result = positions
    while let previous = result.last, !hasClearPixel(between: previous, and: maximum) {
      result.removeLast()
    }
    result.append(maximum)
    return result
  }

  private func firstActivePosition() -> Position? {
    guard let activeOffsets else {
      return nil
    }

    let offset = (activeOffsets.lowerBound / marksStep).rounded(.up) * marksStep
    guard activeOffsets.contains(offset) else {
      return nil
    }
    return position(at: offset, pixelAligned: true)
  }

  private func position(at offset: CGFloat, pixelAligned: Bool) -> Position? {
    let style: Style = activeOffsets?.contains(offset) == true ? .active : .inactive
    let markWidth = style == .active ? activeMarkWidth : inactiveMarkWidth
    guard let markWidth, markWidth > 0 else {
      return nil
    }

    let center = offset == range
      ? availableWidth
      : min(availableWidth, availableWidth / range * offset)
    let origin = center + (horizontalInset - markWidth) / 2
    let x = pixelAligned ? (origin * scale).rounded(.down) / scale : origin
    return Position(x: x, style: style, width: markWidth)
  }

  private func hasClearPixel(between previous: Position, and next: Position) -> Bool {
    let previousRightEdge = (previous.x * scale + previous.width * scale).rounded(.up)
    let nextLeftEdge = (next.x * scale).rounded(.down)
    return nextLeftEdge - previousRightEdge >= 1
  }
}

extension MarksConfigurationModel.RoundedRectangle {
  fileprivate func render(in ctx: CGContext, with origin: CGPoint = CGPoint(x: 0, y: 0)) {
    let rect = CGRect(origin: origin, size: size).insetBy(dx: borderWidth / 4, dy: borderWidth / 4)
    let radius = min(cornerRadius, rect.height / 2, rect.width / 2)
    let path = CGPath(
      roundedRect: rect,
      cornerWidth: radius,
      cornerHeight: radius,
      transform: nil
    )
    ctx.addPath(path)
    ctx.setLineWidth(borderWidth / 2)
    ctx.setStrokeColor(borderColor.cgColor)
    ctx.setFillColor(color.cgColor)
    ctx.closePath()
    ctx.drawPath(using: .fillStroke)
  }
}
#endif
