import CoreFoundation
import CoreMedia
@testable @_spi(Internal) import DivKit
@testable import LayoutKit
import Testing
import UIKit
import VGSL

let testCardId = DivCardID(rawValue: "test_card_id")

private let mode: TestMode = EnvironmentVars.isSnapshotsUpdateMode ? .update : .verify

private var customActionHandler: DivCustomActionHandling {
  SnapshotCustomActionHandler()
}

private struct SnapshotCustomActionHandler: DivCustomActionHandling {
  func handle(payload: DivDictionary, context: DivActionHandlingContext, sender _: AnyObject?) {
    guard let value = payload["value"] as? String else { return }
    context.variablesStorage.update(
      path: context.path,
      name: DivVariableName(rawValue: "external_variable"),
      value: value
    )
  }
}

@MainActor
final class SnapshotTestRunner {
  private typealias CheckAction = (_ view: UIView?) async throws -> Void

  private let file: JsonFile

  init(file: JsonFile) {
    self.file = file
  }

  func run(
    caseName: String,
    statesByElementId: [String: ElementState] = [:],
    extensions: [DivExtensionHandler] = []
  ) async throws {
    let jsonDict = try #require(readJson(path: file.absolutePath))
    let failOnParsingError = getFailOnParsingError(jsonDict)

    let divKitComponents = try DivKitComponents(
      customActionHandler: customActionHandler,
      extensionHandlers: extensions,
      fontProvider: SnapshotFontProvider(),
      imageHolderFactory: TestImageHolderFactory { Issue.record(Comment(rawValue: $0)) },
      layoutDirection: getLayoutDirection(jsonDict),
      reporter: failOnParsingError ? SnapshotTestReporter() : nil,
      textScaleProvider: getTextScaleProvider(jsonDict),
      playerFactory: StubPlayerFactory()
    )
    for (id, state) in statesByElementId {
      let paths = elementPaths(id: id, json: jsonDict)
      guard paths.count <= 1 else {
        Issue.record("Can not seed state: id '\(id)' is not unique in \(file.name)")
        continue
      }
      if let path = paths.first {
        divKitComponents.blockStateStorage.setState(path: path, state: state)
      }
    }

    divKitComponents.variablesStorage.append(
      variables: [DivVariableName(rawValue: "external_variable"): .string("initial")],
      triggerUpdate: false
    )

    let view = DivView(divKitComponents: divKitComponents)
    try await view.setSource(DivViewSource(
      kind: .json(jsonDict.getOptionalField("div_data") ?? jsonDict),
      cardId: testCardId
    ))

    if let steps = try loadSteps(dictionary: jsonDict) {
      for step in steps {
        try await run(step, in: view, components: divKitComponents, caseName: caseName)
      }
    } else {
      try await checkSnapshots(view: view, caseName: caseName)
    }
  }

  private func run(
    _ step: TestStep,
    in view: DivView,
    components: DivKitComponents,
    caseName: String
  ) async throws {
    switch step {
    case let .action(action):
      components.actionHandler.handle(
        action,
        path: testCardId.path,
        source: .tap,
        sender: nil
      )
    case let .wait(durationMs):
      try await Task.sleep(nanoseconds: durationMs * 1_000_000)
    case .verifyText, .verifySnapshot:
      break
    }

    components.flushUpdateActions()
    view.forceLayout()

    switch step {
    case let .verifyText(targetId, expectedText):
      try verifyText(expectedText, of: targetId, in: view)
    case let .verifySnapshot(name):
      let check: CheckAction = { additionalView in
        try await self.checkSnapshots(
          view: view,
          caseName: caseName,
          stepName: name,
          additionalView: additionalView
        )
      }
      let tooltipManager = components.tooltipManager as! DefaultTooltipManager
      try await tooltipsTestStepRun(manager: tooltipManager, check: check)
    case .action, .wait:
      break
    }
  }

  private func tooltipsTestStepRun(
    manager: DefaultTooltipManager,
    check: CheckAction
  ) async throws {
    let tooltip = await manager.currentTooltipView()
    return try await check(tooltip)
  }

  private func verifyText(_ expectedText: String, of targetId: String, in view: UIView) throws {
    let targetView = try #require(
      findView(withId: targetId, in: view),
      "No view with id '\(targetId)'"
    )
    let actualText = targetView.accessibilityLabel ?? (targetView as? UILabel)?.text
    #expect(actualText == expectedText, "Text mismatch for id '\(targetId)'")
  }

  private func findView(withId id: String, in view: UIView) -> UIView? {
    if view.accessibilityIdentifier == id {
      return view
    }
    for subview in view.subviews {
      if let found = findView(withId: id, in: subview) {
        return found
      }
    }
    return nil
  }

  private func getLayoutDirection(
    _ json: [String: any Sendable]
  ) -> UserInterfaceLayoutDirection {
    let configuration = try? json.getField("configuration") as [String: any Sendable]
    guard configuration?["layout_direction"] as? String == "rtl" else {
      return .leftToRight
    }
    return .rightToLeft
  }

  private func getTextScaleProvider(
    _ json: [String: any Sendable]
  ) throws -> DivTextScaleProvider? {
    let configuration: [String: any Sendable]? = try json.getOptionalField("configuration")
    guard let value = configuration?["font_scale"] else { return nil }

    let number = try #require(value as? NSNumber, "font_scale must be a positive finite number")
    let factor = CGFloat(number.doubleValue)
    try #require(
      CFGetTypeID(number) != CFBooleanGetTypeID() && factor.isFinite && factor > 0,
      "font_scale must be a positive finite number"
    )
    return SnapshotTextScaleProvider(factor: factor)
  }

  private func getFailOnParsingError(
    _ json: [String: any Sendable]
  ) -> Bool {
    let configuration = try? json.getField("configuration") as [String: any Sendable]
    return configuration?["fail_on_parsing_error"] as? Bool ?? true
  }

  private func loadSteps(
    dictionary: [String: any Sendable]
  ) throws -> [TestStep]? {
    guard dictionary["steps"] != nil else {
      return nil
    }

    let stepDictionaries: [[String: any Sendable]] = try dictionary.getField("steps")
    var steps: [TestStep] = []

    for stepDictionary in stepDictionaries {
      let type: String = try stepDictionary.getField("type")

      switch type {
      case "div_action":
        let actionDictionary: [String: any Sendable] = try stepDictionary.getField("action")
        let action = try DivTemplates.empty.parseValue(
          type: DivAction.self,
          from: actionDictionary
        ).unwrap()
        steps.append(.action(action))
      case "wait":
        let durationMs: Int64 = try stepDictionary.getField("duration_ms")
        guard durationMs >= 0, durationMs <= Int64.max / 1_000_000 else {
          throw TestStepParsingError.invalidWaitDuration(durationMs)
        }
        steps.append(.wait(UInt64(durationMs)))
      case "verify_snapshot":
        let name: String = try stepDictionary.getField("name")
        steps.append(.verifySnapshot(name: name))
      case "verify_text":
        let target: [String: any Sendable] = try stepDictionary.getField("target")
        let targetType: String = try target.getField("type")
        guard targetType == "div_id" else {
          throw TestStepParsingError.unsupportedTargetType(targetType)
        }
        let targetId: String = try target.getField("id")
        let expectedText: String = try stepDictionary.getField("text")
        steps.append(.verifyText(targetId: targetId, expectedText: expectedText))
      default:
        throw TestStepParsingError.unsupportedType(type)
      }
    }

    return steps
  }

  private func checkSnapshots(
    view: DivView,
    caseName: String,
    stepName: String? = nil,
    additionalView: UIView? = nil
  ) async throws {
    for _ in 0..<2 {
      view.layoutIfNeeded()
      await Task.yield()
    }

    let screen = Screen.makeForScale(UIScreen.main.scale)
    let cardSize = view.cardSize?.sizeFor(parentViewSize: screen.size) ?? .zero
    view.frame = CGRect(origin: .zero, size: cardSize)

    let testView = {
      if let additionalView {
        let testView = UIView()
        testView.addSubview(view)
        testView.addSubview(additionalView)

        testView.frame.origin = view.frame.origin
        testView.frame.size = view.frame.size.max(
          size: additionalView.frame.size
        )
        return testView
      } else {
        return view
      }
    }()

    let nonEmptyView: UIView
    if testView.bounds.isEmpty {
      let label = UILabel()
      label.text = "<empty view>"
      label.frame = CGRect(origin: .zero, size: label.intrinsicContentSize)
      nonEmptyView = label
    } else {
      nonEmptyView = testView
    }

    try SnapshotTestKit.compareSnapshot(
      #require(nonEmptyView.makeSnapshot()),
      referenceFileUrl: referenceFileUrl(screen: screen, caseName: caseName, stepName: stepName),
      mode: mode
    )
  }

  private func referenceFileUrl(
    screen: Screen,
    caseName: String,
    stepName: String?
  ) -> URL {
    var stepDescription = ""
    if let stepName {
      stepDescription = "_" + stepName
    }
    return URL(fileURLWithPath: ReferenceSet.referenceSnapshotsPath, isDirectory: true)
      .appendingPathComponent(file.subdirectory)
      .appendingPathComponent(
        "\(caseName)_\(Int(screen.size.width))@\(Int(screen.scale))x\(stepDescription).png",
        isDirectory: false
      )
  }
}

private final class SnapshotTextScaleProvider: DivTextScaleProvider {
  private let factor: CGFloat

  init(factor: CGFloat) {
    self.factor = factor
  }

  func scaledValue(for size: CGFloat) -> CGFloat {
    size * factor
  }

  @MainActor
  func addObserver(_: @escaping @MainActor @Sendable () -> Void) -> Disposable {
    .empty
  }
}

private struct SnapshotTestReporter: DivReporter {
  func reportError(cardId _: DivCardID, error: DivError) {
    if error.kind == .deserialization {
      Issue.record(Comment(rawValue: error.prettyMessage))
    }
  }
}

@MainActor
private struct StubPlayerFactory: @MainActor PlayerFactory {
  func makePlayer(data _: VideoData?, config _: PlaybackConfig?) -> Player {
    StubPlayer()
  }

  func makePlayerView() -> PlayerView {
    StubPlayerView()
  }
}

private struct StubPlayer: Player {
  var signal: Signal<PlayerEvent> { .empty }

  func set(data _: VideoData, config _: PlaybackConfig) {}
  func play() {}
  func pause() {}
  func set(isMuted _: Bool) {}
  func seek(to _: CMTime) {}
}

private final class StubPlayerView: UIView, @MainActor PlayerView {
  func attach(player _: Player) {}
  func onVisibleBoundsChanged(from _: CGRect, to _: CGRect) {}
}

/// Repeats the path DivKit builds while modeling a card: every div contributes its id
/// (or its type when there is no id), and every item of a container contributes its index.
/// The state has to be stored under the exact path, otherwise the element does not see it.
/// Every match is returned, so that an id shared by several elements does not silently
/// seed an arbitrary one of them.
private func elementPaths(id: String, json: [String: Any]) -> [UIElementPath] {
  func find(div: [String: Any], path: UIElementPath, into paths: inout [UIElementPath]) {
    let divId = div["id"] as? String
    guard let segment = divId ?? div["type"] as? String else {
      return
    }
    let divPath = path + segment
    if divId == id {
      paths.append(divPath)
    }
    let items = div["items"] as? [[String: Any]] ?? []
    for (index, item) in items.enumerated() {
      find(div: item, path: divPath + String(index), into: &paths)
    }
  }

  let divData = json["div_data"] as? [String: Any] ?? json
  let card = divData["card"] as? [String: Any] ?? divData
  let states = card["states"] as? [[String: Any]] ?? []
  var paths = [UIElementPath]()
  for state in states {
    guard let div = state["div"] as? [String: Any],
          let stateId = state["state_id"] else {
      continue
    }
    find(div: div, path: testCardId.path + "\(stateId)", into: &paths)
  }
  return paths
}

private func readJson(path: String) -> [String: any Sendable]? {
  guard let data = FileManager.default.contents(atPath: path) else {
    return nil
  }
  return (try? JSONSerialization.jsonObject(with: data)) as? [String: any Sendable]
}

private enum TestStep: Sendable {
  case action(DivActionBase)
  case wait(UInt64)
  case verifyText(targetId: String, expectedText: String)
  case verifySnapshot(name: String)
}

private enum TestStepParsingError: Error {
  case invalidWaitDuration(Int64)
  case unsupportedTargetType(String)
  case unsupportedType(String)
}

extension CGSize {
  fileprivate func max(size: CGSize) -> CGSize {
    CGSize(
      width: Swift.max(width, size.width),
      height: Swift.max(height, size.height)
    )
  }
}
