import Foundation
import LayoutKit
import Testing

@Suite
struct UserInterfaceActionCodingTests {
  @Test
  func swipeSourceSurvivesCoding() throws {
    let params = UserInterfaceAction.DivActionParams(
      action: .object(["log_id": .string("swipe")]),
      path: "card",
      source: .swipe,
      url: nil
    )
    let data = try JSONEncoder().encode(UserInterfaceAction.Payload.divAction(params: params))
    let json = try #require(JSONSerialization.jsonObject(with: data) as? [String: Any])
    let decoded = try JSONDecoder().decode(UserInterfaceAction.Payload.self, from: data)

    #expect(json["divActionSource"] as? String == "swipe")
    #expect(decoded.divActionParams?.source == .swipe)
  }

  @Test
  func decodesLegacyActionSources() throws {
    let cases: [(String?, UserInterfaceAction.DivActionSource)] = [
      ("tap", .tap), ("visibility", .visibility), (nil, .tap), ("unknown", .tap),
    ]
    for (rawSource, expectedSource) in cases {
      var json: [String: Any] = ["kind": "divAction", "json": [:], "path": "card"]
      json["divActionSource"] = rawSource
      let data = try JSONSerialization.data(withJSONObject: json)
      let decoded = try JSONDecoder().decode(UserInterfaceAction.Payload.self, from: data)

      #expect(decoded.divActionParams?.source == expectedSource)
    }
  }

  @Test
  func divActionParams_roundTripPreservesPath() throws {
    let path = UIElementPath("card") + "anchor" + "tooltip#hint" + "0" + "button"
    let params = UserInterfaceAction.DivActionParams(
      action: .object(["log_id": .string("action")]),
      path: path,
      source: .timer,
      url: nil
    )
    let payload = UserInterfaceAction.Payload.divAction(params: params)

    let data = try JSONEncoder().encode(payload)
    let decodedPayload = try JSONDecoder().decode(
      UserInterfaceAction.Payload.self,
      from: data
    )

    #expect(decodedPayload.divActionParams?.path == path)
    #expect(decodedPayload.divActionParams?.source == .timer)
  }
}
