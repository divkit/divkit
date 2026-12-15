import DivKit
import LayoutKit

@MainActor
final class UITestLogReporter: @preconcurrency DivReporter, @preconcurrency DivExtensionHandler {
  let id = "uitest-log"

  private var events: [String] = []
  private var durationsByPath: [UIElementPath: [UITestLogDuration]] = [:]

  func accept(div: DivBase, context: DivBlockModelingContext) {
    let resolver = context.expressionResolver
    let visibilityActions = div.visibilityActions ?? div.visibilityAction.map { [$0] } ?? []
    var durations = logDurations(
      for: visibilityActions,
      resolver: resolver
    ) { action, resolver in
      action.resolveVisibilityDuration(resolver)
    }
    durations += logDurations(
      for: div.disappearActions ?? [],
      resolver: resolver
    ) { action, resolver in
      action.resolveDisappearDuration(resolver)
    }
    durationsByPath[context.path] = durations
  }

  func reportAction(cardId _: DivCardID, info: DivActionInfo) {
    guard info.source == .visibility || info.source == .disappear else { return }
    events.append(info.logId)
  }

  func reportError(cardId _: DivCardID, error _: DivError) {}

  func logs() -> UITestLogSnapshot {
    return UITestLogSnapshot(
      events: events,
      durations: durationsByPath.values.flatMap { $0 }
    )
  }

  private func logDurations<Action: DivSightAction>(
    for actions: [Action],
    resolver: ExpressionResolver,
    duration: (Action, ExpressionResolver) -> Int
  ) -> [UITestLogDuration] {
    actions.map { action in
      UITestLogDuration(
        id: action.resolveLogId(resolver) ?? "",
        durationMilliseconds: duration(action, resolver)
      )
    }
  }
}
