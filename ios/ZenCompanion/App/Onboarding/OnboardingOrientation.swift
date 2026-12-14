import SwiftUI
import UIKit

/// The onboarding is portrait-only on the iPhone; the app turns again once it
/// is done. The app delegate hands UIKit whatever `mask` says.
@MainActor
enum OrientationLock {
    static var mask = free

    /// What Info.plist allows: the iPhone never turns upside down.
    private static var free: UIInterfaceOrientationMask {
        UIDevice.current.userInterfaceIdiom == .phone ? .allButUpsideDown : .all
    }

    static func portrait(_ on: Bool) {
        guard UIDevice.current.userInterfaceIdiom == .phone else { return }
        mask = on ? .portrait : free
        for scene in UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }) {
            for window in scene.windows {
                window.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
            }
            if on {
                scene.requestGeometryUpdate(.iOS(interfaceOrientations: .portrait)) { _ in }
            }
        }
    }
}

final class OrientationAppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        OrientationLock.mask
    }

    /// SwiftUI owns the scene; this only adds a delegate to it that hears the
    /// Home Screen quick actions (see `LauncherSceneDelegate`).
    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        let configuration = UISceneConfiguration(
            name: connectingSceneSession.configuration.name,
            sessionRole: connectingSceneSession.role
        )
        configuration.delegateClass = LauncherSceneDelegate.self
        return configuration
    }
}

/// Home Screen quick actions: the one that started the app arrives with the
/// connection options, one chosen while the app runs through the second call.
/// Both only name an action; `LauncherAction` knows the three it accepts.
final class LauncherSceneDelegate: NSObject, UIWindowSceneDelegate {
    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let item = connectionOptions.shortcutItem else { return }
        Task { @MainActor in LauncherActionInbox.shared.receive(shortcutType: item.type) }
    }

    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        Task { @MainActor in
            completionHandler(LauncherActionInbox.shared.receive(shortcutType: shortcutItem.type))
        }
    }
}
