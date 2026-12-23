package com.stripeterminalreactnative

import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableMap
import com.stripe.stripeterminal.Terminal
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

@RunWith(JUnit4::class)
class RetrieveIntentValidationTest {
    companion object {
        @ClassRule
        @JvmField
        val typeReplacer = ReactNativeTypeReplacementRule()
    }

    private val context = mockk<ReactApplicationContext>(relaxed = true)
    private val terminal = mockk<Terminal>()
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
    fun `retrievePaymentIntent resolves missing client secret as RN invalid parameter`() {
        assertMissingClientSecret(module::retrievePaymentIntent)
        verify(exactly = 0) { terminal.retrievePaymentIntent(any(), any()) }
    }

    @Test
    fun `retrieveSetupIntent resolves missing client secret as RN invalid parameter`() {
        assertMissingClientSecret(module::retrieveSetupIntent)
        verify(exactly = 0) { terminal.retrieveSetupIntent(any(), any()) }
    }

    private fun assertMissingClientSecret(operation: (String?, Promise) -> Unit) {
        val promise = mockk<Promise>(relaxed = true)

        operation(null, promise)

        val resolved = slot<ReadableMap>()
        verify(exactly = 1) { promise.resolve(capture(resolved)) }
        val error = requireNotNull(resolved.captured.getMap("error"))
        assertEquals("rn", error.getString("error_source"))
        assertEquals("INVALID_REQUIRED_PARAMETER", error.getString("code"))
        assertEquals("You must provide a clientSecret", error.getString("message"))
    }
}
