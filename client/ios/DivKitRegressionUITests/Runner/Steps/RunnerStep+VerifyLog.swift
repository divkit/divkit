import Foundation

extension RunnerStep {
  struct VerifyLog: Decodable {
    let id: String
    let count: Int?

    private enum CodingKeys: String, CodingKey {
      case id
      case count
    }

    init(from decoder: Decoder) throws {
      let container = try decoder.container(keyedBy: CodingKeys.self)
      id = try container.decode(String.self, forKey: .id)
      count = try container.decodeIfPresent(Int.self, forKey: .count)
      if let count, count < 0 {
        throw DecodingError.dataCorruptedError(
          forKey: .count,
          in: container,
          debugDescription: "verify_log count must be nonnegative"
        )
      }
    }
  }
}

extension RunnerExecutor {
  func execute(_ step: RunnerStep.VerifyLog) async throws {
    let snapshot = try await connection.logs()
    guard snapshot.knownLogIds.contains(step.id) else {
      throw VerifyLogError.unknownId(id: step.id)
    }
    let actual = snapshot.events.filter { $0 == step.id }.count
    guard step.count.map({ actual == $0 }) ?? (actual > 0) else {
      throw VerifyLogError.countMismatch(
        id: step.id,
        expected: step.count,
        actual: actual
      )
    }
  }
}

private enum VerifyLogError: LocalizedError {
  case unknownId(id: String)
  case countMismatch(id: String, expected: Int?, actual: Int)

  var errorDescription: String? {
    switch self {
    case let .unknownId(id):
      "verify_log has no declared action with id=\(id)"
    case let .countMismatch(id, expected, actual):
      "verify_log expected \(expected.map { "exactly \($0)" } ?? "at least one") event(s) "
        + "with id=\(id); observed \(actual)"
    }
  }
}
