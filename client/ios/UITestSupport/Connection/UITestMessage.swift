import Foundation
import VGSL

enum UITestRequest: Codable {
  case divAction(JSONDictionary)
  case logs
  case snapshotRegion
}

enum UITestResponse: Codable, Sendable {
  enum SuccessResponse: Codable, Sendable {
    case divAction
    case logs(UITestLogSnapshot)
    case snapshotRegion(CGRect)
  }

  case success(SuccessResponse)
  case failure(String)
}

struct UITestLogSnapshot: Codable, Sendable, Equatable {
  let events: [String]
  let durations: [UITestLogDuration]
}

struct UITestLogDuration: Codable, Sendable, Equatable {
  let id: String
  let durationMilliseconds: Int
}
