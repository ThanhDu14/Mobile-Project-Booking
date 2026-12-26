package com.example.booking_app.feature.assistant.di

import com.example.booking_app.core.assistant.*
import com.example.booking_app.feature.assistant.data.*
import com.example.booking_app.feature.assistant.domain.*
import com.example.booking_app.feature.assistant.ui.DefaultAssistantHost
import com.example.booking_app.core.session.LocalSessionEndHook
import dagger.multibindings.IntoSet
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Feature-owned bindings keep core independent of feature implementation packages. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AssistantModule {
    @Binds @IntoSet abstract fun sessionEnd(impl: AssistantSessionCoordinator): LocalSessionEndHook
    @Binds abstract fun api(impl: SupabaseAssistantApi): AssistantApi
    @Binds abstract fun transport(impl: SupabaseAssistantTransport): AssistantTransport
    @Binds abstract fun history(impl: EncryptedAssistantHistoryRepository): AssistantHistory
    @Binds abstract fun disk(impl: AtomicAssistantHistoryDisk): AssistantHistoryDisk
    @Binds abstract fun guides(impl: AssetAssistantGuideRepository): AssistantGuideProvider
    @Binds abstract fun reader(impl: DomainAssistantReader): AssistantReader
    @Binds abstract fun host(impl: DefaultAssistantHost): AssistantHost
    @Binds abstract fun navigator(impl: DefaultAssistantNavigator): AssistantNavigator
}
