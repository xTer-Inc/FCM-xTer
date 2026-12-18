package com.xter.fcmxter

import android.app.Application
import com.xter.fcmxter.cloud.FirebaseCloudRepository

class FcmXterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseCloudRepository.ensureFirebaseInitialized(this)
    }
}
