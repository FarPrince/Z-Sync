import SwiftUI
import WidgetKit

/// The Home Screen search widget: a search bar that opens a new tab with the
/// address field focused, and a button for a new private tab. Both are plain
/// links into the app (`tara://new-tab`, `tara://new-private-tab`), which
/// `LauncherAction` in the app reads; the widget shows no page data and
/// reads none.
struct SearchEntry: TimelineEntry {
    let date: Date
}

struct SearchProvider: TimelineProvider {
    func placeholder(in context: Context) -> SearchEntry {
        SearchEntry(date: .now)
    }

    func getSnapshot(in context: Context, completion: @escaping (SearchEntry) -> Void) {
        completion(SearchEntry(date: .now))
    }

    /// Nothing in the widget changes with time, so one entry is all it needs.
    func getTimeline(in context: Context, completion: @escaping (Timeline<SearchEntry>) -> Void) {
        completion(Timeline(entries: [SearchEntry(date: .now)], policy: .never))
    }
}

struct SearchWidgetView: View {
    private static let newTab = URL(string: "tara://new-tab")!
    private static let newPrivateTab = URL(string: "tara://new-private-tab")!

    var body: some View {
        HStack(spacing: 10) {
            Link(destination: Self.newTab) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                    Text("Search or enter address")
                        .lineLimit(1)
                    Spacer(minLength: 0)
                }
                .font(.system(size: 15, weight: .medium, design: .rounded))
                .foregroundStyle(.secondary)
                .padding(.horizontal, 16)
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(.fill.tertiary, in: Capsule())
            }

            Link(destination: Self.newPrivateTab) {
                Image(systemName: "eyeglasses")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundStyle(.primary)
                    .frame(width: 48, height: 48)
                    .background(.fill.tertiary, in: Circle())
            }
            .accessibilityLabel("New Private Tab")
        }
        .containerBackground(.background, for: .widget)
    }
}

@main
struct SearchWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "SearchWidget", provider: SearchProvider()) { _ in
            SearchWidgetView()
        }
        .configurationDisplayName("Tara")
        .description("Search the web or open an address in a new tab.")
        .supportedFamilies([.systemMedium])
    }
}
