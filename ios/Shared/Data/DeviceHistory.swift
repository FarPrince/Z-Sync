import Foundation

// MARK: - Synced browsing history
//
// Firefox Sync's classic `history` collection: one encrypted record per
// visited URL, cleartext {"histUri", "title", "visits": [{date, type}]} with
// microseconds-since-epoch visit dates and optional WBO-level "deleted": true.
// `SyncedActivityService` is the read-only view; `ZenHistory` decodes records
// and plans the writes behind "Sync history" (SPEC §7.7).
enum SyncedActivityService {
    // MARK: - Models

    struct HistoryEntry: Identifiable, Hashable {
        var id: String { url }
        let title: String
        let url: String
        var lastVisit: Date?
    }

    struct Activity: Equatable {
        var history: [HistoryEntry]
    }

    // MARK: - Load

    static func load() async throws -> Activity {
        if AccountStore.isDemo {
            return DemoCatalog.activity
        }
        return try await AccountStore.withClient { try await load(client: $0) }
    }

    static func load(client: SyncClient) async throws -> Activity {
        Activity(history: try await historyEntries(client: client))
    }

    // MARK: - Synced history (`history` collection)

    static func historyEntries(client: SyncClient, limit: Int = 400) async throws -> [HistoryEntry] {
        let records = try await client.getRecentRecords(collection: "history", limit: limit)
        var out: [HistoryEntry] = []
        for record in records {
            guard let id = record["id"] as? String, !id.isEmpty else { continue }
            guard let cleartext = try? await client.decryptRecord(collection: "history", record: record) else {
                continue
            }
            if (cleartext["deleted"] as? Bool) == true { continue }
            guard let url = cleartext["histUri"] as? String,
                  let scheme = URL(string: url)?.scheme?.lowercased(),
                  scheme == "http" || scheme == "https"
            else { continue }
            // Visit dates are microseconds since epoch (Places convention);
            // some clients send doubles or strings instead of integers.
            let lastVisit = (cleartext["visits"] as? [[String: Any]])?
                .compactMap { visit -> Double? in
                    if let ms = visit["date"] as? Double { return ms }
                    if let msInt = visit["date"] as? Int { return Double(msInt) }
                    if let msStr = visit["date"] as? String { return Double(msStr) }
                    return nil
                }
                .max()
                .map { Date(timeIntervalSince1970: $0 / 1_000_000) }
            out.append(HistoryEntry(
                title: (cleartext["title"] as? String) ?? "",
                url: url,
                lastVisit: lastVisit
            ))
        }
        out.sort { ($0.lastVisit?.timeIntervalSince1970 ?? 0) > ($1.lastVisit?.timeIntervalSince1970 ?? 0) }
        return out
    }
}

// MARK: - Contract (SPEC §7.7)

/// Decoding one `history` record and planning which local pages are written
/// back. Pure functions over cleartext records, so the contract fixtures
/// `wire-history-decode-table` and `wire-history-upload-plan` pin them without
/// a network. The sync itself is `HistorySyncService`.
///
/// Android port: `ZenHistory` in `sync/ZenHistory.kt`.
enum ZenHistory {
    static let collection = "history"

    /// The newest records one sync reads; the collection is too large to page through.
    static let readLimit = 500

    /// Record ids named in one read, so the address stays short.
    static let idsPerRequest = 50

    static let maxRecordsPerPost = 100

    /// Firefox's own cap on the visits one record keeps.
    static let maxVisitsPerRecord = 20

    /// The Places transition type of a followed link.
    private static let linkVisitType = 1

    private static let historyEngineVersion = 1.0
    private static let storageVersion = 5.0

    /// One page of the desktop's history as the collection holds it.
    struct Entry: Equatable {
        let id: String
        let url: String
        let title: String
        /// The newest counted visit, or nil when the record has none.
        let lastVisitedMs: Int64?
        let visitCount: Int
    }

    enum DropReason: String {
        case missingId
        case notWebPage
    }

    enum Decoded: Equatable {
        case page(Entry)
        /// A delete: recognized so it is not mistaken for corruption.
        case tombstone(id: String)
        case dropped(DropReason)
    }

    /// One local page, as the upload plan sees it.
    struct LocalPage: Equatable {
        let url: String
        let title: String
        let lastVisitedMs: Int64
        /// The record id the page was last written under or read from.
        var guid: String?
    }

    static func decode(_ cleartext: [String: Any]) -> Decoded {
        // Only the JSON boolean makes a tombstone, and it wins over every other field.
        if isTrue(cleartext["deleted"]) { return .tombstone(id: cleartext["id"] as? String ?? "") }
        guard let id = cleartext["id"] as? String, !id.isEmpty else { return .dropped(.missingId) }
        guard let url = cleartext["histUri"] as? String,
              let colon = url.firstIndex(of: ":"),
              ["http", "https"].contains(url[..<colon].lowercased())
        else { return .dropped(.notWebPage) }
        let dates = visits(of: cleartext["visits"]).map { $0.date }
        return .page(Entry(
            id: id,
            url: url,
            title: cleartext["title"] as? String ?? "",
            lastVisitedMs: dates.max().map(milliseconds),
            visitCount: dates.count
        ))
    }

    /// What the plan sends: one record for each local page newer than
    /// `watermarkMs`, in the given order. `remote` holds the cleartext records
    /// of the last read; `newID` hands out an id for a page nothing names yet.
    static func uploadPlan(
        local: [LocalPage],
        watermarkMs: Int64,
        remote: [[String: Any]],
        newID: () -> String
    ) -> [[String: Any]] {
        let live = remote.filter { !isTrue($0["deleted"]) && !(($0["id"] as? String) ?? "").isEmpty }
        var byID: [String: [String: Any]] = [:]
        var byAddress: [String: [String: Any]] = [:]
        for record in live {
            if let id = record["id"] as? String { byID[id] = record }
            if let address = record["histUri"] as? String { byAddress[address] = record }
        }
        var plan: [[String: Any]] = []
        for page in local where page.lastVisitedMs > watermarkMs {
            let id = page.guid ?? (byAddress[page.url]?["id"] as? String) ?? newID()
            let base = byID[id]
            var record = base ?? [:]
            let title = page.title.isEmpty ? (base?["title"] as? String ?? "") : page.title
            let newDate = page.lastVisitedMs * 1000
            let kept = visits(of: base?["visits"]).filter { $0.date != Double(newDate) }
            let newVisit: (date: Double, raw: [String: Any]) = (Double(newDate), ["date": newDate, "type": linkVisitType])
            let newest = ([newVisit] + kept)
                .sorted { $0.date > $1.date }
                .prefix(maxVisitsPerRecord)
            record["id"] = id
            record["histUri"] = page.url
            record["title"] = title
            record["visits"] = newest.map { $0.raw }
            plan.append(record)
        }
        return plan
    }

    /// The history write gate (SPEC §7.7): a positive `engines.history.version`
    /// of `1` inside a `storageVersion: 5` meta/global. Anything else is read-only.
    static func isWritable(metaGlobal payload: String?) -> Bool {
        guard let payload,
              let data = payload.data(using: .utf8),
              let meta = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
        else { return false }
        if meta["storageVersion"] != nil, number(meta["storageVersion"]) != storageVersion { return false }
        guard let engines = meta["engines"] as? [String: Any],
              let history = engines["history"] as? [String: Any]
        else { return false }
        return number(history["version"]) == historyEngineVersion
    }

    /// A JSON number, never a boolean.
    private static func number(_ raw: Any?) -> Double? {
        guard let n = raw as? NSNumber, CFGetTypeID(n) != CFBooleanGetTypeID() else { return nil }
        return n.doubleValue
    }

    /// Only the JSON boolean `true`: `1` and `"true"` are not.
    private static func isTrue(_ raw: Any?) -> Bool {
        guard let n = raw as? NSNumber, CFGetTypeID(n) == CFBooleanGetTypeID() else { return false }
        return n.boolValue
    }

    /// A visit date in microseconds: a finite number above zero, or text that reads as one.
    private static func microseconds(_ raw: Any?) -> Double? {
        let value: Double?
        if let n = number(raw) {
            value = n
        } else if let text = raw as? String {
            value = Double(text)
        } else {
            value = nil
        }
        guard let value, value.isFinite, value > 0, value < 9.0e21 else { return nil }
        return value
    }

    private static func milliseconds(_ microseconds: Double) -> Int64 {
        Int64((microseconds / 1000).rounded(.towardZero))
    }

    /// The visits that count, each with its raw object so unknown fields survive a rewrite.
    private static func visits(of raw: Any?) -> [(date: Double, raw: [String: Any])] {
        (raw as? [Any] ?? []).compactMap { element in
            guard let visit = element as? [String: Any], let date = microseconds(visit["date"]) else { return nil }
            return (date, visit)
        }
    }
}
