import XCTest

@testable import stripe_terminal_react_native
import StripeTerminal

final class MappersTests: XCTestCase {

    override func setUpWithError() throws {
        // Put setup code here. This method is called before the invocation of each test method in the class.
    }

    override func tearDownWithError() throws {
        // Put teardown code here. This method is called after the invocation of each test method in the class.
    }

    func testPersistedPaymentIntentTaxHooksMapping() throws {
        // Use the native JSON decoder, as in IntentErrorCacheTests.
        let decoder = try XCTUnwrap(NSClassFromString("SCPPaymentIntent") as? NSObject.Type)
        let intent = try XCTUnwrap(decoder.perform(NSSelectorFromString("decodedObjectFromJSON:"), with: [
            "id": "pi_123", "object": "payment_intent", "amount": 1099,
            "currency": "usd", "status": "requires_payment_method", "livemode": false,
            "created": 1772066544, "capture_method": "manual",
            "payment_method_types": ["card_present"],
            "hooks": ["inputs": ["tax": ["calculation": "taxcalc_123"]]]
        ])?.takeUnretainedValue() as? PaymentIntent)
        let mapped = Mappers.mapFromPaymentIntent(intent, uuid: "uuid")
        let hooks = mapped["hooks"] as? NSDictionary
        let inputs = hooks?["inputs"] as? NSDictionary
        XCTAssertEqual((inputs?["tax"] as? NSDictionary)?["calculation"] as? String, "taxcalc_123")
    }

    func testLocationStatusMapper() {
        // bric note: Just an example, this isn't really a useful test since this mapper just maps from
        // and to constants
        XCTAssertEqual(Mappers.mapFromLocationStatus(.notSet), "notSet")
    }

    func testMapToTogglesAllowsMissingOptionalText() throws {
        let toggles = try Mappers.mapToToggles([
            ["defaultValue": "enabled"] as NSDictionary
        ])

        let toggle = try XCTUnwrap(toggles.first)
        XCTAssertNil(toggle.title)
        XCTAssertNil(toggle.stripeDescription)
        XCTAssertEqual(toggle.defaultValue, .enabled)
    }

    func testMapFromRequestPartialAuthorization() {
        XCTAssertEqual(Mappers.mapFromRequestPartialAuthorization(CardPresentRequestPartialAuthorization.ifAvailable.rawValue), "if_available")
        XCTAssertEqual(Mappers.mapFromRequestPartialAuthorization(CardPresentRequestPartialAuthorization.never.rawValue), "never")
        XCTAssertEqual(Mappers.mapFromRequestPartialAuthorization(100), "")
        XCTAssertEqual(Mappers.mapFromRequestPartialAuthorization(0), "if_available")
        XCTAssertEqual(Mappers.mapFromRequestPartialAuthorization(1), "never")
    }

    func testMapFromMulticaptureStatus() {
        XCTAssertEqual(Mappers.mapFromMulticaptureStatus(.available), "available")
        XCTAssertEqual(Mappers.mapFromMulticaptureStatus(.unavailable), "unavailable")
        XCTAssertEqual(Mappers.mapFromMulticaptureStatus(.unknown), "unknown")
    }

    func testMapFromOvercaptureStatus() {
        XCTAssertEqual(Mappers.mapFromOvercaptureStatus(.unknown), "unknown")
        XCTAssertEqual(Mappers.mapFromOvercaptureStatus(.notSupported), "notSupported")
        XCTAssertEqual(Mappers.mapFromOvercaptureStatus(.supported), "supported")
    }

    func testMapFromRequestReauthorization() {
        XCTAssertEqual(Mappers.mapFromRequestReauthorization(CardPresentRequestReauthorization.ifAvailable.rawValue), "if_available")
        XCTAssertEqual(Mappers.mapFromRequestReauthorization(CardPresentRequestReauthorization.never.rawValue), "never")
        XCTAssertEqual(Mappers.mapFromRequestReauthorization(100), nil)
        XCTAssertEqual(Mappers.mapFromRequestReauthorization(0), "if_available")
        XCTAssertEqual(Mappers.mapFromRequestReauthorization(1), "never")
    }

    func testMapFromReauthorizationStatus() {
        XCTAssertEqual(Mappers.mapFromReauthorizationStatus(.available), "available")
        XCTAssertEqual(Mappers.mapFromReauthorizationStatus(.unavailable), "unavailable")
        XCTAssertEqual(Mappers.mapFromReauthorizationStatus(.unknown), "unknown")
    }

    func testMapToSetupIntent() throws {
        let params: NSDictionary = [
            "customer" : "fakeCustomer",
            "description" : "fakeDescription",
            "onBehalfOf" : "fakeOnBehalfOf",
            "paymentMethodTypes" : ["card", "cardPresent"],
            "usage" : "onSession"
        ]
        let setupIntent = try Mappers.mapToSetupIntent(params).build()

        XCTAssertEqual(setupIntent.customer, "fakeCustomer")
        XCTAssertEqual(setupIntent.stripeDescription, "fakeDescription")
        XCTAssertEqual(setupIntent.onBehalfOf, "fakeOnBehalfOf")
        XCTAssertEqual(setupIntent.paymentMethodTypes, [PaymentMethodType.card, PaymentMethodType.cardPresent])
        XCTAssertEqual(setupIntent.usage, SetupIntentUsage.onSession)
    }

    func testMapToSetupIntentUsage() {
        XCTAssertEqual(Mappers.mapToSetupIntentUsage("onSession"), SetupIntentUsage.onSession)
        XCTAssertEqual(Mappers.mapToSetupIntentUsage("offSession"), SetupIntentUsage.offSession)
    }

    func testMapToPaymentMethodType() {
        XCTAssertEqual(Mappers.mapToPaymentMethodType("card"), PaymentMethodType.card)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("cardPresent"), PaymentMethodType.cardPresent)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("card_present"), PaymentMethodType.cardPresent)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("interacPresent"), PaymentMethodType.interacPresent)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("interac_present"), PaymentMethodType.interacPresent)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("wechatPay"), PaymentMethodType.wechatPay)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("wechat_pay"), PaymentMethodType.wechatPay)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("affirm"), PaymentMethodType.affirm)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("paynow"), PaymentMethodType.paynow)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("paypay"), PaymentMethodType.paypay)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("klarna"), PaymentMethodType.klarna)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("swish"), PaymentMethodType.swish)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("alipay_plus"), PaymentMethodType.alipayPlus)
        XCTAssertEqual(Mappers.mapToPaymentMethodType("adbPay"), PaymentMethodType.unknown)
    }

    func testMapPaymentIntentPaymentMethodTypes() {
        XCTAssertEqual(
            Mappers.mapPaymentIntentPaymentMethodTypes(["cardPresent", "interacPresent"]),
            [PaymentMethodType.cardPresent, PaymentMethodType.interacPresent]
        )
    }

    func testMapPaymentIntentPaymentMethodTypesEmpty() {
        XCTAssertEqual(
            Mappers.mapPaymentIntentPaymentMethodTypes([]),
            []
        )
    }

    func testMapFromPaymentMethodOptionsOmitsAbsentAuthorizationFieldsAndInstallments() throws {
        let cardPresentParameters = try CardPresentParametersBuilder()
            .setRequestExtendedAuthorization(false)
            .setRequestIncrementalAuthorizationSupport(false)
            .build()
        let options = try PaymentMethodOptionsParametersBuilder(
            cardPresentParameters: cardPresentParameters
        ).build()

        let result = try XCTUnwrap(Mappers.mapFromPaymentMethodOptions(options))
        let cardPresent = try XCTUnwrap(result["cardPresent"] as? NSDictionary)

        XCTAssertEqual(cardPresent["requestExtendedAuthorization"] as? Bool, false)
        XCTAssertEqual(cardPresent["requestIncrementalAuthorizationSupport"] as? Bool, false)
        XCTAssertNil(cardPresent["requestPartialAuthorization"])
        XCTAssertNil(cardPresent["requestReauthorization"])
        XCTAssertNil(cardPresent["installments"])
    }

    func testMapFromPaymentMethodOptionsPreservesAuthorizationValues() throws {
        for (partialAuthorization, reauthorization) in [
            (CardPresentRequestPartialAuthorization.ifAvailable, CardPresentRequestReauthorization.never),
            (.never, .ifAvailable)
        ] {
            let cardPresentParameters = try CardPresentParametersBuilder()
                .setRequestExtendedAuthorization(true)
                .setRequestIncrementalAuthorizationSupport(true)
                .setRequestPartialAuthorization(partialAuthorization)
                .setRequestReauthorization(reauthorization)
                .build()
            let options = try PaymentMethodOptionsParametersBuilder(
                cardPresentParameters: cardPresentParameters
            ).build()

            let result = try XCTUnwrap(Mappers.mapFromPaymentMethodOptions(options))
            let cardPresent = try XCTUnwrap(result["cardPresent"] as? NSDictionary)

            XCTAssertEqual(cardPresent["requestExtendedAuthorization"] as? Bool, true)
            XCTAssertEqual(cardPresent["requestIncrementalAuthorizationSupport"] as? Bool, true)
            XCTAssertEqual(cardPresent["requestPartialAuthorization"] as? String,
                           partialAuthorization == .ifAvailable ? "if_available" : "never")
            XCTAssertEqual(cardPresent["requestReauthorization"] as? String,
                           reauthorization == .ifAvailable ? "if_available" : "never")
        }
    }

    func testMapFromInstallmentDetailsMapsEmptyPlans() throws {
        let details = try makeInstallmentsParameters(enabled: true, availablePlans: [])

        let result = try XCTUnwrap(Mappers.mapFromInstallmentDetails(details))
        let plans = try XCTUnwrap(result["availablePlans"] as? [NSDictionary])

        XCTAssertTrue(plans.isEmpty)
        XCTAssertNil(result["plan"])
    }

    func testMapFromInstallmentDetailsMapsMultiplePlansAndSelectedPlan() throws {
        let firstPlan = try makeInstallmentPlan(type: InstallmentPlanType.fixedCount.rawValue, count: 3, interval: InstallmentPlanInterval.month.rawValue)
        let secondPlan = try makeInstallmentPlan(type: InstallmentPlanType.fixedCount.rawValue, count: 6, interval: InstallmentPlanInterval.month.rawValue)
        let details = try makeInstallmentsParameters(
            enabled: true,
            availablePlans: [firstPlan, secondPlan],
            plan: secondPlan
        )

        let result = try XCTUnwrap(Mappers.mapFromInstallmentDetails(details))
        let plans = try XCTUnwrap(result["availablePlans"] as? [NSDictionary])

        XCTAssertEqual(plans.count, 2)
        XCTAssertEqual(plans[0]["type"] as? String, "fixed_count")
        XCTAssertEqual(plans[0]["count"] as? Int, 3)
        XCTAssertEqual(plans[0]["interval"] as? String, "month")
        XCTAssertEqual(plans[1]["count"] as? Int, 6)
        XCTAssertEqual((result["plan"] as? NSDictionary)?["count"] as? Int, 6)
    }

    func testMapFromInstallmentDetailsOmitsAbsentSelectedPlan() throws {
        let plan = try makeInstallmentPlan(type: InstallmentPlanType.fixedCount.rawValue, count: 3, interval: InstallmentPlanInterval.month.rawValue)
        let details = try makeInstallmentsParameters(enabled: false, availablePlans: [plan])

        let result = try XCTUnwrap(Mappers.mapFromInstallmentDetails(details))

        XCTAssertEqual(result["enabled"] as? Bool, false)
        XCTAssertNil(result["plan"])
    }

    func testMapFromInstallmentPlanDetailsOmitsUnknownTypeAndInterval() throws {
        let unknownType = try makeInstallmentPlan(type: 99, count: 3, interval: 99)
        let knownTypeUnknownInterval = try makeInstallmentPlan(
            type: InstallmentPlanType.fixedCount.rawValue,
            count: 3,
            interval: 99
        )

        XCTAssertNil(Mappers.mapFromInstallmentPlanDetails(unknownType))
        let mapped = try XCTUnwrap(Mappers.mapFromInstallmentPlanDetails(knownTypeUnknownInterval))
        XCTAssertEqual(mapped["type"] as? String, "fixed_count")
        XCTAssertEqual(mapped["count"] as? Int, 3)
        XCTAssertNil(mapped["interval"])
    }

    private func makeInstallmentPlan(type: UInt, count: Int, interval: UInt) throws -> InstallmentPlanDetails {
        let plan = try XCTUnwrap(ObjCRuntimeHelper.createInstance(className: "SCPInstallmentPlanDetails"))
        plan.setValue(NSNumber(value: type), forKey: "type")
        plan.setValue(NSNumber(value: count), forKey: "count")
        plan.setValue(NSNumber(value: interval), forKey: "interval")
        return try XCTUnwrap(plan as? InstallmentPlanDetails)
    }

    private func makeInstallmentsParameters(
        enabled: Bool,
        availablePlans: [InstallmentPlanDetails],
        plan: InstallmentPlanDetails? = nil
    ) throws -> InstallmentsParameters {
        let details = try XCTUnwrap(ObjCRuntimeHelper.createInstance(className: "SCPInstallmentsParameters"))
        details.setValue(enabled, forKey: "enabled")
        details.setValue(availablePlans, forKey: "availablePlans")
        details.setValue(plan, forKey: "plan")
        return try XCTUnwrap(details as? InstallmentsParameters)
    }

    func testCollectInputsReturnsMapper() {
        let textResult = TestableTextResult(skipped: false, text: "Written text from the reader", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        let numericResult = TestableNumericResult(skipped: false, numericString: "123456", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        let phoneResult = TestablePhoneResult(skipped: false, phone: "+1 425-555-1234", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        let emailResult = TestableEmailResult(skipped: false, email: "unit.test@test.com", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        let selectionResult = TestableSelectionResult(skipped: false, selection: "Yes", selectionId: "yes_id", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        let signatureResult = TestableSignatureResult(skipped: false, signatureSvg: "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 974 943\" fill=\"none\" stroke-linecap=\"round\" stroke-linejoin=\"round\" stroke-width=\"10\" stroke=\"black\"><g><path d=\"M468.5171463.52472 L468.5171 463.52472 \"/></g></svg>", toggles: [
            ToggleResult.enabled.rawValue as NSNumber,
            ToggleResult.skipped.rawValue as NSNumber,
        ])
        var output: NSDictionary = Mappers.mapFromCollectInputsResults([
            textResult
        ])
        XCTAssertNotNil(output.object(forKey: "collectInputResults"))
        XCTAssertTrue(output["collectInputResults"] is [NSDictionary])

        var results: [NSDictionary] = output["collectInputResults"] as! [NSDictionary]

        XCTAssertEqual(results.count, 1)
        guard let result = results.first else {
            XCTFail("CollectInput result should have had a result")
            return
        }
        guard
            let skipped = result["skipped"] as? Bool,
            let toggles = result["toggles"] as? [String],
            let formType = result["formType"] as? String,
            let text = result["text"] as? String else {
            XCTFail("CollectInput TestResult should have had text, formType, skipped and toggles")
            return
        }
        XCTAssertFalse(skipped)
        XCTAssertEqual(toggles.count, 2)
        XCTAssertEqual(toggles[0], "enabled")
        XCTAssertEqual(toggles[1], "skipped")
        XCTAssertEqual(formType, "text")
        XCTAssertEqual(text, "Written text from the reader")

        output = Mappers.mapFromCollectInputsResults([
            numericResult, phoneResult, emailResult, selectionResult, signatureResult
        ])
        XCTAssertNotNil(output.object(forKey: "collectInputResults"))
        XCTAssertTrue(output["collectInputResults"] is [NSDictionary])

        results = output["collectInputResults"] as! [NSDictionary]

        let testNumericString = "numericString"
        let testPhone = "phone"
        let testEmail = "email"
        let testSelection = "selection"
        let testSelectionId = "selectionId"
        let testSignatureSvg = "signatureSvg"
        XCTAssertEqual(results.count, 5)
        XCTAssertTrue(results[0][testNumericString] != nil)
        XCTAssertTrue(results[1][testPhone] != nil)
        XCTAssertTrue(results[2][testEmail] != nil)
        XCTAssertTrue(results[3][testSelection] != nil)
        XCTAssertTrue(results[4][testSignatureSvg] != nil)

        XCTAssertTrue(results[0]["formType"] as! String == "numeric")
        XCTAssertTrue(results[1]["formType"] as! String == "phone")
        XCTAssertTrue(results[2]["formType"] as! String == "email")
        XCTAssertTrue(results[3]["formType"] as! String == "selection")
        XCTAssertTrue(results[4]["formType"] as! String == "signature")

        for result in results {
            if ((result.object(forKey: testNumericString)) != nil) {
                guard
                    let skipped = result["skipped"] as? Bool,
                    let toggles = result["toggles"] as? [String],
                    let numericString = result[testNumericString] as? String else {
                    XCTFail("CollectInput NumericResult should have had numericString, skipped and toggles")
                    return
                }
                XCTAssertFalse(skipped)
                XCTAssertEqual(toggles.count, 2)
                XCTAssertEqual(toggles[0], "enabled")
                XCTAssertEqual(toggles[1], "skipped")
                XCTAssertEqual(numericString, "123456")
            }
            if ((result.object(forKey: testPhone)) != nil) {
                guard
                    let skipped = result["skipped"] as? Bool,
                    let toggles = result["toggles"] as? [String],
                    let phone = result[testPhone] as? String else {
                    XCTFail("CollectInput PhoneResult should have had phone, skipped and toggles")
                    return
                }
                XCTAssertFalse(skipped)
                XCTAssertEqual(toggles.count, 2)
                XCTAssertEqual(toggles[0], "enabled")
                XCTAssertEqual(toggles[1], "skipped")
                XCTAssertEqual(phone, "+1 425-555-1234")
            }
            if ((result.object(forKey: testEmail)) != nil) {
                guard
                    let skipped = result["skipped"] as? Bool,
                    let toggles = result["toggles"] as? [String],
                    let email = result[testEmail] as? String else {
                    XCTFail("CollectInput EmailResult should have had email, skipped and toggles")
                    return
                }
                XCTAssertFalse(skipped)
                XCTAssertEqual(toggles.count, 2)
                XCTAssertEqual(toggles[0], "enabled")
                XCTAssertEqual(toggles[1], "skipped")
                XCTAssertEqual(email, "unit.test@test.com")
            }
            if ((result.object(forKey: testSelection)) != nil) {
                guard
                    let skipped = result["skipped"] as? Bool,
                    let toggles = result["toggles"] as? [String],
                    let selection = result[testSelection] as? String,
                    let selectionId = result[testSelectionId] as? String else {
                    XCTFail("CollectInput SelectionResult should have had selection, skipped and toggles")
                    return
                }
                XCTAssertFalse(skipped)
                XCTAssertEqual(toggles.count, 2)
                XCTAssertEqual(toggles[0], "enabled")
                XCTAssertEqual(toggles[1], "skipped")
                XCTAssertEqual(selection, "Yes")
                XCTAssertEqual(selectionId, "yes_id")
            }
            if ((result.object(forKey: testSignatureSvg)) != nil) {
                guard
                    let skipped = result["skipped"] as? Bool,
                    let toggles = result["toggles"] as? [String],
                    let signatureSvg = result[testSignatureSvg] as? String else {
                    XCTFail("CollectInput SignatureResult should have had signatureSvg, skipped and toggles")
                    return
                }
                XCTAssertFalse(skipped)
                XCTAssertEqual(toggles.count, 2)
                XCTAssertEqual(toggles[0], "enabled")
                XCTAssertEqual(toggles[1], "skipped")
                XCTAssertEqual(signatureSvg, "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 974 943\" fill=\"none\" stroke-linecap=\"round\" stroke-linejoin=\"round\" stroke-width=\"10\" stroke=\"black\"><g><path d=\"M468.5171463.52472 L468.5171 463.52472 \"/></g></svg>")
            }
        }
    }

    func testMapToSimulatedCollectInputsResultBehaviors() {
          let testCases: [(input: String, expectedSucceeded: SimulatedCollectInputsSkipBehavior?)] = [
                  ("all", .all),
                  ("none", SimulatedCollectInputsSkipBehavior.none),
                  ("timeout", nil),
                  ("invalid", SimulatedCollectInputsSkipBehavior.none)
          ]

          for (input, expectedBehavior) in testCases {
              let result = Mappers.mapToSimulatedCollectInputsResult(input)

              if let expected = expectedBehavior {
                  guard let succeeded = result as? SimulatedCollectInputsResultSucceeded else {
                      XCTFail("Expected SimulatedCollectInputsResultSucceeded for input '\(input)'")
                      continue
                  }
                  XCTAssertEqual(succeeded.simulatedCollectInputsSkipBehavior, expected, "Wrong skipBehavior for input '\(input)'")
              } else {
                  XCTAssertTrue(result is SimulatedCollectInputsResultTimeout, "Expected SimulatedCollectInputsResultTimeout for input '\(input)'")
              }
          }
    }

    func testMapToSimulatedSurchargeConsentResult() {
        XCTAssertEqual(Mappers.mapToSimulatedSurchargeConsentResult("accepted"), .accepted)
        XCTAssertEqual(Mappers.mapToSimulatedSurchargeConsentResult("declined"), .declined)
        XCTAssertEqual(Mappers.mapToSimulatedSurchargeConsentResult("timeout"), .timeout)
        for input in ["Declined", "", "unknown"] {
            XCTAssertNil(Mappers.mapToSimulatedSurchargeConsentResult(input), "Expected nil for '\(input)'")
        }
    }

    func testMapToUIImage() {
        // Simple 1x1 PNG image
        let base64Image = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=="

        // Test valid data URI with PNG
        let validDataURI = "data:image/png;base64," + base64Image
        let pngImage = Mappers.mapToUIImage(validDataURI)
        XCTAssertNotNil(pngImage, "Should create UIImage from valid PNG data URI")
        XCTAssertEqual(pngImage?.size.width, 1)
        XCTAssertEqual(pngImage?.size.height, 1)

        // Test valid plain base64 string
        XCTAssertNotNil(Mappers.mapToUIImage(base64Image), "Should create UIImage from valid base64 string")

        // Test invalid data URI - missing comma
        let invalidDataURINoComma = "data:image/png;base64" + base64Image
        XCTAssertNil(Mappers.mapToUIImage(invalidDataURINoComma), "Should return nil for data URI without comma")

        // Test invalid data URI - too many components
        let invalidDataURITooMany = "data:image/png;base64,abc,def"
        XCTAssertNil(Mappers.mapToUIImage(invalidDataURITooMany), "Should return nil for data URI with too many components")

        // Test invalid data URI - empty base64
        let invalidDataURIEmpty = "data:image/png;base64,"
        XCTAssertNil(Mappers.mapToUIImage(invalidDataURIEmpty), "Should return nil for data URI with empty base64")

        // Test invalid base64 string
        let invalidBase64 = "not-valid-base64-data"
        XCTAssertNil(Mappers.mapToUIImage(invalidBase64), "Should return nil for invalid base64 string")

        // Test empty string
        let emptyString = ""
        XCTAssertNil(Mappers.mapToUIImage(emptyString), "Should return nil for empty string")
    }

    func testMapToCustomerCancellation() {
        let enable = Mappers.mapToCustomerCancellation("enableIfAvailable")
        XCTAssertEqual(enable, .enableIfAvailable)
        let disable = Mappers.mapToCustomerCancellation("disableIfAvailable")
        XCTAssertEqual(disable, .disableIfAvailable)
    }

    func testMapToCollectDataType() {
        XCTAssertEqual(Mappers.mapToCollectDataType("magstripe"), .magstripe)
        XCTAssertEqual(Mappers.mapToCollectDataType("nfcUid"), .nfcUid)
        XCTAssertNil(Mappers.mapToCollectDataType("unknown"))
        XCTAssertNil(Mappers.mapToCollectDataType("unsupported"))
    }

    func testMapToMotoConfiguration() {
        let nilConfiguration = Mappers.mapToMotoConfiguration(nil)
        XCTAssertEqual(nilConfiguration, nil)
        let emptyConfiguration = Mappers.mapToMotoConfiguration([:])
        XCTAssertEqual(emptyConfiguration?.skipCvc, false)
        let skipCvcConfiguration = Mappers.mapToMotoConfiguration(["skipCvc": true])
        XCTAssertEqual(skipCvcConfiguration?.skipCvc, true)
    }

    func testMapToLocaleConfigMapsHardcodedLocaleConfig() throws {
        let config = try Mappers.mapToLocaleConfig([
            "type": "hardcoded",
            "locale": "fr-FR"
        ])

        let hardcodedConfig = config as? HardcodedLocaleConfig
        XCTAssertNotNil(hardcodedConfig)
        XCTAssertEqual(hardcodedConfig?.locale, "fr-FR")
    }

    func testMapToLocaleConfigMapsCardLanguagePreferenceLocaleConfig() throws {
        let config = try Mappers.mapToLocaleConfig([
            "type": "cardLanguagePreferenceIfAvailable"
        ])

        XCTAssertTrue(config === LocaleConfig.cardLanguagePreferenceIfAvailable)
    }

    func testMapToLocaleConfigReturnsNilForMissingConfig() throws {
        XCTAssertNil(try Mappers.mapToLocaleConfig(nil))
    }

    func testMapToLocaleConfigReturnsNilForHardcodedMissingLocale() throws {
        let config = try Mappers.mapToLocaleConfig([
            "type": "hardcoded"
        ])

        XCTAssertNil(config)
    }

    func testMapToLocaleConfigReturnsNilForUnknownType() throws {
        let config = try Mappers.mapToLocaleConfig([
            "type": "unknown"
        ])

        XCTAssertNil(config)
    }

    func testMapToLocaleConfigPropagatesInvalidHardcodedLocaleError() {
        XCTAssertThrowsError(try Mappers.mapToLocaleConfig([
            "type": "hardcoded",
            "locale": "not_a_locale"
        ]))
    }

    func testBuildCollectPaymentIntentConfigurationWithAllParameters() throws {
        // GIVEN params with all configuration parameters
        let params: NSDictionary = [
            "skipTipping": true,
            "skipDonation": true,
            "tipEligibleAmount": 1000,
            "updatePaymentIntent": true,
            "customerCancellation": "enableIfAvailable",
            "requestDynamicCurrencyConversion": true,
            "surchargeNotice": "Test surcharge notice",
            "allowRedisplay": "always",
            "motoConfiguration": [
                "skipCvc": true
            ]
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with all parameters
        XCTAssertEqual(config.skipTipping, true)
        XCTAssertEqual(config.skipDonation, true)
        XCTAssertEqual(config.updatePaymentIntent, true)
        XCTAssertEqual(config.requestDynamicCurrencyConversion, true)
        XCTAssertEqual(config.customerCancellation, .enableIfAvailable)
        XCTAssertEqual(config.allowRedisplay, .always)
        XCTAssertEqual(config.surchargeNotice, "Test surcharge notice")
        XCTAssertEqual(config.tippingConfiguration?.eligibleAmount, 1000)
        XCTAssertEqual(config.motoConfiguration?.skipCvc, true)
    }

    func testBuildCollectPaymentIntentConfigurationWithSurchargeNoticeWithoutUpdatePaymentIntent() throws {
        let parameterSets: [NSDictionary] = [
            ["surchargeNotice": "Test surcharge notice"],
            ["surchargeNotice": "Test surcharge notice", "updatePaymentIntent": false]
        ]

        for params in parameterSets {
            let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

            XCTAssertFalse(config.updatePaymentIntent)
            XCTAssertEqual(config.surchargeNotice, "Test surcharge notice")
        }
    }

    func testBuildCollectPaymentIntentConfigurationWithSkipDonation() throws {
        // GIVEN params with skipDonation only
        let params: NSDictionary = [
            "skipDonation": true
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with skipDonation enabled
        XCTAssertEqual(config.skipDonation, true)
    }

    func testBuildCollectPaymentIntentConfigurationWithSkipTipping() throws {
        // GIVEN params with skipTipping only
        let params: NSDictionary = [
            "skipTipping": true
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with skipTipping enabled
        XCTAssertEqual(config.skipTipping, true)
    }

    func testBuildCollectPaymentIntentConfigurationWithTipEligibleAmount() throws {
        // GIVEN params with tipEligibleAmount only
        let params: NSDictionary = [
            "tipEligibleAmount": 1000
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with tipping configuration
        XCTAssertEqual(config.tippingConfiguration?.eligibleAmount, 1000)
    }

    func testBuildCollectPaymentIntentConfigurationWithCustomerCancellation() throws {
        // GIVEN params with customerCancellation only
        let params: NSDictionary = [
            "customerCancellation": "enableIfAvailable"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with customerCancellation
        XCTAssertEqual(config.customerCancellation, .enableIfAvailable)
    }

    func testBuildCollectPaymentIntentConfigurationWithAllowRedisplay() throws {
        // GIVEN params with allowRedisplay set to limited
        let params: NSDictionary = [
            "allowRedisplay": "limited"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with allowRedisplay
        XCTAssertEqual(config.allowRedisplay, .limited)
    }

    func testBuildCollectPaymentIntentConfigurationWithMotoConfiguration() throws {
        // GIVEN params with motoConfiguration only
        let params: NSDictionary = [
            "motoConfiguration": [
                "skipCvc": false
            ]
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with motoConfiguration
        XCTAssertEqual(config.motoConfiguration?.skipCvc, false)
    }

    func testBuildCollectPaymentIntentConfigurationWithEmptyParams() throws {
        // GIVEN empty params
        let params: NSDictionary = [:]

        // WHEN building the configuration
        let config = try Mappers.buildCollectPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with defaults
        XCTAssertEqual(config.skipTipping, false)
        XCTAssertEqual(config.skipDonation, false)
        XCTAssertEqual(config.updatePaymentIntent, false)
        XCTAssertEqual(config.requestDynamicCurrencyConversion, false)
        XCTAssertNil(config.tippingConfiguration)
        XCTAssertNil(config.motoConfiguration)
    }

    func testBuildConfirmPaymentIntentConfigurationWithSurchargeAndReturnUrl() throws {
        // GIVEN params with surcharge configuration and returnUrl
        let params: NSDictionary = [
            "surcharge": [
                "amount": 100,
                "consent": [
                    "collection": "enabled",
                    "notice": "Test surcharge notice"
                ]
            ] as [String: Any],
            "returnUrl": "https://example.com/return"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildConfirmPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with returnUrl
        XCTAssertEqual(config.returnUrl, "https://example.com/return")
    }

    func testBuildConfirmPaymentIntentConfigurationWithOnlyReturnUrl() throws {
        // GIVEN params with only returnUrl
        let params: NSDictionary = [
            "returnUrl": "https://example.com/return"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildConfirmPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with returnUrl
        XCTAssertEqual(config.returnUrl, "https://example.com/return")
    }

    func testBuildConfirmPaymentIntentConfigurationWithEmptyParams() throws {
        // GIVEN empty params
        let params: NSDictionary = [:]

        // WHEN building the configuration
        let config = try Mappers.buildConfirmPaymentIntentConfiguration(from: params)

        // THEN configuration should be built successfully with defaults
        XCTAssertNil(config.returnUrl)
    }

    // MARK: - AmountDetails Tests

    func testMapFromAmountDetailsWithNilInputs() {
        let result = Mappers.mapFromAmountDetails(nil)

        let tip = result["tip"] as? NSDictionary
        XCTAssertNotNil(tip)
        XCTAssertNil(tip?["amount"])

        let surcharge = result["surcharge"] as? NSDictionary
        XCTAssertNotNil(surcharge)
        XCTAssertNil(surcharge?["amount"])
        XCTAssertNil(surcharge?["status"])
        XCTAssertNil(surcharge?["maximumAmount"])
    }

    func testMapFromAmountDetailsWithNilSurcharge() {
        let result = Mappers.mapFromAmountDetails(nil)

        let surcharge = result["surcharge"] as? NSDictionary
        XCTAssertNotNil(surcharge)
        XCTAssertNil(surcharge?["amount"])
        XCTAssertNil(surcharge?["status"])
        XCTAssertNil(surcharge?["maximumAmount"])
    }

    // MARK: - Surcharge Tests

    func testMapFromSurchargeStatusKnownValues() {
        XCTAssertEqual(Mappers.mapFromSurchargeStatus(NSNumber(value: SurchargeStatus.available.rawValue)), "available")
        XCTAssertEqual(Mappers.mapFromSurchargeStatus(NSNumber(value: SurchargeStatus.unavailable.rawValue)), "unavailable")
    }

    func testMapFromSurchargeStatusUnknownValueIsNil() {
        XCTAssertNil(Mappers.mapFromSurchargeStatus(NSNumber(value: 99)))
    }

    func testMapFromSurchargeStatusNilIsNil() {
        XCTAssertNil(Mappers.mapFromSurchargeStatus(nil))
    }

    func testMapToSurchargeConfigurationWithConsentWithoutNotice() throws {
        let dict: [String: Any] = [
            "amount": UInt(100),
            "consent": ["collection": "enabled"]
        ]

        let config = try XCTUnwrap(try Mappers.mapToSurchargeConfiguration(from: dict))

        let consent = try XCTUnwrap(config.consent)
        XCTAssertEqual(consent.collection, .enabled)
        XCTAssertNil(consent.notice)
    }

    func testMapToSurchargeConfigurationWithZeroAmountThrowsInvalidRequiredParameter() {
        let dict: [String: Any] = ["amount": UInt(0)]

        XCTAssertThrowsError(try Mappers.mapToSurchargeConfiguration(from: dict)) { error in
            XCTAssertEqual((error as NSError).code, ErrorCode.Code.invalidRequiredParameter.rawValue)
        }
    }

    func testMapToSurchargeConfigurationWithConsentNoticeAtMaxLength() throws {
        let dict: [String: Any] = [
            "amount": UInt(100),
            "consent": ["collection": "enabled", "notice": String(repeating: "a", count: 220)]
        ]

        let config = try XCTUnwrap(try Mappers.mapToSurchargeConfiguration(from: dict))

        XCTAssertEqual(config.consent?.notice?.count, 220)
    }

    func testMapToSurchargeConfigurationWithConsentNoticeOverMaxLengthThrowsInvalidRequiredParameter() {
        let dict: [String: Any] = [
            "amount": UInt(100),
            "consent": ["collection": "enabled", "notice": String(repeating: "a", count: 221)]
        ]

        XCTAssertThrowsError(try Mappers.mapToSurchargeConfiguration(from: dict)) { error in
            XCTAssertEqual((error as NSError).code, ErrorCode.Code.invalidRequiredParameter.rawValue)
        }
    }

    // MARK: - Discovery Configuration Tests

    func testMapToDiscoveryConfigurationForBluetoothScan() throws {
        let config = try Mappers.mapToDiscoveryConfiguration(
            "bluetoothScan",
            simulated: true,
            locationId: nil,
            discoveryFilter: nil,
            timeout: 30
        )

        XCTAssertTrue(config is BluetoothScanDiscoveryConfiguration)
        let bluetoothConfig = config as! BluetoothScanDiscoveryConfiguration
        XCTAssertEqual(bluetoothConfig.timeout, 30)
        XCTAssertEqual(bluetoothConfig.simulated, true)
    }

    func testMapToDiscoveryConfigurationForBluetoothProximity() throws {
        let config = try Mappers.mapToDiscoveryConfiguration(
            "bluetoothProximity",
            simulated: false,
            locationId: nil,
            discoveryFilter: nil,
            timeout: 0
        )

        XCTAssertTrue(config is BluetoothProximityDiscoveryConfiguration)
        let bluetoothConfig = config as! BluetoothProximityDiscoveryConfiguration
        XCTAssertEqual(bluetoothConfig.simulated, false)
    }

    func testMapToDiscoveryConfigurationForInternetWithAllParams() throws {
        let filter = DiscoveryFilter.byReaderId("tmr_123")

        let config = try Mappers.mapToDiscoveryConfiguration(
            "internet",
            simulated: false,
            locationId: "1234",
            discoveryFilter: filter,
            timeout: 60
        )

        XCTAssertTrue(config is InternetDiscoveryConfiguration)
        let internetConfig = config as! InternetDiscoveryConfiguration
        XCTAssertEqual(internetConfig.timeout, 60)
        XCTAssertEqual(internetConfig.simulated, false)
        XCTAssertEqual(internetConfig.locationId, "1234")
    }

    func testMapToDiscoveryConfigurationForUsb() throws {
        let config = try Mappers.mapToDiscoveryConfiguration(
            "usb",
            simulated: true,
            locationId: nil,
            discoveryFilter: nil,
            timeout: 15
        )

        XCTAssertTrue(config is UsbDiscoveryConfiguration)
        let usbConfig = config as! UsbDiscoveryConfiguration
        XCTAssertEqual(usbConfig.timeout, 15)
        XCTAssertEqual(usbConfig.simulated, true)
    }

    func testMapToDiscoveryConfigurationForTapToPay() throws {
        let config = try Mappers.mapToDiscoveryConfiguration(
            "tapToPay",
            simulated: false,
            locationId: nil,
            discoveryFilter: nil,
            timeout: 0
        )

        XCTAssertTrue(config is TapToPayDiscoveryConfiguration)
        let tapToPayConfig = config as! TapToPayDiscoveryConfiguration
        XCTAssertEqual(tapToPayConfig.simulated, false)
    }

    //TODO: defer when iOS support
    // func testMapToDiscoveryFilter() {
    //   let emptyFilter: [String: String] = [:]
    //   let filterReader: [String: String] = ["readerId": "1234"]
    //   let filterSerial: [String: String] = ["serialNumber": "5678"]
    //   XCTAssertEqual(Mappers.mapToDiscoveryFilter(nil), nil)
    //   XCTAssertEqual(Mappers.mapToDiscoveryFilter(emptyFilter), DiscoveryFilter.none())
    //   XCTAssertEqual(Mappers.mapToDiscoveryFilter(filterReader), DiscoveryFilter.byReaderId("1234"))
    //   XCTAssertEqual(Mappers.mapToDiscoveryFilter(filterSerial), DiscoveryFilter.bySerialNumber("5678"))
    // }

    func testBuildCollectSetupIntentConfigurationWithAllParameters() throws {
        // GIVEN params with all configuration parameters
        let params: NSDictionary = [
            "customerCancellation": "enableIfAvailable",
            "motoConfiguration": [
                "skipCvc": true
            ],
            "collectionReason": "saveCard"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectSetupIntentConfiguration(from: params)

        // THEN configuration should be built successfully with all parameters
        XCTAssertEqual(config.customerCancellation, .enableIfAvailable)
        XCTAssertEqual(config.motoConfiguration?.skipCvc, true)
        XCTAssertEqual(config.collectionReason, .saveCard)
    }

    func testBuildCollectSetupIntentConfigurationWithCustomerCancellation() throws {
        // GIVEN params with customerCancellation only
        let params: NSDictionary = [
            "customerCancellation": "disableIfAvailable"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectSetupIntentConfiguration(from: params)

        // THEN configuration should be built successfully with customerCancellation
        XCTAssertEqual(config.customerCancellation, .disableIfAvailable)
    }

    func testBuildCollectSetupIntentConfigurationWithMotoConfiguration() throws {
        // GIVEN params with motoConfiguration only
        let params: NSDictionary = [
            "motoConfiguration": [
                "skipCvc": false
            ]
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectSetupIntentConfiguration(from: params)

        // THEN configuration should be built successfully with motoConfiguration
        XCTAssertEqual(config.motoConfiguration?.skipCvc, false)
    }

    func testBuildCollectSetupIntentConfigurationWithCollectionReason() throws {
        // GIVEN params with collectionReason only
        let params: NSDictionary = [
            "collectionReason": "verify"
        ]

        // WHEN building the configuration
        let config = try Mappers.buildCollectSetupIntentConfiguration(from: params)

        // THEN configuration should be built successfully with collectionReason
        XCTAssertEqual(config.collectionReason, .verify)
    }

    func testBuildCollectSetupIntentConfigurationWithEmptyParams() throws {
        // GIVEN empty params
        let params: NSDictionary = [:]

        // WHEN building the configuration
        let config = try Mappers.buildCollectSetupIntentConfiguration(from: params)

        // THEN configuration should be built successfully with defaults
        XCTAssertNil(config.motoConfiguration)
        // Note: collectionReason may have a default value set by the SDK
    }

    func testDeviceTypeRoundtripMapping() {
        let allDeviceTypes: [DeviceType] = [
            .tapToPay,
            .chipper1X,
            .chipper2X,
            .etna,
            .stripeM2,
            .stripeS700,
            .stripeS700DevKit,
            .stripeS710,
            .stripeS710DevKit,
            .stripeT600,
            .stripeT600DevKit,
            .wiseCube,
            .wisePad3,
            .wisePosE,
            .wisePosEDevKit,
            .verifoneV660p,
            .verifoneV660pDevKit,
            .verifoneM425,
            .verifoneM450,
            .verifoneP630,
            .verifoneUX700,
            .verifoneUX700DevKit,
            .verifoneVM100,
            .verifoneVP100,
            .unknown,
        ]

        for deviceType in allDeviceTypes {
            let rnString = Mappers.mapFromDeviceType(deviceType)
            let mappedBack = Mappers.mapToDeviceType(rnString)
            XCTAssertEqual(
                deviceType,
                mappedBack,
                "DeviceType roundtrip failed for \(deviceType): mapped to \"\(rnString)\", but mapped back to \(String(describing: mappedBack))"
            )
        }
    }

    func testMapFromReaderDisconnectReasonPeerRemovedPairingInformation() {
        XCTAssertEqual(
            Mappers.mapFromReaderDisconnectReason(.peerRemovedPairingInformation),
            "peerRemovedPairingInformation"
        )
    }

    func testMapToSetupIntentCollectionReason() {
        XCTAssertEqual(Mappers.mapToSetupIntentCollectionReason("saveCard"), .saveCard)
        XCTAssertEqual(Mappers.mapToSetupIntentCollectionReason("verify"), .verify)
        XCTAssertNil(Mappers.mapToSetupIntentCollectionReason("invalid"))
        XCTAssertNil(Mappers.mapToSetupIntentCollectionReason(nil))
    }


    // MARK: - mapFromRefund Tests

    func testMapFromRefund_mapsRequiredFields() {
        // SDK Refund objects have init NS_UNAVAILABLE, so we use Obj-C runtime to create a dummy instance
        guard let refund = ObjCRuntimeHelper.createInstance(className: "SCPRefund") else {
            XCTFail("Could not create SCPRefund instance via Obj-C runtime")
            return
        }

        // Set all non-nullable fields via KVC (required to avoid crash when Swift accesses them)
        refund.setValue("re_test_123", forKey: "stripeId")
        refund.setValue(NSNumber(value: 5000), forKey: "amount")
        refund.setValue("usd", forKey: "currency")
        refund.setValue(["key1": "value1"], forKey: "metadata")
        refund.setValue(NSNumber(value: RefundStatus.succeeded.rawValue), forKey: "status")
        refund.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")

        guard let typedRefund = refund as? Refund else {
            XCTFail("SCPRefund instance could not be cast to Refund")
            return
        }
        let mapped = Mappers.mapFromRefund(typedRefund)

        XCTAssertEqual(mapped["id"] as? String, "re_test_123")
        XCTAssertEqual(mapped["amount"] as? UInt, 5000)
        XCTAssertEqual(mapped["currency"] as? String, "usd")
        XCTAssertEqual(mapped["status"] as? String, "succeeded")
        XCTAssertNotNil(mapped["created"])

        guard let metadata = mapped["metadata"] as? NSDictionary else {
            XCTFail("metadata should be an NSDictionary")
            return
        }
        XCTAssertEqual(metadata["key1"] as? String, "value1")

        // Optional fields should be absent when not set
        XCTAssertNil(mapped["balanceTransaction"])
        XCTAssertNil(mapped["chargeId"])
        XCTAssertNil(mapped["description"])
        XCTAssertNil(mapped["failureBalanceTransaction"])
        XCTAssertNil(mapped["failureReason"])
        XCTAssertNil(mapped["paymentIntentId"])
        XCTAssertNil(mapped["reason"])
        XCTAssertNil(mapped["receiptNumber"])
        XCTAssertNil(mapped["sourceTransferReversal"])
        XCTAssertNil(mapped["transferReversal"])
        XCTAssertNil(mapped["nextAction"])
    }

    func testMapFromRefund_mapsOptionalFields() {
        guard let refund = ObjCRuntimeHelper.createInstance(className: "SCPRefund") else {
            XCTFail("Could not create SCPRefund instance via Obj-C runtime")
            return
        }

        // Required fields
        refund.setValue("re_test_456", forKey: "stripeId")
        refund.setValue(NSNumber(value: 1000), forKey: "amount")
        refund.setValue("eur", forKey: "currency")
        refund.setValue([:] as [String: String], forKey: "metadata")
        refund.setValue(NSNumber(value: RefundStatus.pending.rawValue), forKey: "status")

        // Optional fields
        refund.setValue("bt_abc", forKey: "balanceTransaction")
        refund.setValue("ch_xyz", forKey: "chargeId")
        refund.setValue("Test refund", forKey: "stripeDescription")
        refund.setValue("fbt_abc", forKey: "failureBalanceTransaction")
        refund.setValue("expired_or_canceled_card", forKey: "failureReason")
        refund.setValue("pi_abc", forKey: "paymentIntentId")
        refund.setValue("duplicate", forKey: "reason")
        refund.setValue("1234-5678", forKey: "receiptNumber")
        refund.setValue("str_abc", forKey: "sourceTransferReversal")
        refund.setValue("tr_abc", forKey: "transferReversal")
        refund.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")

        guard let typedRefund = refund as? Refund else {
            XCTFail("SCPRefund instance could not be cast to Refund")
            return
        }
        let mapped = Mappers.mapFromRefund(typedRefund)

        XCTAssertEqual(mapped["id"] as? String, "re_test_456")
        XCTAssertEqual(mapped["status"] as? String, "pending")
        XCTAssertEqual(mapped["balanceTransaction"] as? String, "bt_abc")
        XCTAssertEqual(mapped["chargeId"] as? String, "ch_xyz")
        XCTAssertEqual(mapped["description"] as? String, "Test refund")
        XCTAssertEqual(mapped["failureBalanceTransaction"] as? String, "fbt_abc")
        XCTAssertEqual(mapped["failureReason"] as? String, "expired_or_canceled_card")
        XCTAssertEqual(mapped["paymentIntentId"] as? String, "pi_abc")
        XCTAssertEqual(mapped["reason"] as? String, "duplicate")
        XCTAssertEqual(mapped["receiptNumber"] as? String, "1234-5678")
        XCTAssertEqual(mapped["sourceTransferReversal"] as? String, "str_abc")
        XCTAssertEqual(mapped["transferReversal"] as? String, "tr_abc")
        XCTAssertNotNil(mapped["created"])
    }

    func testMapFromRefund_mapsNextAction() {
        let json: NSDictionary = [
            "id": "re_test_next_action",
            "amount": 1000,
            "currency": "usd",
            "created": 1700000000,
            "payment_intent": "pi_test",
            "status": "requires_action",
            "next_action": [
                "type": "display_details",
                "display_details": [
                    "expires_at": 1700000100,
                    "email_sent": [
                        "email_sent_at": 1700000000,
                        "email_sent_to": "customer@example.com"
                    ]
                ]
            ]
        ]
        guard let typedRefund = ObjCRuntimeHelper.decodeRefund(json: json) else {
            XCTFail("Could not decode SCPRefund via Obj-C runtime")
            return
        }

        let mapped = Mappers.mapFromRefund(typedRefund)
        let mappedNextAction = mapped["nextAction"] as? NSDictionary
        let mappedDisplayDetails = mappedNextAction?["displayDetails"] as? NSDictionary
        let mappedEmailSent = mappedDisplayDetails?["emailSent"] as? NSDictionary

        XCTAssertEqual(mapped["status"] as? String, "requiresAction")
        XCTAssertEqual(mappedNextAction?["type"] as? String, "display_details")
        XCTAssertEqual(mappedDisplayDetails?["expiresAt"] as? String, "1700000100000")
        XCTAssertEqual(mappedEmailSent?["emailSentAt"] as? String, "1700000000000")
        XCTAssertEqual(mappedEmailSent?["emailSentTo"] as? String, "customer@example.com")
    }

    func testMapFromRefundStatus() {
        XCTAssertEqual(Mappers.mapFromRefundStatus(.succeeded), "succeeded")
        XCTAssertEqual(Mappers.mapFromRefundStatus(.pending), "pending")
        XCTAssertEqual(Mappers.mapFromRefundStatus(.failed), "failed")
        XCTAssertEqual(Mappers.mapFromRefundStatus(.canceled), "canceled")
        XCTAssertEqual(Mappers.mapFromRefundStatus(.requiresAction), "requiresAction")
        XCTAssertEqual(Mappers.mapFromRefundStatus(.unknown), "unknown")
    }

    // MARK: - mapFromSetupIntent Tests

    func testMapFromSetupIntent_mapsRequiredAndOptionalFields() {
        guard let si = ObjCRuntimeHelper.createInstance(className: "SCPSetupIntent") else {
            XCTFail("Could not create SCPSetupIntent instance via Obj-C runtime")
            return
        }

        let testUuid = "test-uuid-123"

        // Set all non-nullable fields via KVC, then optional fields
        si.setValue("seti_test_789", forKey: "stripeId")
        si.setValue(true, forKey: "livemode")
        si.setValue(NSNumber(value: SetupIntentStatus.requiresConfirmation.rawValue), forKey: "status")
        si.setValue(NSNumber(value: SetupIntentUsage.offSession.rawValue), forKey: "usage")
        si.setValue([
            NSNumber(value: PaymentMethodType.cardPresent.rawValue),
            NSNumber(value: PaymentMethodType.wechatPay.rawValue)
        ], forKey: "paymentMethodTypes")
        si.setValue("cus_test", forKey: "customer")
        si.setValue("Test setup intent", forKey: "stripeDescription")
        si.setValue("app_test", forKey: "application")
        si.setValue("cxl_reason", forKey: "cancellationReason")
        si.setValue("seti_secret_test", forKey: "clientSecret")
        si.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")
        si.setValue("mandate_test", forKey: "mandate")
        si.setValue(["meta_key": "meta_val"], forKey: "metadata")
        si.setValue("acct_test", forKey: "onBehalfOf")
        si.setValue("pm_test", forKey: "paymentMethodId")
        guard let paymentMethod = ObjCRuntimeHelper.createInstance(className: "SCPPaymentMethod") else {
            XCTFail("Could not create SCPPaymentMethod instance via Obj-C runtime")
            return
        }
        paymentMethod.setValue("pm_test", forKey: "stripeId")
        paymentMethod.setValue(NSNumber(value: PaymentMethodType.cardPresent.rawValue), forKey: "type")
        paymentMethod.setValue([:] as [String: String], forKey: "metadata")
        paymentMethod.setValue(false, forKey: "livemode")
        si.setValue(paymentMethod, forKey: "paymentMethod")
        si.setValue("sum_test", forKey: "singleUseMandate")

        guard let typedSI = si as? SetupIntent else {
            XCTFail("SCPSetupIntent instance could not be cast to SetupIntent")
            return
        }
        let mapped = Mappers.mapFromSetupIntent(typedSI, uuid: testUuid)

        XCTAssertEqual(mapped["sdkUuid"] as? String, testUuid)
        XCTAssertEqual(mapped["id"] as? String, "seti_test_789")
        XCTAssertEqual(mapped["livemode"] as? Bool, true)
        XCTAssertEqual(mapped["status"] as? String, "requiresConfirmation")
        XCTAssertEqual(mapped["usage"] as? String, "offSession")
        XCTAssertEqual(mapped["customer"] as? String, "cus_test")
        XCTAssertEqual(mapped["description"] as? String, "Test setup intent")
        XCTAssertEqual(mapped["application"] as? String, "app_test")
        XCTAssertEqual(mapped["cancellationReason"] as? String, "cxl_reason")
        XCTAssertEqual(mapped["clientSecret"] as? String, "seti_secret_test")
        XCTAssertNotNil(mapped["created"])
        XCTAssertEqual(mapped["mandate"] as? String, "mandate_test")
        XCTAssertEqual(mapped["onBehalfOf"] as? String, "acct_test")
        XCTAssertEqual(mapped["paymentMethodId"] as? String, "pm_test")
        XCTAssertEqual((mapped["paymentMethod"] as? NSDictionary)?["id"] as? String, "pm_test")
        XCTAssertEqual(mapped["singleUseMandate"] as? String, "sum_test")
        XCTAssertEqual(mapped["paymentMethodTypes"] as? [String], ["cardPresent", "wechatPay"])

        guard let metadata = mapped["metadata"] as? NSDictionary else {
            XCTFail("metadata should be an NSDictionary")
            return
        }
        XCTAssertEqual(metadata["meta_key"] as? String, "meta_val")
    }

    func testMapFromSetupIntent_nilOptionalFieldsAreAbsent() {
        guard let si = ObjCRuntimeHelper.createInstance(className: "SCPSetupIntent") else {
            XCTFail("Could not create SCPSetupIntent instance via Obj-C runtime")
            return
        }

        // Set all non-nullable fields via KVC (required to avoid crash when Swift accesses them)
        si.setValue(NSNumber(value: SetupIntentStatus.requiresPaymentMethod.rawValue), forKey: "status")
        si.setValue(NSNumber(value: SetupIntentUsage.onSession.rawValue), forKey: "usage")
        si.setValue(false, forKey: "livemode")
        si.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")
        si.setValue([] as [NSNumber], forKey: "paymentMethodTypes")

        guard let typedSI = si as? SetupIntent else {
            XCTFail("SCPSetupIntent instance could not be cast to SetupIntent")
            return
        }
        let mapped = Mappers.mapFromSetupIntent(typedSI, uuid: "uuid")

        XCTAssertEqual(mapped["sdkUuid"] as? String, "uuid")
        XCTAssertEqual(mapped["status"] as? String, "requiresPaymentMethod")
        XCTAssertEqual(mapped["usage"] as? String, "onSession")
        // Optional fields should be nil/absent
        XCTAssertNil(mapped["id"])
        XCTAssertNil(mapped["customer"])
        XCTAssertNil(mapped["latestAttempt"])
        XCTAssertNil(mapped["lastSetupError"])
    }

    func testMapFromPaymentIntent_mapsLatestChargeIdWithoutExpandedCharge() {
        guard let pi = ObjCRuntimeHelper.createInstance(className: "SCPPaymentIntent") else {
            XCTFail("Could not create SCPPaymentIntent instance via Obj-C runtime")
            return
        }

        pi.setValue(100, forKey: "amount")
        pi.setValue(NSNumber(value: CaptureMethod.automaticAsync.rawValue), forKey: "captureMethod")
        pi.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")
        pi.setValue("usd", forKey: "currency")
        pi.setValue(false, forKey: "livemode")
        pi.setValue(NSNumber(value: PaymentIntentStatus.succeeded.rawValue), forKey: "status")
        pi.setValue("ch_latest", forKey: "latestChargeId")
        pi.setValue("ca_test", forKey: "application")
        pi.setValue("prv_test", forKey: "review")
        pi.setValue([
            NSNumber(value: PaymentMethodType.interacPresent.rawValue),
            NSNumber(value: PaymentMethodType.wechatPay.rawValue)
        ], forKey: "paymentMethodTypes")

        guard let typedPI = pi as? PaymentIntent else {
            XCTFail("SCPPaymentIntent instance could not be cast to PaymentIntent")
            return
        }
        let mapped = Mappers.mapFromPaymentIntent(typedPI, uuid: "uuid")

        XCTAssertEqual(mapped["latestChargeId"] as? String, "ch_latest")
        XCTAssertEqual(mapped["application"] as? String, "ca_test")
        XCTAssertEqual(mapped["review"] as? String, "prv_test")
        XCTAssertEqual(mapped["paymentMethodTypes"] as? [String], ["interacPresent", "wechatPay"])
        XCTAssertNil(mapped["latestCharge"])
    }

    func testMapFromCardPresent_mapsStringReadMethod() {
        guard let details = ObjCRuntimeHelper.createInstance(className: "SCPCardPresentDetails") else {
            XCTFail("Could not create SCPCardPresentDetails instance via Obj-C runtime")
            return
        }

        details.setValue("4242", forKey: "last4")
        details.setValue(12, forKey: "expMonth")
        details.setValue(2030, forKey: "expYear")
        details.setValue("visa", forKey: "brand")
        details.setValue("contact_emv", forKey: "readMethod")
        details.setValue("par_test", forKey: "paymentAccountReference")
        details.setValue(NSNumber(value: OvercaptureStatus.supported.rawValue), forKey: "overcaptureStatus")

        guard let typedDetails = details as? CardPresentDetails else {
            XCTFail("SCPCardPresentDetails instance could not be cast to CardPresentDetails")
            return
        }
        let mapped = Mappers.mapFromCardPresent(typedDetails)

        XCTAssertEqual(mapped["readMethod"] as? String, "contact_emv")
        XCTAssertEqual(mapped["paymentAccountReference"] as? String, "par_test")
        XCTAssertEqual(mapped["overcaptureStatus"] as? String, "supported")
    }

    func testMapFromReceiptDetails_usesCanonicalTerminalVerificationResultKey() {
        guard let receipt = ObjCRuntimeHelper.createInstance(className: "SCPReceiptDetails") else {
            XCTFail("Could not create SCPReceiptDetails instance via Obj-C runtime")
            return
        }

        receipt.setValue("Visa", forKey: "applicationPreferredName")
        receipt.setValue("A0000000031010", forKey: "dedicatedFileName")
        receipt.setValue("00", forKey: "authorizationResponseCode")
        receipt.setValue("cryptogram", forKey: "applicationCryptogram")
        receipt.setValue("tvr-value", forKey: "terminalVerificationResults")
        receipt.setValue("tsi-value", forKey: "transactionStatusInformation")
        receipt.setValue("signature", forKey: "cardholderVerificationMethod")

        guard let typedReceipt = receipt as? ReceiptDetails else {
            XCTFail("SCPReceiptDetails instance could not be cast to ReceiptDetails")
            return
        }
        let mapped = Mappers.mapFromReceiptDetails(typedReceipt)

        XCTAssertEqual(mapped["terminalVerificationResult"] as? String, "tvr-value")
        XCTAssertNil(mapped["terminalVerificationResults"])
    }

    // MARK: - mapFromSetupAttempt Tests

    func testMapFromSetupAttempt_nilReturnsNil() {
        let result = Mappers.mapFromSetupAttempt(nil)
        XCTAssertNil(result)
    }

    func testMapFromSetupAttempt_mapsAllFields() {
        guard let attempt = ObjCRuntimeHelper.createInstance(className: "SCPSetupAttempt") else {
            XCTFail("Could not create SCPSetupAttempt instance via Obj-C runtime")
            return
        }

        attempt.setValue("setatt_test_123", forKey: "stripeId")
        attempt.setValue("succeeded", forKey: "status")
        attempt.setValue("seti_parent", forKey: "setupIntent")
        attempt.setValue(true, forKey: "livemode")
        attempt.setValue(NSNumber(value: SetupIntentUsage.offSession.rawValue), forKey: "usage")
        attempt.setValue(Date(timeIntervalSince1970: 1700000000), forKey: "created")
        attempt.setValue("cus_test", forKey: "customer")
        attempt.setValue("acct_test", forKey: "onBehalfOf")
        attempt.setValue("app_test", forKey: "application")
        attempt.setValue("pm_test", forKey: "paymentMethod")

        guard let typedAttempt = attempt as? SetupAttempt else {
            XCTFail("SCPSetupAttempt instance could not be cast to SetupAttempt")
            return
        }
        let mapped = Mappers.mapFromSetupAttempt(typedAttempt)

        XCTAssertEqual(mapped?["id"] as? String, "setatt_test_123")
        XCTAssertEqual(mapped?["status"] as? String, "succeeded")
        XCTAssertEqual(mapped?["setupIntentId"] as? String, "seti_parent")
        XCTAssertEqual(mapped?["livemode"] as? Bool, true)
        XCTAssertEqual(mapped?["usage"] as? String, "offSession")
        XCTAssertNotNil(mapped?["created"])
        XCTAssertEqual(mapped?["customer"] as? String, "cus_test")
        XCTAssertEqual(mapped?["onBehalfOfId"] as? String, "acct_test")
        XCTAssertEqual(mapped?["applicationId"] as? String, "app_test")
        XCTAssertEqual(mapped?["paymentMethodId"] as? String, "pm_test")
        // setupError and paymentMethodDetails are nil by default
        XCTAssertNil(mapped?["setupError"])
        XCTAssertNil(mapped?["paymentMethodDetails"])
    }

    // MARK: - mapFromSetupAttemptPaymentMethodDetails Tests

    func testMapFromSetupAttemptPaymentMethodDetails_nilReturnsNil() {
        let result = Mappers.mapFromSetupAttemptPaymentMethodDetails(nil)
        XCTAssertNil(result)
    }

    func testMapFromSetupAttemptPaymentMethodDetails_mapsType() {
        guard let details = ObjCRuntimeHelper.createInstance(className: "SCPSetupAttemptPaymentMethodDetails") else {
            XCTFail("Could not create SCPSetupAttemptPaymentMethodDetails instance via Obj-C runtime")
            return
        }

        details.setValue(NSNumber(value: PaymentMethodType.cardPresent.rawValue), forKey: "type")

        guard let typedDetails = details as? SetupAttemptPaymentMethodDetails else {
            XCTFail("SCPSetupAttemptPaymentMethodDetails instance could not be cast to SetupAttemptPaymentMethodDetails")
            return
        }
        let mapped = Mappers.mapFromSetupAttemptPaymentMethodDetails(typedDetails)

        XCTAssertEqual(mapped?["type"] as? String, "cardPresent")
        // cardPresent and interacPresent are nil by default
        XCTAssertNil(mapped?["cardPresent"])
        XCTAssertNil(mapped?["interacPresent"])
    }

    // MARK: - mapFromSetupAttemptCardPresentDetails Tests

    func testMapFromSetupAttemptCardPresentDetails_nilReturnsNil() {
        let result = Mappers.mapFromSetupAttemptCardPresentDetails(nil)
        XCTAssertNil(result)
    }

    func testMapFromSetupAttemptCardPresentDetails_mapsFields() {
        guard let details = ObjCRuntimeHelper.createInstance(className: "SCPSetupAttemptCardPresentDetails") else {
            XCTFail("Could not create SCPSetupAttemptCardPresentDetails instance via Obj-C runtime")
            return
        }

        details.setValue("emv_auth_data_value", forKey: "emvAuthData")
        details.setValue("pm_generated_card", forKey: "generatedCard")

        guard let typedDetails = details as? SetupAttemptCardPresentDetails else {
            XCTFail("SCPSetupAttemptCardPresentDetails instance could not be cast to SetupAttemptCardPresentDetails")
            return
        }
        let mapped = Mappers.mapFromSetupAttemptCardPresentDetails(typedDetails)

        XCTAssertEqual(mapped?["emvAuthData"] as? String, "emv_auth_data_value")
        XCTAssertEqual(mapped?["generatedCard"] as? String, "pm_generated_card")
    }

    // MARK: - mapFromSetupIntentStatus Tests

    func testMapFromSetupIntentStatus() {
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.canceled), "canceled")
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.processing), "processing")
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.requiresConfirmation), "requiresConfirmation")
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.requiresPaymentMethod), "requiresPaymentMethod")
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.succeeded), "succeeded")
        XCTAssertEqual(Mappers.mapFromSetupIntentStatus(.requiresAction), "requiresAction")
    }

    // MARK: - mapFromSetupIntentUsage Tests

    func testMapFromSetupIntentUsage() {
        XCTAssertEqual(Mappers.mapFromSetupIntentUsage(.offSession), "offSession")
        XCTAssertEqual(Mappers.mapFromSetupIntentUsage(.onSession), "onSession")
    }

    // MARK: - UpdateComponent tests

    func testMapToUpdateComponent() {
        XCTAssertEqual(Mappers.mapToUpdateComponent("firmware"), .firmware)
        XCTAssertEqual(Mappers.mapToUpdateComponent("config"), .config)
        XCTAssertEqual(Mappers.mapToUpdateComponent("keys"), .keys)
        XCTAssertEqual(Mappers.mapToUpdateComponent("incremental"), .incremental)
        XCTAssertNil(Mappers.mapToUpdateComponent("unknown"))
    }

    func testMapFromUpdateComponents() {
        let components: UpdateComponent = [.firmware, .config]
        let result = Mappers.mapFromUpdateComponents(components)
        XCTAssertTrue(result.contains("firmware"))
        XCTAssertTrue(result.contains("config"))
        XCTAssertEqual(result.count, 2)
    }

    // MARK: - TestReaderUpdate tests

    func testMapToTestReaderUpdateAvailable() {
        let dict: NSDictionary = [
            "type": "available",
            "components": ["firmware", "config"]
        ]
        let result = Mappers.mapToTestReaderUpdate(dict)
        XCTAssertNotNil(result)
        XCTAssertEqual(result!.updateType, .available)
        XCTAssertTrue(result!.components.contains(.firmware))
        XCTAssertTrue(result!.components.contains(.config))
    }

    func testMapToTestReaderUpdateRequired() {
        let dict: NSDictionary = [
            "type": "required",
            "components": ["keys"]
        ]
        let result = Mappers.mapToTestReaderUpdate(dict)
        XCTAssertNotNil(result)
        XCTAssertEqual(result!.updateType, .required)
        XCTAssertTrue(result!.components.contains(.keys))
    }

    func testMapToTestReaderUpdateRequiredOffline() {
        let dict: NSDictionary = [
            "type": "requiredOffline",
            "components": ["incremental"]
        ]
        let result = Mappers.mapToTestReaderUpdate(dict)
        XCTAssertNotNil(result)
        XCTAssertEqual(result!.updateType, .requiredOffline)
    }

    func testMapToTestReaderUpdateLowBattery() {
        let dict: NSDictionary = ["type": "lowBattery"]
        let result = Mappers.mapToTestReaderUpdate(dict)
        XCTAssertNotNil(result)
        XCTAssertEqual(result!.updateType, .lowBattery)
    }

    func testMapToTestReaderUpdateLowBatterySucceedConnect() {
        let dict: NSDictionary = ["type": "lowBatterySucceedConnect"]
        let result = Mappers.mapToTestReaderUpdate(dict)
        XCTAssertNotNil(result)
        XCTAssertEqual(result!.updateType, .lowBatterySucceedConnect)
    }

    func testMapToTestReaderUpdateRandom() {
        let dict: NSDictionary = ["type": "random"]
        let result = Mappers.mapToTestReaderUpdate(dict)
        // random returns a randomly selected type or null, just verify it doesn't crash
    }

    func testMapToTestReaderUpdateUnknownType() {
        let dict: NSDictionary = ["type": "unknown"]
        XCTAssertNil(Mappers.mapToTestReaderUpdate(dict))
    }

    func testMapToTestReaderUpdateMissingType() {
        let dict: NSDictionary = [:]
        XCTAssertNil(Mappers.mapToTestReaderUpdate(dict))

    }

    func testMapToReaderSettingsParametersMapsAccessibilitySettings() {
        let result = Mappers.mapToReaderSettingsParameters([
            "textToSpeechViaSpeakers": true,
        ])

        guard case let .accessibility(parameters) = result else {
            return XCTFail("Expected accessibility parameters")
        }
        XCTAssertTrue(parameters.textToSpeechViaSpeakers)
    }

    func testMapToReaderSettingsParametersMapsBuzzerVolumeLevels() {
        let low = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "low"],
        ])
        let high = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "high"],
        ])
        let custom = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "custom", "volume": 3],
        ])

        guard case let .buzzerVolume(lowParameters) = low,
              case let .buzzerVolume(highParameters) = high,
              case let .buzzerVolume(customParameters) = custom else {
            return XCTFail("Expected buzzer volume parameters")
        }
        XCTAssertEqual(lowParameters.level, .low)
        XCTAssertEqual(highParameters.level, .high)
        XCTAssertEqual(customParameters.level, .custom)
        XCTAssertEqual(customParameters.volume, 3)
    }

    func testMapToReaderSettingsParametersRejectsMixedAndMalformedSettings() {
        let mixed = Mappers.mapToReaderSettingsParameters([
            "textToSpeechViaSpeakers": true,
            "buzzerVolume": ["level": "low"],
        ])
        let malformed = Mappers.mapToReaderSettingsParameters([
            "textToSpeechViaSpeakers": "true",
        ])
        let missingCustomVolume = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "custom"],
        ])
        let fractionalCustomVolume = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "custom", "volume": 3.5],
        ])
        let booleanCustomVolume = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "custom", "volume": true],
        ])
        let outOfRangeCustomVolume = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "custom", "volume": Double(Int.max)],
        ])
        let malformedBuzzerVolume = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": "high",
        ])
        let unsupportedLevel = Mappers.mapToReaderSettingsParameters([
            "buzzerVolume": ["level": "medium"],
        ])

        guard case let .invalid(mixedMessage) = mixed,
              case let .invalid(malformedMessage) = malformed,
              case let .invalid(missingVolumeMessage) = missingCustomVolume,
              case let .invalid(fractionalVolumeMessage) = fractionalCustomVolume,
              case let .invalid(booleanVolumeMessage) = booleanCustomVolume,
              case let .invalid(outOfRangeVolumeMessage) = outOfRangeCustomVolume,
              case let .invalid(malformedBuzzerVolumeMessage) = malformedBuzzerVolume,
              case let .invalid(unsupportedLevelMessage) = unsupportedLevel else {
            return XCTFail("Expected invalid parameter results")
        }
        XCTAssertEqual(
            mixedMessage,
            "You must provide exactly one of textToSpeechViaSpeakers or buzzerVolume."
        )
        XCTAssertEqual(malformedMessage, "textToSpeechViaSpeakers must be a boolean.")
        XCTAssertEqual(
            missingVolumeMessage,
            "You must provide volume when buzzerVolume.level is custom."
        )
        XCTAssertEqual(fractionalVolumeMessage, "buzzerVolume.volume must be an integer.")
        XCTAssertEqual(booleanVolumeMessage, "buzzerVolume.volume must be an integer.")
        XCTAssertEqual(outOfRangeVolumeMessage, "buzzerVolume.volume must be an integer.")
        XCTAssertEqual(malformedBuzzerVolumeMessage, "buzzerVolume must be an object.")
        XCTAssertEqual(unsupportedLevelMessage, "Unsupported buzzerVolume.level: medium.")
    }

    func testMapFromReaderSettingsMapsSupportedBuzzerVolume() throws {
        let accessibility = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderAccessibility")
        )
        accessibility.setValue(
            NSNumber(value: ReaderTextToSpeechStatus.off.rawValue),
            forKey: "textToSpeechStatus"
        )

        let volume = try XCTUnwrap(ObjCRuntimeHelper.createInstance(className: "SCPBuzzerVolume"))
        volume.setValue(NSNumber(value: 3), forKey: "currentVolume")
        volume.setValue(NSNumber(value: 5), forKey: "maxVolume")

        let readerBuzzerVolume = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderBuzzerVolume")
        )
        readerBuzzerVolume.setValue(volume, forKey: "volume")

        let settingsObject = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderSettings")
        )
        settingsObject.setValue(accessibility, forKey: "accessibility")
        settingsObject.setValue(readerBuzzerVolume, forKey: "buzzerVolume")
        let settings = try XCTUnwrap(settingsObject as? ReaderSettings)

        let result = Mappers.mapFromReaderSettings(settings)
        let mappedBuzzerVolume = try XCTUnwrap(result["buzzerVolume"] as? NSDictionary)

        XCTAssertEqual(mappedBuzzerVolume["currentVolume"] as? Int, 3)
        XCTAssertEqual(mappedBuzzerVolume["maxVolume"] as? Int, 5)
        XCTAssertNil(mappedBuzzerVolume["error"])
    }

    func testMapFromReaderSettingsMapsUnsupportedBuzzerVolumeError() throws {
        let accessibility = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderAccessibility")
        )
        accessibility.setValue(
            NSNumber(value: ReaderTextToSpeechStatus.off.rawValue),
            forKey: "textToSpeechStatus"
        )

        let readerBuzzerVolume = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderBuzzerVolume")
        )
        readerBuzzerVolume.setValue(
            NSError(domain: "test", code: 123, userInfo: [NSLocalizedDescriptionKey: "Unsupported"]),
            forKey: "error"
        )

        let settingsObject = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderSettings")
        )
        settingsObject.setValue(accessibility, forKey: "accessibility")
        settingsObject.setValue(readerBuzzerVolume, forKey: "buzzerVolume")
        let settings = try XCTUnwrap(settingsObject as? ReaderSettings)

        let result = Mappers.mapFromReaderSettings(settings)
        let mappedBuzzerVolume = try XCTUnwrap(result["buzzerVolume"] as? NSDictionary)
        let error = try XCTUnwrap(mappedBuzzerVolume["error"] as? NSDictionary)

        XCTAssertEqual(error["message"] as? String, "Unsupported")
        XCTAssertEqual(error["error_source"] as? String, "native")
    }

    func testMapFromReaderSettingsOmitsAccessibilityStatusOnError() throws {
        let accessibility = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderAccessibility")
        )
        accessibility.setValue(
            NSNumber(value: ReaderTextToSpeechStatus.off.rawValue),
            forKey: "textToSpeechStatus"
        )
        accessibility.setValue(
            NSError(domain: "test", code: 123, userInfo: [NSLocalizedDescriptionKey: "Unsupported"]),
            forKey: "error"
        )

        let volume = try XCTUnwrap(ObjCRuntimeHelper.createInstance(className: "SCPBuzzerVolume"))
        volume.setValue(NSNumber(value: 3), forKey: "currentVolume")
        volume.setValue(NSNumber(value: 5), forKey: "maxVolume")
        let readerBuzzerVolume = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderBuzzerVolume")
        )
        readerBuzzerVolume.setValue(volume, forKey: "volume")

        let settingsObject = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderSettings")
        )
        settingsObject.setValue(accessibility, forKey: "accessibility")
        settingsObject.setValue(readerBuzzerVolume, forKey: "buzzerVolume")
        let settings = try XCTUnwrap(settingsObject as? ReaderSettings)

        let result = Mappers.mapFromReaderSettings(settings)
        let mappedAccessibility = try XCTUnwrap(result["accessibility"] as? NSDictionary)

        XCTAssertNil(mappedAccessibility["textToSpeechStatus"])
        let error = try XCTUnwrap(mappedAccessibility["error"] as? NSDictionary)
        XCTAssertEqual(error["error_source"] as? String, "native")
        XCTAssertEqual(error["message"] as? String, "Unsupported")
    }

    func testMapFromReaderSettingsMapsUnknownAccessibilityStatusToError() throws {
        let accessibility = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderAccessibility")
        )
        accessibility.setValue(
            NSNumber(value: ReaderTextToSpeechStatus.unknown.rawValue),
            forKey: "textToSpeechStatus"
        )

        let volume = try XCTUnwrap(ObjCRuntimeHelper.createInstance(className: "SCPBuzzerVolume"))
        volume.setValue(NSNumber(value: 3), forKey: "currentVolume")
        volume.setValue(NSNumber(value: 5), forKey: "maxVolume")
        let readerBuzzerVolume = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderBuzzerVolume")
        )
        readerBuzzerVolume.setValue(volume, forKey: "volume")

        let settingsObject = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderSettings")
        )
        settingsObject.setValue(accessibility, forKey: "accessibility")
        settingsObject.setValue(readerBuzzerVolume, forKey: "buzzerVolume")
        let settings = try XCTUnwrap(settingsObject as? ReaderSettings)

        let result = Mappers.mapFromReaderSettings(settings)
        let mappedAccessibility = try XCTUnwrap(result["accessibility"] as? NSDictionary)
        let accessibilityError = try XCTUnwrap(mappedAccessibility["error"] as? NSDictionary)
        let mappedBuzzerVolume = try XCTUnwrap(result["buzzerVolume"] as? NSDictionary)

        XCTAssertNil(mappedAccessibility["textToSpeechStatus"])
        XCTAssertEqual(accessibilityError["code"] as? String, "UNEXPECTED_SDK_ERROR")
        XCTAssertEqual(accessibilityError["error_source"] as? String, "rn")
        XCTAssertEqual(mappedBuzzerVolume["currentVolume"] as? Int, 3)
        XCTAssertEqual(mappedBuzzerVolume["maxVolume"] as? Int, 5)
        XCTAssertNil(result["error"])
    }

    func testMapFromReaderSettingsRejectsInvalidNativeBuzzerResult() throws {
        let accessibility = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderAccessibility")
        )
        accessibility.setValue(
            NSNumber(value: ReaderTextToSpeechStatus.off.rawValue),
            forKey: "textToSpeechStatus"
        )
        let readerBuzzerVolume = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderBuzzerVolume")
        )
        let settingsObject = try XCTUnwrap(
            ObjCRuntimeHelper.createInstance(className: "SCPReaderSettings")
        )
        settingsObject.setValue(accessibility, forKey: "accessibility")
        settingsObject.setValue(readerBuzzerVolume, forKey: "buzzerVolume")
        let settings = try XCTUnwrap(settingsObject as? ReaderSettings)

        let result = Mappers.mapFromReaderSettings(settings)
        let error = try XCTUnwrap(result["error"] as? NSDictionary)

        XCTAssertEqual(error["code"] as? String, "UNEXPECTED_SDK_ERROR")
        XCTAssertEqual(error["error_source"] as? String, "rn")
    }
}

struct TestableTextResult : stripe_terminal_react_native.TextResult {
    var skipped: Bool
    var text: String?
    var toggles: [NSNumber]
}

struct TestableNumericResult : stripe_terminal_react_native.NumericResult {
    var skipped: Bool
    var numericString: String?
    var toggles: [NSNumber]
}

struct TestablePhoneResult : stripe_terminal_react_native.PhoneResult {
    var skipped: Bool
    var phone: String?
    var toggles: [NSNumber]
}

struct TestableEmailResult : stripe_terminal_react_native.EmailResult {
    var skipped: Bool
    var email: String?
    var toggles: [NSNumber]
}

struct TestableSelectionResult : stripe_terminal_react_native.SelectionResult {
    var skipped: Bool
    var selection: String?
    var selectionId: String?
    var toggles: [NSNumber]
}

struct TestableSignatureResult : stripe_terminal_react_native.SignatureResult {
    var skipped: Bool
    var signatureSvg: String?
    var toggles: [NSNumber]
}

// MARK: - Obj-C Runtime Helper

/// Helper to create instances of SDK classes that have `init NS_UNAVAILABLE`.
/// These are Obj-C classes (NSObject subclasses) so we can use the runtime to
/// allocate + init them, then use KVC (setValue:forKey:) to set properties.
private enum ObjCRuntimeHelper {
    static func decodeRefund(json: NSDictionary) -> Refund? {
        guard let cls = NSClassFromString("SCPRefund") as? NSObject.Type else {
            return nil
        }
        return cls.perform(
            NSSelectorFromString("decodedObjectFromJSON:"),
            with: json
        )?.takeUnretainedValue() as? Refund
    }

    static func createInstance(className: String) -> NSObject? {
        guard let cls = NSClassFromString(className) as? NSObject.Type else {
            return nil
        }
        guard let allocated = cls.perform(NSSelectorFromString("alloc"))?.takeRetainedValue() as? NSObject else {
            return nil
        }
        // takeUnretainedValue is correct here because init returns self for these concrete
        // NSObject subclasses (not class clusters), so the retain from alloc still applies.
        guard let initialized = allocated.perform(NSSelectorFromString("init"))?.takeUnretainedValue() as? NSObject else {
            return nil
        }
        return initialized
    }
}
