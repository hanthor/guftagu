import GuftaguApp
import SwiftUI

@main
struct PhoneApp: App {
    var body: some Scene {
        WindowGroup { Screens().ignoresSafeArea() }
    }
}

/// The shared Compose screens.
private struct Screens: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainKt.mainViewController() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
