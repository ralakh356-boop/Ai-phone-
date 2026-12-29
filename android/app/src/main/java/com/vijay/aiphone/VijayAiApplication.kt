package com.vijay.aiphone

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.vijay.aiphone.memory.MemoryRetentionWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class VijayAiApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        initializeFirebaseIfConfigured()
        MemoryRetentionWorker.schedule(this)
    }

    private fun initializeFirebaseIfConfigured() {
        try {
            val app = FirebaseApp.initializeApp(this)
            if (app != null) {
                val appCheck = FirebaseAppCheck.getInstance()
                if (BuildConfig.DEBUG) {
                    // Use reflection only for debug-only dependency so release APK compiles without debug artifact
                    try {
                        val debugFactoryClass = Class.forName(
                            "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory",
                        )
                        val factory = debugFactoryClass.getMethod("getInstance").invoke(null)
                        val method = appCheck.javaClass.getMethod(
                            "installAppCheckProviderFactory",
                            Class.forName("com.google.firebase.appcheck.AppCheckProviderFactory"),
                        )
                        method.invoke(appCheck, factory)
                    } catch (e: Exception) {
                        Log.w(TAG, "Debug App Check provider unavailable: ${e.javaClass.simpleName}")
                    }
                } else {
                    appCheck.installAppCheckProviderFactory(
                        PlayIntegrityAppCheckProviderFactory.getInstance(),
                    )
                }
            } else {
                Log.i(TAG, "Firebase not configured yet (no google-services.json). Offline fallback active.")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase init skipped safely: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "VijayAiApp"
    }
}
