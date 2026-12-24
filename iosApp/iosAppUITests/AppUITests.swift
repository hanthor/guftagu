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

    /// Opens Recall from Today, scrolling to it if it is further down.
    private func openRecall() {
        let recall = matching("label BEGINSWITH %@", "Recall").firstMatch
        for _ in 0..<6 where !(recall.exists && recall.isHittable) { app.swipeUp() }
        XCTAssertTrue(recall.exists && recall.isHittable, "Recall can't be tapped on Today")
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
        for name in tabs {
            let it = tab(name)
            wait(for: it)
            XCTAssertTrue(screen.contains(it.frame), "\(name) runs off the screen: \(it.frame)")
            XCTAssertTrue(it.isHittable, "\(name) can't be tapped")
        }
        openRecall()
        let show = element("Show meaning")
        XCTAssertTrue(screen.contains(show.frame), "Show meaning runs off the screen: \(show.frame)")
        XCTAssertTrue(show.isHittable, "Show meaning can't be tapped")
        show.tap()
        wait(for: element("Good"))
    }

    func testTheAppIsDarkWhenThePhoneIs() throws {
        XCUIDevice.shared.appearance = .light
        open()
        for light in try edgeBrightness() { XCTAssertGreaterThan(light, 0.7, "the background isn't light to begin with") }
        app.terminate()

        XCUIDevice.shared.appearance = .dark
        open()
        for light in try edgeBrightness() { XCTAssertLessThan(light, 0.3, "the background isn't dark") }
    }

    /// How bright the screen is in the margin left of the page, where only the background shows. From 0 to 1.
    private func edgeBrightness() throws -> [CGFloat] {
        let picture = app.screenshot()
        let attachment = XCTAttachment(screenshot: picture)
        attachment.lifetime = .keepAlways
        add(attachment)
        let image = try XCTUnwrap(picture.image.cgImage)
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
