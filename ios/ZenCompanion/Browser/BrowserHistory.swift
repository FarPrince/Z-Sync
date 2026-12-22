import Foundation
import Observation
import UIKit

/// One address the reader has been to. A second visit updates the entry, so
/// the list holds each page once, at the time it was last open.
struct BrowserVisit: Codable, Equatable, Identifiable {
    let url: String
    var title: String
    var lastVisited: Date
    var visits: Int
    /// The id of this page's record in Zen's history, once it has been read or written there.
    var guid: String?

    var id: String { url }

    var host: String {
        let host = URL(string: url)?.host ?? url
        return host.hasPrefix("www.") ? String(host.dropFirst(4)) : host
    }

    /// The address without its scheme, so two pages of a site can be told apart.
    var displayAddress: String {
        var text = url
        if let range = text.range(of: "://") { text = String(text[range.upperBound...]) }
        if text.hasPrefix("www.") { text = String(text.dropFirst(4)) }
        return text.hasSuffix("/") ? String(text.dropLast()) : text
    }
}

/// The pages opened in the browser, on this phone: it stays out of device
/// backups and enters Zen's data only while "Sync history" is on (see
/// `HistorySyncService`). It is the phone's, not the account's, so signing out
/// keeps it; entries go one at a time, from the history list.
///
/// Android port: `BrowserHistory` in `data/BrowserHistory.kt`.
@MainActor
@Observable
final class BrowserHistoryStore {
    static let shared = BrowserHistoryStore()
    nonisolated static let maxEntries = 5_000

    /// Newest first.
    private(set) var visits: [BrowserVisit]

    @ObservationIgnored private let fileURL: URL
    @ObservationIgnored private let saveDelay: Duration
    @ObservationIgnored private var saveTask: Task<Void, Never>?
    @ObservationIgnored private var backgroundObserver: NSObjectProtocol?

    init(fileURL: URL = BrowserHistoryStore.defaultFileURL, saveDelay: Duration = .seconds(1)) {
        self.fileURL = fileURL
        self.saveDelay = saveDelay
        let decoder = JSONDecoder()
        let stored = (try? Data(contentsOf: fileURL)).flatMap { try? decoder.decode([BrowserVisit].self, from: $0) } ?? []
        // Older builds saved the login a page was opened with: the list is
        // cleaned before it is shown, and the file is written again below so it
        // no longer holds the logins either.
        let cleaned = Self.cleanedHistory(stored)
        visits = cleaned ?? stored
        // The app may be ended while in the background, before the save is due.
        backgroundObserver = NotificationCenter.default.addObserver(
            forName: UIApplication.didEnterBackgroundNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            MainActor.assumeIsolated { self?.saveNow() }
        }
        if let cleaned {
            // Nothing waits to be saved here: the loaded list is what goes.
            write(cleaned)
        }
    }

    /// The address history keeps, or nil for what is not a web page. A jump
    /// inside a page is the same page.
    nonisolated static func address(of url: URL?) -> String? {
        guard let url,
              let scheme = url.scheme?.lowercased(), scheme == "http" || scheme == "https",
              var components = URLComponents(url: url, resolvingAgainstBaseURL: false) else { return nil }
        components.fragment = nil
        // `user:pass@` is a login typed into the address, not part of the page.
        components.user = nil
        components.password = nil
        return components.url?.absoluteString
    }

    /// Stored history as it should read, or nil when it already does: every
    /// address goes through `address(of:)`, so a login an older build saved
    /// goes, a page that is not one goes, and two entries that end up at the
    /// same page become one. The caller writes a cleaned list back, so the old
    /// file loses the logins too.
    nonisolated static func cleanedHistory(_ visits: [BrowserVisit]) -> [BrowserVisit]? {
        var cleaned: [BrowserVisit] = []
        for visit in visits {
            guard let address = address(of: URL(string: visit.url)) else { continue }
            guard let at = cleaned.firstIndex(where: { $0.url == address }) else {
                cleaned.append(
                    BrowserVisit(
                        url: address,
                        title: visit.title,
                        lastVisited: visit.lastVisited,
                        visits: visit.visits,
                        guid: visit.guid
                    )
                )
                continue
            }
            let kept = cleaned[at]
            // The newer of the two names the page, unless it arrived without a title.
            let visitIsNewer = visit.lastVisited >= kept.lastVisited
            let newer = visitIsNewer ? visit : kept
            let older = visitIsNewer ? kept : visit
            cleaned[at] = BrowserVisit(
                url: address,
                title: newer.title.isEmpty ? older.title : newer.title,
                lastVisited: newer.lastVisited,
                visits: kept.visits + visit.visits,
                guid: kept.guid ?? visit.guid
            )
        }
        return cleaned == visits ? nil : cleaned
    }

    func record(_ url: URL?, title: String, at date: Date = Date()) {
        guard let address = Self.address(of: url) else { return }
        var visit = BrowserVisit(url: address, title: title, lastVisited: date, visits: 1)
        if let index = visits.firstIndex(where: { $0.url == address }) {
            let earlier = visits.remove(at: index)
            visit.visits = earlier.visits + 1
            visit.guid = earlier.guid
            if title.isEmpty { visit.title = earlier.title }
        }
        visits.insert(visit, at: 0)
        if visits.count > Self.maxEntries {
            visits.removeLast(visits.count - Self.maxEntries)
        }
        scheduleSave()
    }

    /// Titles often arrive after the page has finished.
    func updateTitle(_ title: String, of address: String) {
        guard !title.isEmpty, let index = visits.firstIndex(where: { $0.url == address }),
              visits[index].title != title else { return }
        visits[index].title = title
        scheduleSave()
    }

    /// The desktop's history, read by a sync, folded into the list.
    func mergeSynced(_ entries: [ZenHistory.Entry], deleted: Set<String>) {
        let merged = Self.withSyncedHistory(visits, entries: entries, deleted: deleted)
        guard merged != visits else { return }
        visits = merged
        scheduleSave()
    }

    /// The record ids a sync wrote pages under, by address, so the next sync names the same records.
    func assignGuids(_ guids: [String: String]) {
        guard !guids.isEmpty else { return }
        for index in visits.indices {
            if let guid = guids[visits[index].url] { visits[index].guid = guid }
        }
        scheduleSave()
    }

    /// The ids belong to an account that is gone; a later account gets new ones.
    func forgetGuids() {
        guard visits.contains(where: { $0.guid != nil }) else { return }
        for index in visits.indices { visits[index].guid = nil }
        scheduleSave()
    }

    /// `visits` with the desktop's history folded in (SPEC §7.7, a list the apps
    /// keep for themselves): a page the desktop knows is updated, one it does not
    /// know is added, and a page whose record the desktop deleted goes. Counts take
    /// the larger of the two, so reading the same record twice never adds a visit.
    /// Newest first, the oldest over the limit gone.
    nonisolated static func withSyncedHistory(
        _ visits: [BrowserVisit],
        entries: [ZenHistory.Entry],
        deleted: Set<String>,
        limit: Int = maxEntries
    ) -> [BrowserVisit] {
        var order: [String] = []
        var byAddress: [String: BrowserVisit] = [:]
        for visit in visits where !(visit.guid.map(deleted.contains) ?? false) {
            if byAddress[visit.url] == nil { order.append(visit.url) }
            byAddress[visit.url] = visit
        }
        for entry in entries {
            guard let milliseconds = entry.lastVisitedMs,
                  let address = address(of: URL(string: entry.url)) else { continue }
            let last = Date(timeIntervalSince1970: TimeInterval(milliseconds) / 1000)
            guard var local = byAddress[address] else {
                order.append(address)
                byAddress[address] = BrowserVisit(
                    url: address,
                    title: entry.title,
                    lastVisited: last,
                    visits: max(entry.visitCount, 1),
                    guid: entry.id
                )
                continue
            }
            if last > local.lastVisited, !entry.title.isEmpty {
                local.title = entry.title
            } else if local.title.isEmpty {
                local.title = entry.title
            }
            local.lastVisited = max(local.lastVisited, last)
            local.visits = max(local.visits, entry.visitCount)
            local.guid = local.guid ?? entry.id
            byAddress[address] = local
        }
        let merged = order.enumerated().compactMap { index, address in
            byAddress[address].map { (index: index, visit: $0) }
        }
        return merged
            .sorted { a, b in
                a.visit.lastVisited != b.visit.lastVisited ? a.visit.lastVisited > b.visit.lastVisited : a.index < b.index
            }
            .prefix(limit)
            .map { $0.visit }
    }

    func remove(_ visit: BrowserVisit) {
        visits.removeAll { $0.url == visit.url }
        scheduleSave()
    }

    /// Forgets the pages last open at or after [date].
    /// Returns them, so their Zen records can go too.
    @discardableResult
    func removeSince(_ date: Date) -> [BrowserVisit] {
        let removed = visits.filter { $0.lastVisited >= date }
        guard !removed.isEmpty else { return [] }
        visits = visits.filter { $0.lastVisited < date }
        scheduleSave()
        return removed
    }

    func removeAll() {
        visits = []
        saveTask?.cancel()
        saveTask = nil
        try? FileManager.default.removeItem(at: fileURL)
    }

    /// Every word must appear in the title or the address.
    func search(_ query: String) -> [BrowserVisit] {
        let words = Self.words(in: query)
        guard !words.isEmpty else { return visits }
        return visits.filter { Self.matches($0, words: words) }
    }

    /// Up to [limit] pages for the text in the address field, leaving out the
    /// page that is already open. Only a real match counts: every typed word
    /// must start a word of the page's title or address. A site whose name
    /// starts with the text comes first, then the pages visited most.
    func suggestions(for text: String, excluding current: URL? = nil, limit: Int = 2) -> [BrowserVisit] {
        Self.suggestions(in: visits, for: text, excluding: current, limit: limit)
    }

    /// The same match over a copy of the list, so it can run off the main actor.
    nonisolated static func suggestions(in visits: [BrowserVisit], for text: String, excluding current: URL? = nil, limit: Int = 2) -> [BrowserVisit] {
        let typed = typedWords(text)
        guard typed.joined().count >= minimumTypedLetters else { return [] }
        let open = address(of: current)
        // Worked out once per page: this runs on every keystroke.
        let found = visits
            .filter { $0.url != open && isCloseMatch($0, typed: typed) }
            .enumerated()
            .map { (visit: $0.element, order: $0.offset, namesSite: $0.element.host.lowercased().hasPrefix(typed[0])) }
        let ranked = found.sorted { a, b in
            if a.namesSite != b.namesSite { return a.namesSite }
            if a.visit.visits != b.visit.visits { return a.visit.visits > b.visit.visits }
            return a.order < b.order
        }
        return ranked.prefix(limit).map(\.visit)
    }

    /// Writes a waiting save right away. Nothing is waiting after `removeAll`,
    /// so this cannot bring a removed list back.
    func saveNow() {
        guard saveTask != nil else { return }
        saveTask?.cancel()
        saveTask = nil
        write(visits)
    }

    private func scheduleSave() {
        saveTask?.cancel()
        let delay = saveDelay
        saveTask = Task { [weak self] in
            try? await Task.sleep(for: delay)
            guard !Task.isCancelled, let self else { return }
            self.saveTask = nil
            self.write(self.visits)
        }
    }

    private func write(_ visits: [BrowserVisit]) {
        guard let data = try? JSONEncoder().encode(visits) else { return }
        try? FileManager.default.createDirectory(
            at: fileURL.deletingLastPathComponent(),
            withIntermediateDirectories: true
        )
        guard (try? data.write(to: fileURL, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])) != nil else { return }
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        var url = fileURL
        try? url.setResourceValues(values)
    }

    private nonisolated static let minimumTypedLetters = 2

    /// The typed text as words, without the parts every address shares.
    private nonisolated static func typedWords(_ text: String) -> [String] {
        var value = text.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
        for prefix in ["https://", "http://", "www."] where value.hasPrefix(prefix) {
            value.removeFirst(prefix.count)
        }
        return tokens(in: value)
    }

    private nonisolated static func tokens(in text: String) -> [String] {
        text.lowercased().split { !$0.isLetter && !$0.isNumber }.map(String.init)
    }

    private nonisolated static func isCloseMatch(_ visit: BrowserVisit, typed: [String]) -> Bool {
        let address = visit.displayAddress.split(separator: "?", maxSplits: 1).first.map(String.init) ?? ""
        let pageWords = tokens(in: visit.title) + tokens(in: address)
        return typed.allSatisfy { word in pageWords.contains { $0.hasPrefix(word) } }
    }

    private nonisolated static func words(in text: String) -> [String] {
        text.lowercased().split(whereSeparator: \.isWhitespace).map(String.init)
    }

    private nonisolated static func matches(_ visit: BrowserVisit, words: [String]) -> Bool {
        let title = visit.title.lowercased()
        let url = visit.url.lowercased()
        return words.allSatisfy { title.contains($0) || url.contains($0) }
    }

    nonisolated static var defaultFileURL: URL {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("browser-history.json")
    }
}

/// The "Sync history" option and the point up to which pages were already
/// written. Off until chosen; turning it on shares the pages opened from then
/// on, never the history already on the phone.
enum HistorySyncSettings {
    static func isOn(_ preferences: PreferencesStoring) -> Bool {
        preferences.bool(PreferenceKeys.syncHistory, scope: .standard)
    }

    static func setOn(_ on: Bool, _ preferences: PreferencesStoring, now: Date = Date()) {
        let wasOn = isOn(preferences)
        preferences.setBool(on, PreferenceKeys.syncHistory, scope: .standard)
        if on, !wasOn { setUploadedThrough(milliseconds(now), preferences) }
    }

    /// The newest page (ms) the last sync had already written; later pages are still to go.
    static func uploadedThrough(_ preferences: PreferencesStoring) -> Int64 {
        preferences.string(PreferenceKeys.historyUploadedThrough, scope: .standard).flatMap { Int64($0) } ?? 0
    }

    static func setUploadedThrough(_ milliseconds: Int64, _ preferences: PreferencesStoring) {
        preferences.setString(String(milliseconds), PreferenceKeys.historyUploadedThrough, scope: .standard)
    }

    /// When the desktop's history last changed, as the last sync saw it; 0 before the first read.
    static func seenModified(_ preferences: PreferencesStoring) -> Double {
        preferences.string(PreferenceKeys.historySeenModified, scope: .standard).flatMap { Double($0) } ?? 0
    }

    static func setSeenModified(_ modified: Double, _ preferences: PreferencesStoring) {
        preferences.setString(String(modified), PreferenceKeys.historySeenModified, scope: .standard)
    }

    static func milliseconds(_ date: Date) -> Int64 {
        Int64((date.timeIntervalSince1970 * 1000).rounded())
    }
}

/// Reads the desktop's browsing history into the phone's list and, while
/// "Sync history" is on, writes the pages opened here to the Firefox Sync
/// `history` collection (SPEC §7.7). Nothing leaves the phone with the option
/// off, and turning it on shares only the pages opened from then on.
///
/// Android port: `HistorySyncService` in `sync/HistorySyncService.kt`.
@MainActor
final class HistorySyncService {
    static let shared = HistorySyncService()

    /// A sync that follows another one sooner than this is skipped, unless it is forced.
    private static let minimumInterval: TimeInterval = 5 * 60

    private let history: BrowserHistoryStore
    private let preferences: PreferencesStoring
    private var lastRun: Date?
    private var running = false
    private var forcedAfterRun = false

    init(history: BrowserHistoryStore = .shared, preferences: PreferencesStoring = AppServices.preferences) {
        self.history = history
        self.preferences = preferences
    }

    /// Whether the option is on and a real account is signed in.
    private var isActive: Bool {
        guard HistorySyncSettings.isOn(preferences), let account = AccountStore.load() else { return false }
        return !account.isDemo
    }

    /// Starts a sync in the background when the option is on and one is due.
    /// Cheap to call from anywhere: a closed option, a missing account and a
    /// recent sync all return at once.
    func requestSync(force: Bool = false) {
        guard isActive else { return }
        // A forced sync waits for the one running instead of being lost.
        if running {
            if force { forcedAfterRun = true }
            return
        }
        if !force, let lastRun, Date().timeIntervalSince(lastRun) < Self.minimumInterval { return }
        running = true
        lastRun = Date()
        Task {
            defer {
                running = false
                if forcedAfterRun {
                    forcedAfterRun = false
                    requestSync(force: true)
                }
            }
            // The next sync tries again; the list on the phone is untouched.
            try? await AccountStore.withClient { client in try await self.sync(client: client, force: force) }
        }
    }

    /// One sync: the desktop's newest records come in, unless its history is as
    /// the last sync left it, and the pages opened since the last one go out.
    func sync(client: SyncClient, force: Bool = false) async throws {
        let modified = try await client.infoCollections()[ZenHistory.collection] ?? 0
        let changed = force || modified != HistorySyncSettings.seenModified(preferences)
        var cleartexts: [[String: Any]] = []
        if changed {
            let records = try await client.getRecentRecords(collection: ZenHistory.collection, limit: ZenHistory.readLimit)
            for record in records {
                guard let id = record["id"] as? String, !id.isEmpty,
                      var cleartext = try? await client.decryptRecord(collection: ZenHistory.collection, record: record)
                else { continue }
                // The record id also rides on the envelope; the cleartext may leave it out.
                if cleartext["id"] as? String == nil { cleartext["id"] = id }
                cleartexts.append(cleartext)
            }
            var entries: [ZenHistory.Entry] = []
            var deleted = Set<String>()
            for cleartext in cleartexts {
                switch ZenHistory.decode(cleartext) {
                case .page(let entry): entries.append(entry)
                case .tombstone(let id): deleted.insert(id)
                case .dropped: break
                }
            }
            // A sign-out or a switch-off while the read ran: nothing of it is kept.
            guard isActive else { return }
            history.mergeSynced(entries, deleted: deleted)
            HistorySyncSettings.setSeenModified(modified, preferences)
        }
        try await upload(client: client, read: cleartexts)
    }

    private func upload(client: SyncClient, read: [[String: Any]]) async throws {
        let through = HistorySyncSettings.uploadedThrough(preferences)
        let candidates = history.visits.filter { HistorySyncSettings.milliseconds($0.lastVisited) > through }
        guard !candidates.isEmpty else { return }
        let meta = try await client.metaGlobalPayload()
        guard ZenHistory.isWritable(metaGlobal: meta) else { return }
        // A page the desktop read from this phone, or visited later itself, is already there.
        var remoteLast: [String: Int64] = [:]
        for cleartext in read {
            if case .page(let entry) = ZenHistory.decode(cleartext) { remoteLast[entry.id] = entry.lastVisitedMs ?? 0 }
        }
        let pendingVisits = candidates.filter { visit in
            guard let guid = visit.guid else { return true }
            return (remoteLast[guid] ?? -1) < HistorySyncSettings.milliseconds(visit.lastVisited)
        }
        // A record older than the newest ones read is rewritten from what is stored, not from nothing.
        let readIDs = Set(read.compactMap { $0["id"] as? String })
        let unread = pendingVisits.compactMap(\.guid).filter { !readIDs.contains($0) }
        var remote = read
        for record in try await client.getRecords(collection: ZenHistory.collection, ids: unread) {
            guard let id = record["id"] as? String,
                  var cleartext = try? await client.decryptRecord(collection: ZenHistory.collection, record: record)
            else { continue }
            if cleartext["id"] as? String == nil { cleartext["id"] = id }
            remote.append(cleartext)
        }
        let pending = pendingVisits.map {
            ZenHistory.LocalPage(
                url: $0.url,
                title: $0.title,
                lastVisitedMs: HistorySyncSettings.milliseconds($0.lastVisited),
                guid: $0.guid
            )
        }
        let plan = ZenHistory.uploadPlan(
            local: pending,
            watermarkMs: through,
            remote: remote,
            newID: BookmarksSyncService.randomBookmarkID
        )
        var everythingApplied = true
        var written: [String: String] = [:]
        for start in stride(from: 0, to: plan.count, by: ZenHistory.maxRecordsPerPost) {
            let chunk = Array(plan[start..<min(start + ZenHistory.maxRecordsPerPost, plan.count)])
            let records = chunk.map { SyncWriteRecord(id: $0["id"] as? String ?? "", cleartext: $0) }
            let applied: Set<String>
            switch try await client.postRecords(collection: ZenHistory.collection, records: records, ifUnmodifiedSince: nil) {
            case .applied: applied = Set(records.map(\.id))
            case .partialFailure(let succeeded, _): applied = Set(succeeded)
            case .preconditionFailed: applied = []
            }
            if applied.count != records.count { everythingApplied = false }
            for record in chunk {
                if let id = record["id"] as? String, applied.contains(id), let url = record["histUri"] as? String {
                    written[url] = id
                }
            }
        }
        guard isActive else { return }
        // A retry names the records that did land by the same ids.
        history.assignGuids(written)
        if everythingApplied, let newest = candidates.map({ HistorySyncSettings.milliseconds($0.lastVisited) }).max() {
            HistorySyncSettings.setUploadedThrough(newest, preferences)
        }
    }

    /// A page deleted on the phone: the record it was written under is tombstoned, best effort.
    func forget(guid: String?) {
        guard let guid, isActive else { return }
        Task {
            // The page stays in the desktop's history; the phone's list is already clean.
            try? await AccountStore.withClient { (client: SyncClient) async throws -> Void in
                let meta = try await client.metaGlobalPayload()
                guard ZenHistory.isWritable(metaGlobal: meta) else { return }
                try await client.putTombstone(collection: ZenHistory.collection, id: guid)
            }
        }
    }

    /// The account is gone: its record ids go, and pages opened while signed out are never shared.
    func accountEnded() {
        if HistorySyncSettings.isOn(preferences) {
            HistorySyncSettings.setUploadedThrough(HistorySyncSettings.milliseconds(Date()), preferences)
        }
        HistorySyncSettings.setSeenModified(0, preferences)
        history.forgetGuids()
    }
}
