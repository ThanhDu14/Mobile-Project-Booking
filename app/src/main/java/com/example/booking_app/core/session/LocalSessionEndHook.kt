package com.example.booking_app.core.session

/** Local cleanup only. Unlike token-dependent hooks this also runs on account deletion. */
fun interface LocalSessionEndHook {
    suspend fun end(uid: String, reason: SignOutReason?)
}
