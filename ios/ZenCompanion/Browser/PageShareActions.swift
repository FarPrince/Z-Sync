import CoreImage.CIFilterBuiltins
import SwiftUI
import UIKit
import WebKit

/// One extra row in the page's share sheet, next to Print: the sheet's own
/// actions row, like Chrome's. The sheet closes first, then [action] runs, so
/// a sheet it opens never fights the dismissal.
final class PageShareActivity: UIActivity {
    private let kind: String
    private let name: String
    private let symbol: String
    private let action: () -> Void

    /// Runs once the share sheet is gone; the sheet's completion handler
    /// calls it.
    private(set) var afterDismissal: (() -> Void)?

    init(kind: String, title: String, symbol: String, action: @escaping () -> Void) {
        self.kind = kind
        self.name = title
        self.symbol = symbol
        self.action = action
    }

    override class var activityCategory: UIActivity.Category { .action }
    override var activityType: UIActivity.ActivityType? {
        UIActivity.ActivityType("de.kjell.zencompanion.share.\(kind)")
    }
    override var activityTitle: String? { name }
    override var activityImage: UIImage? { UIImage(systemName: symbol) }

    override func canPerform(withActivityItems activityItems: [Any]) -> Bool { true }

    override func perform() {
        afterDismissal = action
        activityDidFinish(true)
    }
}

/// The QR code of an address, drawn as hard pixels so a camera reads it.
enum QRCodeImage {
    static func make(for text: String, side: CGFloat = 512) -> UIImage? {
        guard let data = text.data(using: .utf8) else { return nil }
        let filter = CIFilter.qrCodeGenerator()
        filter.message = data
        filter.correctionLevel = "M"
        guard let output = filter.outputImage, output.extent.width > 0 else { return nil }
        let scale = (side / output.extent.width).rounded(.down)
        let scaled = output.transformed(by: CGAffineTransform(scaleX: max(scale, 1), y: max(scale, 1)))
        let context = CIContext()
        guard let cg = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cg)
    }
}

/// The page's address as a QR code, over the page.
struct QRCodeSheet: View {
    let url: URL
    let title: String
    let onDone: () -> Void

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                if let image = QRCodeImage.make(for: url.absoluteString) {
                    Image(uiImage: image)
                        .interpolation(.none)
                        .resizable()
                        .scaledToFit()
                        .padding(16)
                        .background(Color.white, in: RoundedRectangle(cornerRadius: 16))
                        .frame(maxWidth: 320)
                        .accessibilityLabel(Text("share.qr_code"))
                }
                Text(PageTitle.headline(title, url: url))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
                Spacer(minLength: 0)
            }
            .padding(.top, 24)
            .navigationTitle(Text("share.qr_code"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(action: onDone) { Text("common.done") }
                }
            }
        }
        .presentationDetents([.medium])
    }
}

extension MiniBrowserModel {
    /// The longest page the screenshot takes, in points; a taller one is cut
    /// here so memory stays small.
    static let longScreenshotMaxHeight: CGFloat = 12_000

    /// The whole page as one image, from the top to [longScreenshotMaxHeight].
    func longScreenshot() async -> UIImage? {
        guard let webView else { return nil }
        let size = webView.scrollView.contentSize
        guard size.width > 0, size.height > 0 else { return nil }
        let config = WKSnapshotConfiguration()
        config.rect = CGRect(
            x: 0,
            y: 0,
            width: size.width,
            height: min(size.height, Self.longScreenshotMaxHeight)
        )
        config.snapshotWidth = NSNumber(value: Double(webView.bounds.width * 2))
        return try? await webView.takeSnapshot(configuration: config)
    }
}
