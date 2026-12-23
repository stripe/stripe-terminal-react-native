package com.stripeterminalreactnative

import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
import com.stripe.stripeterminal.external.api.ApiError
import com.stripe.stripeterminal.external.models.SetupError
import com.stripe.stripeterminal.external.models.TerminalErrorCode
import com.stripe.stripeterminal.external.models.TerminalException
import kotlinx.coroutines.CancellationException

/** Identifies who supplied the error instance, independent of its code or exception type. */
internal enum class ErrorSource(val value: String) {
    RN("rn"),
    NATIVE("native")
}

/**
 * Creates an error response from a throwable
 *
 * @param throwable The throwable to convert to an error response
 * @param source The provider of the error instance
 * @return ReadableMap containing the error structure
 */
internal fun createError(throwable: Throwable, source: ErrorSource): ReadableMap =
    nativeMapOf { putError(throwable, source) }

/**
 * Creates an error response from a throwable with a UUID
 *
 * @param throwable The throwable to convert to an error response
 * @param source The provider of the error instance
 * @param uuid The UUID to associate with response objects (PaymentIntent, SetupIntent)
 * @return ReadableMap containing the error structure
 */
internal fun createError(throwable: Throwable, uuid: String, source: ErrorSource): ReadableMap =
    nativeMapOf { putError(throwable, source, uuid) }

/**
 * Populates this WritableMap with error structure
 *
 * Adds the error object, including any associated response objects (PaymentIntent, SetupIntent,
 * Refund), to the root level of the response.
 *
 * @param throwable The throwable to convert to an error
 * @param source The provider of the error instance
 * @param uuid Optional UUID to associate with response objects
 * @return This WritableMap for chaining
 */
internal fun WritableMap.putError(throwable: Throwable, source: ErrorSource, uuid: String? = null): ReadableMap = apply {
    putMap(
        ErrorConstants.ERROR_KEY,
        nativeMapOf {
            putErrorContents(throwable)
            putString(ErrorConstants.ERROR_SOURCE_KEY, source.value)
            addResponseObjects(throwable, uuid)
        }
    )
}

/**
 * Adds error contents (name, message, code, apiError, underlyingError, metadata) to the error object
 *
 * Routes to the appropriate handler based on whether the throwable is a TerminalException or not.
 *
 * @param throwable The throwable to convert
 */
private fun WritableMap.putErrorContents(throwable: Throwable?) {
    when (throwable) {
        is TerminalException -> putStripeErrorContents(throwable)
        else -> putNonStripeErrorContents(throwable)
    }
}

/**
 * Populates StripeError contents from TerminalException
 *
 * Extracts name, message, code, and other fields from a TerminalException and
 * adds them to this WritableMap.
 *
 * @param exception The TerminalException to extract error information from
 */
private fun WritableMap.putStripeErrorContents(exception: TerminalException) {
    putString(ErrorConstants.NAME_KEY, ErrorConstants.STRIPE_ERROR_NAME)
    putString(ErrorConstants.MESSAGE_KEY, exception.errorMessage)
    putString(ErrorConstants.CODE_KEY, exception.errorCode.convertToReactNativeErrorCode())
    putString(ErrorConstants.NATIVE_ERROR_CODE_KEY, exception.errorCode.toString())

    addTopLevelApiError(exception.apiError)
    addTopLevelUnderlyingError(exception.cause)
    addPlatformMetadata()
}

/**
 * Populates NonStripeError contents from generic Throwable
 *
 * Handles non-TerminalException throwables by creating a generic error structure
 * with UNEXPECTED_SDK_ERROR code.
 *
 * @param throwable The generic throwable to extract error information from
 */
private fun WritableMap.putNonStripeErrorContents(throwable: Throwable?) {
    putString(ErrorConstants.NAME_KEY, ErrorConstants.NON_STRIPE_ERROR_NAME)
    putString(ErrorConstants.MESSAGE_KEY, throwable?.message ?: ErrorConstants.UNKNOWN_ERROR_MESSAGE)
    putString(ErrorConstants.CODE_KEY, TerminalErrorCode.UNEXPECTED_SDK_ERROR.convertToReactNativeErrorCode())
    putString(ErrorConstants.NATIVE_ERROR_CODE_KEY, TerminalErrorCode.UNEXPECTED_SDK_ERROR.toString())

    addTopLevelUnderlyingError(throwable?.cause)
    addPlatformMetadata()
}

/**
 * Adds response objects that may accompany an error (paymentIntent, setupIntent, refund)
 *
 * These objects are placed directly on the error object.
 * They represent the state of resources even when the operation fails (partial success).
 *
 * Example: A payment may be declined (error), but the PaymentIntent was still created
 * and needs to be returned so the caller can retry or cancel it.
 *
 * @param throwable The throwable that may contain response objects
 * @param uuid Optional UUID to associate with response objects
 */
private fun WritableMap.addResponseObjects(throwable: Throwable, uuid: String?) {
    if (throwable is TerminalException) {
        throwable.paymentIntent?.let {
            putMap(ErrorConstants.PAYMENT_INTENT_KEY, mapFromPaymentIntent(it, uuid ?: ""))
        }
        throwable.setupIntent?.let {
            putMap(ErrorConstants.SETUP_INTENT_KEY, mapFromSetupIntent(it, uuid ?: ""))
        }
        throwable.refund?.let {
            putMap(ErrorConstants.REFUND_KEY, mapFromRefund(it))
        }
    }
}

/**
 * Maps an ApiError to a ReadableMap.
 *
 * Used for TerminalException.apiError, PaymentIntent.lastPaymentError,
 * and SetupIntent.lastSetupError.
 *
 * Field handling:
 * - code, message, declineCode: Required fields (with fallbacks if null)
 * - type, charge, docUrl, param, requestLogUrl, adviceCode, networkAdviceCode, networkDeclineCode: Optional, omitted if null
 *
 * @param apiError The ApiError to map, or null if not available
 * @return ReadableMap containing the ApiError structure, or null if apiError is null
 */
internal fun mapFromApiError(apiError: ApiError?): ReadableMap? = apiError?.let { apiErr ->
    nativeMapOf {
        putString(ErrorConstants.API_ERROR_CODE_KEY, apiErr.code ?: ErrorConstants.API_ERROR_UNKNOWN_CODE)
        putString(ErrorConstants.API_ERROR_MESSAGE_KEY, apiErr.message)
        putString(ErrorConstants.API_ERROR_DECLINE_CODE_KEY, apiErr.declineCode ?: ErrorConstants.API_ERROR_REQUIRED_FIELD_EMPTY)
        apiErr.type?.let { putString(ErrorConstants.API_ERROR_TYPE_KEY, it.toString()) }
        apiErr.charge?.let { putString(ErrorConstants.API_ERROR_CHARGE_KEY, it) }
        apiErr.docUrl?.let { putString(ErrorConstants.API_ERROR_DOC_URL_KEY, it) }
        apiErr.param?.let { putString(ErrorConstants.API_ERROR_PARAM_KEY, it) }
        apiErr.requestLogUrl?.let { putString(ErrorConstants.API_ERROR_REQUEST_LOG_URL_KEY, it) }
        apiErr.adviceCode?.let { putString(ErrorConstants.API_ERROR_ADVICE_CODE_KEY, it) }
        apiErr.networkAdviceCode?.let { putString(ErrorConstants.API_ERROR_NETWORK_ADVICE_CODE_KEY, it) }
        apiErr.networkDeclineCode?.let { putString(ErrorConstants.API_ERROR_NETWORK_DECLINE_CODE_KEY, it) }
        apiErr.localizationResult?.let { locResult ->
            putMap(ErrorConstants.API_ERROR_LOCALIZATION_RESULT_KEY, nativeMapOf {
                putString(ErrorConstants.LOCALIZATION_RESULT_REQUESTED_LOCALE_KEY, locResult.requestedLocale)
                putString(ErrorConstants.LOCALIZATION_RESULT_RESOLVED_LOCALE_KEY, locResult.resolvedLocale)
            })
        }
    }
}

/**
 * Maps a SetupError to a ReadableMap.
 *
 * Used for SetupAttempt.setupError. SetupError is a distinct type from ApiError:
 * - Shares: code, message, declineCode, docUrl, param, adviceCode, networkAdviceCode, networkDeclineCode
 * - SetupError-only: paymentMethod, paymentMethodType
 * - Not present (unlike ApiError): charge, requestLogUrl
 * - type is non-null (SetupErrorType), always emitted
 *
 * Both mapFromApiError and mapFromSetupError map to the same TypeScript
 * ApiErrorInformation interface on the RN side.
 *
 * @param setupError The SetupError to map, or null if not available
 * @return ReadableMap containing the error structure, or null if setupError is null
 */
internal fun mapFromSetupError(setupError: SetupError?): ReadableMap? = setupError?.let { err ->
    nativeMapOf {
        putString(ErrorConstants.API_ERROR_CODE_KEY, err.code ?: ErrorConstants.API_ERROR_UNKNOWN_CODE)
        putString(ErrorConstants.API_ERROR_MESSAGE_KEY, err.message)
        putString(ErrorConstants.API_ERROR_DECLINE_CODE_KEY, err.declineCode ?: ErrorConstants.API_ERROR_REQUIRED_FIELD_EMPTY)
        putString(ErrorConstants.API_ERROR_TYPE_KEY, err.type.toString())
        err.docUrl?.let { putString(ErrorConstants.API_ERROR_DOC_URL_KEY, it) }
        err.param?.let { putString(ErrorConstants.API_ERROR_PARAM_KEY, it) }
        err.adviceCode?.let { putString(ErrorConstants.API_ERROR_ADVICE_CODE_KEY, it) }
        err.networkAdviceCode?.let { putString(ErrorConstants.API_ERROR_NETWORK_ADVICE_CODE_KEY, it) }
        err.networkDeclineCode?.let { putString(ErrorConstants.API_ERROR_NETWORK_DECLINE_CODE_KEY, it) }
        err.paymentMethod?.let { putMap(ErrorConstants.API_ERROR_PAYMENT_METHOD_KEY, mapFromPaymentMethod(it)) }
        err.paymentMethodType?.let { putString(ErrorConstants.API_ERROR_PAYMENT_METHOD_TYPE_KEY, it) }
    }
}

/**
 * Adds ApiError information to top-level of error object
 *
 * @param apiError The ApiError from TerminalException, or null if not available
 */
private fun WritableMap.addTopLevelApiError(apiError: ApiError?) {
    mapFromApiError(apiError)?.let { apiErrorMap ->
        putMap(ErrorConstants.API_ERROR_KEY, apiErrorMap)
    }
}

/**
 * Adds underlying error information to top-level of error object
 *
 * Maps Android's exception cause to the unified underlyingError structure.
 *
 * @param cause The cause of the exception, or null if not available
 */
private fun WritableMap.addTopLevelUnderlyingError(cause: Throwable?) {
    cause?.let { c ->
        putMap(
            ErrorConstants.UNDERLYING_ERROR_KEY,
            nativeMapOf {
                putString(ErrorConstants.UNDERLYING_ERROR_CODE_KEY, c.javaClass.simpleName)
                putString(ErrorConstants.UNDERLYING_ERROR_MESSAGE_KEY, c.message ?: ErrorConstants.UNKNOWN_CAUSE_MESSAGE)
            }
        )
    }
}

/**
 * Adds platform-specific metadata fields to the error object
 *
 * Android: Currently empty - no platform-specific fields are extracted from TerminalException.
 * iOS: Extracts fields like deviceBannedUntilDate, httpStatusCode, etc. from NSError.userInfo.
 */
private fun WritableMap.addPlatformMetadata() {
    putMap(ErrorConstants.METADATA_KEY, nativeMapOf {})
}

/**
 * An error raised by the RN bridge itself, such as parameter validation or bridge state checks.
 *
 * [TerminalException] is final and is also what the native SDK throws, so the bridge wraps its own
 * errors in this type to keep their source distinguishable. Mirrors `BridgeError` on iOS.
 *
 * @property error The error payload resolved to JavaScript
 */
internal class BridgeException(val error: TerminalException) : RuntimeException(error.errorMessage, error)

/**
 * Creates a [BridgeException] to throw for an error raised by the RN bridge.
 *
 * @param code The error code
 * @param message The error message
 * @return The exception to throw
 */
internal fun bridgeError(code: TerminalErrorCode, message: String): BridgeException =
    BridgeException(TerminalException(code, message))

/**
 * Requires a cancelable to be non-null, throwing BridgeException if null
 *
 * Used to validate that a cancelable operation exists before attempting to cancel it.
 *
 * @param T The type of the cancelable
 * @param cancelable The cancelable to validate
 * @param lazyMessage Lazy message provider for the exception
 * @return The non-null cancelable
 * @throws BridgeException with CANCEL_FAILED code if cancelable is null
 */
@Throws(BridgeException::class)
internal fun <T> requireCancelable(cancelable: T?, lazyMessage: () -> String): T {
    return cancelable ?: throw bridgeError(
        TerminalErrorCode.CANCEL_FAILED,
        lazyMessage()
    )
}

/**
 * Throws BridgeException if command is not null (indicating SDK is busy)
 *
 * Used to check if an operation is already in progress before starting a new one.
 *
 * @param T The type of the command
 * @param command The current command being executed, or null if SDK is idle
 * @param lazyMessage Lazy message provider for the exception
 * @return Unit? Always returns null if successful
 * @throws BridgeException with READER_BUSY code if command is not null
 */
@Throws(BridgeException::class)
internal fun <T> throwIfBusy(command: T?, lazyMessage: () -> String): Unit? {
    return command?.run {
        throw bridgeError(
            TerminalErrorCode.READER_BUSY,
            lazyMessage()
        )
    }
}

/**
 * Requires a non-null parameter, throwing BridgeException if null
 *
 * Used to validate required parameters in SDK methods.
 *
 * @param T The type of the parameter
 * @param input The parameter to validate
 * @param lazyMessage Lazy message provider for the exception
 * @return The non-null parameter
 * @throws BridgeException with INVALID_REQUIRED_PARAMETER code if input is null
 */
@Throws(BridgeException::class)
internal fun <T> requireNonNullParameter(input: T?, lazyMessage: () -> String): T {
    return input ?: throw bridgeError(
        TerminalErrorCode.INVALID_REQUIRED_PARAMETER,
        lazyMessage()
    )
}

/**
 * Executes a block and resolves promise with error if any exception is thrown
 *
 * See [resolveException] for how the error source is attributed.
 *
 * @param promise The React Native promise to resolve with error if exception occurs
 * @param block The block to execute
 */
internal fun withExceptionResolver(promise: Promise, block: () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        promise.resolveException(e)
    }
}

/**
 * Executes a suspending block and resolves promise with error if any exception is thrown
 *
 * See [resolveException] for how the error source is attributed.
 *
 * @param promise The React Native promise to resolve with error if exception occurs
 * @param block The suspending block to execute
 */
internal suspend fun withSuspendExceptionResolver(promise: Promise, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        promise.resolveException(e)
    }
}

/**
 * Resolves an exception thrown synchronously from a bridge method.
 *
 * - [BridgeException]: raised by the bridge, so [ErrorSource.RN].
 * - [TerminalException]: only the native SDK throws it directly, so [ErrorSource.NATIVE].
 * - [IllegalArgumentException]: an argument was rejected, so INVALID_REQUIRED_PARAMETER. The native
 *   SDK validates most parameter objects with `require()`, which carries no Terminal error code,
 *   so the bridge supplies the error instance and it is attributed to [ErrorSource.RN]; the
 *   thrower can't be identified for the reason below. Its type is kept in `underlyingError`.
 * - Anything else is resolved as UNEXPECTED_SDK_ERROR instead of escaping the bridge as a JS
 *   `Exception in HostFunction` error. It is attributed to [ErrorSource.RN]: most of these are
 *   bridge failures such as [ReadableMap] argument errors, and the thrower can't be identified
 *   reliably (R8 renames classes in release builds). This includes the rare non-[TerminalException]
 *   thrown by a native SDK call; its type is kept in `underlyingError`.
 */
private fun Promise.resolveException(e: Exception) {
    val error = when (e) {
        is BridgeException -> createError(e.error, ErrorSource.RN)
        is TerminalException -> createError(e, ErrorSource.NATIVE)
        is IllegalArgumentException -> createError(e.asInvalidParameterError(), ErrorSource.RN)
        else -> createError(e.asUnexpectedError(), ErrorSource.RN)
    }
    resolve(error)
}

private fun IllegalArgumentException.asInvalidParameterError(): TerminalException =
    TerminalException(TerminalErrorCode.INVALID_REQUIRED_PARAMETER, message ?: "Invalid parameter", this)

private fun Exception.asUnexpectedError(): TerminalException =
    TerminalException(TerminalErrorCode.UNEXPECTED_SDK_ERROR, message ?: ErrorConstants.UNKNOWN_ERROR_MESSAGE, this)

/**
 * Converts Android Terminal SDK TerminalErrorCode to React Native error code string
 *
 * This extension function maps Android-specific error codes to the unified React Native
 * error code strings that are consistent across both platforms (iOS and Android).
 *
 * Note: Exhaustive when expression - if new error codes are added to the Android SDK,
 * this function will fail to compile, ensuring all cases are explicitly handled.
 *
 * @receiver TerminalErrorCode from Android Terminal SDK
 * @return Unified React Native error code string
 */
fun TerminalErrorCode.convertToReactNativeErrorCode(): String = when (this) {
    // Integration-like
    TerminalErrorCode.CANCEL_FAILED -> "CANCEL_FAILED"
    TerminalErrorCode.NOT_CONNECTED_TO_READER -> "NOT_CONNECTED_TO_READER"
    TerminalErrorCode.ALREADY_CONNECTED_TO_READER -> "ALREADY_CONNECTED_TO_READER"
    TerminalErrorCode.BLUETOOTH_PERMISSION_DENIED -> "BLUETOOTH_PERMISSION_DENIED"
    TerminalErrorCode.CONFIRM_INVALID_PAYMENT_INTENT -> "CONFIRM_INVALID_PAYMENT_INTENT"
    TerminalErrorCode.CONFIRM_INVALID_SETUP_INTENT -> "CONFIRM_INVALID_SETUP_INTENT"
    TerminalErrorCode.INVALID_CLIENT_SECRET -> "INVALID_CLIENT_SECRET"
    TerminalErrorCode.UNSUPPORTED_OPERATION -> "UNSUPPORTED_OPERATION"
    TerminalErrorCode.UNEXPECTED_OPERATION -> "UNEXPECTED_OPERATION"
    TerminalErrorCode.UNSUPPORTED_SDK -> "UNSUPPORTED_SDK"
    TerminalErrorCode.USB_PERMISSION_DENIED -> "USB_PERMISSION_DENIED"
    TerminalErrorCode.MISSING_PREREQUISITE -> "MISSING_PREREQUISITE"
    TerminalErrorCode.MISSING_REQUIRED_PARAMETER -> "MISSING_REQUIRED_PARAMETER"
    TerminalErrorCode.INVALID_REQUIRED_PARAMETER -> "INVALID_REQUIRED_PARAMETER"
    TerminalErrorCode.INVALID_TIP_PARAMETER -> "INVALID_TIP_PARAMETER"
    TerminalErrorCode.TAP_TO_PAY_LIBRARY_NOT_INCLUDED -> "TAP_TO_PAY_LIBRARY_NOT_INCLUDED"
    TerminalErrorCode.TAP_TO_PAY_UNSUPPORTED_DEVICE -> "TAP_TO_PAY_UNSUPPORTED_DEVICE"
    TerminalErrorCode.TAP_TO_PAY_UNSUPPORTED_ANDROID_VERSION -> "TAP_TO_PAY_UNSUPPORTED_ANDROID_VERSION"
    TerminalErrorCode.TAP_TO_PAY_DEVICE_TAMPERED -> "TAP_TO_PAY_DEVICE_TAMPERED"
    TerminalErrorCode.TAP_TO_PAY_INSECURE_ENVIRONMENT -> "TAP_TO_PAY_INSECURE_ENVIRONMENT"
    TerminalErrorCode.TAP_TO_PAY_DEBUG_NOT_SUPPORTED -> "TAP_TO_PAY_DEBUG_NOT_SUPPORTED"
    TerminalErrorCode.TAP_TO_PAY_UNSUPPORTED_PROCESSOR -> "TAP_TO_PAY_UNSUPPORTED_PROCESSOR"
    TerminalErrorCode.TAP_TO_PAY_PIN_UNAVAILABLE -> "TAP_TO_PAY_PIN_UNAVAILABLE"
    TerminalErrorCode.OFFLINE_MODE_UNSUPPORTED_ANDROID_VERSION -> "OFFLINE_MODE_UNSUPPORTED_ANDROID_VERSION"

    // User-like
    TerminalErrorCode.CANCELED -> "CANCELED"
    TerminalErrorCode.CANCELED_BY_READER -> "CANCELED_BY_READER"
    TerminalErrorCode.LOCATION_SERVICES_DISABLED -> "LOCATION_SERVICES_DISABLED"
    TerminalErrorCode.BLUETOOTH_SCAN_TIMED_OUT -> "BLUETOOTH_SCAN_TIMED_OUT"
    TerminalErrorCode.BLUETOOTH_LOW_ENERGY_UNSUPPORTED -> "BLUETOOTH_LOW_ENERGY_UNSUPPORTED"
    TerminalErrorCode.READER_SOFTWARE_UPDATE_FAILED_BATTERY_LOW -> "READER_SOFTWARE_UPDATE_FAILED_BATTERY_LOW"
    TerminalErrorCode.READER_SOFTWARE_UPDATE_FAILED_INTERRUPTED -> "READER_SOFTWARE_UPDATE_FAILED_INTERRUPTED"
    TerminalErrorCode.CARD_INSERT_NOT_READ -> "CARD_INSERT_NOT_READ"
    TerminalErrorCode.CARD_SWIPE_NOT_READ -> "CARD_SWIPE_NOT_READ"
    TerminalErrorCode.CARD_READ_TIMED_OUT -> "CARD_READ_TIMED_OUT"
    TerminalErrorCode.CARD_REMOVED -> "CARD_REMOVED"
    TerminalErrorCode.CUSTOMER_CONSENT_REQUIRED -> "CUSTOMER_CONSENT_REQUIRED"
    TerminalErrorCode.CARD_LEFT_IN_READER -> "CARD_LEFT_IN_READER"
    TerminalErrorCode.USB_DISCOVERY_TIMED_OUT -> "USB_DISCOVERY_TIMED_OUT"
    TerminalErrorCode.FEATURE_NOT_ENABLED_ON_ACCOUNT -> "FEATURE_NOT_ENABLED_ON_ACCOUNT"

    // Reader / Hardware
    TerminalErrorCode.READER_BUSY -> "READER_BUSY"
    TerminalErrorCode.READER_COMMUNICATION_ERROR -> "READER_COMMUNICATION_ERROR"
    TerminalErrorCode.READER_TAMPERED -> "READER_TAMPERED"
    TerminalErrorCode.BLUETOOTH_ERROR -> "BLUETOOTH_ERROR"
    TerminalErrorCode.BLUETOOTH_DISCONNECTED -> "BLUETOOTH_DISCONNECTED"
    TerminalErrorCode.BLUETOOTH_RECONNECT_STARTED -> "BLUETOOTH_RECONNECT_STARTED"
    TerminalErrorCode.USB_DISCONNECTED -> "USB_DISCONNECTED"
    TerminalErrorCode.USB_RECONNECT_STARTED -> "USB_RECONNECT_STARTED"
    TerminalErrorCode.READER_CONNECTED_TO_ANOTHER_DEVICE -> "READER_CONNECTED_TO_ANOTHER_DEVICE"
    TerminalErrorCode.READER_BATTERY_CRITICALLY_LOW -> "READER_BATTERY_CRITICALLY_LOW"
    TerminalErrorCode.READER_BATTERY_LOW -> "READER_BATTERY_LOW"
    TerminalErrorCode.READER_SOFTWARE_UPDATE_FAILED -> "READER_SOFTWARE_UPDATE_FAILED"
    TerminalErrorCode.READER_SOFTWARE_UPDATE_FAILED_READER_ERROR -> "READER_SOFTWARE_UPDATE_FAILED_READER_ERROR"
    TerminalErrorCode.READER_SOFTWARE_UPDATE_FAILED_SERVER_ERROR -> "READER_SOFTWARE_UPDATE_FAILED_SERVER_ERROR"
    TerminalErrorCode.TAP_TO_PAY_NFC_DISABLED -> "TAP_TO_PAY_NFC_DISABLED"
    TerminalErrorCode.UNSUPPORTED_READER_VERSION -> "UNSUPPORTED_READER_VERSION"
    TerminalErrorCode.GENERIC_READER_ERROR -> "GENERIC_READER_ERROR"

    // Unexpected
    TerminalErrorCode.UNEXPECTED_SDK_ERROR -> "UNEXPECTED_SDK_ERROR"

    // Payment
    TerminalErrorCode.DECLINED_BY_STRIPE_API -> "DECLINED_BY_STRIPE_API"
    TerminalErrorCode.DECLINED_BY_READER -> "DECLINED_BY_READER"
    TerminalErrorCode.FLEET_PURCHASE_RESTRICTION_VIOLATED -> "FLEET_PURCHASE_RESTRICTION_VIOLATED"
    TerminalErrorCode.INVALID_INSTALLMENT_PLAN -> "INVALID_INSTALLMENT_PLAN"

    // Network
    TerminalErrorCode.REQUEST_TIMED_OUT -> "REQUEST_TIMED_OUT"
    TerminalErrorCode.STRIPE_API_CONNECTION_ERROR -> "STRIPE_API_CONNECTION_ERROR"
    TerminalErrorCode.STRIPE_API_ERROR -> "STRIPE_API_ERROR"
    TerminalErrorCode.STRIPE_API_RESPONSE_DECODING_ERROR -> "STRIPE_API_RESPONSE_DECODING_ERROR"
    TerminalErrorCode.CONNECTION_TOKEN_PROVIDER_ERROR -> "CONNECTION_TOKEN_PROVIDER_ERROR"
    TerminalErrorCode.SESSION_EXPIRED -> "SESSION_EXPIRED"
    TerminalErrorCode.ANDROID_API_LEVEL_ERROR -> "ANDROID_API_LEVEL_ERROR"

    // Offline / Account / Currency constraints
    TerminalErrorCode.AMOUNT_EXCEEDS_MAX_OFFLINE_AMOUNT -> "AMOUNT_EXCEEDS_MAX_OFFLINE_AMOUNT"
    TerminalErrorCode.OFFLINE_PAYMENTS_DATABASE_TOO_LARGE -> "OFFLINE_PAYMENTS_DATABASE_TOO_LARGE"
    TerminalErrorCode.READER_CONNECTION_NOT_AVAILABLE_OFFLINE -> "READER_CONNECTION_NOT_AVAILABLE_OFFLINE"
    TerminalErrorCode.LOCATION_CONNECTION_NOT_AVAILABLE_OFFLINE -> "LOCATION_CONNECTION_NOT_AVAILABLE_OFFLINE"
    TerminalErrorCode.NO_LAST_SEEN_ACCOUNT -> "NO_LAST_SEEN_ACCOUNT"
    TerminalErrorCode.INVALID_OFFLINE_CURRENCY -> "INVALID_OFFLINE_CURRENCY"
    TerminalErrorCode.CARD_SWIPE_NOT_AVAILABLE -> "CARD_SWIPE_NOT_AVAILABLE"
    TerminalErrorCode.INTERAC_NOT_SUPPORTED_OFFLINE -> "INTERAC_NOT_SUPPORTED_OFFLINE"
    TerminalErrorCode.ONLINE_PIN_NOT_SUPPORTED_OFFLINE -> "ONLINE_PIN_NOT_SUPPORTED_OFFLINE"
    TerminalErrorCode.MOBILE_WALLET_NOT_SUPPORTED_ON_SETUP_INTENTS -> "MOBILE_WALLET_NOT_SUPPORTED_ON_SETUP_INTENTS"
    TerminalErrorCode.OFFLINE_AND_CARD_EXPIRED -> "OFFLINE_AND_CARD_EXPIRED"
    TerminalErrorCode.OFFLINE_TRANSACTION_DECLINED -> "OFFLINE_TRANSACTION_DECLINED"
    TerminalErrorCode.OFFLINE_COLLECT_AND_CONFIRM_MISMATCH -> "OFFLINE_COLLECT_AND_CONFIRM_MISMATCH"
    TerminalErrorCode.OFFLINE_TESTMODE_PAYMENT_IN_LIVEMODE -> "OFFLINE_TESTMODE_PAYMENT_IN_LIVEMODE"
    TerminalErrorCode.SIMULATED_OFFLINE_MODE_NOT_AVAILABLE_IN_LIVEMODE -> "SIMULATED_OFFLINE_MODE_NOT_AVAILABLE_IN_LIVEMODE"
    TerminalErrorCode.OFFLINE_LIVEMODE_PAYMENT_IN_TESTMODE -> "OFFLINE_LIVEMODE_PAYMENT_IN_TESTMODE"
    TerminalErrorCode.OFFLINE_PAYMENT_INTENT_NOT_FOUND -> "OFFLINE_PAYMENT_INTENT_NOT_FOUND"
    TerminalErrorCode.MISSING_EMV_DATA -> "MISSING_EMV_DATA"
    TerminalErrorCode.CONNECTION_TOKEN_PROVIDER_ERROR_WHILE_FORWARDING -> "CONNECTION_TOKEN_PROVIDER_ERROR_WHILE_FORWARDING"
    TerminalErrorCode.ACCOUNT_ID_MISMATCH_WHILE_FORWARDING -> "ACCOUNT_ID_MISMATCH_WHILE_FORWARDING"
    TerminalErrorCode.FORCE_OFFLINE_WITH_FEATURE_DISABLED -> "FORCE_OFFLINE_WITH_FEATURE_DISABLED"
    TerminalErrorCode.NOT_CONNECTED_TO_INTERNET_AND_REQUIRE_ONLINE_SET -> "NOT_CONNECTED_TO_INTERNET_AND_REQUIRE_ONLINE_SET"
    TerminalErrorCode.TEST_CARD_IN_LIVEMODE -> "TEST_CARD_IN_LIVEMODE"

    // Collect Inputs
    TerminalErrorCode.COLLECT_INPUTS_APPLICATION_ERROR -> "COLLECT_INPUTS_APPLICATION_ERROR"
    TerminalErrorCode.COLLECT_INPUTS_TIMED_OUT -> "COLLECT_INPUTS_TIMED_OUT"
    TerminalErrorCode.COLLECT_INPUTS_INVALID_PARAMETER -> "COLLECT_INPUTS_INVALID_PARAMETER"
    TerminalErrorCode.COLLECT_INPUTS_UNSUPPORTED -> "COLLECT_INPUTS_UNSUPPORTED"

    // Reader settings / security / surcharge
    TerminalErrorCode.READER_SETTINGS_ERROR -> "READER_SETTINGS_ERROR"
    TerminalErrorCode.READER_MISSING_ENCRYPTION_KEYS -> "READER_MISSING_ENCRYPTION_KEYS"
    TerminalErrorCode.INVALID_SURCHARGE_PARAMETER -> "INVALID_SURCHARGE_PARAMETER"
    TerminalErrorCode.READER_COMMUNICATION_SSL_ERROR -> "READER_COMMUNICATION_SSL_ERROR"
    TerminalErrorCode.ALLOW_REDISPLAY_INVALID -> "ALLOW_REDISPLAY_INVALID"
    TerminalErrorCode.CANCELED_DUE_TO_INTEGRATION_ERROR -> "CANCELED_DUE_TO_INTEGRATION_ERROR"

    // Printer
    TerminalErrorCode.PRINTER_BUSY -> "PRINTER_BUSY"
    TerminalErrorCode.PRINTER_PAPERJAM -> "PRINTER_PAPERJAM"
    TerminalErrorCode.PRINTER_OUT_OF_PAPER -> "PRINTER_OUT_OF_PAPER"
    TerminalErrorCode.PRINTER_COVER_OPEN -> "PRINTER_COVER_OPEN"
    TerminalErrorCode.PRINTER_ABSENT -> "PRINTER_ABSENT"
    TerminalErrorCode.PRINTER_UNAVAILABLE -> "PRINTER_UNAVAILABLE"
    TerminalErrorCode.PRINTER_ERROR -> "PRINTER_ERROR"
    TerminalErrorCode.INVALID_MOTO_CONFIGURATION -> "INVALID_MOTO_CONFIGURATION"

    // Barcode
    TerminalErrorCode.BARCODE_SCANNER_UNAVAILABLE -> "BARCODE_SCANNER_UNAVAILABLE"
    TerminalErrorCode.BARCODE_REQUESTED_SCANNER_NOT_FOUND -> "BARCODE_REQUESTED_SCANNER_NOT_FOUND"
    TerminalErrorCode.BARCODE_SCANNING_UNSUPPORTED_DEVICE -> "BARCODE_SCANNING_UNSUPPORTED_DEVICE"
}
