#if os(iOS)
import CoreGraphics
@testable import LayoutKit
import Testing
import UIKit
import VGSL

@MainActor
@Suite
struct SliderViewLayoutTests {
  @Test
  func denseMarksKeepTransparentGapsBetweenRenderedTicks() {
    let layerSize = CGSize(width: 280, height: 40)
    let markWidth: CGFloat = 8
    let layer = makeMarksLayer(
      size: layerSize,
      values: 0...300,
      firstThumb: 100,
      activeMark: makeMark(width: markWidth, color: .yellow),
      inactiveMark: makeMark(width: markWidth, color: .gray)
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize)
    let activeOpaqueRuns = fullyOpaqueRunMetrics(alpha[12..<94])
    let inactiveOpaqueRuns = fullyOpaqueRunMetrics(alpha[94..<268])

    #expect(activeOpaqueRuns.count > 1)
    #expect(inactiveOpaqueRuns.count > 1)
    #expect(activeOpaqueRuns.longest <= Int(markWidth))
    #expect(inactiveOpaqueRuns.longest <= Int(markWidth))
  }

  @Test
  func tickPositionsAdvanceForLargeMinimumValue() {
    let minValue = CGFloat(Int64(1) << 60)
    let positions = SliderMarkLayout(
      minValue: minValue,
      maxValue: minValue + 256,
      marksStep: 1,
      availableWidth: 248,
      horizontalInset: 32,
      scale: 1,
      firstThumb: minValue,
      secondThumb: minValue,
      activeMarkWidth: 8,
      inactiveMarkWidth: 8
    ).positions()

    #expect(positions.count == 26)
    #expect(positions.first?.x == 12)
    #expect(positions.last?.x == 260)
  }

  @Test
  func unusedInactiveMarkWidthDoesNotThinActiveTicks() {
    let positions = SliderMarkLayout(
      minValue: 0,
      maxValue: 20,
      marksStep: 1,
      availableWidth: 248,
      horizontalInset: 32,
      scale: 1,
      firstThumb: 20,
      secondThumb: 0,
      activeMarkWidth: 1,
      inactiveMarkWidth: 20
    ).positions()

    #expect(positions.count == 21)
    #expect(positions.allSatisfy { $0.style == .active })
  }

  @Test
  func markSpacingEqualToMarkWidthLeavesClearPixels() {
    let layerSize = CGSize(width: 280, height: 40)
    let mark = MarksConfigurationModel.RoundedRectangle(
      size: CGSize(width: 1, height: 8),
      cornerRadius: 0,
      color: .black,
      borderWidth: 0,
      borderColor: .clear
    )
    let layer = makeMarksLayer(
      size: layerSize,
      values: 0...248,
      firstThumb: 100,
      activeMark: mark,
      inactiveMark: mark
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize)
    let runs = fullyOpaqueRunMetrics(alpha[15..<265])

    #expect(runs.count > 1)
    #expect(runs.longest == 1)
    #expect(Array(alpha[101..<104]) == [.max, 0, .max])
  }

  @Test
  func denseActiveOnlyMarksKeepATickBetweenNearbyThumbs() {
    let layerSize = CGSize(width: 280, height: 40)
    let layer = makeMarksLayer(
      size: layerSize,
      values: 0...300,
      firstThumb: 45,
      secondThumb: 50,
      activeMark: makeMark(width: 8, color: .yellow),
      inactiveMark: .empty
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize)
    let activeTrack = alpha[49..<61]

    #expect(fullyOpaqueRunMetrics(activeTrack).count == 1)
    #expect(alpha[..<49].allSatisfy { $0 == 0 })
    #expect(alpha[61...].allSatisfy { $0 == 0 })
  }

  @Test(arguments: [45...46, 301...305])
  func denseActiveOnlyMarksRequireATickInTheSliderDomain(thumbs: ClosedRange<Int>) {
    let layout = SliderMarkLayout(
      minValue: 0,
      maxValue: 300,
      marksStep: 4,
      availableWidth: 248,
      horizontalInset: 32,
      scale: 1,
      firstThumb: CGFloat(thumbs.lowerBound),
      secondThumb: CGFloat(thumbs.upperBound),
      activeMarkWidth: 8,
      inactiveMarkWidth: nil
    )

    #expect(layout.positions().isEmpty)
  }

  @Test
  func markSpacingKeepsPixelGapAtRoundingBoundary() {
    let layerSize = CGSize(width: 112, height: 40)
    let horizontalInset: CGFloat = 32
    let markWidth: CGFloat = 8
    let layer = MarksLayer()
    layer.contentsScale = 1
    layer.bounds = CGRect(origin: .zero, size: layerSize)
    layer.firstThumbProgress = 50
    layer.secondThumbProgress = 0
    layer.configuration = MarksConfiguration(
      modelConfiguration: MarksConfigurationModel(
        minValue: 0,
        maxValue: 100,
        activeMark: makeMark(width: markWidth, color: .yellow),
        inactiveMark: makeMark(width: markWidth, color: .gray),
        layoutDirection: .leftToRight
      ),
      horizontalInset: horizontalInset,
      marksStep: 1
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize)
    let opaqueRuns = fullyOpaqueRunMetrics(alpha[12..<100])

    #expect(opaqueRuns.count == 9)
    #expect(opaqueRuns.longest <= Int(markWidth))
  }

  @Test
  func offGridMaximumMarkIsRendered() {
    let layerSize = CGSize(width: 280, height: 40)
    let horizontalInset: CGFloat = 32
    let inactiveMarkWidth: CGFloat = 8
    let layer = MarksLayer()
    layer.bounds = CGRect(origin: .zero, size: layerSize)
    layer.firstThumbProgress = 300
    layer.secondThumbProgress = 0
    layer.configuration = MarksConfiguration(
      modelConfiguration: MarksConfigurationModel(
        minValue: 0,
        maxValue: 301,
        activeMark: makeMark(width: 2, color: .yellow),
        inactiveMark: makeMark(width: inactiveMarkWidth, color: .gray),
        layoutDirection: .leftToRight
      ),
      horizontalInset: horizontalInset,
      marksStep: 1
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize)
    let endpointSampleX = Int(
      layerSize.width - (horizontalInset - inactiveMarkWidth) / 2 - 2
    )

    #expect(alpha[endpointSampleX] > 0)
  }

  @Test
  func spacedMarksKeepSubpixelPositions() {
    let layerSize = CGSize(width: 44, height: 8)
    let scale: CGFloat = 3
    let mark = MarksConfigurationModel.RoundedRectangle(
      size: CGSize(width: 1, height: 6),
      cornerRadius: 0,
      color: .black,
      borderWidth: 0,
      borderColor: .clear
    )
    let layer = MarksLayer()
    layer.contentsScale = scale
    layer.bounds = CGRect(origin: .zero, size: layerSize)
    layer.firstThumbProgress = 3.75
    layer.configuration = MarksConfiguration(
      modelConfiguration: MarksConfigurationModel(
        minValue: 0,
        maxValue: 16,
        activeMark: mark,
        inactiveMark: mark,
        layoutDirection: .leftToRight
      ),
      horizontalInset: 4,
      marksStep: 1
    )

    let alpha = renderCenterAlpha(of: layer, size: layerSize, scale: scale)

    #expect(alpha[3] == 0)
    #expect(alpha[4] > 0 && alpha[4] < .max)
    #expect(Array(alpha[5..<7]) == [.max, .max])
    #expect(alpha[7] > 0 && alpha[7] < .max)
    #expect(alpha[8] == 0)
    #expect(Array(alpha[11..<16]) == [0, .max, .max, .max, 0])
    #expect(Array(alpha[41..<46]) == [0, .max, .max, .max, 0])
  }

  @Test(
    arguments: [UserInterfaceLayoutDirection.leftToRight, .rightToLeft],
    [4, 3, -996]
  )
  func degenerateRangeKeepsFiniteFramesAndLeadingThumb(
    direction: UserInterfaceLayoutDirection,
    maxValue: Int
  ) {
    let model = makeDegenerateSliderModel(direction: direction, maxValue: maxValue)
    #expect(model.ranges.isEmpty)
    let view = SliderView()
    view.frame = CGRect(x: 0, y: 0, width: 200, height: 40)
    view.setSliderModel(model)
    view.layoutIfNeeded()

    expectFiniteFrames(in: view)

    let rangeViews = view.subviews
      .filter { !($0 is BlockView) && !($0 is MarksView) }
      .flatMap(\.subviews)
    #expect(rangeViews.isEmpty)
    #expect(model.firstThumb.value.value == 4)
    #expect(model.secondThumb?.value.value == 4)

    let thumbs = view.subviews.compactMap { $0 as? BlockView }
    #expect(thumbs.count == 2)
    for thumb in thumbs {
      switch direction {
      case .leftToRight:
        #expect(thumb.frame.minX.isApproximatelyEqualTo(0))
      case .rightToLeft:
        #expect(thumb.frame.maxX.isApproximatelyEqualTo(view.bounds.width))
      @unknown default:
        Issue.record("Unknown layout direction")
      }
    }

    if let marksView = view.subviews.first(where: { $0 is MarksView }),
       marksView.bounds.width > 0,
       marksView.bounds.height > 0 {
      let renderer = UIGraphicsImageRenderer(bounds: marksView.bounds)
      _ = renderer.image { context in
        marksView.layer.render(in: context.cgContext)
      }
    }
  }
}

private func renderPixels(of layer: CALayer, size: CGSize, scale: CGFloat = 1) -> [UInt8] {
  let width = Int(size.width * scale)
  let height = Int(size.height * scale)
  let bytesPerPixel = 4
  let bytesPerRow = width * bytesPerPixel
  var pixels = [UInt8](repeating: 0, count: bytesPerRow * height)
  pixels.withUnsafeMutableBytes { buffer in
    let context = CGContext(
      data: buffer.baseAddress,
      width: width,
      height: height,
      bitsPerComponent: 8,
      bytesPerRow: bytesPerRow,
      space: CGColorSpaceCreateDeviceRGB(),
      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    )!
    context.scaleBy(x: scale, y: scale)
    layer.draw(in: context)
  }
  return pixels
}

private func renderCenterAlpha(
  of layer: CALayer,
  size: CGSize,
  scale: CGFloat = 1
) -> [UInt8] {
  let pixels = renderPixels(of: layer, size: size, scale: scale)
  let width = Int(size.width * scale)
  let bytesPerPixel = 4
  let rowOffset = Int(size.height * scale) / 2 * width * bytesPerPixel
  return (0..<width).map { pixels[rowOffset + $0 * bytesPerPixel + 3] }
}

private func fullyOpaqueRunMetrics(_ alpha: ArraySlice<UInt8>) -> (count: Int, longest: Int) {
  var count = 0
  var currentRun = 0
  var longestRun = 0
  for opacity in alpha {
    if opacity < .max {
      currentRun = 0
    } else {
      if currentRun == 0 {
        count += 1
      }
      currentRun += 1
      longestRun = max(longestRun, currentRun)
    }
  }
  return (count, longestRun)
}

@MainActor
private func makeMarksLayer(
  size: CGSize,
  values: ClosedRange<CGFloat>,
  firstThumb: CGFloat,
  secondThumb: CGFloat = 0,
  activeMark: MarksConfigurationModel.RoundedRectangle,
  inactiveMark: MarksConfigurationModel.RoundedRectangle
) -> MarksLayer {
  let layer = MarksLayer()
  layer.contentsScale = 1
  layer.bounds = CGRect(origin: .zero, size: size)
  layer.firstThumbProgress = firstThumb
  layer.secondThumbProgress = secondThumb
  layer.configuration = MarksConfiguration(
    modelConfiguration: MarksConfigurationModel(
      minValue: values.lowerBound,
      maxValue: values.upperBound,
      activeMark: activeMark,
      inactiveMark: inactiveMark,
      layoutDirection: .leftToRight
    ),
    horizontalInset: 32,
    marksStep: 1
  )
  return layer
}

private func makeMark(
  width: CGFloat,
  color: Color
) -> MarksConfigurationModel.RoundedRectangle {
  MarksConfigurationModel.RoundedRectangle(
    size: CGSize(width: width, height: 8),
    cornerRadius: 4,
    color: color,
    borderWidth: 2,
    borderColor: .white
  )
}

@MainActor
private func expectFiniteFrames(in view: UIView) {
  for subview in view.subviews {
    #expect(subview.frame.origin.x.isFinite)
    #expect(subview.frame.origin.y.isFinite)
    #expect(subview.frame.size.width.isFinite)
    #expect(subview.frame.size.height.isFinite)
    expectFiniteFrames(in: subview)
  }
}

private func makeDegenerateSliderModel(
  direction: UserInterfaceLayoutDirection,
  maxValue: Int
) -> SliderModel {
  let thumbSize = CGSize(width: 24, height: 24)
  let thumb = { (name: String, value: Int) in
    SliderModel.ThumbModel(
      block: SeparatorBlock(),
      value: Binding(name: name, value: Property(initialValue: value)),
      size: thumbSize,
      offset: .zero
    )
  }
  let track = SeparatorBlock()
  return SliderModel(
    firstThumb: thumb("first", 15),
    secondThumb: thumb("second", -3),
    minValue: 4,
    maxValue: maxValue,
    marksConfiguration: MarksConfigurationModel(
      minValue: 4,
      maxValue: CGFloat(maxValue),
      activeMark: MarksConfigurationModel.RoundedRectangle(
        size: CGSize(width: 4, height: 4),
        cornerRadius: 2,
        color: .black,
        borderWidth: 0,
        borderColor: .clear
      ),
      inactiveMark: MarksConfigurationModel.RoundedRectangle(
        size: CGSize(width: 4, height: 4),
        cornerRadius: 2,
        color: .gray,
        borderWidth: 0,
        borderColor: .clear
      ),
      layoutDirection: direction
    ),
    ranges: [
      SliderModel.RangeModel(
        start: 0,
        end: 10,
        margins: .zero,
        activeTrack: track,
        inactiveTrack: track
      ),
    ],
    layoutDirection: direction,
    path: UIElementPath("slider"),
    isEnabled: true,
    pressStartActions: [],
    pressEndActions: []
  )
}
#endif
