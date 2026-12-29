import GuftaguApp
import SwiftUI
import UIKit

/// Hears the buttons of notifications. It does so before launch finishes, so also when iOS starts the app in the background with no screen.
final class Launch: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, willFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        MainKt.setUpNotifications()
        return true
    }
}

@main
struct PhoneApp: App {
    @UIApplicationDelegateAdaptor(Launch.self) private var launch

    var body: some Scene {
        WindowGroup { Screens().ignoresSafeArea() }
    }
}

/// The shared Compose screens.
private struct Screens: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainKt.mainViewController() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
