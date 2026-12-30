package com.example.booking_app.feature.booking

import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint

/** Empty debug host. Instrumentation supplies a graph without starting app observers. */
@AndroidEntryPoint
class BookingTestActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("assistantGraph", false)) {
            setContentView(android.widget.FrameLayout(this).apply { id = com.example.booking_app.R.id.nav_host_fragment })
        }
    }
}
