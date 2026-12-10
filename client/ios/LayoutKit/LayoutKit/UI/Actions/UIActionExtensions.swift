#if os(iOS)
import UIKit
#endif

extension UserInterfaceAction {
  #if os(iOS)
  public typealias ResponderType = UIResponder
  #else
  public typealias ResponderType = AnyObject
  #endif

  public func perform(sendingFrom sender: ResponderType) {
    #if os(iOS)
    AnalyticsTouchEvent(touchType: .click, path: path).sendFrom(sender)
    UIActionEvent(uiAction: self, originalSender: sender).sendFrom(sender)
    #endif
  }

  public func performLongPress(sendingFrom sender: ResponderType) {
    #if os(iOS)
    AnalyticsTouchEvent(touchType: .longPress, path: path).sendFrom(sender)
    UIActionEvent(uiAction: self, originalSender: sender).sendFrom(sender)
    #endif
  }
}

extension [UserInterfaceAction] {
  public func perform(sendingFrom sender: UserInterfaceAction.ResponderType) {
    #if os(iOS)
    forEach {
      AnalyticsTouchEvent(touchType: .click, path: $0.path).sendFrom(sender)
    }

    sendActions(from: sender)
    #endif
  }

  #if os(iOS)
  func performSwipe(sendingFrom sender: UIResponder) {
    forEach { AnalyticsSwipeEvent(path: $0.path).sendFrom(sender) }
    sendActions(from: sender)
  }

  private func sendActions(from sender: UIResponder) {
    map { UIActionEvent(uiAction: $0, originalSender: sender) }.sendFrom(sender)
  }
  #endif
}
