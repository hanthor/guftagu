import BackgroundTasks
import GuftaguApp
import SwiftUI

@main
struct PhoneApp: App {
    @UIApplicationDelegateAdaptor(Delegate.self) private var delegate

    var body: some Scene {
        WindowGroup { Screens().ignoresSafeArea() }
    }
}

/// The shared Compose screens.
private struct Screens: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainKt.mainViewController() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

/// Registers the background refresh and starts hearing the buttons of notifications, both of which iOS needs done before the app has finished
/// launching. That way they also work when iOS starts the app in the background with no screen.
private final class Delegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        MainKt.setUpNotifications()
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Refresh.identifier, using: .main) { task in Refresh.run(task as! BGAppRefreshTask) }
        // iOS decides whether and when to run it, so it is asked for each time the app goes away.
        NotificationCenter.default.addObserver(forName: UIApplication.didEnterBackgroundNotification, object: nil, queue: .main) { _ in Refresh.schedule() }
        return true
    }
}

/// Lets iOS wake the app now and then to plan its reminders again, so that they don't run out for someone who doesn't open it.
private enum Refresh {
    /// Also in Info.plist, under BGTaskSchedulerPermittedIdentifiers.
    static let identifier = "app.guftagu.refresh"

    static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: identifier)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 12 * 60 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    static func run(_ task: BGAppRefreshTask) {
        // The next one first, so that nothing below can end them.
        schedule()
        var finished = false
        task.expirationHandler = {
            if !finished { finished = true; task.setTaskCompleted(success: false) }
        }
        MainKt.refreshReminders()
        if !finished { finished = true; task.setTaskCompleted(success: true) }
    }
}
