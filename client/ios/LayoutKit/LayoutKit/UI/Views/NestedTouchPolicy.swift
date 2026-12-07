enum NestedTouchPolicy {
  struct Ancestor {
    let scrollsVertically: Bool
    let scrollsHorizontally: Bool
    let galleryDirection: ScrollDirection?
  }

  enum Decision {
    case gallery
    case galleryAndAncestor
  }

  static func decision(
    direction: ScrollDirection,
    canScrollAlongAxis: Bool,
    ancestor: Ancestor
  ) -> Decision? {
    guard canScrollAlongAxis,
          direction.isHorizontal ? ancestor.scrollsVertically : ancestor.scrollsHorizontally
    else { return nil }

    if let galleryDirection = ancestor.galleryDirection {
      return galleryDirection == direction ? nil : .galleryAndAncestor
    }

    // A host scroll view can participate as the vertical parent of a horizontal gallery.
    return direction.isHorizontal ? .gallery : nil
  }
}
