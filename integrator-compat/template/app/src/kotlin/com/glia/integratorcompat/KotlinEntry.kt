package com.glia.integratorcompat

import android.app.Activity
import com.glia.widgets.GliaWidgets
import com.glia.widgets.GliaWidgetsConfig
import com.glia.widgets.Region

// The app is only built, never run, so the configuration values are placeholders
object KotlinEntry {
    fun startChat(activity: Activity) {
        val config = GliaWidgetsConfig.Builder()
            .setSiteId("site-id")
            .setRegion(Region.US)
            .setContext(activity.applicationContext)
            .build()

        GliaWidgets.init(
            config,
            { GliaWidgets.getEngagementLauncher("queue-id").startChat(activity) },
            { }
        )
    }
}
