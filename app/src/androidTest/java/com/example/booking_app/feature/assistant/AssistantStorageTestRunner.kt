package com.example.booking_app.feature.assistant

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/** Storage-only tests never start production session, network or notification observers. */
class AssistantStorageTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, Application::class.java.name, context)
}
