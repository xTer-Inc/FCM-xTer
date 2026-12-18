package com.xter.fcmxter

import android.app.Application
import com.xter.fcmxter.cloud.FirebaseCloudRepository
import com.xter.fcmxter.notification.LocalAlertNotifier

class FcmXterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseCloudRepository.ensureFirebaseInitialized(this)
        LocalAlertNotifier.ensureChannel(this)
    }
}
