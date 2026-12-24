import XCTest

/// The real app on a simulator, for what the shared screen tests can't reach: the swipe from the edge, and the phone's own text size and dark setting.
final class AppUITests: XCTestCase {
    private var app: XCUIApplication!
    private let tabs = ["Today", "Reading", "Library", "Progress"]

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
    }

    override func tearDown() {
        app.terminate()
        XCUIDevice.shared.appearance = .light
    }

    /// Opens the app in English at this text size and comes to Today, past the welcome questions if nobody has been here before.
    private func open(textSize: String = "UICTContentSizeCategoryL") {
        app.launchArguments = ["-AppleLanguages", "(en)", "-AppleLocale", "en_US", "-UIPreferredContentSizeCategoryName", textSize]
        app.launch()
        let skip = element("Skip the questions"), home = element("Aadaab!")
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

    /// A finger on the middle of it. `isHittable` won't do: Compose also offers the words inside a button as an element of their own, which counts as covered.
    private func tapCentre(_ element: XCUIElement) {
        element.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
    }

    /// Opens Recall from Today, scrolling to it if it is further down.
    private func openRecall() {
        let recall = matching("label BEGINSWITH %@", "Recall").firstMatch
        let bottom = tab("Today").frame.minY
        func reachable() -> Bool { recall.exists && recall.isHittable && recall.frame.midY < bottom }
        // Slow drags that stop where they end: with large text a fling can carry Recall past the top.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7)), to = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.45))
        for _ in 0..<20 where !reachable() { from.press(forDuration: 0.05, thenDragTo: to, withVelocity: .slow, thenHoldForDuration: 0.2) }
        XCTAssertTrue(reachable(), "Recall can't be tapped on Today")
        recall.tap()
        wait(for: element("Show meaning"))
    }

    func testSwipingFromTheEdgeGoesBack() {
        open()
        openRecall()
        XCTAssertFalse(element("Aadaab!").exists, "Today is still there")
        let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        edge.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
        wait(for: element("Aadaab!"))
        let gone = XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: element("Show meaning"))
        XCTAssertEqual(XCTWaiter().wait(for: [gone], timeout: 10), .completed, "Recall is still there")
    }

    func testLargeTextIsUsedAndEverythingCanStillBeTapped() {
        open()
        let usual = element("Aadaab!").frame.height
        app.terminate()

        open(textSize: "UICTContentSizeCategoryAccessibilityL")
        XCTAssertGreaterThan(element("Aadaab!").frame.height, usual * 1.2, "the text is no larger")
        let screen = app.windows.firstMatch.frame
        // Today last, to go on from there.
        for name in tabs.dropFirst() + tabs.prefix(1) {
            let it = tab(name)
            wait(for: it)
            XCTAssertTrue(screen.contains(it.frame), "\(name) runs off the screen: \(it.frame)")
            tapCentre(it)
            let chosen = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@ AND selected == true", name)).firstMatch
            XCTAssertTrue(chosen.waitForExistence(timeout: 10), "\(name) can't be tapped")
        }
        openRecall()
        let show = element("Show meaning")
        XCTAssertTrue(screen.contains(show.frame), "Show meaning runs off the screen: \(show.frame)")
        tapCentre(show)
        // The button says when the card comes back too: "Good", then "4d" on a line of its own.
        wait(for: matching("label BEGINSWITH %@", "Good").firstMatch)
    }

    func testTheAppIsDarkWhenThePhoneIs() throws {
        XCUIDevice.shared.appearance = .light
        open()
        try waitForBackground("the background isn't light to begin with") { $0 > 0.7 }
        app.terminate()

        XCUIDevice.shared.appearance = .dark
        open()
        try waitForBackground("the background isn't dark, with the simulator's appearance at \(XCUIDevice.shared.appearance.rawValue) (2 is dark)") { $0 < 0.3 }
    }

    /// Looks until the background is as it should be: the elements can be there while the app is still opening.
    private func waitForBackground(_ otherwise: String, file: StaticString = #filePath, line: UInt = #line, _ fits: (CGFloat) -> Bool) throws {
        let until = Date().addingTimeInterval(15)
        var seen = try edgeBrightness()
        while !seen.allSatisfy(fits) && Date() < until { seen = try edgeBrightness() }
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.lifetime = .keepAlways
        add(attachment)
        XCTAssertTrue(seen.allSatisfy(fits), "\(otherwise): brightness \(seen)", file: file, line: line)
    }

    /// How bright the screen is in the margin left of the page, where only the background shows. From 0 to 1.
    private func edgeBrightness() throws -> [CGFloat] {
        let image = try XCTUnwrap(app.screenshot().image.cgImage)
        return try [0.3, 0.5, 0.7].map { (down: CGFloat) -> CGFloat in
            let at = CGRect(x: 4, y: Int(CGFloat(image.height) * down), width: 1, height: 1)
            let dot = try XCTUnwrap(image.cropping(to: at))
            var rgba = [UInt8](repeating: 0, count: 4)
            try rgba.withUnsafeMutableBytes { bytes in
                let context = try XCTUnwrap(CGContext(data: bytes.baseAddress, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4,
                    space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue))
                context.draw(dot, in: CGRect(x: 0, y: 0, width: 1, height: 1))
            }
            return (CGFloat(rgba[0]) + CGFloat(rgba[1]) + CGFloat(rgba[2])) / (3 * 255)
        }
    }
}
