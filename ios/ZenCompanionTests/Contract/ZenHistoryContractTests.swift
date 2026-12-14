import XCTest

@testable import ZenCompanion

/// Contract conformance for the Firefox Sync `history` collection
/// (shared/contract/SPEC.md §7.7): the decode table and the upload plan are
/// known-answer tests.
final class ZenHistoryContractTests: XCTestCase {
    func testDecodeTable() throws {
        for testCase in ContractFixtures.cases("wire-history-decode-table") {
            let name = try XCTUnwrap(testCase["id"] as? String)
            let input = try XCTUnwrap(testCase["input"] as? [String: Any])
            let expect = try XCTUnwrap(testCase["expect"] as? [String: Any])
            let decoded = ZenHistory.decode(input)

            switch expect["decodesAs"] as? String {
            case "tombstone":
                XCTAssertEqual(decoded, .tombstone(id: expect["id"] as? String ?? ""), name)
            case "dropped":
                let reason = ZenHistory.DropReason(rawValue: expect["reason"] as? String ?? "")
                XCTAssertNotNil(reason, "\(name): unknown reason")
                XCTAssertEqual(decoded, .dropped(try XCTUnwrap(reason)), name)
            case "entry":
                guard case .page(let entry) = decoded else {
                    XCTFail("\(name): expected an entry")
                    continue
                }
                XCTAssertEqual(entry.id, expect["id"] as? String, name)
                XCTAssertEqual(entry.url, expect["url"] as? String, name)
                XCTAssertEqual(entry.title, expect["title"] as? String, name)
                XCTAssertEqual(entry.visitCount, (expect["visitCount"] as? NSNumber)?.intValue, name)
                XCTAssertEqual(entry.lastVisitedMs, (expect["lastVisitedMs"] as? NSNumber)?.int64Value, name)
            default:
                XCTFail("\(name): unknown decodesAs")
            }
        }
    }

    func testUploadPlan() throws {
        for testCase in ContractFixtures.cases("wire-history-upload-plan") {
            let name = try XCTUnwrap(testCase["id"] as? String)
            let input = try XCTUnwrap(testCase["input"] as? [String: Any])
            let local = try XCTUnwrap(input["local"] as? [[String: Any]]).map { page in
                ZenHistory.LocalPage(
                    url: page["url"] as? String ?? "",
                    title: page["title"] as? String ?? "",
                    lastVisitedMs: (page["lastVisitedMs"] as? NSNumber)?.int64Value ?? 0,
                    guid: page["guid"] as? String
                )
            }
            let remote = try XCTUnwrap(input["remote"] as? [[String: Any]])
            var ids = try XCTUnwrap(input["newIds"] as? [String])[...]
            let plan = ZenHistory.uploadPlan(
                local: local,
                watermarkMs: (input["watermarkMs"] as? NSNumber)?.int64Value ?? 0,
                remote: remote,
                newID: { ids.popFirst() ?? "out-of-ids" }
            )
            let expect = try XCTUnwrap(testCase["expect"] as? [String: Any])
            XCTAssertEqual(jsonData(plan), jsonData(expect["records"]), name)
        }
    }

    func testWritesNeedAPositiveVersionOneHistoryEngine() {
        func meta(_ engines: String) -> String { #"{"storageVersion":5,"engines":\#(engines)}"# }
        XCTAssertTrue(ZenHistory.isWritable(metaGlobal: meta(#"{"history":{"version":1}}"#)))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: nil))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: "not json"))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: meta(#"{"history":{"version":2}}"#)))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: meta(#"{"history":{"version":"1"}}"#)))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: meta(#"{"bookmarks":{"version":2}}"#)))
        XCTAssertFalse(ZenHistory.isWritable(metaGlobal: #"{"storageVersion":4,"engines":{"history":{"version":1}}}"#))
    }

    /// Compares JSON regardless of Swift/NSNumber representation.
    private func jsonData(_ value: Any?) -> Data? {
        guard let value else { return nil }
        return try? JSONSerialization.data(withJSONObject: value, options: [.sortedKeys, .fragmentsAllowed])
    }
}
