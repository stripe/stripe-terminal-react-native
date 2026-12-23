package com.stripeterminalreactnative

import com.facebook.react.bridge.JavaOnlyArray
import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.ReactApplicationContext
import com.stripe.stripeterminal.Terminal
import com.stripe.stripeterminal.external.callable.PaymentIntentCallback
import com.stripe.stripeterminal.external.models.CardPresentCaptureMethod
import com.stripe.stripeterminal.external.models.CardPresentParameters
import com.stripe.stripeterminal.external.models.CaptureMethod
import com.stripe.stripeterminal.external.models.CreateConfiguration
import com.stripe.stripeterminal.external.models.OfflineBehavior
import com.stripe.stripeterminal.external.models.PaymentIntentParameters
import com.stripe.stripeterminal.external.models.TerminalException
import com.stripe.stripeterminal.external.models.TerminalErrorCode
import com.stripe.stripeterminal.external.models.PaymentIntentHooks
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.ClassRule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(JUnit4::class)
class CreatePaymentIntentTest {

    companion object {
        @ClassRule
        @JvmField
        val typeReplacer = ReactNativeTypeReplacementRule()
    }

    private val context = mockk<ReactApplicationContext>(relaxed = true)
    private val terminal = mockk<Terminal>(relaxed = true)
    private lateinit var module: StripeTerminalReactNativeModule

    @Before
    fun setUp() {
        mockkObject(Terminal.Companion)
        every { Terminal.getInstance() } returns terminal
        module = StripeTerminalReactNativeModule(context)
    }

    @After
    fun tearDown() {
        unmockkObject(Terminal.Companion)
    }

    @Test
    fun `createPaymentIntent passes tax hooks and final amount to SDK`() {
        val params = JavaOnlyMap.of("amount", 1099, "currency", "usd", "hooks",
            JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", JavaOnlyMap.of("calculation", "taxcalc_123"))))
        val captured = slot<PaymentIntentParameters>()
        every { terminal.createPaymentIntent(capture(captured), any(), any()) } returns Unit

        module.createPaymentIntent(params, mockk(relaxed = true))

        assertEquals("taxcalc_123", captured.captured.hooks?.inputs?.tax?.calculation)
        assertEquals(1099L, captured.captured.amount)
    }

    @Test
    fun `tax hooks forward force offline configuration and surface native rejection`() {
        val configuration = slot<CreateConfiguration>()
        val parameters = slot<PaymentIntentParameters>()
        val callback = slot<PaymentIntentCallback>()
        val message = "Tax PaymentIntent creation cannot use OfflineBehavior.FORCE_OFFLINE."
        every { terminal.createPaymentIntent(capture(parameters), capture(callback), capture(configuration)) } answers {
            callback.captured.onFailure(TerminalException(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, message))
        }
        val promise = mockk<Promise>(relaxed = true)
        module.createPaymentIntent(JavaOnlyMap.of(
            "amount", 1099, "currency", "usd", "offlineBehavior", "force_offline",
            "hooks", JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", JavaOnlyMap.of("calculation", "taxcalc_123"))),
        ), promise)

        assertEquals("taxcalc_123", parameters.captured.hooks?.inputs?.tax?.calculation)
        assertEquals(OfflineBehavior.FORCE_OFFLINE, configuration.captured.offlineBehavior)
        val resolved = slot<ReadableMap>()
        verify(exactly = 1) { promise.resolve(capture(resolved)) }
        val error = resolved.captured.getMap("error")!!
        assertEquals("INVALID_REQUIRED_PARAMETER", error.getString("code"))
        assertEquals(message, error.getString("message"))
        assertEquals("native", error.getString("error_source"))
    }

    @Test
    fun `createPaymentIntent rejects malformed hooks without creating a payment`() {
        val values = listOf(
            "not an object", JavaOnlyMap.of("inputs", false),
            JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", 1)),
            JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", JavaOnlyMap())),
            JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", JavaOnlyMap.of("calculation", 123))),
        )
        values.forEach { hooks ->
            val promise = mockk<Promise>(relaxed = true)
            module.createPaymentIntent(JavaOnlyMap.of("amount", 1099, "currency", "usd", "hooks", hooks), promise)
            val resolved = slot<ReadableMap>()
            verify(exactly = 1) { promise.resolve(capture(resolved)) }
            assertEquals("INVALID_REQUIRED_PARAMETER", resolved.captured.getMap("error")?.getString("code"))
            assertEquals("rn", resolved.captured.getMap("error")?.getString("error_source"))
        }
        verify(exactly = 0) { terminal.createPaymentIntent(any(), any(), any()) }
    }

    @Test
    fun `create failure preserves known intent and native diagnostics for reconciliation`() {
        val intent = mockPaymentIntent()
        every { intent.lastPaymentError } returns null
        every { intent.hooks } returns PaymentIntentHooks(
            PaymentIntentHooks.Inputs(
                PaymentIntentHooks.Inputs.Tax("taxcalc_123")
            )
        )
        val failure = TerminalException(
            TerminalErrorCode.STRIPE_API_RESPONSE_DECODING_ERROR,
            "Tax linkage verification failed; do not collect or recreate it.",
            apiError = mockApiError().apply {
                every { paymentIntent } returns intent
                every { setupIntent } returns null
                every { refund } returns null
            },
        )
        val callback = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(any(), capture(callback), any()) } answers {
            callback.captured.onFailure(failure)
        }
        val promise = mockk<Promise>(relaxed = true)
        module.createPaymentIntent(JavaOnlyMap.of("amount", 1099, "currency", "usd"), promise)
        val resolved = slot<ReadableMap>()
        verify { promise.resolve(capture(resolved)) }
        val error = resolved.captured.getMap("error")!!
        assertEquals("native", error.getString("error_source"))
        assertEquals("STRIPE_API_RESPONSE_DECODING_ERROR", error.getString("code"))
        val mapped = error.getMap("paymentIntent")!!
        assertEquals(intent.id, mapped.getString("id"))
        assertEquals(intent.clientSecret, mapped.getString("clientSecret"))
        assertEquals("taxcalc_123", mapped.getMap("hooks")?.getMap("inputs")?.getMap("tax")?.getString("calculation"))
        assertEquals(intent, module.paymentIntents[mapped.getString("sdkUuid")])
    }

    @Test
    fun `blank calculation fails before creating a payment`() {
        val params = JavaOnlyMap.of("amount", 1099, "currency", "usd", "hooks",
            JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", JavaOnlyMap.of("calculation", ""))))
        val promise = mockk<Promise>(relaxed = true)
        module.createPaymentIntent(params, promise)
        val resolved = slot<ReadableMap>()
        verify(exactly = 1) { promise.resolve(capture(resolved)) }
        assertEquals("native", resolved.captured.getMap("error")?.getString("error_source"))
        verify(exactly = 0) { terminal.createPaymentIntent(any(), any(), any()) }
    }

    @Test
    fun `createPaymentIntent resolves an unexpected exception instead of throwing`() {
        every { terminal.createPaymentIntent(any(), any(), any()) } throws IllegalStateException("boom")
        val promise = mockk<Promise>(relaxed = true)

        module.createPaymentIntent(JavaOnlyMap.of("amount", 1099, "currency", "usd"), promise)

        val resolved = slot<ReadableMap>()
        verify(exactly = 1) { promise.resolve(capture(resolved)) }
        val error = resolved.captured.getMap("error")!!
        assertEquals("UNEXPECTED_SDK_ERROR", error.getString("code"))
        assertEquals("boom", error.getString("message"))
    }

    @Test
    fun `tax hooks omit missing or null parents and preserve empty objects`() {
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap()))
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap.of("hooks", null)))
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap.of("hooks", JavaOnlyMap()))?.inputs)
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap.of("hooks", JavaOnlyMap.of("inputs", null)))?.inputs)
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap.of("hooks", JavaOnlyMap.of("inputs", JavaOnlyMap())))?.inputs?.tax)
        assertNull(mapToPaymentIntentHooks(JavaOnlyMap.of("hooks", JavaOnlyMap.of("inputs", JavaOnlyMap.of("tax", null))))?.inputs?.tax)
    }

    @Test
    fun `createPaymentIntent does not throw when captureDelayDays is omitted`() {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "usd")
            putArray("paymentMethodTypes", JavaOnlyArray())
            putMap("paymentMethodOptions", JavaOnlyMap().apply {
                putString("captureMethod", "manual")
            })
        }

        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(any(), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))
        assertEquals(1, module.paymentIntents.size)
    }

    @Test
    fun `createPaymentIntent treats null optional primitives as omitted`() {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "usd")
            putArray("paymentMethodTypes", JavaOnlyArray())
            putNull("applicationFeeAmount")
            putMap("paymentMethodOptions", JavaOnlyMap().apply {
                putNull("requestExtendedAuthorization")
                putNull("requestIncrementalAuthorizationSupport")
                putNull("captureDelayDays")
                putMap("installments", JavaOnlyMap().apply {
                    putNull("enabled")
                })
            })
        }

        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(any(), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))

        assertEquals(1, module.paymentIntents.size)
    }

    @Test
    fun `createPaymentIntent maps automatic_async capture method`() {
        val capturedParams = capturePaymentIntentParameters("automatic_async")

        assertEquals(CaptureMethod.AutomaticAsync, capturedParams.captureMethod)
    }

    @Test
    fun `createPaymentIntent preserves automatic_async default when capture method is omitted`() {
        val capturedParams = capturePaymentIntentParameters(null)

        assertEquals(CaptureMethod.AutomaticAsync, capturedParams.captureMethod)
    }

    @Test
    fun `createPaymentIntent maps automatic_delayed to CardPresentCaptureMethod AutomaticDelayed with captureDelayDays`() {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "usd")
            putArray("paymentMethodTypes", JavaOnlyArray())
            putMap("paymentMethodOptions", JavaOnlyMap().apply {
                putString("captureMethod", "automatic_delayed")
                putInt("captureDelayDays", 2)
            })
        }

        val intentParamsSlot = slot<PaymentIntentParameters>()
        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(capture(intentParamsSlot), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))

        val capturedParams = intentParamsSlot.captured
        val cardPresentParams = capturedParams.paymentMethodOptionsParameters?.cardPresentParameters
        assertEquals(CardPresentCaptureMethod.AutomaticDelayed, cardPresentParams?.captureMethod)
        assertEquals(2, cardPresentParams?.captureDelayDays)
    }

    @Test
    fun `createPaymentIntent captureDelayDays is null when not provided`() {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "usd")
            putArray("paymentMethodTypes", JavaOnlyArray())
            putMap("paymentMethodOptions", JavaOnlyMap().apply {
                putString("captureMethod", "automatic_delayed")
            })
        }

        val intentParamsSlot = slot<PaymentIntentParameters>()
        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(capture(intentParamsSlot), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))

        val capturedParams = intentParamsSlot.captured
        val cardPresentParams = capturedParams.paymentMethodOptionsParameters?.cardPresentParameters
        assertEquals(CardPresentCaptureMethod.AutomaticDelayed, cardPresentParams?.captureMethod)
        assertNull(cardPresentParams?.captureDelayDays)
    }

    @Test
    fun `createPaymentIntent omits installments when paymentMethodOptions is absent`() {
        val cardPresentParams = createPaymentIntentWithInstallments()

        assertNull(cardPresentParams?.installments)
    }

    @Test
    fun `createPaymentIntent omits installments when paymentMethodOptions is empty`() {
        val cardPresentParams = createPaymentIntentWithInstallments(
            includeEmptyPaymentMethodOptions = true,
        )

        assertNull(cardPresentParams?.installments)
    }

    @Test
    fun `createPaymentIntent maps enabled installments`() {
        val cardPresentParams = createPaymentIntentWithInstallments(enabled = true)

        assertEquals(true, cardPresentParams?.installments?.enabled)
    }

    @Test
    fun `createPaymentIntent preserves explicitly disabled installments`() {
        val cardPresentParams = createPaymentIntentWithInstallments(enabled = false)

        assertEquals(false, cardPresentParams?.installments?.enabled)
    }

    private fun capturePaymentIntentParameters(captureMethod: String?): PaymentIntentParameters {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "usd")
            putArray("paymentMethodTypes", JavaOnlyArray())
            captureMethod?.let { putString("captureMethod", it) }
        }

        val intentParamsSlot = slot<PaymentIntentParameters>()
        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(capture(intentParamsSlot), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))
        return intentParamsSlot.captured
    }

    private fun createPaymentIntentWithInstallments(
        enabled: Boolean? = null,
        includeEmptyPaymentMethodOptions: Boolean = false,
    ): CardPresentParameters? {
        val params = JavaOnlyMap().apply {
            putInt("amount", 5000)
            putString("currency", "mxn")
            putArray("paymentMethodTypes", JavaOnlyArray())
            when {
                enabled != null -> putMap("paymentMethodOptions", JavaOnlyMap().apply {
                    putMap("installments", JavaOnlyMap().apply {
                        putBoolean("enabled", enabled)
                    })
                })
                includeEmptyPaymentMethodOptions -> putMap("paymentMethodOptions", JavaOnlyMap())
            }
        }

        val intentParamsSlot = slot<PaymentIntentParameters>()
        val cbSlot = slot<PaymentIntentCallback>()
        every { terminal.createPaymentIntent(capture(intentParamsSlot), capture(cbSlot), any()) } answers {
            cbSlot.captured.onSuccess(mockPaymentIntent())
        }

        module.createPaymentIntent(params, mockk(relaxed = true))

        return intentParamsSlot.captured.paymentMethodOptionsParameters?.cardPresentParameters
    }
}
