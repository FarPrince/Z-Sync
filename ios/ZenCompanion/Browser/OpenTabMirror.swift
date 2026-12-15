import Foundation
import Observation

/// Where `OpenTabMirror` writes: Zen's normal tabs. A fake in tests; the real
/// one is `SpacesSyncService` (`LiveOpenTabMirrorRemote`).
@MainActor
protocol OpenTabMirrorRemote {
    /// Adds a normal tab to the space and returns its record id. Never pins.
    func add(url: URL, title: String, spaceID: String) async throws -> String
    func update(recordID: String, url: URL, title: String) async throws
    func delete(recordID: String) async throws
}

/// What `OpenTabMirror` needs of one open page.
struct MirrorPage: Equatable {
    let id: String
    let url: URL
    let title: String
}

extension OpenPage {
    /// The page as a tab in Zen: a web address, not private, not a space's own
    /// tab and not the page a pin was made from (its pinned copy is already in
    /// Zen). Nil for a page that stays on the phone.
    var mirrorPage: MirrorPage? {
        guard !model.isPrivate, !openedFromSpace, model.pinnedURL == nil, let url,
              let scheme = url.scheme?.lowercased(), scheme == "https" || scheme == "http"
        else { return nil }
        return MirrorPage(id: id, url: url, title: title)
    }
}

/// Keeps the pages open on this phone as normal tabs in a Zen space, when
/// "Sync open tabs" is on: a page that opens becomes a tab, the tab follows its
/// address and title, and it goes when the page closes. A page's record id is
/// saved with the page's id, so a restart carries on where it was.
///
/// Only what the mirror wrote is ever updated or removed: a tab the user made
/// in Zen is never touched. A tab the user closed in Zen is not brought back
/// for the same page. Private pages never leave the phone. Android port:
/// `OpenTabMirror` in `sync/OpenTabMirror.kt`.
@MainActor
final class OpenTabMirror {
    /// The tab written for one page.
    struct Entry: Codable, Equatable {
        let recordID: String
        let spaceID: String
        var url: String
        var title: String
    }

    /// What a pass did, so the caller knows whether to try again.
    enum Outcome: Equatable {
        case done
        case retry
        case unavailable
    }

    private struct Saved: Codable {
        var active: Bool
        var entries: [String: Entry]
        var released: [String]
    }

    private let fileURL: URL
    private(set) var isActive = false
    private var entries: [String: Entry] = [:]
    /// Pages left alone for good: open before the switch went on, or closed in Zen.
    private var released: Set<String> = []

    init(fileURL: URL) {
        self.fileURL = fileURL
        if let data = try? Data(contentsOf: fileURL),
           let saved = try? JSONDecoder().decode(Saved.self, from: data) {
            isActive = saved.active
            entries = saved.entries
            released = Set(saved.released)
        }
    }

    /// Turns the mirror on. The pages open now stay on the phone; only pages
    /// that open from now on are written, as with the history switch.
    func enable(openPageIDs: [String]) {
        guard !isActive else { return }
        isActive = true
        released.formUnion(openPageIDs)
        write()
    }

    /// Turns the mirror off. Tabs already in Zen stay; they are no longer ours.
    func disable() {
        guard isActive || !entries.isEmpty || !released.isEmpty else { return }
        isActive = false
        entries = [:]
        released = []
        write()
    }

    func entry(for pageID: String) -> Entry? { entries[pageID] }

    /// One pass over the open pages: writes what changed since the last one.
    /// `allPageIDs` is every page open, `pages` the ones that qualify;
    /// `spaceFor` names the space a new tab joins, or nil when none is known.
    func sync(
        allPageIDs: Set<String>,
        pages: [MirrorPage],
        remote: OpenTabMirrorRemote,
        spaceFor: () -> String?
    ) async -> Outcome {
        guard isActive else { return .done }
        var outcome = Outcome.done
        func failed(_ error: Error) {
            if error is SpacesSyncService.NormalTabsUnavailable {
                outcome = .unavailable
            } else if outcome != .unavailable {
                outcome = .retry
            }
        }

        // A page that is gone cannot come back under its id.
        let kept = released.intersection(allPageIDs)
        if kept != released {
            released = kept
            write()
        }

        // The pages that closed (or stopped qualifying) take their tab along.
        let wantedIDs = Set(pages.map(\.id))
        for (pageID, entry) in entries.sorted(by: { $0.key < $1.key }) where !wantedIDs.contains(pageID) {
            do {
                try await remote.delete(recordID: entry.recordID)
                entries[pageID] = nil
                write()
            } catch {
                failed(error)
            }
        }

        for page in pages {
            if outcome == .unavailable { break }
            if released.contains(page.id) { continue }
            let title = page.title.isEmpty ? page.url.absoluteString : page.title
            let known = entries[page.id]
            do {
                if let known {
                    guard known.url != page.url.absoluteString || known.title != title else { continue }
                    try await remote.update(recordID: known.recordID, url: page.url, title: title)
                    entries[page.id] = Entry(
                        recordID: known.recordID,
                        spaceID: known.spaceID,
                        url: page.url.absoluteString,
                        title: title
                    )
                    write()
                } else {
                    guard let spaceID = spaceFor() else { continue }
                    let recordID = try await remote.add(url: page.url, title: title, spaceID: spaceID)
                    entries[page.id] = Entry(
                        recordID: recordID,
                        spaceID: spaceID,
                        url: page.url.absoluteString,
                        title: title
                    )
                    write()
                }
            } catch SyncError.targetMissing {
                if known != nil {
                    // Closed in Zen: it stays closed for this page.
                    entries[page.id] = nil
                    released.insert(page.id)
                    write()
                } else {
                    outcome = outcome == .unavailable ? outcome : .retry
                }
            } catch {
                failed(error)
            }
        }
        return outcome
    }

    /// The space a new tab joins: the last one in use if it still exists, else the first.
    static func spaceFor(lastSpaceID: String?, spaceIDs: [String]) -> String? {
        if let lastSpaceID, spaceIDs.contains(lastSpaceID) { return lastSpaceID }
        return spaceIDs.first
    }

    private func write() {
        let saved = Saved(active: isActive, entries: entries, released: released.sorted())
        guard let data = try? JSONEncoder().encode(saved) else { return }
        try? FileManager.default.createDirectory(
            at: fileURL.deletingLastPathComponent(),
            withIntermediateDirectories: true
        )
        try? data.write(to: fileURL, options: .atomic)
    }
}

/// The real Zen account (or the demo's cache) behind the mirror.
struct LiveOpenTabMirrorRemote: OpenTabMirrorRemote {
    func add(url: URL, title: String, spaceID: String) async throws -> String {
        try await SpacesSyncService.addTab(
            url: url,
            title: title,
            to: spaceID,
            kind: .normal,
            pinFallback: false
        ).recordId
    }

    func update(recordID: String, url: URL, title: String) async throws {
        try await SpacesSyncService.updateTabAddress(id: recordID, url: url, title: title)
    }

    func delete(recordID: String) async throws {
        try await SpacesSyncService.deleteTab(id: recordID)
    }
}

/// Watches the open pages and runs the mirror when "Sync open tabs" is on. A
/// burst of navigation settles for a few seconds before it is written, one
/// pass runs at a time, and a failed pass is tried again.
@MainActor
final class OpenTabMirrorDriver {
    static let shared = OpenTabMirrorDriver(
        store: .shared,
        mirror: OpenTabMirror(
            fileURL: FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
                .appendingPathComponent("OpenPages", isDirectory: true)
                .appendingPathComponent("open_tab_mirror.json")
        ),
        remote: LiveOpenTabMirrorRemote()
    )

    static let settleDelay: Duration = .seconds(3)
    static let retryDelay: Duration = .seconds(30)

    private let store: OpenPagesStore
    private let mirror: OpenTabMirror
    private let remote: OpenTabMirrorRemote
    private let preferences: PreferencesStoring
    private let isSignedIn: () -> Bool
    private let cachedSnapshot: () -> ZenSnapshot?
    private var scheduled: Task<Void, Never>?
    private var running = false
    private var again = false
    private var started = false

    init(
        store: OpenPagesStore,
        mirror: OpenTabMirror,
        remote: OpenTabMirrorRemote,
        preferences: PreferencesStoring = AppServices.preferences,
        isSignedIn: @escaping () -> Bool = { AccountStore.isSignedIn },
        cachedSnapshot: @escaping () -> ZenSnapshot? = { SpacesSyncService.cachedSnapshot() }
    ) {
        self.store = store
        self.mirror = mirror
        self.remote = remote
        self.preferences = preferences
        self.isSignedIn = isSignedIn
        self.cachedSnapshot = cachedSnapshot
    }

    /// Begins watching the pages; called once at launch.
    func start() {
        guard !started else { return }
        started = true
        track()
        schedule(after: Self.settleDelay)
    }

    /// The switch in Settings. The pages open now stay on the phone; off, the
    /// tabs in Zen are left be.
    func setEnabled(_ on: Bool) {
        if on {
            mirror.enable(openPageIDs: store.pages.map(\.id))
            schedule(after: Self.settleDelay)
        } else {
            mirror.disable()
        }
    }

    private func track() {
        withObservationTracking {
            for page in store.pages {
                _ = (page.id, page.url, page.title, page.model.isPrivate, page.openedFromSpace, page.model.pinnedURL)
            }
        } onChange: { [weak self] in
            Task { @MainActor in
                guard let self else { return }
                self.schedule(after: Self.settleDelay)
                self.track()
            }
        }
    }

    private func schedule(after delay: Duration) {
        scheduled?.cancel()
        scheduled = Task { [weak self] in
            try? await Task.sleep(for: delay)
            guard !Task.isCancelled else { return }
            await self?.pass()
        }
    }

    private func pass() async {
        guard mirror.isActive else { return }
        if running {
            again = true
            return
        }
        running = true
        defer { running = false }
        repeat {
            again = false
            guard preferences.bool(PreferenceKeys.syncOpenTabs, scope: .standard), isSignedIn(),
                  cachedSnapshot()?.normalTabsCapability == .enabled
            else { return }
            let pages = store.pages
            let spaceIDs = cachedSnapshot()?.spaces.map(\.id) ?? []
            let outcome = await mirror.sync(
                allPageIDs: Set(pages.map(\.id)),
                pages: pages.compactMap(\.mirrorPage),
                remote: remote
            ) {
                OpenTabMirror.spaceFor(
                    lastSpaceID: preferences.string(PreferenceKeys.lastSpaceId, scope: .appGroup),
                    spaceIDs: spaceIDs
                )
            }
            if outcome == .retry { schedule(after: Self.retryDelay) }
        } while again
    }
}
