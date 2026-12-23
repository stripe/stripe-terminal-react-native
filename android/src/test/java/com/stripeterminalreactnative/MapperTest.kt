package com.stripeterminalreactnative

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.facebook.react.bridge.JavaOnlyArray
import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.ReadableArray
import com.facebook.react.bridge.ReadableMap
import com.stripe.stripeterminal.external.DonationApi
import com.stripe.stripeterminal.external.Surcharging
import com.stripe.stripeterminal.external.models.AllowRedisplay
import com.stripe.stripeterminal.external.models.AmountDetails
import com.stripe.stripeterminal.external.models.BatteryStatus
import com.stripe.stripeterminal.external.models.BuzzerVolumeLevel
import com.stripe.stripeterminal.external.models.DeviceType
import com.stripe.stripeterminal.external.models.CardPresentRequestPartialAuthorization
import com.stripe.stripeterminal.external.models.CardPresentRequestReauthorization
import com.stripe.stripeterminal.external.models.MulticaptureStatus
import com.stripe.stripeterminal.external.models.OvercaptureStatus
import com.stripe.stripeterminal.external.models.CardPresentOptions
import com.stripe.stripeterminal.external.models.CollectDataType
import com.stripe.stripeterminal.external.models.CollectSetupIntentConfiguration
import com.stripe.stripeterminal.external.models.AppTransitionAnimation
import com.stripe.stripeterminal.external.models.AppTransitionPreset
import com.stripe.stripeterminal.external.models.ConnectionConfiguration
import com.stripe.stripeterminal.external.models.TerminalException
import com.stripe.stripeterminal.external.models.CustomerCancellation
import com.stripe.stripeterminal.external.models.DiscoveryConfiguration
import com.stripe.stripeterminal.external.models.DiscoveryFilter
import com.stripe.stripeterminal.external.models.EasyConnectConfiguration
import com.stripe.stripeterminal.external.models.LocaleConfig
import com.stripe.stripeterminal.external.models.PaymentIntent
import com.stripe.stripeterminal.external.models.PaymentIntentHooks
import com.stripe.stripeterminal.external.models.PaymentMethodType
import com.stripe.stripeterminal.external.models.InstallmentDetails
import com.stripe.stripeterminal.external.models.InstallmentPlanDetails
import com.stripe.stripeterminal.external.models.InstallmentPlanInterval
import com.stripe.stripeterminal.external.models.InstallmentPlanType
import com.stripe.stripeterminal.external.models.PaymentMethodOptions
import com.stripe.stripeterminal.external.models.ReaderSoftwareUpdate
import com.stripe.stripeterminal.external.models.ReaderAccessibility
import com.stripe.stripeterminal.external.models.ReaderBuzzerVolume
import com.stripe.stripeterminal.external.models.ReaderSettings
import com.stripe.stripeterminal.external.models.ReaderSettingsParameters
import com.stripe.stripeterminal.external.models.ReaderSupportResult
import com.stripe.stripeterminal.external.models.ReaderTextToSpeechStatus
import com.stripe.stripeterminal.external.models.TerminalErrorCode
import com.stripe.stripeterminal.external.models.ReauthorizationStatus
import com.stripe.stripeterminal.external.models.SurchargeDetails
import com.stripe.stripeterminal.external.models.SurchargeStatus
import com.stripe.stripeterminal.external.models.SurchargeConsentCollection as NativeSurchargeConsentCollection
import com.stripe.stripeterminal.external.models.SimulatedCollectInputsResult
import com.stripe.stripeterminal.external.models.TestReaderUpdate
import com.stripe.stripeterminal.external.models.SimulatedCollectInputsSkipBehavior
import com.stripe.stripeterminal.external.models.SimulatedSurchargeConsentResult
import com.stripe.stripeterminal.external.models.TapToPayUxConfiguration
import com.stripe.stripeterminal.external.models.TapToPayUpdateRequirement
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.ClassRule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class MapperTest {
    @Test
    fun `payment intent maps persisted tax hooks and omits absent hooks`() {
        val intent = mockPaymentIntent()
        assertFalse(mapFromPaymentIntent(intent, "uuid").hasKey("hooks"))
        val hooks = PaymentIntentHooks(
            PaymentIntentHooks.Inputs(
                PaymentIntentHooks.Inputs.Tax("taxcalc_123")
            )
        )
        every { intent.hooks } returns hooks
        assertEquals("taxcalc_123", mapFromPaymentIntent(intent, "uuid").getMap("hooks")
            ?.getMap("inputs")?.getMap("tax")?.getString("calculation"))
        assertFalse(mapFromPaymentIntentHooks(PaymentIntentHooks()).hasKey("inputs"))
    }

    companion object {

        @ClassRule
        @JvmField
        val typeReplacer = ReactNativeTypeReplacementRule()
    }

    @Test
    fun `optional primitive readers treat null as omitted`() {
        val params = JavaOnlyMap().apply {
            putNull("optionalBoolean")
            putNull("optionalInt")
        }

        assertNull(params.getBooleanSafely("optionalBoolean"))
        assertFalse(getBoolean(params, "optionalBoolean"))
        assertTrue(getBoolean(params, "optionalBoolean", defaultValue = true))
        assertNull(getInt(params, "optionalInt"))
    }

    @Test
    fun `test mapToPaymentMethodDetailsType transform`() {
        val paymentMethodTypes = mockk<ReadableArray>()
        every { paymentMethodTypes.toArrayList() } returns arrayListOf("card", "cardPresent")

        val result = mapToPaymentMethodDetailsType(paymentMethodTypes)

        assertTrue(
            result.containsAll(
                listOf(
                    PaymentMethodType.CARD,
                    PaymentMethodType.CARD_PRESENT
                )
            )
        )
    }

    @Test
    fun `test mapToPaymentMethodDetailsType accepts snake_case`() {
        val paymentMethodTypes = mockk<ReadableArray>()
        every { paymentMethodTypes.toArrayList() } returns arrayListOf("card_present", "interac_present", "wechat_pay")

        val result = mapToPaymentMethodDetailsType(paymentMethodTypes)

        assertTrue(
            result.containsAll(
                listOf(
                    PaymentMethodType.CARD_PRESENT,
                    PaymentMethodType.INTERAC_PRESENT,
                    PaymentMethodType.WECHAT_PAY
                )
            )
        )
    }

    @Test
    fun `test mapToPaymentMethodDetailsType includes interacPresent`() {
        val paymentMethodTypes = mockk<ReadableArray>()
        every { paymentMethodTypes.toArrayList() } returns arrayListOf("cardPresent", "interacPresent")

        val result = mapToPaymentMethodDetailsType(paymentMethodTypes)

        assertTrue(
            result.containsAll(
                listOf(
                    PaymentMethodType.CARD_PRESENT,
                    PaymentMethodType.INTERAC_PRESENT
                )
            )
        )
    }

    @Test
    fun `test mapToPaymentMethodDetailsType maps affirm paynow paypay klarna swish Alipay+`() {
        val paymentMethodTypes = mockk<ReadableArray>()
        every { paymentMethodTypes.toArrayList() } returns arrayListOf("affirm", "paynow", "paypay", "klarna", "swish", "alipay_plus")

        val result = mapToPaymentMethodDetailsType(paymentMethodTypes)

        assertTrue(
            result.containsAll(
                listOf(
                    PaymentMethodType.AFFIRM,
                    PaymentMethodType.PAYNOW,
                    PaymentMethodType.PAYPAY,
                    PaymentMethodType.KLARNA,
                    PaymentMethodType.SWISH,
                    PaymentMethodType.ALIPAY_PLUS
                )
            )
        )
    }

    @Test
    fun `test mapToSetupIntentPaymentMethodDetailsType transform`() {
        assertEquals(
            mapFromRequestPartialAuthorization(CardPresentRequestPartialAuthorization.IF_AVAILABLE),
            "if_available"
        )
        assertEquals(
            mapFromRequestPartialAuthorization(CardPresentRequestPartialAuthorization.NEVER),
            "never"
        )
        assertEquals(mapFromRequestPartialAuthorization(null), "")
    }

    @Test
    fun `test mapFromMulticaptureStatus transform`() {
        assertEquals(mapFromMulticaptureStatus(MulticaptureStatus.AVAILABLE), "available")
        assertEquals(mapFromMulticaptureStatus(MulticaptureStatus.UNAVAILABLE), "unavailable")
        assertEquals(mapFromMulticaptureStatus(null), "unknown")
    }

    @Test
    fun `test mapFromOvercaptureStatus transform`() {
        assertEquals(mapFromOvercaptureStatus(OvercaptureStatus.UNKNOWN), "unknown")
        assertEquals(mapFromOvercaptureStatus(OvercaptureStatus.NOT_SUPPORTED), "notSupported")
        assertEquals(mapFromOvercaptureStatus(OvercaptureStatus.SUPPORTED), "supported")
        assertEquals(mapFromOvercaptureStatus(null), "unknown")
    }

    @Test
    fun `test mapFromReauthorizationStatus transform`() {
        assertEquals(mapFromReauthorizationStatus(ReauthorizationStatus.AVAILABLE), "available")
        assertEquals(mapFromReauthorizationStatus(ReauthorizationStatus.UNAVAILABLE), "unavailable")
        assertEquals(mapFromReauthorizationStatus(null), "unknown")
    }

    @Test
    fun `test mapFromBatteryStatus transform`() {
        assertEquals("critical", mapFromBatteryStatus(BatteryStatus.CRITICAL))
        assertEquals("low", mapFromBatteryStatus(BatteryStatus.LOW))
        assertEquals("nominal", mapFromBatteryStatus(BatteryStatus.NOMINAL))
        assertEquals("unknown", mapFromBatteryStatus(BatteryStatus.UNKNOWN))
    }

    @Test
    fun `test mapFromSetupAttempt transform`() {
        val setupAttempt = mockSetupAttempt()
        val result = mapFromSetupAttempt(setupAttempt)
        val expected = expectedSetupAttempt()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromSetupIntentPaymentMethodDetails includes normalized type`() {
        val result = mapFromSetupIntentPaymentMethodDetails(
            mockSetupIntentPaymentMethodDetails()
        )

        assertEquals("cardPresent", result.getString("type"))
    }

    @Test
    fun `test mapFromPaymentIntent transform`() {
        val paymentIntent = mockPaymentIntent()
        val result = mapFromPaymentIntent(paymentIntent, "aa")
        val expected = expectedPaymentIntent()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromPaymentMethodOptions omits absent cardPresent`() {
        val options = mockk<PaymentMethodOptions>()
        every { options.cardPresent } returns null

        val result = assertNotNull(mapFromPaymentMethodOptions(options))

        assertEquals(JavaOnlyMap(), result)
    }

    @Test
    fun `test mapFromPaymentMethodOptions omits absent authorization fields`() {
        val cardPresent = mockk<CardPresentOptions>()
        every { cardPresent.requestExtendedAuthorization } returns null
        every { cardPresent.requestIncrementalAuthorizationSupport } returns null
        every { cardPresent.requestPartialAuthorization } returns null
        every { cardPresent.requestReauthorization } returns null
        every { cardPresent.installments } returns null
        val options = mockk<PaymentMethodOptions>()
        every { options.cardPresent } returns cardPresent

        val result = assertNotNull(mapFromPaymentMethodOptions(options))
        val cardPresentMap = assertNotNull(result.getMap("cardPresent"))

        assertEquals(JavaOnlyMap(), cardPresentMap)
    }

    @Test
    fun `test mapFromPaymentMethodOptions preserves authorization values without installments`() {
        val cardPresent = mockk<CardPresentOptions>()
        every { cardPresent.requestExtendedAuthorization } returns false
        every { cardPresent.requestIncrementalAuthorizationSupport } returns true
        every { cardPresent.requestPartialAuthorization } returns CardPresentRequestPartialAuthorization.IF_AVAILABLE
        every { cardPresent.requestReauthorization } returns CardPresentRequestReauthorization.NEVER
        every { cardPresent.installments } returns null
        val options = mockk<PaymentMethodOptions>()
        every { options.cardPresent } returns cardPresent

        val result = assertNotNull(mapFromPaymentMethodOptions(options))
        val cardPresentMap = assertNotNull(result.getMap("cardPresent"))

        assertEquals(JavaOnlyMap().apply {
            putBoolean("requestExtendedAuthorization", false)
            putBoolean("requestIncrementalAuthorizationSupport", true)
            putString("requestPartialAuthorization", "if_available")
            putString("requestReauthorization", "never")
        }, cardPresentMap)
    }

    @Test
    fun `test mapFromInstallmentDetails maps empty available plans`() {
        val details = InstallmentDetails(enabled = true, availablePlans = emptyList())
        val result = mapFromInstallmentDetails(details)

        assertEquals(true, result?.getBoolean("enabled"))
        assertEquals(0, result?.getArray("availablePlans")?.size())
        assertFalse(result?.hasKey("plan") == true)
    }

    @Test
    fun `test mapFromInstallmentAvailablePlans maps one plan`() {
        val plan = InstallmentPlanDetails(
            type = InstallmentPlanType.FIXED_COUNT,
            count = 3,
            interval = InstallmentPlanInterval.MONTH,
        )

        val result = mapFromInstallmentAvailablePlans(listOf(plan))

        assertEquals(1, result.size())
        assertEquals("fixed_count", result.getMap(0)?.getString("type"))
    }

    @Test
    fun `test mapFromInstallmentDetails maps multiple available plans and selected plan`() {
        val firstPlan = InstallmentPlanDetails(
            type = InstallmentPlanType.FIXED_COUNT,
            count = 3,
            interval = InstallmentPlanInterval.MONTH,
        )
        val secondPlan = firstPlan.copy(count = 6)
        val details = InstallmentDetails(
            enabled = true,
            availablePlans = listOf(firstPlan, secondPlan),
            plan = secondPlan,
        )

        val result = mapFromInstallmentDetails(details)
        val plans = result?.getArray("availablePlans")

        assertEquals(2, plans?.size())
        assertEquals("fixed_count", plans?.getMap(0)?.getString("type"))
        assertEquals(3, plans?.getMap(0)?.getInt("count"))
        assertEquals("month", plans?.getMap(0)?.getString("interval"))
        assertEquals(6, result?.getMap("plan")?.getInt("count"))
    }

    @Test
    fun `test mapFromInstallmentDetails omits selected plan when absent`() {
        val details = InstallmentDetails(
            enabled = false,
            availablePlans = listOf(
                InstallmentPlanDetails(
                    type = InstallmentPlanType.FIXED_COUNT,
                    count = 3,
                    interval = InstallmentPlanInterval.MONTH,
                )
            ),
        )

        val result = mapFromInstallmentDetails(details)

        assertEquals(false, result?.getBoolean("enabled"))
        assertFalse(result?.hasKey("plan") == true)
    }

    @Test
    fun `test mapFromPaymentMethod transform`() {
        val paymentMethod = mockPaymentMethod()
        val result = mapFromPaymentMethod(paymentMethod)
        val expected = expectedPaymentMethod()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromSetupIntent transform`() {
        val setupIntent = mockSetupIntent()
        val result = mapFromSetupIntent(setupIntent, "aa")
        val expected = expectedSetupIntent()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromCharge transform`() {
        val charge = mockCharge()
        val result = mapFromCharge(charge)
        val expected = expectedCharge()
        assertEquals(result, expected)
    }

    @Test
    fun `test optional PaymentIntent fields are omitted when null`() {
        val offlineDetails = mockOfflineDetails()
        every { offlineDetails.cardPresentDetails } returns null
        every { offlineDetails.amountDetails } returns null
        val paymentIntent = mockPaymentIntent()
        every { paymentIntent.id } returns null
        every { paymentIntent.captureMethod } returns null
        every { paymentIntent.currency } returns null
        every { paymentIntent.offlineDetails } returns offlineDetails

        val result = mapFromPaymentIntent(paymentIntent, "aa")

        assertFalse(result.hasKey("id"))
        assertFalse(result.hasKey("captureMethod"))
        assertFalse(result.hasKey("currency"))
        val mappedOfflineDetails = assertNotNull(result.getMap("offlineDetails"))
        assertFalse(mappedOfflineDetails.hasKey("cardPresentDetails"))
        assertFalse(mappedOfflineDetails.hasKey("amountDetails"))
    }

    @Test
    fun `test optional SetupIntent fields are omitted when null`() {
        val setupIntent = mockSetupIntent()
        every { setupIntent.id } returns null
        val setupIntentResult = mapFromSetupIntent(setupIntent, "aa")

        val cardPresentDetails = mockSetupIntentCardPresentDetails()
        every { cardPresentDetails.emvAuthData } returns null
        every { cardPresentDetails.generatedCard } returns null
        val cardPresentResult = assertNotNull(
            mapFromSetupIntentCardPresentDetails(cardPresentDetails)
        )

        assertFalse(setupIntentResult.hasKey("id"))
        assertFalse(cardPresentResult.hasKey("emvAuthData"))
        assertFalse(cardPresentResult.hasKey("generatedCard"))
    }

    @Test
    fun `test optional Charge and card present fields are omitted when null`() {
        val cardPresentDetails = mockCardPresentDetails()
        every { cardPresentDetails.brand } returns null
        every { cardPresentDetails.last4 } returns null
        every { cardPresentDetails.readMethod } returns null
        every { cardPresentDetails.receiptDetails } returns null
        val paymentMethodDetails = mockPaymentMethodDetails()
        every { paymentMethodDetails.cardPresentDetails } returns cardPresentDetails
        val charge = mockCharge()
        every { charge.currency } returns null
        every { charge.paymentMethodDetails } returns paymentMethodDetails

        val result = mapFromCharge(charge)
        val mappedPaymentMethodDetails = assertNotNull(result.getMap("paymentMethodDetails"))
        val mappedCardPresentDetails = assertNotNull(
            mappedPaymentMethodDetails.getMap("cardPresentDetails")
        )

        assertFalse(result.hasKey("currency"))
        assertFalse(mappedCardPresentDetails.hasKey("brand"))
        assertFalse(mappedCardPresentDetails.hasKey("last4"))
        assertFalse(mappedCardPresentDetails.hasKey("readMethod"))
        assertFalse(mappedCardPresentDetails.hasKey("receipt"))
    }

    @Test
    fun `test optional offline card present fields are omitted when null`() {
        val cardPresentDetails = mockOfflineCardPresentDetails()
        every { cardPresentDetails.brand } returns null
        every { cardPresentDetails.cardholderName } returns null
        every { cardPresentDetails.last4 } returns null
        every { cardPresentDetails.readMethod } returns null
        every { cardPresentDetails.receiptDetails } returns null
        val offlineDetails = mockOfflineDetails()
        every { offlineDetails.cardPresentDetails } returns cardPresentDetails
        val paymentIntent = mockPaymentIntent()
        every { paymentIntent.offlineDetails } returns offlineDetails

        val result = mapFromPaymentIntent(paymentIntent, "aa")
        val mappedOfflineDetails = assertNotNull(result.getMap("offlineDetails"))
        val mappedCardPresentDetails = assertNotNull(
            mappedOfflineDetails.getMap("cardPresentDetails")
        )

        assertFalse(mappedCardPresentDetails.hasKey("brand"))
        assertFalse(mappedCardPresentDetails.hasKey("cardholderName"))
        assertFalse(mappedCardPresentDetails.hasKey("last4"))
        assertFalse(mappedCardPresentDetails.hasKey("readMethod"))
        assertFalse(mappedCardPresentDetails.hasKey("receiptDetails"))
    }

    @Test
    fun `test optional ReceiptDetails fields are omitted when null`() {
        assertNull(mapFromReceiptDetails(null))

        val receiptDetails = mockReceiptDetails()
        every { receiptDetails.accountType } returns null
        every { receiptDetails.applicationCryptogram } returns null
        every { receiptDetails.applicationPreferredName } returns null
        every { receiptDetails.authorizationCode } returns null
        every { receiptDetails.authorizationResponseCode } returns null
        every { receiptDetails.cvm } returns null
        every { receiptDetails.dedicatedFileName } returns null
        every { receiptDetails.tsi } returns null
        every { receiptDetails.tvr } returns null

        val result = assertNotNull(mapFromReceiptDetails(receiptDetails))

        listOf(
            "accountType",
            "applicationCryptogram",
            "applicationPreferredName",
            "authorizationCode",
            "authorizationResponseCode",
            "cvm",
            "dedicatedFileName",
            "transactionStatusInformation",
            "terminalVerificationResult"
        ).forEach { assertFalse(result.hasKey(it)) }
    }

    @Test
    fun `test optional Location and QR code fields are omitted when null`() {
        val location = mockLocation()
        every { location.id } returns null
        every { location.livemode } returns null
        val locationResult = assertNotNull(mapFromLocation(location))

        val qrCodeDisplayData = mockQrCodeDisplayData()
        every { qrCodeDisplayData.qrCodeImageUrlSvg } returns null
        val qrCodeResult = mapFromQrCodeDisplayData(qrCodeDisplayData)

        assertFalse(locationResult.hasKey("id"))
        assertFalse(locationResult.hasKey("livemode"))
        assertFalse(qrCodeResult.hasKey("imageUrlSvg"))
    }

    @Test
    fun `test mapFromRefund transform`() {
        val refund = mockRefund()
        val result = mapFromRefund(refund)
        val expected = expectedRefund()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromCardDetails transform`() {
        val cardDetails = mockCardDetails()
        val result = mapFromCardDetails(cardDetails)
        val expected = expectedCardDetails()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromGeneratedFrom transform`() {
        val generatedFrom = mockGeneratedFrom()
        val result = mapFromGeneratedFrom(generatedFrom)
        val expected = expectedGeneratedFrom()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromNextAction transform`() {
        val nextAction = mockNextAction()
        val result = mapFromNextAction(nextAction)
        val expected = expectedNextAction()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromRedirectToUrl transform`() {
        val redirectUrl = mockRedirectUrl()
        val result = mapFromRedirectToUrl(redirectUrl)
        val expected = expectedRedirectUrl()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromUseStripeSdk transform`() {
        val stripeSdk = mockUseStripeSdk()
        val result = mapFromUseStripeSdk(stripeSdk)
        val expected = expectedUseStripeSdk()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapFromWechatPayDisplayQrCode transform`() {
        val wechatPayDisplayQrCode = mockWechatPayDisplayQrCode()
        val result = mapFromWechatPayDisplayQrCode(wechatPayDisplayQrCode)
        val expected = expectedWechatPayDisplayQrCode()
        assertEquals(result, expected)
    }

    @Test
    fun `test mapToTapZone transform`() {
        assertEquals(
            TapToPayUxConfiguration.TapZone.Default,
            mapToTapZone("abc", 1f, 2f, 3f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Default,
            mapToTapZone("default", 1f, 2f, 3f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Above(1f),
            mapToTapZone("above", 1f, 2f, 3f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Below(1f),
            mapToTapZone("below", 1f, 2f, 3f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Front(0.5f, 0.6f),
            mapToTapZone("front", 1f, 0.5f, 0.6f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Behind(0.5f, 0.6f),
            mapToTapZone("behind", 1f, 0.5f, 0.6f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Left(1f),
            mapToTapZone("left", 1f, 2f, 3f)
        )
        assertEquals(
            TapToPayUxConfiguration.TapZone.Right(1f),
            mapToTapZone("right", 1f, 2f, 3f)
        )
    }

    @Test
    fun `test mapToTheme transform and system default`() {
        assertEquals(TapToPayUxConfiguration.Theme.DARK, mapToTheme("dark"))
        assertEquals(TapToPayUxConfiguration.Theme.LIGHT, mapToTheme("light"))
        assertEquals(TapToPayUxConfiguration.Theme.SYSTEM, mapToTheme("system"))
        assertEquals(TapToPayUxConfiguration.Theme.SYSTEM, mapToTheme(null))
        assertEquals(TapToPayUxConfiguration.Theme.SYSTEM, mapToTheme("unknown"))
    }

    @Test
    fun `hexToArgb maps invalid colors to an invalid parameter error`() {
        mockkStatic(Color::class)
        every { Color.parseColor("not-a-color") } throws IllegalArgumentException()

        listOf("", "not-a-color").forEach { color ->
            val exception = assertFailsWith<BridgeException> { hexToArgb(color) }

            assertEquals(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, exception.error.errorCode)
            assertEquals("Invalid ARGB hex format", exception.message)
        }
    }

    @Test
    fun `mapToTapToPayColor maps invalid types to an invalid parameter error`() {
        val colorScheme = JavaOnlyMap().apply { putInt("primary", 123) }

        val exception = assertFailsWith<BridgeException> {
            mapToTapToPayColor(colorScheme, "primary")
        }

        assertEquals(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, exception.error.errorCode)
        assertEquals("Invalid ARGB hex format", exception.message)
    }

    @Test
    fun `mapToTapToPayColor maps missing and null colors to default`() {
        val colorScheme = JavaOnlyMap().apply { putNull("primary") }

        assertEquals(
            TapToPayUxConfiguration.Color.Default,
            mapToTapToPayColor(colorScheme, "primary")
        )
        assertEquals(
            TapToPayUxConfiguration.Color.Default,
            mapToTapToPayColor(colorScheme, "success")
        )
    }

    @Test
    fun `test mapToCustomerCancellation transform`() {
        assertEquals(
            mapToCustomerCancellation("enableIfAvailable"),
            CustomerCancellation.ENABLE_IF_AVAILABLE
        )
        assertEquals(
            mapToCustomerCancellation("disableIfAvailable"),
            CustomerCancellation.DISABLE_IF_AVAILABLE
        )
    }

    @Test
    fun `test mapFromCollectDataType transform`() {
        assertEquals(CollectDataType.MAGSTRIPE, mapFromCollectDataType("magstripe"))
        assertEquals(CollectDataType.NFC_UID, mapFromCollectDataType("nfcUid"))
        assertNull(mapFromCollectDataType("unknown"))
        assertNull(mapFromCollectDataType("unsupported"))
    }

    @Test
    fun `test mapToDiscoveryFilter transform`() {
        assertEquals(
            mapToDiscoveryFilter(null),
            null
        )
        val serialMap = JavaOnlyMap().apply {
            putString("serialNumber", "1234")
        }
        val readerMap = JavaOnlyMap().apply {
            putString("readerId", "tmr_5678")
        }
        assertEquals(
            mapToDiscoveryFilter(serialMap),
            DiscoveryFilter.BySerial("1234")
        )
        assertEquals(
            mapToDiscoveryFilter(readerMap),
            DiscoveryFilter.ByReaderId("tmr_5678")
        )
    }

    @Test
    fun `test mapToLocaleConfig maps hardcoded locale config`() {
        val params = JavaOnlyMap().apply {
            putString("type", "hardcoded")
            putString("locale", "fr-FR")
        }

        val result = mapToLocaleConfig(params)

        assertTrue(result is LocaleConfig.HardcodedLocale)
        assertEquals("fr-FR", result.locale)
    }

    @Test
    fun `test mapToLocaleConfig maps card language preference locale config`() {
        val params = JavaOnlyMap().apply {
            putString("type", "cardLanguagePreferenceIfAvailable")
        }

        val result = mapToLocaleConfig(params)

        assertSame(LocaleConfig.CardLanguagePreferenceIfAvailable, result)
    }

    @Test
    fun `test mapToLocaleConfig returns null for missing config`() {
        val result = mapToLocaleConfig(null)

        assertNull(result)
    }

    @Test
    fun `test mapToLocaleConfig returns null for hardcoded missing locale`() {
        val params = JavaOnlyMap().apply {
            putString("type", "hardcoded")
        }

        val result = mapToLocaleConfig(params)

        assertNull(result)
    }

    @Test
    fun `test mapToLocaleConfig returns null for unknown type`() {
        val params = JavaOnlyMap().apply {
            putString("type", "unknown")
        }

        val result = mapToLocaleConfig(params)

        assertNull(result)
    }

    @Test
    fun `test mapToLocaleConfig propagates invalid hardcoded locale error`() {
        val params = JavaOnlyMap().apply {
            putString("type", "hardcoded")
            putString("locale", "not_a_locale")
        }

        assertFailsWith<TerminalException> {
            mapToLocaleConfig(params)
        }
    }

    @Test
    fun `test mapToMotoConfiguration transform`() {
        assertEquals(
            mapToMotoConfiguration(null),
            null
        )
        assertEquals(
            mapToMotoConfiguration(JavaOnlyMap())?.skipCvc,
            false
        )
        assertEquals(
            mapToMotoConfiguration(JavaOnlyMap().apply {
                putBoolean("skipCvc", true)
            })?.skipCvc,
            true
        )
        assertEquals(
            mapToMotoConfiguration(JavaOnlyMap().apply {
                putNull("skipCvc")
            })?.skipCvc,
            false
        )
    }

    @Test
    fun `test mapToSetupIntentParameters transform`() {
        val params = mockk<ReadableMap>()
        val paymentMethodTypes = mockk<ReadableArray>()
        val metadata = mockk<ReadableMap>()

        every { params.getString("customer") } returns "fakeCustomer"
        every { params.getString("usage") } returns "fakeUsage"
        every { params.getString("description") } returns "fakeDescription"
        every { params.getString("onBehalfOf") } returns "fakeOnBehalfOf"
        every { params.getArray("paymentMethodTypes") } returns paymentMethodTypes
        every { params.getMap("metadata") } returns metadata

        every { paymentMethodTypes.toArrayList() } returns arrayListOf("card")
        every { metadata.toHashMap() } returns hashMapOf("key1" to "value1", "key2" to "value2")

        val result = mapToSetupIntentParameters(params)

        assertEquals("fakeCustomer", result.customer)
        assertEquals("fakeUsage", result.usage)
        assertEquals("fakeDescription", result.description)
        assertEquals("fakeOnBehalfOf", result.onBehalfOf)
        assertTrue(matchesMap(mapOf("key1" to "value1", "key2" to "value2"), result.metadata))
        assertTrue(
            result.paymentMethodTypes.containsAll(
                listOf(
                    PaymentMethodType.CARD
                )
            )
        )
    }

    @Test
    fun `test mapFromSimulatedCollectInputsBehavior transform`() {
        val notSkipInputBehavior = mapFromSimulatedCollectInputsBehavior("none")
        assertTrue {
            notSkipInputBehavior is SimulatedCollectInputsResult.SimulatedCollectInputsResultSucceeded &&
                    notSkipInputBehavior.simulatedCollectInputsSkipBehavior == SimulatedCollectInputsSkipBehavior.NONE
        }

        val skipAllInputBehavior = mapFromSimulatedCollectInputsBehavior("all")
        assertTrue {
            skipAllInputBehavior is SimulatedCollectInputsResult.SimulatedCollectInputsResultSucceeded &&
                    skipAllInputBehavior.simulatedCollectInputsSkipBehavior == SimulatedCollectInputsSkipBehavior.ALL
        }

        val timeoutBehavior = mapFromSimulatedCollectInputsBehavior("timeout")
        assertTrue {
            timeoutBehavior is SimulatedCollectInputsResult.SimulatedCollectInputsResultTimeout
        }

        val unexpectedBehavior = mapFromSimulatedCollectInputsBehavior("unexpected")
        assertTrue {
            unexpectedBehavior is SimulatedCollectInputsResult.SimulatedCollectInputsResultSucceeded &&
                    unexpectedBehavior.simulatedCollectInputsSkipBehavior == SimulatedCollectInputsSkipBehavior.NONE
        }
    }

    @Test
    fun `mapToSimulatedSurchargeConsentResult maps supported values`() {
        assertEquals(SimulatedSurchargeConsentResult.ACCEPTED, mapToSimulatedSurchargeConsentResult("accepted"))
        assertEquals(SimulatedSurchargeConsentResult.DECLINED, mapToSimulatedSurchargeConsentResult("declined"))
        assertEquals(SimulatedSurchargeConsentResult.TIMEOUT, mapToSimulatedSurchargeConsentResult("timeout"))
    }

    @Test
    fun `mapToSimulatedSurchargeConsentResult returns null for unsupported values`() {
        listOf("Declined", "", "unknown").forEach {
            assertNull(mapToSimulatedSurchargeConsentResult(it), "Expected null for '$it'")
        }
    }

    @Test
    fun `test mapToBitmap`() {
        // Simple 1x1 PNG image
        val base64Image =
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=="
        val expectedImageBytes = Base64.getDecoder().decode(base64Image)

        // Mock BitmapFactory.decodeByteArray
        mockkStatic(BitmapFactory::class)
        val mockBitmap = mockk<Bitmap>()
        every { BitmapFactory.decodeByteArray(any(), any(), any()) } returns mockBitmap

        // Test valid data URI with PNG
        val validDataURI = "data:image/png;base64,$base64Image"
        assertEquals(mockBitmap, mapToBitmap(validDataURI))
        verify { BitmapFactory.decodeByteArray(expectedImageBytes, 0, expectedImageBytes.size) }

        // Test valid plain base64 string
        assertEquals(mockBitmap, mapToBitmap(base64Image))
        verify { BitmapFactory.decodeByteArray(expectedImageBytes, 0, expectedImageBytes.size) }

        // Test invalid data URI - missing comma
        val invalidDataURINoComma = "data:image/png;base64$base64Image"
        assertEquals(null, mapToBitmap(invalidDataURINoComma))

        // Test invalid data URI - too many components
        val invalidDataURITooMany = "data:image/png;base64,abc,def"
        assertEquals(null, mapToBitmap(invalidDataURITooMany))

        // Test invalid data URI - empty base64
        val invalidDataURIEmpty = "data:image/png;base64,"
        assertEquals(null, mapToBitmap(invalidDataURIEmpty))

        // Test invalid base64 string
        val invalidBase64 = "not-valid-base64-data"
        assertEquals(null, mapToBitmap(invalidBase64))

        // Test empty string
        val emptyString = ""
        assertEquals(null, mapToBitmap(emptyString))
    }

    @Test
    fun `test buildConfirmPaymentIntentConfiguration with surcharge and returnUrl`() {
        // GIVEN params with surcharge configuration and returnUrl
        val params = JavaOnlyMap().apply {
            putMap("surcharge", JavaOnlyMap().apply {
                putInt("amount", 100)
                putMap("consent", JavaOnlyMap().apply {
                    putString("collection", "enabled")
                    putString("notice", "Test surcharge notice")
                })
            })
            putString("returnUrl", "https://example.com/return")
        }

        // WHEN building the configuration
        val config = buildConfirmPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with returnUrl
        assertTrue(config != null)
        assertEquals("https://example.com/return", config.returnUrl)
    }

    @Test
    fun `test buildConfirmPaymentIntentConfiguration with only returnUrl`() {
        // GIVEN params with only returnUrl
        val params = JavaOnlyMap().apply {
            putString("returnUrl", "https://example.com/return")
        }

        // WHEN building the configuration
        val config = buildConfirmPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with returnUrl
        assertTrue(config != null)
        assertEquals("https://example.com/return", config.returnUrl)
    }

    @Test
    fun `test buildConfirmPaymentIntentConfiguration with empty params`() {
        // GIVEN empty params
        val params = JavaOnlyMap()

        // WHEN building the configuration
        val config = buildConfirmPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with defaults
        assertTrue(config != null)
        assertEquals(null, config.returnUrl)
    }

    @Test
    @OptIn(DonationApi::class)
    fun `test buildCollectPaymentIntentConfiguration with all parameters`() {
        // GIVEN params with all configuration parameters
        val params = JavaOnlyMap().apply {
            putBoolean("skipTipping", true)
            putBoolean("skipDonation", true)
            putInt("tipEligibleAmount", 1000)
            putBoolean("updatePaymentIntent", true)
            putString("customerCancellation", "enableIfAvailable")
            putBoolean("requestDynamicCurrencyConversion", true)
            putString("surchargeNotice", "Test surcharge notice")
            putString("allowRedisplay", "always")
            putMap("motoConfiguration", JavaOnlyMap().apply {
                putBoolean("skipCvc", true)
            })
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with all parameters
        assertTrue(config != null)
        assertEquals(true, config.skipTipping)
        assertEquals(true, config.skipDonation)
        assertEquals(true, config.updatePaymentIntent)
        assertEquals(true, config.requestDynamicCurrencyConversion)
        assertEquals(CustomerCancellation.ENABLE_IF_AVAILABLE, config.customerCancellation)
        assertEquals("Test surcharge notice", config.surchargeNotice)
        assertEquals(1000L, config.tippingConfiguration?.eligibleAmount)
        assertEquals(true, config.motoConfiguration?.skipCvc)
        assertEquals(AllowRedisplay.ALWAYS, config.allowRedisplay)
    }

    @Test
    @OptIn(DonationApi::class)
    fun `test buildCollectPaymentIntentConfiguration with skipDonation`() {
        // GIVEN params with skipDonation only
        val params = JavaOnlyMap().apply {
            putBoolean("skipDonation", true)
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with skipDonation enabled
        assertTrue(config != null)
        assertEquals(true, config.skipDonation)
    }

    @Test
    fun `test buildCollectPaymentIntentConfiguration with skipTipping`() {
        // GIVEN params with skipTipping only
        val params = JavaOnlyMap().apply {
            putBoolean("skipTipping", true)
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with skipTipping enabled
        assertTrue(config != null)
        assertEquals(true, config.skipTipping)
    }

    @Test
    fun `test buildCollectPaymentIntentConfiguration with tipEligibleAmount`() {
        // GIVEN params with tipEligibleAmount only
        val params = JavaOnlyMap().apply {
            putInt("tipEligibleAmount", 1000)
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with tipping configuration
        assertTrue(config != null)
        assertEquals(1000L, config.tippingConfiguration?.eligibleAmount)
    }

    @Test
    fun `test buildCollectPaymentIntentConfiguration with customerCancellation`() {
        // GIVEN params with customerCancellation only
        val params = JavaOnlyMap().apply {
            putString("customerCancellation", "enableIfAvailable")
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with customerCancellation
        assertTrue(config != null)
        assertEquals(CustomerCancellation.ENABLE_IF_AVAILABLE, config.customerCancellation)
    }

    @Test
    fun `test buildCollectPaymentIntentConfiguration with allowRedisplay limited`() {
        // GIVEN params with allowRedisplay set to limited
        val params = JavaOnlyMap().apply {
            putString("allowRedisplay", "limited")
        }

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with allowRedisplay
        assertTrue(config != null)
        assertEquals(AllowRedisplay.LIMITED, config.allowRedisplay)
    }

    @Test
    @OptIn(DonationApi::class)
    fun `test buildCollectPaymentIntentConfiguration with empty params`() {
        // GIVEN empty params
        val params = JavaOnlyMap()

        // WHEN building the configuration
        val config = buildCollectPaymentIntentConfiguration(params)

        // THEN configuration should be built successfully with defaults
        assertTrue(config != null)
        assertEquals(false, config.skipTipping)
        assertEquals(false, config.skipDonation)
        assertEquals(false, config.updatePaymentIntent)
        assertEquals(false, config.requestDynamicCurrencyConversion)
        assertEquals(null, config.tippingConfiguration)
        assertEquals(null, config.motoConfiguration)
    }

    @Test
    fun `test buildCollectSetupIntentConfiguration with all parameters`() {
        // GIVEN params with all configuration parameters
        val params = JavaOnlyMap().apply {
            putString("customerCancellation", "enableIfAvailable")
            putMap("motoConfiguration", JavaOnlyMap().apply {
                putBoolean("skipCvc", true)
            })
            putString("collectionReason", "saveCard")
        }

        // WHEN building the configuration
        val config = buildCollectSetupIntentConfiguration(params)

        // THEN configuration should be built successfully with all parameters
        assertTrue(config != null)
        assertEquals(CustomerCancellation.ENABLE_IF_AVAILABLE, config.customerCancellation)
        assertEquals(true, config.motoConfiguration?.skipCvc)
        assertEquals(CollectSetupIntentConfiguration.CollectionReason.SAVE_CARD, config.collectionReason)
    }

    @Test
    fun `test buildCollectSetupIntentConfiguration with customerCancellation`() {
        // GIVEN params with customerCancellation only
        val params = JavaOnlyMap().apply {
            putString("customerCancellation", "disableIfAvailable")
        }

        // WHEN building the configuration
        val config = buildCollectSetupIntentConfiguration(params)

        // THEN configuration should be built successfully with customerCancellation
        assertTrue(config != null)
        assertEquals(CustomerCancellation.DISABLE_IF_AVAILABLE, config.customerCancellation)
    }

    @Test
    fun `test buildCollectSetupIntentConfiguration with motoConfiguration`() {
        // GIVEN params with motoConfiguration only
        val params = JavaOnlyMap().apply {
            putMap("motoConfiguration", JavaOnlyMap().apply {
                putBoolean("skipCvc", false)
            })
        }

        // WHEN building the configuration
        val config = buildCollectSetupIntentConfiguration(params)

        // THEN configuration should be built successfully with motoConfiguration
        assertTrue(config != null)
        assertEquals(false, config.motoConfiguration?.skipCvc)
    }

    @Test
    fun `test buildCollectSetupIntentConfiguration with collectionReason`() {
        // GIVEN params with collectionReason only
        val params = JavaOnlyMap().apply {
            putString("collectionReason", "verify")
        }

        // WHEN building the configuration
        val config = buildCollectSetupIntentConfiguration(params)

        // THEN configuration should be built successfully with collectionReason
        assertTrue(config != null)
        assertEquals(CollectSetupIntentConfiguration.CollectionReason.VERIFY, config.collectionReason)
    }

    @Test
    fun `test buildCollectSetupIntentConfiguration with empty params`() {
        // GIVEN empty params
        val params = JavaOnlyMap()

        // WHEN building the configuration
        val config = buildCollectSetupIntentConfiguration(params)

        // THEN configuration should be built successfully with defaults
        assertTrue(config != null)
        assertEquals(null, config.motoConfiguration)
        // Note: collectionReason may have a default value set by the SDK
    }

    @Test
    fun `test mapToSetupIntentCollectionReason`() {
        assertEquals(
            CollectSetupIntentConfiguration.CollectionReason.SAVE_CARD,
            mapToSetupIntentCollectionReason("saveCard")
        )
        assertEquals(
            CollectSetupIntentConfiguration.CollectionReason.VERIFY,
            mapToSetupIntentCollectionReason("verify")
        )
        assertEquals(null, mapToSetupIntentCollectionReason("invalid"))
        assertEquals(null, mapToSetupIntentCollectionReason(null))
    }

    @Test
    fun `test getUuidFromPaymentIntentParams with valid params`() {
        // GIVEN params with valid paymentIntent and sdkUuid
        val params = JavaOnlyMap().apply {
            putMap("paymentIntent", JavaOnlyMap().apply {
                putString("sdkUuid", "test-uuid-123")
            })
        }

        // WHEN extracting the UUID
        val uuid = getUuidFromPaymentIntentParams(params)

        // THEN should return the correct UUID
        assertEquals("test-uuid-123", uuid)
    }

    @Test
    fun `test getUuidFromPaymentIntentParams throws when paymentIntent missing`() {
        // GIVEN params without paymentIntent
        val params = JavaOnlyMap()

        // WHEN extracting the UUID
        // THEN should throw exception with appropriate message
        try {
            getUuidFromPaymentIntentParams(params)
            throw AssertionError("Expected TerminalException to be thrown")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("You must provide a paymentIntent") == true)
        }
    }

    @Test
    fun `test getUuidFromPaymentIntentParams throws when sdkUuid missing`() {
        // GIVEN params with paymentIntent but without sdkUuid
        val params = JavaOnlyMap().apply {
            putMap("paymentIntent", JavaOnlyMap())
        }

        // WHEN extracting the UUID
        // THEN should throw exception with appropriate message
        try {
            getUuidFromPaymentIntentParams(params)
            throw AssertionError("Expected TerminalException to be thrown")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("sdkUuid") == true)
        }
    }

    @Test
    fun `test getUuidFromSetupIntentParams with valid params`() {
        // GIVEN params with valid setupIntent and sdkUuid
        val params = JavaOnlyMap().apply {
            putMap("setupIntent", JavaOnlyMap().apply {
                putString("sdkUuid", "test-uuid-456")
            })
        }

        // WHEN extracting the UUID
        val uuid = getUuidFromSetupIntentParams(params)

        // THEN should return the correct UUID
        assertEquals("test-uuid-456", uuid)
    }

    @Test
    fun `test getUuidFromSetupIntentParams throws when setupIntent missing`() {
        // GIVEN params without setupIntent
        val params = JavaOnlyMap()

        // WHEN extracting the UUID
        // THEN should throw exception with appropriate message
        try {
            getUuidFromSetupIntentParams(params)
            throw AssertionError("Expected TerminalException to be thrown")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("You must provide a setupIntent") == true)
        }
    }

    @Test
    fun `test getUuidFromSetupIntentParams throws when sdkUuid missing`() {
        // GIVEN params with setupIntent but without sdkUuid
        val params = JavaOnlyMap().apply {
            putMap("setupIntent", JavaOnlyMap())
        }

        // WHEN extracting the UUID
        // THEN should throw exception with appropriate message
        try {
            getUuidFromSetupIntentParams(params)
            throw AssertionError("Expected TerminalException to be thrown")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("sdkUuid") == true)
        }
    }

    @Test
    fun `test getDiscoveryConfiguration for BLUETOOTH_SCAN`() {
        val params = JavaOnlyMap.of(
            "timeout", 30,
            "simulated", true
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.BLUETOOTH_SCAN,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.BluetoothDiscoveryConfiguration)
        assertEquals(30, config.timeout)
        assertEquals(true, config.isSimulated)
    }

    @Test
    fun `test getDiscoveryConfiguration for INTERNET with all parameters`() {
        val params = JavaOnlyMap.of(
            "locationId", "tml_456",
            "timeout", 60,
            "simulated", false,
            "discoveryFilter", JavaOnlyMap.of("readerId", "tmr_123")
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.INTERNET,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.InternetDiscoveryConfiguration)
        assertEquals(60, config.timeout)
        assertEquals(false, config.isSimulated)
        assertEquals("tml_456", config.location)
        assertTrue(config.discoveryFilter is DiscoveryFilter.ByReaderId)
        assertEquals("tmr_123", (config.discoveryFilter as DiscoveryFilter.ByReaderId).id)
    }

    @Test
    fun `test getDiscoveryConfiguration for INTERNET with serialNumber filter`() {
        val params = JavaOnlyMap.of(
            "locationId", "tml_789",
            "timeout", 45,
            "simulated", true,
            "discoveryFilter", JavaOnlyMap.of("serialNumber", "SN12345")
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.INTERNET,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.InternetDiscoveryConfiguration)
        assertTrue(config.discoveryFilter is DiscoveryFilter.BySerial)
        assertEquals("SN12345", (config.discoveryFilter as DiscoveryFilter.BySerial).serialNumber)
    }

    @Test
    fun `test getDiscoveryConfiguration for INTERNET with no filter`() {
        val params = JavaOnlyMap.of(
            "locationId", "tml_000",
            "timeout", 20,
            "simulated", false
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.INTERNET,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.InternetDiscoveryConfiguration)
        assertTrue(config.discoveryFilter is DiscoveryFilter.None)
    }

    @Test
    fun `test getDiscoveryConfiguration for USB`() {
        val params = JavaOnlyMap.of(
            "timeout", 15,
            "simulated", true
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.USB,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.UsbDiscoveryConfiguration)
        assertEquals(15, config.timeout)
        assertEquals(true, config.isSimulated)
    }

    @Test
    fun `test getDiscoveryConfiguration for TAP_TO_PAY`() {
        val params = JavaOnlyMap.of(
            "simulated", false
        )

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.TAP_TO_PAY,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.TapToPayDiscoveryConfiguration)
        assertEquals(false, config.isSimulated)
    }

    @Test
    fun `test getDiscoveryConfiguration for APPS_ON_DEVICES`() {
        val params = JavaOnlyMap()

        val config = getDiscoveryConfiguration(
            discoveryMethod = DiscoveryMethod.APPS_ON_DEVICES,
            params = params
        )

        assertTrue(config is DiscoveryConfiguration.AppsOnDevicesDiscoveryConfiguration)
    }

    @Test
    fun `test getEasyConnectConfiguration for INTERNET`() {
        val discoveryConfig = mockk<DiscoveryConfiguration.InternetDiscoveryConfiguration>()
        val connectionConfig = mockk<ConnectionConfiguration.InternetConnectionConfiguration>()

        val easyConnectConfig = getEasyConnectConfiguration(
            discoveryConfiguration = discoveryConfig,
            connectionConfiguration = connectionConfig
        )

        assertTrue(easyConnectConfig is EasyConnectConfiguration.InternetEasyConnectConfiguration)
        assertEquals(discoveryConfig, easyConnectConfig.discoveryConfiguration)
        assertEquals(connectionConfig, easyConnectConfig.connectionConfiguration)
    }

    @Test
    fun `test getEasyConnectConfiguration for TAP_TO_PAY`() {
        val discoveryConfig = mockk<DiscoveryConfiguration.TapToPayDiscoveryConfiguration>()
        val connectionConfig = mockk<ConnectionConfiguration.TapToPayConnectionConfiguration>()

        val easyConnectConfig = getEasyConnectConfiguration(
            discoveryConfiguration = discoveryConfig,
            connectionConfiguration = connectionConfig
        )

        assertTrue(easyConnectConfig is EasyConnectConfiguration.TapToPayEasyConnectConfiguration)
        assertEquals(discoveryConfig, easyConnectConfig.discoveryConfiguration)
        assertEquals(connectionConfig, easyConnectConfig.connectionConfiguration)
    }

    @Test
    fun `test DeviceType roundtrip mapping`() {
        DeviceType.entries.forEach { nativeDeviceType ->
            val rnString = mapFromDeviceType(nativeDeviceType)
            val mappedBack = mapToDeviceType(rnString)
            assertEquals(
                nativeDeviceType,
                mappedBack,
                "DeviceType roundtrip failed for $nativeDeviceType: " +
                    "mapped to \"$rnString\", but mapped back to $mappedBack"
            )
        }
    }

    @Test
    fun `test mapToUpdateComponent transform`() {
        assertEquals(ReaderSoftwareUpdate.UpdateComponent.FIRMWARE, mapToUpdateComponent("firmware"))
        assertEquals(ReaderSoftwareUpdate.UpdateComponent.CONFIG, mapToUpdateComponent("config"))
        assertEquals(ReaderSoftwareUpdate.UpdateComponent.KEYS, mapToUpdateComponent("keys"))
        assertEquals(ReaderSoftwareUpdate.UpdateComponent.INCREMENTAL, mapToUpdateComponent("incremental"))
        assertEquals(null, mapToUpdateComponent("unknown"))
    }

    @Test
    fun `test mapFromUpdateComponent transform`() {
        assertEquals("firmware", mapFromUpdateComponent(ReaderSoftwareUpdate.UpdateComponent.FIRMWARE))
        assertEquals("config", mapFromUpdateComponent(ReaderSoftwareUpdate.UpdateComponent.CONFIG))
        assertEquals("keys", mapFromUpdateComponent(ReaderSoftwareUpdate.UpdateComponent.KEYS))
        assertEquals("incremental", mapFromUpdateComponent(ReaderSoftwareUpdate.UpdateComponent.INCREMENTAL))
    }

    @Test
    fun `test mapFromTapToPayUpdateRequirement transform`() {
        val operatingSystem = mapFromTapToPayUpdateRequirement(
            TapToPayUpdateRequirement.OperatingSystem(apiLevel = 35, requiredAtMs = 123L)
        )
        val securityPatch = mapFromTapToPayUpdateRequirement(
            TapToPayUpdateRequirement.SecurityPatch(version = "2026-09-01", requiredAtMs = 456L)
        )
        val terminalSdk = mapFromTapToPayUpdateRequirement(
            TapToPayUpdateRequirement.TerminalSdk(version = "6.1.0", requiredAtMs = 789L)
        )

        assertEquals("operatingSystem", operatingSystem.getString("type"))
        assertEquals(35, operatingSystem.getInt("apiLevel"))
        assertEquals("123", operatingSystem.getString("requiredAt"))
        assertEquals("securityPatch", securityPatch.getString("type"))
        assertEquals("2026-09-01", securityPatch.getString("version"))
        assertEquals("456", securityPatch.getString("requiredAt"))
        assertEquals("terminalSdk", terminalSdk.getString("type"))
        assertEquals("6.1.0", terminalSdk.getString("version"))
        assertEquals("789", terminalSdk.getString("requiredAt"))
    }

    @Test
    fun `test mapToTestReaderUpdate available`() {
        val map = JavaOnlyMap().apply {
            putString("type", "available")
            putArray("components", JavaOnlyArray().apply {
                pushString("firmware")
                pushString("config")
            })
        }
        val result = mapToTestReaderUpdate(map)!!
        assertEquals(TestReaderUpdate.TestReaderUpdateType.AVAILABLE, result.updateType)
        assertEquals(
            setOf(ReaderSoftwareUpdate.UpdateComponent.FIRMWARE, ReaderSoftwareUpdate.UpdateComponent.CONFIG),
            result.components
        )
    }

    @Test
    fun `test mapToTestReaderUpdate required`() {
        val map = JavaOnlyMap().apply {
            putString("type", "required")
            putArray("components", JavaOnlyArray().apply {
                pushString("keys")
            })
        }
        val result = mapToTestReaderUpdate(map)!!
        assertEquals(TestReaderUpdate.TestReaderUpdateType.REQUIRED, result.updateType)
        assertEquals(setOf(ReaderSoftwareUpdate.UpdateComponent.KEYS), result.components)
    }

    @Test
    fun `test mapToTestReaderUpdate requiredOffline`() {
        val map = JavaOnlyMap().apply {
            putString("type", "requiredOffline")
            putArray("components", JavaOnlyArray().apply {
                pushString("incremental")
            })
        }
        val result = mapToTestReaderUpdate(map)!!
        assertEquals(TestReaderUpdate.TestReaderUpdateType.REQUIRED_OFFLINE, result.updateType)
    }

    @Test
    fun `test mapToTestReaderUpdate lowBattery`() {
        val map = JavaOnlyMap().apply {
            putString("type", "lowBattery")
        }
        val result = mapToTestReaderUpdate(map)!!
        assertEquals(TestReaderUpdate.TestReaderUpdateType.LOW_BATTERY, result.updateType)
        assertTrue(result.components.isEmpty())
    }

    @Test
    fun `test mapToTestReaderUpdate lowBatterySucceedConnect`() {
        val map = JavaOnlyMap().apply {
            putString("type", "lowBatterySucceedConnect")
        }
        val result = mapToTestReaderUpdate(map)!!
        assertEquals(TestReaderUpdate.TestReaderUpdateType.LOW_BATTERY_SUCCEED_CONNECT, result.updateType)
        assertTrue(result.components.isEmpty())
    }

    @Test
    fun `test mapToTestReaderUpdate random`() {
        val map = JavaOnlyMap().apply {
            putString("type", "random")
        }
        val result = mapToTestReaderUpdate(map)
        // random returns a randomly selected type or null, just verify it doesn't crash
    }

    @Test
    fun `test mapToTestReaderUpdate returns null for unknown type`() {
        val map = JavaOnlyMap().apply {
            putString("type", "unknown")
        }
        assertEquals(null, mapToTestReaderUpdate(map))
    }

    @Test
    fun `test mapToTestReaderUpdate returns null when type is missing`() {
        val map = JavaOnlyMap()
        assertEquals(null, mapToTestReaderUpdate(map))
    }

    @Test
    fun `test mapFromPaymentIntent surcharge with null maximumAmount`() {
        val surchargeDetails = SurchargeDetails(amount = 5L, maximumAmount = null, status = SurchargeStatus.AVAILABLE)
        val mockAmountDetails = mockk<AmountDetails>(relaxed = true) {
            every { tip } returns mockTip()
            every { donation } returns mockDonation()
            every { surcharge } returns surchargeDetails
        }
        val mockPI = mockPaymentIntent()
        every { mockPI.amountDetails } returns mockAmountDetails

        val result = mapFromPaymentIntent(mockPI, "aa")
        val surchargeResult = result.getMap("amountDetails")?.getMap("surcharge")

        assertEquals(5, surchargeResult?.getInt("amount"))
        assertEquals("available", surchargeResult?.getString("status"))
        assertFalse(surchargeResult?.hasKey("maximumAmount") ?: false)
    }

    @Test
    fun `test mapFromPaymentIntent surcharge with null amount`() {
        val surchargeDetails = SurchargeDetails(amount = null, maximumAmount = 500L, status = SurchargeStatus.AVAILABLE)
        val mockAmountDetails = mockk<AmountDetails>(relaxed = true) {
            every { tip } returns mockTip()
            every { donation } returns mockDonation()
            every { surcharge } returns surchargeDetails
        }
        val mockPI = mockPaymentIntent()
        every { mockPI.amountDetails } returns mockAmountDetails

        val result = mapFromPaymentIntent(mockPI, "aa")
        val surchargeResult = result.getMap("amountDetails")?.getMap("surcharge")

        assertFalse(surchargeResult?.hasKey("amount") ?: false)
        assertEquals("available", surchargeResult?.getString("status"))
        assertEquals(500, surchargeResult?.getInt("maximumAmount"))
    }

    @Test
    fun `test mapFromPaymentIntent surcharge with unavailable status`() {
        val surchargeResult = mapSurchargeDetails(
            SurchargeDetails(amount = 5L, maximumAmount = 500L, status = SurchargeStatus.UNAVAILABLE)
        )

        assertEquals("unavailable", surchargeResult.getString("status"))
    }

    @Test
    fun `test mapFromPaymentIntent surcharge with null status omits status`() {
        val surchargeResult = mapSurchargeDetails(
            SurchargeDetails(amount = 5L, maximumAmount = 500L, status = null)
        )

        assertFalse(surchargeResult.hasKey("status"))
        assertEquals(5, surchargeResult.getInt("amount"))
    }

    @OptIn(Surcharging::class)
    @Test
    fun `test mapToSurchargeConfiguration with consent without notice`() {
        val surchargeMap = JavaOnlyMap().apply {
            putInt("amount", 100)
            putMap("consent", JavaOnlyMap().apply {
                putString("collection", "enabled")
            })
        }

        val config = assertNotNull(mapToSurchargeConfiguration(surchargeMap))

        assertEquals(NativeSurchargeConsentCollection.ENABLED, config.consent.collection)
        assertNull(config.consent.notice)
    }

    private fun mapSurchargeDetails(surchargeDetails: SurchargeDetails): ReadableMap {
        val mockAmountDetails = mockk<AmountDetails>(relaxed = true) {
            every { tip } returns mockTip()
            every { donation } returns mockDonation()
            every { surcharge } returns surchargeDetails
        }
        val mockPI = mockPaymentIntent()
        every { mockPI.amountDetails } returns mockAmountDetails

        return assertNotNull(mapFromPaymentIntent(mockPI, "aa").getMap("amountDetails")?.getMap("surcharge"))
    }

    @Test
    fun `mapToAppTransitionAnimation returns SystemDefault for null params`() {
        val result = mapToAppTransitionAnimation(null)
        assertEquals(AppTransitionAnimation.SystemDefault, result)
    }

    @Test
    fun `mapToAppTransitionAnimation returns SystemDefault for systemDefault type`() {
        val params = JavaOnlyMap().apply { putString("type", "systemDefault") }
        val result = mapToAppTransitionAnimation(params)
        assertEquals(AppTransitionAnimation.SystemDefault, result)
    }

    @Test
    fun `mapToAppTransitionAnimation returns Preset for slideFromBottom`() {
        val params = JavaOnlyMap().apply {
            putString("type", "preset")
            putString("preset", "slideFromBottom")
        }
        val result = mapToAppTransitionAnimation(params)
        assertEquals(AppTransitionAnimation.Preset(AppTransitionPreset.SLIDE_FROM_BOTTOM), result)
    }

    @Test
    fun `mapToAppTransitionAnimation returns Custom with provided resource IDs`() {
        val params = JavaOnlyMap().apply {
            putString("type", "custom")
            putInt("enterAnim", 12345)
            putInt("exitAnim", 67890)
        }
        val result = mapToAppTransitionAnimation(params)
        assertEquals(AppTransitionAnimation.Custom(12345, 67890), result)
    }

    @Test
    fun `mapToAppTransitionAnimation returns Custom with NO_ANIMATION for missing resource IDs`() {
        val params = JavaOnlyMap().apply { putString("type", "custom") }
        val result = mapToAppTransitionAnimation(params)
        assertEquals(
            AppTransitionAnimation.Custom(
                AppTransitionAnimation.Custom.NO_ANIMATION,
                AppTransitionAnimation.Custom.NO_ANIMATION
            ),
            result
        )
    }

    @Test(expected = BridgeException::class)
    fun `mapToAppTransitionAnimation throws for unknown type`() {
        val params = JavaOnlyMap().apply { putString("type", "dissolve") }
        mapToAppTransitionAnimation(params)
    }

    @Test(expected = BridgeException::class)
    fun `mapToAppTransitionAnimation throws for missing type`() {
        mapToAppTransitionAnimation(JavaOnlyMap())
    }

    @Test(expected = BridgeException::class)
    fun `mapToAppTransitionAnimation throws for unknown preset`() {
        val params = JavaOnlyMap().apply {
            putString("type", "preset")
            putString("preset", "spinCube")
        }
        mapToAppTransitionAnimation(params)
    }

    @Test(expected = BridgeException::class)
    fun `mapToAppTransitionAnimation throws for preset with null preset value`() {
        val params = JavaOnlyMap().apply { putString("type", "preset") }
        mapToAppTransitionAnimation(params)
    }

    @Test
    fun `test getEasyConnectConfiguration for APPS_ON_DEVICES`() {
        val discoveryConfig = mockk<DiscoveryConfiguration.AppsOnDevicesDiscoveryConfiguration>()
        val connectionConfig = mockk<ConnectionConfiguration.AppsOnDevicesConnectionConfiguration>()

        val easyConnectConfig = getEasyConnectConfiguration(
            discoveryConfiguration = discoveryConfig,
            connectionConfiguration = connectionConfig
        )

        assertTrue(easyConnectConfig is EasyConnectConfiguration.AppsOnDevicesEasyConnectionConfiguration)
        assertEquals(discoveryConfig, easyConnectConfig.discoveryConfiguration)
        assertEquals(connectionConfig, easyConnectConfig.connectionConfiguration)
    }

    @Test
    fun `mapFromReaderSupportResult returns true and no error when supported`() {
        val readerSupportResult = mockk<ReaderSupportResult> {
            every { isSupported } returns true
            every { error } returns null
        }
        val result = mapFromReaderSupportResult(readerSupportResult) as JavaOnlyMap
        assertTrue(result.getBoolean("readerSupportResult"))
        assertFalse(result.hasKey("error"), "error key should not be present when supported")
    }

    @Test
    fun `mapFromReaderSupportResult returns false and StripeError when NotSupported with TerminalException`() {
        val terminalException = mockk<TerminalException>(relaxed = true) {
            every { errorCode } returns TerminalErrorCode.READER_BUSY
            every { errorMessage } returns "This device does not support Tap to Pay"
            every { message } returns "This device does not support Tap to Pay"
            every { apiError } returns null
            every { cause } returns null
            every { paymentIntent } returns null
            every { setupIntent } returns null
            every { refund } returns null
        }
        val readerSupportResult = mockk<ReaderSupportResult> {
            every { isSupported } returns false
            every { error } returns terminalException
        }
        val result = mapFromReaderSupportResult(readerSupportResult) as JavaOnlyMap
        assertFalse(result.getBoolean("readerSupportResult"))
        val error = result.getMap("error") as JavaOnlyMap
        assertNotNull(error)
        assertEquals("StripeError", error.getString("name"))
        assertEquals(TerminalErrorCode.READER_BUSY.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals("This device does not support Tap to Pay", error.getString("message"))
    }

    @Test
    fun `mapToReaderSettingsParameters maps accessibility settings`() {
        val params = JavaOnlyMap().apply {
            putBoolean("textToSpeechViaSpeakers", true)
        }

        val result = mapToReaderSettingsParameters(params)

        assertTrue(result is ReaderSettingsParameters.AccessibilityParameters)
        assertTrue(result.textToSpeechViaSpeakers)
    }

    @Test
    fun `mapToReaderSettingsParameters maps buzzer volume levels`() {
        fun params(level: String, volume: Int? = null) = JavaOnlyMap().apply {
            putMap("buzzerVolume", JavaOnlyMap().apply {
                putString("level", level)
                volume?.let { putInt("volume", it) }
            })
        }

        val low = mapToReaderSettingsParameters(params("low"))
        val high = mapToReaderSettingsParameters(params("high"))
        val custom = mapToReaderSettingsParameters(params("custom", 3))

        assertEquals(
            BuzzerVolumeLevel.Low,
            (low as ReaderSettingsParameters.BuzzerVolumeParameters).level
        )
        assertEquals(
            BuzzerVolumeLevel.High,
            (high as ReaderSettingsParameters.BuzzerVolumeParameters).level
        )
        assertEquals(
            BuzzerVolumeLevel.Exact(3),
            (custom as ReaderSettingsParameters.BuzzerVolumeParameters).level
        )
    }

    @Test
    fun `mapToReaderSettingsParameters rejects mixed and malformed settings`() {
        val mixed = JavaOnlyMap().apply {
            putBoolean("textToSpeechViaSpeakers", true)
            putMap("buzzerVolume", JavaOnlyMap().apply { putString("level", "low") })
        }
        val malformed = JavaOnlyMap().apply {
            putString("textToSpeechViaSpeakers", "true")
        }
        val missingCustomVolume = JavaOnlyMap().apply {
            putMap("buzzerVolume", JavaOnlyMap().apply { putString("level", "custom") })
        }
        val fractionalCustomVolume = JavaOnlyMap().apply {
            putMap("buzzerVolume", JavaOnlyMap().apply {
                putString("level", "custom")
                putDouble("volume", 3.5)
            })
        }
        val booleanCustomVolume = JavaOnlyMap().apply {
            putMap("buzzerVolume", JavaOnlyMap().apply {
                putString("level", "custom")
                putBoolean("volume", true)
            })
        }
        val unsupportedLevel = JavaOnlyMap().apply {
            putMap("buzzerVolume", JavaOnlyMap().apply { putString("level", "medium") })
        }

        assertEquals(
            "You must provide exactly one of textToSpeechViaSpeakers or buzzerVolume.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(mixed)
            }.message
        )
        assertEquals(
            "textToSpeechViaSpeakers must be a boolean.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(malformed)
            }.message
        )
        assertEquals(
            "You must provide volume when buzzerVolume.level is custom.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(missingCustomVolume)
            }.message
        )
        assertEquals(
            "buzzerVolume.volume must be an integer.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(fractionalCustomVolume)
            }.message
        )
        assertEquals(
            "buzzerVolume.volume must be an integer.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(booleanCustomVolume)
            }.message
        )
        assertEquals(
            "Unsupported buzzerVolume.level: medium.",
            assertFailsWith<BridgeException> {
                mapToReaderSettingsParameters(unsupportedLevel)
            }.message
        )
    }

    @Test
    fun `mapFromReaderSettings maps supported buzzer volume`() {
        val settings = ReaderSettings(
            readerAccessibility = ReaderAccessibility.Error(
                RuntimeException("Accessibility is not supported")
            ),
            readerBuzzerVolume = ReaderBuzzerVolume.BuzzerVolume(
                maxVolume = 5,
                currentVolume = 3
            )
        )

        val result = mapFromReaderSettings(settings) as JavaOnlyMap
        val buzzerVolume = result.getMap("buzzerVolume") as JavaOnlyMap
        val accessibility = result.getMap("accessibility") as JavaOnlyMap

        assertEquals(3, buzzerVolume.getInt("currentVolume"))
        assertEquals(5, buzzerVolume.getInt("maxVolume"))
        assertFalse(buzzerVolume.hasKey("error"))
        assertFalse(result.hasKey("error"))
        assertFalse(accessibility.hasKey("textToSpeechStatus"))
        assertEquals("native", accessibility.getMap("error")?.getString("error_source"))
        assertEquals(
            "Accessibility is not supported",
            accessibility.getMap("error")?.getString("message")
        )
    }

    @Test
    fun `mapFromReaderSettings maps unsupported buzzer volume error`() {
        val settings = ReaderSettings(
            readerAccessibility = ReaderAccessibility.Accessibility(ReaderTextToSpeechStatus.OFF),
            readerBuzzerVolume = ReaderBuzzerVolume.Error(
                RuntimeException("Buzzer volume is not supported")
            )
        )

        val result = mapFromReaderSettings(settings) as JavaOnlyMap
        val buzzerVolume = result.getMap("buzzerVolume") as JavaOnlyMap
        val error = buzzerVolume.getMap("error") as JavaOnlyMap

        assertEquals("NonStripeError", error.getString("name"))
        assertEquals("Buzzer volume is not supported", error.getString("message"))
        assertEquals("native", error.getString("error_source"))
    }
}

private fun <T> matchesMap(map: Map<String, T>, reference: Map<String, T>?): Boolean {
    return map.all { (k, v) -> reference?.get(k) == v } && map.size == reference?.size
}
