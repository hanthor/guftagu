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
    @Environment(\.colorScheme) private var scheme

    func makeUIViewController(context: Context) -> UIViewController {
        MainKt.setDark(on: scheme == .dark)
        return MainKt.mainViewController()
    }
    func updateUIViewController(_ controller: UIViewController, context: Context) { MainKt.setDark(on: scheme == .dark) }
}
