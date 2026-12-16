import DivKit
import LayoutKit

@MainActor
final class UITestLogReporter: @preconcurrency DivReporter, @preconcurrency DivExtensionHandler {
  let id = "uitest-log"

  private var events: [String] = []
  private var knownLogIds = Set<String>()

  func accept(div: DivBase, context: DivBlockModelingContext) {
    let resolver = context.expressionResolver
    let visibilityActions = div.visibilityActions ?? div.visibilityAction.map { [$0] } ?? []
    knownLogIds.formUnion(visibilityActions.compactMap { $0.resolveLogId(resolver) })
    knownLogIds.formUnion((div.disappearActions ?? []).compactMap { $0.resolveLogId(resolver) })
  }

  func reportAction(cardId _: DivCardID, info: DivActionInfo) {
    guard info.source == .visibility || info.source == .disappear else { return }
    events.append(info.logId)
  }

  func reportError(cardId _: DivCardID, error _: DivError) {}

  func logs() -> UITestLogSnapshot {
    return UITestLogSnapshot(
      events: events,
      knownLogIds: knownLogIds
    )
  }
}
