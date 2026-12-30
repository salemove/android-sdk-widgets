package com.glia.exampleapp

import android.content.Context
import android.os.StrictMode
import android.util.Log
import android.webkit.WebView
import com.glia.exampleapp.data.AppState
import com.glia.widgets.GliaWidgets
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class Application : android.app.Application() {

    val appState: AppState by lazy { AppState(this) }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)

        if (com.glia.widgets.BuildConfig.DEBUG) {
            setupStrictMode()
        }
    }

    override fun onCreate() {
        super.onCreate()
        // The acceptance tests switch Appium into the WebView context. That needs this, because release builds are not debuggable.
        WebView.setWebContentsDebuggingEnabled(true)
        initFirebase()

        GliaWidgets.setCustomCardAdapter(ExampleCustomCardAdapter())
    }

    private fun initFirebase() {
        val projectId = getString(R.string.firebase_proj_id)
        val appId = getString(R.string.firebase_app_id)
        val apiKey = getString(R.string.firebase_api_key)
        if (projectId.isEmpty() || appId.isEmpty() || apiKey.isEmpty()) {
            Log.e("PushNotification", "Failed to find Firebase credentials. Aborting Firebase setup")
            Log.e("PushNotification", "Push notifications will not be available")
            return
        }

        val options = FirebaseOptions.Builder()
            .setProjectId(projectId)
            .setApplicationId(appId)
            .setApiKey(apiKey)
            .build()
        FirebaseApp.initializeApp(this, options)
    }

    // There is no ThreadPolicy, because the libraries the app uses violate it all the time.
    private fun setupStrictMode() {
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectActivityLeaks()
                .detectLeakedRegistrationObjects()
                .penaltyLog()
                .penaltyDeath()
                .build()
        )

        Log.i("StrictMode", "Strict Mode enabled for debug build.")
    }
}
