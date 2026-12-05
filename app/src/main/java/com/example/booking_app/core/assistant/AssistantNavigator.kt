package com.example.booking_app.core.assistant

import androidx.navigation.NavController

interface AssistantNavigator { fun open(controller: NavController, action: AssistantAction) }
