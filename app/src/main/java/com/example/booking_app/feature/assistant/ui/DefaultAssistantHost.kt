package com.example.booking_app.feature.assistant.ui

import androidx.fragment.app.FragmentManager
import com.example.booking_app.core.assistant.AssistantHost
import javax.inject.Inject

class DefaultAssistantHost @Inject constructor() : AssistantHost {
    override fun show(manager: FragmentManager) {
        if (!manager.isStateSaved && manager.findFragmentByTag(AssistantFragment.TAG) == null)
            AssistantFragment().showNow(manager, AssistantFragment.TAG)
    }
    override fun close(manager: FragmentManager) {
        (manager.findFragmentByTag(AssistantFragment.TAG) as? AssistantFragment)?.dismissAllowingStateLoss()
    }
}
