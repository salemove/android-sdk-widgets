package com.glia.exampleapp.data

import androidx.core.net.toUri
import com.glia.widgets.Region
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeepLinkTest {

    private val saved: GliaConfiguration = GliaConfiguration(
        siteId = "saved site",
        queueId = "saved queue",
        visitorContextAssetId = "saved asset",
        suppressPushPermission = true
    )

    private fun apply(link: String): GliaConfiguration? = DeepLink.apply(link.toUri(), saved)

    @Test
    fun `apply reads the link of the acceptance tests`() {
        val result = apply(
            "glia://widgets/secret?site_id=site&queue_id=queue&visitor_context_asset_id=&base_domain=at.example.com&suppress_pn_permission_dialog=false"
        )

        assertEquals("site", result?.siteId)
        assertEquals("queue", result?.queueId)
        assertEquals("", result?.visitorContextAssetId)
        assertEquals(Region.Custom("at.example.com"), result?.region)
        assertEquals(false, result?.suppressPushPermission)
    }

    @Test
    fun `apply keeps the saved values that the link does not have`() {
        val result = apply("glia://widgets/secret")

        assertEquals(saved.copy(environment = Environment.CUSTOM, customEnvironmentUrl = "at.samo.io"), result)
    }

    @Test
    fun `apply takes the region from base_domain, then environment, then acceptance`() {
        assertEquals(Region.Custom("domain"), apply("glia://widgets/secret?base_domain=domain&environment=eu")?.region)
        assertEquals(Region.EU, apply("glia://widgets/secret?environment=eu")?.region)
        assertEquals(Region.Custom("at.samo.io"), apply("glia://widgets/secret?base_domain=")?.region)
    }

    @Test
    fun `apply turns the default queue off only when the link has a queue`() {
        val current = saved.copy(useDefaultQueue = true)

        assertEquals("queue", DeepLink.apply("glia://widgets/secret?queue_id=queue".toUri(), current)?.selectedQueueId)
        assertEquals(true, DeepLink.apply("glia://widgets/secret?queue_id=".toUri(), current)?.useDefaultQueue)
    }

    @Test
    fun `isSettings is true only for the settings link`() {
        assertTrue(DeepLink.isSettings("glia://widgets/settings".toUri()))
        assertFalse(DeepLink.isSettings("glia://widgets/secret".toUri()))
        assertFalse(DeepLink.isSettings("glia:settings".toUri()))
    }

    @Test
    fun `apply returns null for other links`() {
        assertNull(apply("glia://widgets/token?site_id=site"))
        assertNull(apply("glia:widgets"))
    }
}
