import XCTest
import ObjectiveC

@testable import stripe_terminal_react_native
import StripeTerminal

final class CreatePaymentIntentTests: XCTestCase {

    private var sut: StripeTerminalReactNative!

    override func setUp() {
        super.setUp()
        sut = StripeTerminalReactNative()
    }

    override func tearDown() {
        sut = nil
        super.tearDown()
    }

    func testTaxHooksBuildsNativeParametersWithoutChangingAmount() throws {
        let hooks = try XCTUnwrap(Mappers.mapToPaymentIntentHooks([
            "hooks": ["inputs": ["tax": ["calculation": "taxcalc_123"]]]
        ]))
        let parameters = try PaymentIntentParametersBuilder(amount: 1099, currency: "usd")
            .setHooks(hooks).build()
        XCTAssertEqual(parameters.hooks?.inputs?.tax?.calculation, "taxcalc_123")
        XCTAssertEqual(parameters.amount, 1099)
    }

    @MainActor
    func testTaxHooksForwardForceOfflineAndSurfaceNativeRejection() async throws {
        if !Terminal.isInitialized() {
            Terminal.initWithTokenProvider(TokenProvider.shared)
        }
        let message = "Tax PaymentIntent creation cannot use force offline."
        let nativeError = NSError(
            domain: ErrorConstants.stripeTerminalDomain,
            code: ErrorCode.invalidRequiredParameter.rawValue,
            userInfo: [NSLocalizedDescriptionKey: message]
        )
        let create: @convention(block) (
            Terminal, PaymentIntentParameters, CreateConfiguration, @escaping PaymentIntentCompletionBlock
        ) -> Void = { _, parameters, configuration, completion in
            XCTAssertEqual(parameters.hooks?.inputs?.tax?.calculation, "taxcalc_123")
            XCTAssertEqual(configuration.offlineBehavior.rawValue, OfflineBehavior.forceOffline.rawValue)
            completion(nil, nativeError)
        }
        let selector = #selector(Terminal.createPaymentIntent(_:createConfig:completion:))
        let method = try XCTUnwrap(class_getInstanceMethod(Terminal.self, selector))
        let replacement = imp_implementationWithBlock(create)
        let original = method_setImplementation(method, replacement)
        defer {
            method_setImplementation(method, original)
            imp_removeBlock(replacement)
        }
        let resolved = expectation(description: "Native offline rejection reaches JS")
        sut.createPaymentIntent(
            params: [
                "amount": 1099, "currency": "usd", "offlineBehavior": "force_offline",
                "hooks": ["inputs": ["tax": ["calculation": "taxcalc_123"]]]
            ],
            resolver: { value in
                let error = (value as? NSDictionary)?["error"] as? NSDictionary
                XCTAssertEqual(error?["code"] as? String, "INVALID_REQUIRED_PARAMETER")
                XCTAssertEqual(error?["message"] as? String, message)
                XCTAssertEqual(error?["error_source"] as? String, "native")
                resolved.fulfill()
            },
            rejecter: { _, _, _ in XCTFail("Expected a resolved native error") }
        )
        await fulfillment(of: [resolved], timeout: 5)
    }

    func testTaxHooksOmitMissingAndNullParents() throws {
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks([:]))
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks(["hooks": NSNull()]))
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks(["hooks": [:]])?.inputs)
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks(["hooks": ["inputs": NSNull()]])?.inputs)
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks(["hooks": ["inputs": [:]]])?.inputs?.tax)
        XCTAssertNil(try Mappers.mapToPaymentIntentHooks(["hooks": ["inputs": ["tax": NSNull()]]])?.inputs?.tax)
    }

    func testMalformedTaxHooksResolveBridgeErrorsWithoutCreatingAPayment() {
        let values: [Any] = [
            "not an object", ["inputs": false], ["inputs": ["tax": 1]],
            ["inputs": ["tax": [:]]], ["inputs": ["tax": ["calculation": 123]]]
        ]
        for hooks in values {
            var resolved: NSDictionary?
            sut.createPaymentIntent(
                params: ["amount": 1099, "currency": "usd", "hooks": hooks],
                resolver: { resolved = $0 as? NSDictionary },
                rejecter: { _, _, _ in XCTFail("Expected a resolved bridge error") }
            )
            let error = resolved?["error"] as? NSDictionary
            XCTAssertEqual(error?["code"] as? String, "INVALID_REQUIRED_PARAMETER")
            XCTAssertEqual(error?["error_source"] as? String, "rn")
        }
    }

    func testInvalidCalculationRetainsNativeErrorAttribution() {
        for calculation in ["", "taxcalc_preview_123", "invalid"] {
            var resolved: NSDictionary?
            sut.createPaymentIntent(
                params: ["amount": 1099, "currency": "usd", "hooks": ["inputs": ["tax": ["calculation": calculation]]]],
                resolver: { resolved = $0 as? NSDictionary },
                rejecter: { _, _, _ in XCTFail("Expected a resolved native error") }
            )
            XCTAssertEqual((resolved?["error"] as? NSDictionary)?["error_source"] as? String, "native")
        }
    }

    func testCaptureMethodMapping() {
        XCTAssertNil(Mappers.mapToCaptureMethod(nil), "nil should preserve the SDK's automatic-async default")
        XCTAssertEqual(Mappers.mapToCaptureMethod("automatic"), .automatic)
        XCTAssertEqual(Mappers.mapToCaptureMethod("automatic_async"), .automaticAsync)
        XCTAssertEqual(Mappers.mapToCaptureMethod("manual"), .manual)
        XCTAssertNil(Mappers.mapToCaptureMethod("unknown_value"))

        XCTAssertEqual(Mappers.mapFromCaptureMethod(.automatic), "automatic")
        XCTAssertEqual(Mappers.mapFromCaptureMethod(.automaticAsync), "automatic_async")
        XCTAssertEqual(Mappers.mapFromCaptureMethod(.manual), "manual")
    }

    func testInstallmentsInputIsAbsentWhenPaymentMethodOptionsAreAbsent() throws {
        let installments = try sut.mapToInstallmentsParameters(nil)

        XCTAssertNil(installments)
    }

    func testEmptyPaymentMethodOptionsOmitsInstallments() throws {
        let installments = try sut.mapToInstallmentsParameters([:])

        XCTAssertNil(installments)
    }

    func testEnabledInstallmentsInputBuildsAnEnabledNativeModel() throws {
        let installments = try sut.mapToInstallmentsParameters([
            "installments": ["enabled": true]
        ])

        XCTAssertEqual(installments?.enabled, true)
    }

    func testDisabledInstallmentsInputPreservesFalseInTheNativeModel() throws {
        let installments = try sut.mapToInstallmentsParameters([
            "installments": ["enabled": false]
        ])

        XCTAssertEqual(installments?.enabled, false)
    }

    func testInvalidInstallmentsEnabledInputThrows() {
        XCTAssertThrowsError(try sut.mapToInstallmentsParameters([
            "installments": ["enabled": "true"]
        ]))
    }
}
