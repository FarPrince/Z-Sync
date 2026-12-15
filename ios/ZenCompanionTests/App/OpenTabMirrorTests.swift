import XCTest

@testable import ZenCompanion

@MainActor
final class OpenTabMirrorTests: XCTestCase {
    private final class FakeRemote: OpenTabMirrorRemote {
        var tabs: [String: (url: String, title: String)] = [:]
        var spaces: [String: String] = [:]
        var failWith: Error?
        var gone: Set<String> = []
        private var counter = 0

        func add(url: URL, title: String, spaceID: String) async throws -> String {
            if let failWith { throw failWith }
            counter += 1
            let id = "tab-\(counter)"
            tabs[id] = (url.absoluteString, title)
            spaces[id] = spaceID
            return id
        }

        func update(recordID: String, url: URL, title: String) async throws {
            if let failWith { throw failWith }
            if gone.contains(recordID) { throw SyncError.targetMissing }
            tabs[recordID] = (url.absoluteString, title)
        }

        func delete(recordID: String) async throws {
            if let failWith { throw failWith }
            tabs[recordID] = nil
        }
    }

    private var directory: URL!

    override func setUp() async throws {
        directory = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
    }

    override func tearDown() async throws {
        try? FileManager.default.removeItem(at: directory)
    }

    private var file: URL { directory.appendingPathComponent("mirror.json") }

    private func mirror(enabled: Bool = true, existing: [String] = []) -> OpenTabMirror {
        let mirror = OpenTabMirror(fileURL: file)
        if enabled { mirror.enable(openPageIDs: existing) }
        return mirror
    }

    private func page(_ id: String, _ url: String, _ title: String? = nil) -> MirrorPage {
        MirrorPage(id: id, url: URL(string: url)!, title: title ?? "T \(id)")
    }

    private func run(
        _ mirror: OpenTabMirror,
        _ remote: FakeRemote,
        _ pages: [MirrorPage],
        open: [String]? = nil,
        space: String? = "s1"
    ) async -> OpenTabMirror.Outcome {
        await mirror.sync(
            allPageIDs: Set(open ?? pages.map(\.id)),
            pages: pages,
            remote: remote,
            spaceFor: { space }
        )
    }

    func testAnOpenedPageBecomesANormalTabInTheSpace() async {
        let mirror = mirror()
        let remote = FakeRemote()
        let outcome = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertEqual(outcome, .done)
        XCTAssertEqual(remote.tabs["tab-1"]?.url, "https://a.example/")
        XCTAssertEqual(remote.tabs["tab-1"]?.title, "T a")
        XCTAssertEqual(remote.spaces["tab-1"], "s1")
    }

    func testTheTabFollowsThePageAndGoesWhenItCloses() async {
        let mirror = mirror()
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        _ = await run(mirror, remote, [page("a", "https://b.example/", "B")])
        XCTAssertEqual(remote.tabs["tab-1"]?.url, "https://b.example/")
        XCTAssertEqual(remote.tabs["tab-1"]?.title, "B")
        _ = await run(mirror, remote, [])
        XCTAssertTrue(remote.tabs.isEmpty)
        XCTAssertNil(mirror.entry(for: "a"))
    }

    func testNothingChangedWritesNothing() async {
        let mirror = mirror()
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        remote.failWith = SyncError.conflict
        let outcome = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertEqual(outcome, .done)
    }

    func testPagesOpenBeforeTheSwitchStayOnThePhone() async {
        let mirror = mirror(existing: ["old"])
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("old", "https://old.example/"), page("new", "https://new.example/")])
        XCTAssertEqual(remote.tabs.count, 1)
        XCTAssertEqual(remote.tabs.values.first?.url, "https://new.example/")
    }

    func testAPageThatStopsQualifyingTakesItsTabAway() async {
        let mirror = mirror()
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        // The page is still open (a pin was made from it), but no longer a tab.
        _ = await run(mirror, remote, [], open: ["a"])
        XCTAssertTrue(remote.tabs.isEmpty)
    }

    func testATabClosedInZenIsNotBroughtBack() async {
        let mirror = mirror()
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        remote.gone.insert("tab-1")
        _ = await run(mirror, remote, [page("a", "https://b.example/")])
        _ = await run(mirror, remote, [page("a", "https://c.example/")])
        XCTAssertEqual(remote.tabs.count, 1)
        XCTAssertEqual(remote.tabs["tab-1"]?.url, "https://a.example/")
    }

    func testAFailedWriteAsksForARetry() async {
        let mirror = mirror()
        let remote = FakeRemote()
        remote.failWith = SyncError.network("offline")
        let failed = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertEqual(failed, .retry)
        remote.failWith = nil
        let retried = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertEqual(retried, .done)
        XCTAssertEqual(remote.tabs.count, 1)
    }

    func testZenWithoutNormalTabsStopsTheMirror() async {
        let mirror = mirror()
        let remote = FakeRemote()
        remote.failWith = SpacesSyncService.NormalTabsUnavailable()
        let outcome = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertEqual(outcome, .unavailable)
        XCTAssertTrue(remote.tabs.isEmpty)
    }

    func testWithoutASpaceNothingIsWritten() async {
        let mirror = mirror()
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")], space: nil)
        XCTAssertTrue(remote.tabs.isEmpty)
    }

    func testTheMirrorDoesNothingUntilEnabledAndLeavesTabsWhenDisabled() async {
        let mirror = mirror(enabled: false)
        let remote = FakeRemote()
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        XCTAssertTrue(remote.tabs.isEmpty)
        mirror.enable(openPageIDs: [])
        _ = await run(mirror, remote, [page("a", "https://a.example/")])
        mirror.disable()
        XCTAssertFalse(mirror.isActive)
        _ = await run(mirror, remote, [])
        XCTAssertEqual(remote.tabs.count, 1)
    }

    func testTheMirrorKeepsItsTabsAcrossARestart() async {
        let first = mirror(existing: ["old"])
        let remote = FakeRemote()
        _ = await run(first, remote, [page("a", "https://a.example/"), page("old", "https://old.example/")])

        let second = OpenTabMirror(fileURL: file)
        XCTAssertTrue(second.isActive)
        _ = await run(second, remote, [page("a", "https://a.example/"), page("old", "https://old.example/")])
        XCTAssertEqual(remote.tabs.count, 1)
        _ = await run(second, remote, [])
        XCTAssertTrue(remote.tabs.isEmpty)
    }

    func testTheSpaceIsTheLastOneInUseOrTheFirst() {
        XCTAssertEqual(OpenTabMirror.spaceFor(lastSpaceID: "b", spaceIDs: ["a", "b"]), "b")
        XCTAssertEqual(OpenTabMirror.spaceFor(lastSpaceID: "gone", spaceIDs: ["a", "b"]), "a")
        XCTAssertEqual(OpenTabMirror.spaceFor(lastSpaceID: nil, spaceIDs: ["a", "b"]), "a")
        XCTAssertNil(OpenTabMirror.spaceFor(lastSpaceID: "a", spaceIDs: []))
    }
}
