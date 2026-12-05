package com.example.booking_app.feature.assistant.domain

/** No provider body, request text or credentials are kept in an exception. */
class AssistantFailure(val code: String) : Exception(code)
