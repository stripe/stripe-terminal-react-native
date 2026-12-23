import XCTest
import StripeTerminal

@testable import stripe_terminal_react_native

final class SimulatorConfigurationTests: XCTestCase {

    override func setUp() {
        super.setUp()
        if !Terminal.isInitialized() {
            Terminal.initWithTokenProvider(TokenProvider.shared)
        }
    }

    override func tearDown() {
        Terminal.shared.simulatorConfiguration.simulatedCollectInputsResult = nil
        Terminal.shared.simulatorConfiguration.simulatedSurchargeConsentResult = .accepted
        super.tearDown()
    }

    func testSetSimulatedSurchargeConsentResultUpdatesOnlyConsentResult() throws {
        let sut = StripeTerminalReactNative()
        let simulatedCard = Terminal.shared.simulatorConfiguration.simulatedCard
        var resolved: [String: Any]?
        var rejected = false

        sut.setSimulatedSurchargeConsentResult(
            "declined",
            resolver: { resolved = $0 as? [String: Any] },
            rejecter: { _, _, _ in rejected = true }
        )

        XCTAssertFalse(rejected)
        XCTAssertEqual(try XCTUnwrap(resolved).count, 0)
        XCTAssertEqual(Terminal.shared.simulatorConfiguration.simulatedSurchargeConsentResult, .declined)
        XCTAssertTrue(Terminal.shared.simulatorConfiguration.simulatedCard === simulatedCard)
    }

    func testSetSimulatedCollectInputsResultResolvesInvalidParameterForUnknownValue() throws {
        let sut = StripeTerminalReactNative()
        Terminal.shared.simulatorConfiguration.simulatedCollectInputsResult = Mappers.mapToSimulatedCollectInputsResult("timeout")
        var resolved: [String: Any]?
        var rejected = false

        sut.setSimulatedCollectInputsResult(
            "unknown",
            resolver: { resolved = $0 as? [String: Any] },
            rejecter: { _, _, _ in rejected = true }
        )

        XCTAssertFalse(rejected)
        let error = try XCTUnwrap(resolved?["error"] as? [String: Any])
        XCTAssertEqual(error["code"] as? String, "INVALID_REQUIRED_PARAMETER")
        XCTAssertEqual(error["error_source"] as? String, "rn")
        XCTAssertEqual(
            error["message"] as? String,
            "The simulatedCollectInputsBehavior must be \"all\", \"none\", or \"timeout\"."
        )
        XCTAssertTrue(Terminal.shared.simulatorConfiguration.simulatedCollectInputsResult is SimulatedCollectInputsResultTimeout)
    }

    func testSetSimulatedSurchargeConsentResultResolvesInvalidParameterForUnknownValue() throws {
        let sut = StripeTerminalReactNative()
        Terminal.shared.simulatorConfiguration.simulatedSurchargeConsentResult = .timeout
        var resolved: [String: Any]?
        var rejected = false

        sut.setSimulatedSurchargeConsentResult(
            "Declined",
            resolver: { resolved = $0 as? [String: Any] },
            rejecter: { _, _, _ in rejected = true }
        )

        XCTAssertFalse(rejected)
        let error = try XCTUnwrap(resolved?["error"] as? [String: Any])
        XCTAssertEqual(error["code"] as? String, "INVALID_REQUIRED_PARAMETER")
        XCTAssertEqual(error["error_source"] as? String, "rn")
        XCTAssertEqual(
            error["message"] as? String,
            "The simulatedSurchargeConsentResult must be \"accepted\", \"declined\", or \"timeout\"."
        )
        XCTAssertEqual(Terminal.shared.simulatorConfiguration.simulatedSurchargeConsentResult, .timeout)
    }
}
