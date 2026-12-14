import SwiftUI

/// The browser's archive: the pages this phone closed, and the browsing
/// history one toolbar button away.
///
/// The sheet owns the one navigation stack: closed tabs are its root and the
/// history is pushed on top, so no second bar stacks under the first. History
/// and Done sit in different toolbar placements, so iOS 26 draws them as two
/// separate glass buttons instead of one capsule.
struct BrowserArchiveSheet: View {
    // The Zen archive's side is hidden for now: this sheet shows only this
    // phone's content. These inputs and the account's data stay untouched so
    // the switch can come back without a new call site.
    let allSpaces: [ZenSpace]
    let scheme: ColorScheme
    var canSave = true
    var onOpen: (BrowserVisit) -> Void
    var onOpenClosed: (ClosedPage) -> Void
    var onOpenURL: (URL, ZenSpace) -> Void

    @State private var showsHistory: Bool
    @Environment(\.dismiss) private var dismiss

    /// `startsOnHistory` opens on the history, the closed tabs one Back away.
    init(
        allSpaces: [ZenSpace],
        scheme: ColorScheme,
        canSave: Bool = true,
        startsOnHistory: Bool = false,
        onOpen: @escaping (BrowserVisit) -> Void,
        onOpenClosed: @escaping (ClosedPage) -> Void,
        onOpenURL: @escaping (URL, ZenSpace) -> Void
    ) {
        self.allSpaces = allSpaces
        self.scheme = scheme
        self.canSave = canSave
        self.onOpen = onOpen
        self.onOpenClosed = onOpenClosed
        self.onOpenURL = onOpenURL
        _showsHistory = State(initialValue: startsOnHistory)
    }

    var body: some View {
        NavigationStack {
            ClosedPagesView(onOpen: openClosed)
                .background(Palette.groupedBackground(scheme).ignoresSafeArea())
                .navigationBarTitleDisplayMode(.inline)
                .navigationTitle(Text("archive.title"))
                .toolbar { toolbar }
                .navigationDestination(isPresented: $showsHistory) {
                    BrowserHistoryView(onOpen: openVisit)
                }
        }
    }

    @ToolbarContentBuilder
    private var toolbar: some ToolbarContent {
        // Leading, so the history is its own glass button on the left; Done
        // keeps the trailing confirmation placement and its own capsule.
        ToolbarItem(placement: .topBarLeading) {
            Button {
                showsHistory = true
            } label: {
                Text("archive.history")
            }
        }
        ToolbarItem(placement: .confirmationAction) {
            ToolbarIconButton(systemName: "xmark", accessibilityKey: "common.done") {
                dismiss()
            }
        }
    }

    /// A reopened page is the browser's to show, so the sheet goes with it.
    private func openClosed(_ page: ClosedPage) {
        onOpenClosed(page)
        dismiss()
    }

    /// A history entry opens in the page behind the sheet; close it so the
    /// page is not left hidden.
    private func openVisit(_ visit: BrowserVisit) {
        onOpen(visit)
        dismiss()
    }
}
