package com.glia.exampleapp.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import com.glia.exampleapp.R
import com.glia.widgets.Region
import com.glia.widgets.authentication.Authentication
import io.mockk.every
import io.mockk.spyk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ConfigurationRepositoryTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val repository: ConfigurationRepository = ConfigurationRepository(context)
    private val preferences: SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    @Test
    fun `load returns the build values when nothing is saved`() {
        val configuration = repository.load()

        assertEquals(context.getString(R.string.site_id), configuration.siteId)
        assertEquals(context.getString(R.string.glia_queue_id), configuration.queueId)
        assertEquals(context.getString(R.string.glia_jwt), configuration.authToken)
        assertTrue(configuration.isAutoConfigureEnabled)
        assertFalse(configuration.useDefaultQueue)
    }

    @Test
    fun `load returns every saved value`() {
        val configuration = GliaConfiguration(
            environment = Environment.CUSTOM,
            customEnvironmentUrl = "https://custom.example.com",
            siteId = "site",
            companyName = "company",
            manualLocaleOverride = "et",
            suppressPushPermission = true,
            isBubbleInsideAppEnabled = false,
            isBubbleOutsideAppEnabled = false,
            themeColors = ThemeColors().with(ThemeColor.BACKGROUND, 0x8000748B.toInt()),
            useRemoteConfiguration = true,
            remoteConfiguration = RemoteConfiguration.SAMPLE,
            useDefaultQueue = true,
            queueId = "queue",
            visitorContextAssetId = "asset",
            isAutoConfigureEnabled = false,
            authenticationBehavior = Authentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT,
            stopPushOnDeauthenticate = true,
            authToken = "token"
        )

        repository.save(configuration)

        assertEquals(configuration, repository.load())
    }

    @Test
    fun `save does not store the build values so a rebuild can change them`() {
        repository.save(repository.load())

        listOf("site_id", "queue_id", "environment", "auth_token").forEach { assertFalse(it, preferences.contains(it)) }
    }

    @Test
    fun `load returns the build token when the saved one is cleared`() {
        // Local and CI builds have different tokens, and CI has none.
        val repository = ConfigurationRepository(spyk(context) { every { getString(R.string.glia_jwt) } returns "built" })
        repository.save(repository.load().copy(authToken = "token"))
        assertEquals("token", repository.load().authToken)

        repository.save(repository.load().copy(authToken = ""))

        assertEquals("built", repository.load().authToken)
    }

    @Test
    fun `a color name saved by the previous test app is the default color`() {
        preferences.edit().putString(ThemeColor.PRIMARY.prefKey, "red").commit()

        assertEquals(ThemeColors(), repository.load().themeColors)
    }

    @Test
    fun `a color returned to the default is no longer saved`() {
        repository.save(repository.load().copy(themeColors = ThemeColors().with(ThemeColor.PRIMARY, Color.RED)))

        repository.save(repository.load().copy(themeColors = ThemeColors()))

        assertFalse(preferences.contains(ThemeColor.PRIMARY.prefKey))
    }

    @Test
    fun `toWidgetsConfig passes every setting to the SDK`() {
        val config = GliaConfiguration(
            environment = Environment.EU,
            siteId = "site",
            companyName = "company",
            manualLocaleOverride = "et",
            suppressPushPermission = true,
            isBubbleInsideAppEnabled = true,
            isBubbleOutsideAppEnabled = false,
            themeColors = ThemeColors().with(ThemeColor.PRIMARY, Color.RED)
        ).toWidgetsConfig(context)

        assertEquals("site", config.siteId)
        assertEquals(Region.EU, config.region)
        assertEquals("company", config.companyName)
        assertEquals("et", config.manualLocaleOverride)
        assertEquals(true, config.suppressPushNotificationsPermissionRequestDuringAuthentication)
        assertEquals(true, config.enableBubbleInsideApp)
        assertEquals(false, config.enableBubbleOutsideApp)
        assertEquals(ThemeColors().with(ThemeColor.PRIMARY, Color.RED).toJson(), config.uiJsonRemoteConfig)
    }

    @Test
    fun `region of each environment is the one the SDK expects`() {
        val expected = mapOf("beta" to Region.Custom("beta"), "US" to Region.US, "eu" to Region.EU, "a.example.com" to Region.Custom("a.example.com"))

        expected.forEach { (saved, region) ->
            preferences.edit().putString("environment", saved).commit()
            assertEquals(saved, region, repository.load().region)
        }
    }

    @Test
    fun `selectedQueueId is null for the default queue and for a blank ID`() {
        assertEquals("queue", GliaConfiguration(queueId = "queue").selectedQueueId)
        assertNull(GliaConfiguration(queueId = "queue", useDefaultQueue = true).selectedQueueId)
        assertNull(GliaConfiguration(queueId = " ").selectedQueueId)
    }

    @Test
    fun `needsRestartAfter is true only for the values that go to init`() {
        val applied = GliaConfiguration(siteId = "site")

        assertFalse(applied.copy(queueId = "queue", useDefaultQueue = true, authToken = "token").needsRestartAfter(applied))
        assertFalse(applied.copy(authenticationBehavior = Authentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT).needsRestartAfter(applied))
        assertTrue(applied.copy(siteId = "other").needsRestartAfter(applied))
        assertTrue(applied.copy(isBubbleInsideAppEnabled = false).needsRestartAfter(applied))
        assertTrue(applied.copy(themeColors = ThemeColors().with(ThemeColor.PRIMARY, Color.RED)).needsRestartAfter(applied))
    }
}
