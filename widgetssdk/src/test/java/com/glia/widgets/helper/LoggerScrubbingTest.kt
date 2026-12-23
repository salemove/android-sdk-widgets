package com.glia.widgets.helper

import android.util.Log
import com.glia.androidsdk.LogLevel
import com.glia.androidsdk.LoggingAdapter
import com.glia.widgets.helper.Logger.TAG_PREFIX
import io.mockk.MockKMatcherScope
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class LoggerScrubbingTest {

    private val adapter: LoggingAdapter = mockk(relaxed = true)

    @Before
    fun setUp() {
        Logger.addAdapter(adapter)
        Logger.setIsDebug(false)
        ShadowLog.clear()
    }

    @After
    fun tearDown() {
        Logger.removeAdapter(adapter)
        Logger.removeGlobalMetadata(GLOBAL_KEY)
    }

    @Test
    fun `log scrubs the message and metadata before an adapter sees them`() {
        Logger.d(LOG_TAG, "Authorization: Bearer leaked", mapOf("key" to "gls_leaked"))
        Logger.i(LOG_TAG, "x-api-key: leaked")
        Logger.w(LOG_TAG, "token eyJa.eyJb.leaked")

        verify { adapter.log(LogLevel.DEBUG, PREFIXED_TAG, "[HEADER]", containing("key" to "[API SECRET]")) }
        verify { adapter.log(LogLevel.INFO, PREFIXED_TAG, "[HEADER]", any()) }
        verify { adapter.log(LogLevel.WARN, PREFIXED_TAG, "token [JWT]", any()) }
    }

    @Test
    fun `log scrubs global metadata before an adapter sees it`() {
        Logger.addGlobalMetadata(mapOf(GLOBAL_KEY to "Bearer leaked"))

        Logger.i(LOG_TAG, "message")

        verify { adapter.log(LogLevel.INFO, PREFIXED_TAG, "message", containing(GLOBAL_KEY to "[BEARER]")) }
    }

    @Test
    fun `error scrubs the message, throwable and metadata before an adapter sees them`() {
        val cause = IllegalStateException("glu_leaked")
        val throwable = slot<Throwable>()

        Logger.e(LOG_TAG, "Bearer leaked", RuntimeException("x-auth-token: leaked", cause), mapOf("key" to "Bearer leaked"))

        verify { adapter.error(PREFIXED_TAG, "[BEARER]", capture(throwable), containing("key" to "[BEARER]")) }
        assertEquals("[HEADER]", throwable.captured.message)
        assertEquals("[API SECRET]", throwable.captured.cause?.message)
        assertFalse(throwable.captured.stackTraceToString().contains("leaked"))
    }

    @Test
    fun `deprecated use is scrubbed before an adapter sees it`() {
        Logger.logDeprecatedMethodUse(LOG_TAG, "authenticate(Bearer leaked)")

        verify { adapter.log(LogLevel.INFO, PREFIXED_TAG, "Deprecated method usage: authenticate([BEARER])", any()) }
    }

    @Test
    fun `debug build scrubs what it prints to logcat`() {
        Logger.setIsDebug(true)

        Logger.d(LOG_TAG, "Bearer leaked")
        Logger.e(LOG_TAG, "gls_leaked", RuntimeException("x-api-key: leaked"))

        val logs = ShadowLog.getLogsForTag(PREFIXED_TAG)
        assertEquals(listOf(Log.DEBUG to "[BEARER]", Log.ERROR to "[API SECRET]"), logs.map { it.type to it.msg })
        assertEquals("[HEADER]", logs.last().throwable?.message)
        verify(exactly = 0) { adapter.log(any(), any(), any(), any()) }
    }

    // Other tests leave global metadata such as site_id behind, so match only the entry under test.
    private fun MockKMatcherScope.containing(entry: Pair<String, String>): Map<String, String> =
        match { it[entry.first] == entry.second }

    private companion object {
        const val LOG_TAG: String = "tag"
        const val PREFIXED_TAG: String = TAG_PREFIX + LOG_TAG
        const val GLOBAL_KEY: String = "scrubbing_test_global"
    }
}
