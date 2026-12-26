import XCTest

/// The real app on a simulator, for what the shared screen tests can't reach: the swipe from the edge.
final class AppUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
    }

    override func tearDown() {
        app.terminate()
    }

    /// Opens the app in English at the usual text size and comes to Today, past the welcome questions if nobody has been here before.
    private func open() {
        app.launchArguments = ["-AppleLanguages", "(en)", "-AppleLocale", "en_US", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryL"]
        app.launch()
        let skip = element("Skip the questions"), home = element("Namaste!")
        let either = XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in skip.exists || home.exists }, object: nil)
        XCTAssertEqual(XCTWaiter().wait(for: [either], timeout: 60), .completed, "neither the welcome questions nor Today came up")
        if skip.exists { skip.tap() }
        wait(for: home)
    }

    private func matching(_ format: String, _ text: String) -> XCUIElementQuery {
        app.descendants(matching: .any).matching(NSPredicate(format: format, text))
    }

    private func element(_ label: String) -> XCUIElement { matching("label == %@", label).firstMatch }

    private func wait(for element: XCUIElement, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(element.waitForExistence(timeout: 20), "\(element) didn't appear", file: file, line: line)
    }

    /// The one of the four at the bottom: a page may show the same word higher up.
    private func tab(_ name: String) -> XCUIElement {
        matching("label == %@", name).allElementsBoundByIndex.max { $0.frame.minY < $1.frame.minY } ?? element(name)
    }

    /// Opens Recall from Today, scrolling to it if it is further down.
    private func openRecall() {
        let recall = matching("label BEGINSWITH %@", "Recall").firstMatch
        let bottom = tab("Today").frame.minY
        func reachable() -> Bool { recall.exists && recall.isHittable && recall.frame.midY < bottom }
        // Slow drags that stop where they end: a fling can carry Recall past the top.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7)), to = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.45))
        for _ in 0..<20 where !reachable() { from.press(forDuration: 0.05, thenDragTo: to, withVelocity: .slow, thenHoldForDuration: 0.2) }
        XCTAssertTrue(reachable(), "Recall can't be tapped on Today")
        recall.tap()
        wait(for: element("Show meaning"))
    }

    func testSwipingFromTheEdgeGoesBack() {
        open()
        openRecall()
        XCTAssertFalse(element("Namaste!").exists, "Today is still there")
        let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        edge.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
        wait(for: element("Namaste!"))
        let gone = XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: element("Show meaning"))
        XCTAssertEqual(XCTWaiter().wait(for: [gone], timeout: 10), .completed, "Recall is still there")
    }
}
