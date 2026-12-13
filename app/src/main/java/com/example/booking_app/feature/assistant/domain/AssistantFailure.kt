package com.example.booking_app.feature.assistant.domain

/** No provider body, request text or credentials are kept in an exception. */
class AssistantFailure(val code: String, val reason: String? = null,
    val supportId: String? = null, val retryAfterSeconds: Int? = null,
    val source: String? = null) : Exception(code)
