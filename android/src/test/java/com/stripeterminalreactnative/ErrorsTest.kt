package com.stripeterminalreactnative

import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.UnexpectedNativeTypeException
import com.stripe.stripeterminal.external.api.ApiError
import com.stripe.stripeterminal.external.models.SetupError
import com.stripe.stripeterminal.external.models.SetupErrorType
import com.stripe.stripeterminal.external.models.TerminalErrorCode
import com.stripe.stripeterminal.external.models.TerminalException
import com.stripeterminalreactnative.TestConstants.API_ERROR_KEY
import com.stripeterminalreactnative.TestConstants.EXCEPTION_CLASS_KEY
import com.stripeterminalreactnative.TestConstants.METADATA_KEY
import com.stripeterminalreactnative.TestConstants.NON_STRIPE_ERROR
import com.stripeterminalreactnative.TestConstants.PAYMENT_INTENT_KEY
import com.stripeterminalreactnative.TestConstants.REFUND_KEY
import com.stripeterminalreactnative.TestConstants.SETUP_INTENT_KEY
import com.stripeterminalreactnative.TestConstants.STRIPE_ERROR
import com.stripeterminalreactnative.TestConstants.UNDERLYING_ERROR_KEY
import com.stripeterminalreactnative.mapFromPaymentIntent
import com.stripeterminalreactnative.mapFromSetupIntent
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.ClassRule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(JUnit4::class)
class ErrorsTest {

    private fun JavaOnlyMap.requireMap(key: String): JavaOnlyMap {
        val map = getMap(key)
        assertNotNull(map, "Expected map for key $key")
        return map as JavaOnlyMap
    }

    private fun mockTerminalException(
        code: TerminalErrorCode,
        message: String,
        apiError: ApiError? = null,
        cause: Throwable? = null
    ): TerminalException = mockk(relaxed = true) {
        every { errorCode } returns code
        every { errorMessage } returns message
        every { this@mockk.message } returns message
        every { this@mockk.apiError } returns apiError
        every { this@mockk.cause } returns cause
        every { paymentIntent } returns null
        every { setupIntent } returns null
        every { refund } returns null
    }

    @Test
    fun `createError uses explicit source for the same TerminalException`() {
        val exception = TerminalException(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, "Invalid parameter")

        val rn = (createError(exception, ErrorSource.RN) as JavaOnlyMap).requireMap("error")
        val native = (createError(exception, ErrorSource.NATIVE) as JavaOnlyMap).requireMap("error")

        assertEquals("rn", rn.getString("error_source"))
        assertEquals("native", native.getString("error_source"))
        assertEquals(
            rn.toHashMap().filterKeys { it != "error_source" },
            native.toHashMap().filterKeys { it != "error_source" }
        )
    }

    @Test
    fun `TerminalErrorCode convertToReactNativeErrorCode returns enum name`() {
        // GIVEN no additional setup
        // WHEN mapping all TerminalErrorCode values
        // THEN each mapping should equal the enum name
        TerminalErrorCode.values().forEach { code ->
            assertEquals(code.name, code.convertToReactNativeErrorCode(), "Mapping mismatch for $code")
        }
    }

    @Test
    fun `createError maps TerminalException to StripeError with apiError at top-level`() {
        // GIVEN a TerminalException with ApiError and cause
        // Note: type is optional and tested separately due to ApiErrorType enum complexity
        val apiError = mockk<ApiError> {
            every { code } returns "api_code"
            every { message } returns "api_message"
            every { declineCode } returns "decline_code"
            every { type } returns null // Optional field, tested in separate test
            every { charge } returns "ch_123"
            every { docUrl } returns "https://stripe.com/docs/error"
            every { param } returns "amount"
            every { requestLogUrl } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { localizationResult } returns null
        }
        val cause = IllegalStateException("cause message")
        val terminalException = mockTerminalException(
            TerminalErrorCode.STRIPE_API_ERROR,
            "terminal failed",
            apiError,
            cause
        )

        // WHEN creating the error map
        val errorWrapper = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")

        // THEN the output should be a StripeError with apiError and underlyingError at top-level
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals("terminal failed", error.getString("message"))
        assertEquals(TerminalErrorCode.STRIPE_API_ERROR.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals(TerminalErrorCode.STRIPE_API_ERROR.toString(), error.getString("nativeErrorCode"))

        // apiError should be at top-level (not in metadata)
        val apiErrorMap = error.requireMap(API_ERROR_KEY)
        assertEquals("api_code", apiErrorMap.getString("code"))
        assertEquals("api_message", apiErrorMap.getString("message"))
        assertEquals("decline_code", apiErrorMap.getString("declineCode"))
        // type is optional and null in this test
        assertFalse(apiErrorMap.hasKey("type"), "type should not be present when null")
        assertEquals("ch_123", apiErrorMap.getString("charge"))
        assertEquals("https://stripe.com/docs/error", apiErrorMap.getString("docUrl"))
        assertEquals("amount", apiErrorMap.getString("param"))

        // underlyingError should be at top-level (not in metadata)
        val underlying = error.requireMap(UNDERLYING_ERROR_KEY)
        assertEquals("IllegalStateException", underlying.getString("code"))
        assertEquals("cause message", underlying.getString("message"))

        // metadata should be empty for Android
        val metadata = error.requireMap(METADATA_KEY)
        assertTrue(metadata.toHashMap().isEmpty(), "Android metadata should be empty")
    }

    @Test
    fun `createError includes ApiError type when present`() {
        // GIVEN a TerminalException with ApiError containing type
        // Note: We use relaxed mocking for ApiErrorType to avoid enum complexity
        val mockType = mockk<com.stripe.stripeterminal.external.api.ApiErrorType>(relaxed = true)
        every { mockType.toString() } returns "card_error"

        val apiError = mockk<ApiError>(relaxed = true) {
            every { code } returns "card_declined"
            every { message } returns "Card was declined"
            every { declineCode } returns "generic_decline"
            every { type } returns mockType
            every { charge } returns null
            every { docUrl } returns null
            every { param } returns null
        }
        val terminalException = mockTerminalException(
            TerminalErrorCode.STRIPE_API_ERROR,
            "Card declined",
            apiError,
            null
        )

        // WHEN creating the error map
        val errorWrapper = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")

        // THEN apiError should include the type field converted to string
        val apiErrorMap = error.requireMap(API_ERROR_KEY)
        assertEquals("card_error", apiErrorMap.getString("type"))
    }

    @Test
    fun `createError with TerminalException without metadata omits optional fields`() {
        // GIVEN a TerminalException without ApiError or cause
        val terminalException = mockTerminalException(
            TerminalErrorCode.CARD_READ_TIMED_OUT,
            "Card timed out"
        )

        // WHEN creating the error map
        val errorWrapper = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")

        // THEN apiError and underlyingError should not be present
        assertFalse(error.hasKey(API_ERROR_KEY), "apiError should not be present")
        assertFalse(error.hasKey(UNDERLYING_ERROR_KEY), "underlyingError should not be present")

        // AND metadata should be empty
        val metadata = error.requireMap(METADATA_KEY)
        assertTrue(metadata.toHashMap().isEmpty(), "Android metadata should be empty")
    }

    @Test
    fun `createError with generic Throwable returns NonStripeError`() {
        // GIVEN a RuntimeException with a cause
        val rootCause = IllegalArgumentException("root cause")
        val runtime = RuntimeException("top level", rootCause)

        // WHEN creating the error map
        val errorWrapper = createError(runtime, ErrorSource.RN) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")

        // THEN the result should describe a NonStripeError with underlyingError at top-level
        assertEquals(NON_STRIPE_ERROR, error.getString("name"))
        assertEquals("top level", error.getString("message"))
        assertEquals(TerminalErrorCode.UNEXPECTED_SDK_ERROR.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals(TerminalErrorCode.UNEXPECTED_SDK_ERROR.toString(), error.getString("nativeErrorCode"))

        // underlyingError should be at top-level
        val underlying = error.requireMap(UNDERLYING_ERROR_KEY)
        assertEquals("IllegalArgumentException", underlying.getString("code"))
        assertEquals("root cause", underlying.getString("message"))

        // metadata should be empty
        val metadata = error.requireMap(METADATA_KEY)
        assertTrue(metadata.toHashMap().isEmpty(), "Android metadata should be empty")
    }

    @Test
    fun `createError with Throwable without cause omits underlyingError`() {
        // GIVEN a RuntimeException without cause
        val runtime = RuntimeException("message only")

        // WHEN creating the error map
        val error = (createError(runtime, ErrorSource.RN) as JavaOnlyMap).requireMap("error")

        // THEN underlyingError should not be present
        assertFalse(error.hasKey(UNDERLYING_ERROR_KEY), "underlyingError should not be present")

        // AND metadata should be empty
        val metadata = error.requireMap(METADATA_KEY)
        assertTrue(metadata.toHashMap().isEmpty(), "Android metadata should be empty")
    }

    @Test
    fun `createError includes paymentIntent inside error when present`() {
        // GIVEN a TerminalException with paymentIntent data
        val paymentIntentMap = JavaOnlyMap().apply { putString("id", "pi_123") }
        every { mapFromPaymentIntent(any(), any()) } returns paymentIntentMap

        val terminalException = mockTerminalException(
            TerminalErrorCode.CANCELED,
            "cancelled"
        )
        every { terminalException.paymentIntent } returns mockk()

        // WHEN creating the error wrapper
        val result = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap

        // THEN paymentIntent should be present inside the error object only
        val error = result.requireMap("error")
        val paymentIntent = error.getMap(PAYMENT_INTENT_KEY) as JavaOnlyMap?
        assertNotNull(paymentIntent)
        assertEquals("pi_123", paymentIntent.getString("id"))
        assertFalse(result.hasKey(PAYMENT_INTENT_KEY))
    }

    @Test
    fun `createError includes refund inside error when present`() {
        // GIVEN a TerminalException with refund data
        val terminalException = mockTerminalException(
            TerminalErrorCode.CANCELED,
            "cancelled"
        )
        every { terminalException.refund } returns mockRefund()

        // WHEN creating the error wrapper
        val result = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap

        // THEN refund should be present inside the error object only
        assertNotNull(result.requireMap("error").getMap(REFUND_KEY))
        assertFalse(result.hasKey(REFUND_KEY))
    }

    @Test
    fun `createError without paymentIntent does not add field`() {
        // GIVEN a TerminalException with null paymentIntent
        val terminalException = mockTerminalException(
            TerminalErrorCode.CANCELED,
            "cancelled"
        )
        every { terminalException.paymentIntent } returns null

        // WHEN creating the error wrapper
        val result = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap

        // THEN paymentIntent key should be absent from both wrapper and error
        assertFalse(result.hasKey(PAYMENT_INTENT_KEY))
        assertFalse(result.requireMap("error").hasKey(PAYMENT_INTENT_KEY))
    }

    @Test
    fun `createError with uuid passes uuid to mapper functions`() {
        // GIVEN a TerminalException with paymentIntent and setupIntent
        val testUuid = "test-uuid-123"
        val paymentIntentMap = JavaOnlyMap().apply {
            putString("id", "pi_test")
            putString("sdkUuid", testUuid)
        }
        val setupIntentMap = JavaOnlyMap().apply {
            putString("id", "seti_test")
            putString("sdkUuid", testUuid)
        }

        val paymentIntentSlot = slot<String>()
        val setupIntentSlot = slot<String>()

        every { mapFromPaymentIntent(any(), capture(paymentIntentSlot)) } returns paymentIntentMap
        every { mapFromSetupIntent(any(), capture(setupIntentSlot)) } returns setupIntentMap

        val terminalException = mockTerminalException(
            TerminalErrorCode.DECLINED_BY_STRIPE_API,
            "Payment declined"
        )
        every { terminalException.paymentIntent } returns mockk()
        every { terminalException.setupIntent } returns mockk()

        // WHEN creating error with uuid
        val result = createError(terminalException, testUuid, ErrorSource.NATIVE) as JavaOnlyMap
        assertEquals("native", result.requireMap("error").getString("error_source"))

        // THEN uuid should be passed to both mapper functions
        assertEquals(testUuid, paymentIntentSlot.captured)
        assertEquals(testUuid, setupIntentSlot.captured)

        // AND paymentIntent and setupIntent should be inside error with correct uuid
        val error = result.requireMap("error")
        val paymentIntent = error.getMap(PAYMENT_INTENT_KEY) as JavaOnlyMap?
        assertNotNull(paymentIntent)
        assertEquals("pi_test", paymentIntent.getString("id"))
        assertEquals(testUuid, paymentIntent.getString("sdkUuid"))

        val setupIntent = error.getMap(SETUP_INTENT_KEY) as JavaOnlyMap?
        assertNotNull(setupIntent)
        assertEquals("seti_test", setupIntent.getString("id"))
        assertEquals(testUuid, setupIntent.getString("sdkUuid"))
        assertFalse(result.hasKey(PAYMENT_INTENT_KEY))
        assertFalse(result.hasKey(SETUP_INTENT_KEY))
    }

    @Test
    fun `createError without uuid uses empty string as default`() {
        // GIVEN a TerminalException with paymentIntent
        val paymentIntentMap = JavaOnlyMap().apply {
            putString("id", "pi_test")
            putString("sdkUuid", "")
        }

        val uuidSlot = slot<String>()
        every { mapFromPaymentIntent(any(), capture(uuidSlot)) } returns paymentIntentMap

        val terminalException = mockTerminalException(
            TerminalErrorCode.DECLINED_BY_STRIPE_API,
            "Payment declined"
        )
        every { terminalException.paymentIntent } returns mockk()

        // WHEN creating error without uuid
        val result = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap

        // THEN empty string should be passed to mapper function
        assertEquals("", uuidSlot.captured)

        // AND paymentIntent should be inside error with empty uuid
        val paymentIntent = result.requireMap("error").getMap(PAYMENT_INTENT_KEY) as JavaOnlyMap?
        assertNotNull(paymentIntent)
        assertEquals("", paymentIntent.getString("sdkUuid"))
        assertFalse(result.hasKey(PAYMENT_INTENT_KEY))
    }

    @Test
    fun `requireCancelable returns value when present`() {
        // GIVEN a non-null cancelable resource
        val cancelable = Any()

        // WHEN invoking requireCancelable
        val result = requireCancelable(cancelable) { "should not throw" }

        // THEN the same instance is returned
        assertSame(cancelable, result)
    }

    @Test
    fun `requireCancelable throws BridgeException when null`() {
        // GIVEN a null cancelable

        // WHEN invoking requireCancelable
        val exception = assertFailsWith<BridgeException> {
            requireCancelable<Any>(null) { "missing cancelable" }
        }

        // THEN a CANCEL_FAILED error should be thrown
        assertEquals(TerminalErrorCode.CANCEL_FAILED, exception.error.errorCode)
    }

    @Test
    fun `throwIfBusy returns unit when no command in progress`() {
        // GIVEN a null command indicating idle state
        val result = throwIfBusy<Unit>(null) { "busy" }

        // WHEN invoking throwIfBusy with null command

        // THEN no exception should be thrown and result remains null
        assertNull(result)
    }

    @Test
    fun `throwIfBusy throws BridgeException when command in progress`() {
        // GIVEN a non-null command placeholder
        val command = Any()

        // WHEN invoking throwIfBusy with ongoing command
        val exception = assertFailsWith<BridgeException> {
            throwIfBusy(command) { "busy" }
        }

        // THEN READER_BUSY error should be raised
        assertEquals(TerminalErrorCode.READER_BUSY, exception.error.errorCode)
    }

    @Test
    fun `requireNonNullParameter returns value when not null`() {
        // GIVEN a parameter value
        val value = "param"

        // WHEN invoking requireNonNullParameter
        val result = requireNonNullParameter(value) { "missing" }

        // THEN the same value is returned
        assertEquals(value, result)
    }

    @Test
    fun `requireNonNullParameter throws BridgeException when null`() {
        // GIVEN a null parameter

        // WHEN invoking requireNonNullParameter
        val exception = assertFailsWith<BridgeException> {
            requireNonNullParameter<String>(null) { "missing" }
        }

        // THEN INVALID_REQUIRED_PARAMETER error should be raised
        assertEquals(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, exception.error.errorCode)
    }

    @Test
    fun `withExceptionResolver resolves BridgeException as rn`() {
        // GIVEN a promise and a block failing with a bridge error
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing withExceptionResolver
        withExceptionResolver(promise) {
            throw bridgeError(TerminalErrorCode.READER_BUSY, "busy")
        }

        // THEN promise.resolve should receive the wrapped StripeError attributed to RN
        val error = resolvedError(promise)
        assertEquals("rn", error.getString("error_source"))
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals(TerminalErrorCode.READER_BUSY.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals("busy", error.getString("message"))
        assertNull(error.getMap(UNDERLYING_ERROR_KEY))
    }

    @Test
    fun `withExceptionResolver resolves TerminalException as native`() {
        // GIVEN a promise and a block failing with an SDK error
        val promise = mockk<Promise>(relaxed = true)
        val exception = mockTerminalException(
            TerminalErrorCode.READER_BUSY,
            "busy"
        )

        // WHEN executing withExceptionResolver
        withExceptionResolver(promise) {
            throw exception
        }

        // THEN promise.resolve should receive a StripeError map attributed to native
        val error = resolvedError(promise)
        assertEquals("native", error.getString("error_source"))
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals(TerminalErrorCode.READER_BUSY.convertToReactNativeErrorCode(), error.getString("code"))
    }

    @Test
    fun `withExceptionResolver resolves unexpected exceptions as rn UNEXPECTED_SDK_ERROR`() {
        // GIVEN a promise and a block failing with a non-TerminalException
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing withExceptionResolver
        withExceptionResolver(promise) {
            throw IllegalStateException("bridge mapping failed")
        }

        // THEN the exception is resolved instead of escaping, keeping its type as the underlying error
        val error = resolvedError(promise)
        assertEquals("rn", error.getString("error_source"))
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals(TerminalErrorCode.UNEXPECTED_SDK_ERROR.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals("bridge mapping failed", error.getString("message"))
        val underlying = error.requireMap(UNDERLYING_ERROR_KEY)
        assertEquals("IllegalStateException", underlying.getString("code"))
    }

    @Test
    fun `withExceptionResolver resolves an IllegalArgumentException as rn INVALID_REQUIRED_PARAMETER`() {
        // GIVEN a promise and a block whose argument validation fails with require()
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing withExceptionResolver
        withExceptionResolver(promise) {
            require(false) { "id cannot be empty" }
        }

        // THEN the code says the input was rejected, the thrower stays unknown, and the type is kept
        val error = resolvedError(promise)
        assertEquals("rn", error.getString("error_source"))
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals(
            TerminalErrorCode.INVALID_REQUIRED_PARAMETER.convertToReactNativeErrorCode(),
            error.getString("code")
        )
        assertEquals("id cannot be empty", error.getString("message"))
        val underlying = error.requireMap(UNDERLYING_ERROR_KEY)
        assertEquals("IllegalArgumentException", underlying.getString("code"))
    }

    @Test
    fun `withExceptionResolver resolves ReadableMap argument errors as rn`() {
        // GIVEN a promise and a block failing while reading bridge arguments
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing withExceptionResolver
        withExceptionResolver(promise) {
            throw UnexpectedNativeTypeException("Value for amount cannot be cast from String to Double")
        }

        // THEN the argument error is attributed to RN
        val error = resolvedError(promise)
        assertEquals("rn", error.getString("error_source"))
        assertEquals(TerminalErrorCode.UNEXPECTED_SDK_ERROR.convertToReactNativeErrorCode(), error.getString("code"))
        assertEquals("UnexpectedNativeTypeException", error.requireMap(UNDERLYING_ERROR_KEY).getString("code"))
    }

    @Test
    fun `withExceptionResolver leaves promise untouched on success`() {
        // GIVEN a promise and a successful block
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing without throwing
        withExceptionResolver(promise) { /* no-op */ }

        // THEN promise.resolve must not be called
        verify(exactly = 0) { promise.resolve(any<ReadableMap>()) }
    }

    @Test
    fun `withSuspendExceptionResolver resolves TerminalException as native`() {
        // GIVEN a promise and a failing suspend block
        val promise = mockk<Promise>(relaxed = true)
        val exception = mockTerminalException(
            TerminalErrorCode.STRIPE_API_ERROR,
            "api error"
        )

        runBlocking {
            // WHEN executing withSuspendExceptionResolver
            withSuspendExceptionResolver(promise) {
                throw exception
            }
        }

        // THEN promise.resolve should be called with a StripeError map attributed to native
        val error = resolvedError(promise)
        assertEquals("native", error.getString("error_source"))
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals(TerminalErrorCode.STRIPE_API_ERROR.convertToReactNativeErrorCode(), error.getString("code"))
    }

    @Test
    fun `withSuspendExceptionResolver resolves BridgeException as rn`() {
        // GIVEN a promise and a suspend block failing with a bridge error
        val promise = mockk<Promise>(relaxed = true)

        runBlocking {
            // WHEN executing withSuspendExceptionResolver
            withSuspendExceptionResolver(promise) {
                throw bridgeError(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, "You must provide a reader")
            }
        }

        // THEN the bridge error is attributed to RN
        val error = resolvedError(promise)
        assertEquals("rn", error.getString("error_source"))
        assertEquals(TerminalErrorCode.INVALID_REQUIRED_PARAMETER.convertToReactNativeErrorCode(), error.getString("code"))
    }

    @Test
    fun `withSuspendExceptionResolver rethrows coroutine cancellation`() {
        // GIVEN a promise and a suspend block that is cancelled
        val promise = mockk<Promise>(relaxed = true)

        // WHEN executing withSuspendExceptionResolver
        assertFailsWith<CancellationException> {
            runBlocking {
                withSuspendExceptionResolver(promise) {
                    throw CancellationException("cancelled")
                }
            }
        }

        // THEN cancellation propagates and the promise is not resolved
        verify(exactly = 0) { promise.resolve(any<ReadableMap>()) }
    }

    private fun resolvedError(promise: Promise): JavaOnlyMap {
        val captured = slot<ReadableMap>()
        verify(exactly = 1) { promise.resolve(capture(captured)) }
        return captured.captured.getMap("error") as JavaOnlyMap
    }

    @Test
    fun `withSuspendExceptionResolver leaves promise untouched on success`() {
        // GIVEN a promise and a successful suspend block
        val promise = mockk<Promise>(relaxed = true)

        runBlocking {
            // WHEN executing without throwing
            withSuspendExceptionResolver(promise) { /* no-op */ }
        }

        // THEN promise.resolve must not be called
        verify(exactly = 0) { promise.resolve(any<ReadableMap>()) }
    }

    @Test
    fun `TerminalErrorCode mapping completeness test`() {
        // GIVEN all TerminalErrorCode enum values
        val allErrorCodes = TerminalErrorCode.values()

        // WHEN mapping each code to RN error code
        // THEN each should have a valid non-empty mapping
        allErrorCodes.forEach { code ->
            val rnCode = code.convertToReactNativeErrorCode()
            assertFalse(rnCode.isEmpty(), "TerminalErrorCode.$code should not map to empty string")
            assertTrue(rnCode.matches(Regex("^[A-Z][A-Z0-9_]*$")),
                      "TerminalErrorCode.$code should map to UPPER_SNAKE_CASE format, got: $rnCode")
            assertEquals(code.name, rnCode, "TerminalErrorCode.$code should map to its enum name")
        }
    }

    @Test
    fun `nested exception chain handling`() {
        // GIVEN a deep exception chain
        val rootCause = IllegalStateException("root cause")
        val midCause = RuntimeException("middle cause", rootCause)
        val terminalException = mockTerminalException(
            TerminalErrorCode.BLUETOOTH_ERROR,
            "bluetooth failed",
            cause = midCause
        )

        // WHEN creating the error map
        val errorWrapper = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")

        // THEN should be StripeError with immediate cause at top-level underlyingError
        assertEquals(STRIPE_ERROR, error.getString("name"))
        assertEquals("bluetooth failed", error.getString("message"))
        assertEquals(TerminalErrorCode.BLUETOOTH_ERROR.convertToReactNativeErrorCode(), error.getString("code"))

        val underlying = error.requireMap(UNDERLYING_ERROR_KEY)
        assertEquals("RuntimeException", underlying.getString("code"))
        assertEquals("middle cause", underlying.getString("message"))

        // NOTE: Only immediate cause is captured, not the full chain
    }

    // ==================== mapFromApiError Tests ====================

    @Test
    fun `mapFromApiError returns null when apiError is null`() {
        // GIVEN a null ApiError
        val apiError: ApiError? = null

        // WHEN mapping
        val result = mapFromApiError(apiError)

        // THEN should return null
        assertNull(result)
    }

    @Test
    fun `mapFromApiError maps all fields correctly when present`() {
        // GIVEN an ApiError with all fields populated
        val mockType = mockk<com.stripe.stripeterminal.external.api.ApiErrorType>(relaxed = true)
        every { mockType.toString() } returns "card_error"

        val apiError = mockk<ApiError> {
            every { code } returns "card_declined"
            every { message } returns "Your card was declined."
            every { declineCode } returns "generic_decline"
            every { type } returns mockType
            every { charge } returns "ch_123"
            every { docUrl } returns "https://stripe.com/docs/error-codes/card-declined"
            every { param } returns "card_number"
            every { requestLogUrl } returns "https://dashboard.stripe.com/logs/req_123"
            every { adviceCode } returns "01"
            every { networkAdviceCode } returns "Z1"
            every { networkDeclineCode } returns "05"
            every { localizationResult } returns null
        }

        // WHEN mapping
        val result = mapFromApiError(apiError) as JavaOnlyMap

        // THEN all fields should be mapped correctly
        assertEquals("card_declined", result.getString("code"))
        assertEquals("Your card was declined.", result.getString("message"))
        assertEquals("generic_decline", result.getString("declineCode"))
        assertEquals("card_error", result.getString("type"))
        assertEquals("ch_123", result.getString("charge"))
        assertEquals("https://stripe.com/docs/error-codes/card-declined", result.getString("docUrl"))
        assertEquals("card_number", result.getString("param"))
        assertEquals("https://dashboard.stripe.com/logs/req_123", result.getString("requestLogUrl"))
        assertEquals("01", result.getString("adviceCode"))
        assertEquals("Z1", result.getString("networkAdviceCode"))
        assertEquals("05", result.getString("networkDeclineCode"))
    }

    @Test
    fun `mapFromApiError uses default values for required fields when null`() {
        // GIVEN an ApiError with null required fields
        val apiError = mockk<ApiError> {
            every { code } returns null
            every { message } returns "Error message"
            every { declineCode } returns null
            every { type } returns null
            every { charge } returns null
            every { docUrl } returns null
            every { param } returns null
            every { requestLogUrl } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { localizationResult } returns null
        }

        // WHEN mapping
        val result = mapFromApiError(apiError) as JavaOnlyMap

        // THEN required fields should use default values
        assertEquals("unknown_api_error_code", result.getString("code"))
        assertEquals("Error message", result.getString("message"))
        assertEquals("", result.getString("declineCode"))
    }

    @Test
    fun `mapFromApiError omits optional fields when null`() {
        // GIVEN an ApiError with only required fields (optional fields are null)
        val apiError = mockk<ApiError> {
            every { code } returns "some_error"
            every { message } returns "Error message"
            every { declineCode } returns "decline"
            every { type } returns null
            every { charge } returns null
            every { docUrl } returns null
            every { param } returns null
            every { requestLogUrl } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { localizationResult } returns null
        }

        // WHEN mapping
        val result = mapFromApiError(apiError) as JavaOnlyMap

        // THEN optional fields should not be present
        assertFalse(result.hasKey("type"), "type should not be present when null")
        assertFalse(result.hasKey("charge"), "charge should not be present when null")
        assertFalse(result.hasKey("docUrl"), "docUrl should not be present when null")
        assertFalse(result.hasKey("param"), "param should not be present when null")
        assertFalse(result.hasKey("requestLogUrl"), "requestLogUrl should not be present when null")
        assertFalse(result.hasKey("adviceCode"), "adviceCode should not be present when null")
        assertFalse(result.hasKey("networkAdviceCode"), "networkAdviceCode should not be present when null")
        assertFalse(result.hasKey("networkDeclineCode"), "networkDeclineCode should not be present when null")
        assertFalse(result.hasKey("localizationResult"), "localizationResult should not be present when null")

        // AND required fields should be present
        assertTrue(result.hasKey("code"))
        assertTrue(result.hasKey("message"))
        assertTrue(result.hasKey("declineCode"))
    }

    @Test
    fun `mapFromApiError includes localizationResult when present`() {
        // GIVEN an ApiError with localizationResult
        val mockLocalizationResult = mockk<ApiError.LocalizationResult> {
            every { requestedLocale } returns "fr-FR"
            every { resolvedLocale } returns "fr"
        }
        val apiError = mockk<ApiError> {
            every { code } returns "card_declined"
            every { message } returns "Votre carte a été refusée."
            every { declineCode } returns "generic_decline"
            every { type } returns null
            every { charge } returns null
            every { docUrl } returns null
            every { param } returns null
            every { requestLogUrl } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { localizationResult } returns mockLocalizationResult
        }

        // WHEN mapping
        val result = mapFromApiError(apiError) as JavaOnlyMap

        // THEN localizationResult should be present as a nested map
        assertTrue(result.hasKey("localizationResult"))
        val locResult = result.getMap("localizationResult") as JavaOnlyMap
        assertEquals("fr-FR", locResult.getString("requestedLocale"))
        assertEquals("fr", locResult.getString("resolvedLocale"))
    }

    @Test
    fun `mapFromApiError is used consistently by addTopLevelApiError in createError`() {
        // GIVEN an ApiError
        val apiError = mockk<ApiError> {
            every { code } returns "test_code"
            every { message } returns "test_message"
            every { declineCode } returns "test_decline"
            every { type } returns null
            every { charge } returns null
            every { docUrl } returns null
            every { param } returns null
            every { requestLogUrl } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { localizationResult } returns null
        }
        val terminalException = mockTerminalException(
            TerminalErrorCode.STRIPE_API_ERROR,
            "API Error",
            apiError
        )

        // WHEN creating error via createError (which uses addTopLevelApiError internally)
        val errorWrapper = createError(terminalException, ErrorSource.NATIVE) as JavaOnlyMap
        val error = errorWrapper.requireMap("error")
        val apiErrorFromCreateError = error.requireMap(API_ERROR_KEY)

        // AND mapping directly via mapFromApiError
        val apiErrorDirect = mapFromApiError(apiError) as JavaOnlyMap

        // THEN both should produce the same result
        assertEquals(apiErrorDirect.getString("code"), apiErrorFromCreateError.getString("code"))
        assertEquals(apiErrorDirect.getString("message"), apiErrorFromCreateError.getString("message"))
        assertEquals(apiErrorDirect.getString("declineCode"), apiErrorFromCreateError.getString("declineCode"))
    }

    // ==================== mapFromSetupError Tests ====================

    @Test
    fun `mapFromSetupError returns null when setupError is null`() {
        val setupError: SetupError? = null
        val result = mapFromSetupError(setupError)
        assertNull(result)
    }

    @Test
    fun `mapFromSetupError maps all fields correctly when present`() {
        val mockType = mockk<SetupErrorType>(relaxed = true)
        every { mockType.toString() } returns "invalid_request_error"

        val setupError = mockk<SetupError> {
            every { code } returns "setup_intent_authentication_failure"
            every { message } returns "Setup authentication failed."
            every { declineCode } returns "generic_decline"
            every { type } returns mockType
            every { docUrl } returns "https://stripe.com/docs/error-codes"
            every { param } returns "payment_method"
            every { adviceCode } returns "01"
            every { networkAdviceCode } returns "Z1"
            every { networkDeclineCode } returns "05"
            every { paymentMethod } returns mockPaymentMethod()
            every { paymentMethodType } returns "card_present"
        }

        val result = mapFromSetupError(setupError) as JavaOnlyMap

        assertEquals("setup_intent_authentication_failure", result.getString("code"))
        assertEquals("Setup authentication failed.", result.getString("message"))
        assertEquals("generic_decline", result.getString("declineCode"))
        assertEquals("invalid_request_error", result.getString("type"))
        assertEquals("https://stripe.com/docs/error-codes", result.getString("docUrl"))
        assertEquals("payment_method", result.getString("param"))
        assertEquals("01", result.getString("adviceCode"))
        assertEquals("Z1", result.getString("networkAdviceCode"))
        assertEquals("05", result.getString("networkDeclineCode"))
        assertTrue(result.hasKey("paymentMethod"))
        assertEquals("card_present", result.getString("paymentMethodType"))
    }

    @Test
    fun `mapFromSetupError omits optional fields when null`() {
        val setupError = mockk<SetupError> {
            every { code } returns "some_error"
            every { message } returns "Error message"
            every { declineCode } returns "decline"
            every { type } returns SetupErrorType.INVALID_REQUEST_ERROR
            every { docUrl } returns null
            every { param } returns null
            every { adviceCode } returns null
            every { networkAdviceCode } returns null
            every { networkDeclineCode } returns null
            every { paymentMethod } returns null
            every { paymentMethodType } returns null
        }

        val result = mapFromSetupError(setupError) as JavaOnlyMap

        assertFalse(result.hasKey("docUrl"), "docUrl should not be present when null")
        assertFalse(result.hasKey("param"), "param should not be present when null")
        assertFalse(result.hasKey("adviceCode"), "adviceCode should not be present when null")
        assertFalse(result.hasKey("networkAdviceCode"), "networkAdviceCode should not be present when null")
        assertFalse(result.hasKey("networkDeclineCode"), "networkDeclineCode should not be present when null")
        assertFalse(result.hasKey("paymentMethod"), "paymentMethod should not be present when null")
        assertFalse(result.hasKey("paymentMethodType"), "paymentMethodType should not be present when null")

        assertTrue(result.hasKey("code"))
        assertTrue(result.hasKey("message"))
        assertTrue(result.hasKey("declineCode"))
        assertTrue(result.hasKey("type"))
    }

    companion object {

        @ClassRule
        @JvmField
        val reactNativeMocks = ReactNativeTypeReplacementRule()
    }
}
