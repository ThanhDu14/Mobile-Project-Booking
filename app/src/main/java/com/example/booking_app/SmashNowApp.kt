package com.example.booking_app

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.booking_app.core.di.ApplicationScope
import com.example.booking_app.feature.account.data.EmailSyncObserver
import com.example.booking_app.feature.notification.data.NotificationChannels
import com.example.booking_app.feature.notification.data.NotificationPushHandler
import com.example.booking_app.feature.notification.data.NotificationTokenCoordinator
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject

@HiltAndroidApp
class SmashNowApp : Application() {

    @Inject
    lateinit var emailSyncObserver: EmailSyncObserver

    @Inject lateinit var notificationChannels: NotificationChannels
    @Inject lateinit var notificationTokens: NotificationTokenCoordinator
    @Inject lateinit var notificationPushes: NotificationPushHandler

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        // App chỉ có giao diện tiếng Việt: ép locale vi để DateUtils, MaterialDatePicker... không ra tiếng Anh theo ngôn ngữ máy.
        // API 33+: AppCompatDelegate cần Activity đang chạy nên gọi thẳng LocaleManager (hệ thống tự lưu).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = getSystemService(LocaleManager::class.java)
            if (localeManager.applicationLocales.toLanguageTags() != APP_LOCALE) {
                localeManager.applicationLocales = LocaleList.forLanguageTags(APP_LOCALE)
            }
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(APP_LOCALE))
        }
        notificationChannels.ensureCreated()
        notificationTokens.start()
        notificationPushes.start(applicationScope)
        // Spec 011 US7: tầng app được phụ thuộc feature/, core/ thì không.
        emailSyncObserver.start(applicationScope)
    }

    private companion object {
        const val APP_LOCALE = "vi-VN"
    }
}
