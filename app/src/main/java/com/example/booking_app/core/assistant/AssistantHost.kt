package com.example.booking_app.core.assistant

import androidx.fragment.app.FragmentManager

interface AssistantHost { fun show(manager: FragmentManager); fun close(manager: FragmentManager) }
