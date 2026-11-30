#if os(iOS)
import UIKit

struct SystemTextScale: Sendable {
  let category: UIContentSizeCategory

  private let points: [(base: CGFloat, scaled: CGFloat)]

  @MainActor
  init(category: UIContentSizeCategory) {
    self.category = category
    guard category != .large else {
      points = []
      return
    }

    let styles: [(style: UIFont.TextStyle, size: CGFloat)] = [
      (.caption2, 11), (.caption1, 12), (.footnote, 13), (.subheadline, 15),
      (.callout, 16), (.body, 17), (.title3, 20), (.title2, 22),
      (.title1, 28), (.largeTitle, 34),
    ]

    let traits = UITraitCollection(preferredContentSizeCategory: category)

    var points: [(base: CGFloat, scaled: CGFloat)] = []
    for (style, base) in styles {
      let size = UIFont.preferredFont(forTextStyle: style, compatibleWith: traits).pointSize
      points.append((base, max(size, points.last?.scaled ?? 0)))
    }
    self.points = points
  }

  func scaledMagnitude(_ size: CGFloat) -> CGFloat {
    guard var lower = points.first else { return size }
    if size <= lower.base {
      return size / lower.base * lower.scaled
    }
    for upper in points.dropFirst() {
      if size <= upper.base {
        let fraction = (size - lower.base) / (upper.base - lower.base)
        return lower.scaled + fraction * (upper.scaled - lower.scaled)
      }
      lower = upper
    }
    return size / lower.base * lower.scaled
  }
}
#endif
