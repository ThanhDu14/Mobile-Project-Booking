package com.example.booking_app.feature.chat.ui.list

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.core.session.AccountAvatarSource
import com.example.booking_app.core.session.AccountEntryNavigator
import com.example.booking_app.core.session.AuthNavigator
import com.example.booking_app.core.ui.header.MainTabHeader
import com.example.booking_app.core.ui.EmptyStateSpec
import com.example.booking_app.core.ui.UiState
import com.example.booking_app.core.ui.render
import com.example.booking_app.databinding.FragmentChatListBinding
import com.example.booking_app.feature.chat.domain.chatErrorOf
import com.example.booking_app.feature.chat.domain.model.ChatMode
import com.example.booking_app.feature.chat.domain.model.ChatSummary
import com.example.booking_app.feature.chat.ui.common.ChatUiText
import com.google.android.material.chip.Chip
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Danh sách cuộc trò chuyện: chế độ `PLAYER` ("Tin nhắn") hoặc `OWNER` ("Tin nhắn khách hàng").
 */
@AndroidEntryPoint
open class ChatListFragment : Fragment(R.layout.fragment_chat_list) {

    @Inject lateinit var authNavigator: AuthNavigator
    @Inject lateinit var avatarSource: AccountAvatarSource
    @Inject lateinit var accountEntryNavigator: AccountEntryNavigator

    private val viewModel: ChatListViewModel by viewModels()

    private var _binding: FragmentChatListBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ChatAdapter

    private val isEmbedded: Boolean
        get() = arguments?.getBoolean(ARG_EMBEDDED, false) == true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentChatListBinding.bind(view)

        // OWNER = màn gốc tab "Tin nhắn" của chủ sân: header tab chung (chuông, avatar), không có nút back.
        val isOwnerTab = viewModel.mode == ChatMode.OWNER && !isEmbedded
        binding.header.root.isVisible = isOwnerTab
        binding.toolbar.isVisible = !isEmbedded && !isOwnerTab
        binding.toolbarDivider.isVisible = !isEmbedded && !isOwnerTab
        if (isOwnerTab) {
            binding.header.tabTitle.setText(R.string.chat_title_owner)
            MainTabHeader.bind(this, binding.header, avatarSource, accountEntryNavigator)
        } else {
            binding.toolbar.setTitle(R.string.chat_title_list)
            binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        }

        adapter = ChatAdapter(
            mode = viewModel.mode,
            currentUidProvider = { viewModel.currentUid },
            onChatClick = { viewModel.onChatClicked(it.id) },
        )
        val lm = LinearLayoutManager(requireContext())
        binding.chatList.layoutManager = lm
        binding.chatList.adapter = adapter
        binding.chatList.addItemDecoration(DividerItemDecoration(requireContext(), lm.orientation))

        val isOwner = viewModel.mode == ChatMode.OWNER
        binding.ownerFiltersScroll.isVisible = isOwner
        binding.listFooter.setText(if (isOwner) R.string.chat_list_owner_footer else R.string.chat_list_player_footer)
        binding.emptyTitle.setText(if (isOwner) R.string.chat_empty_owner_title else R.string.chat_empty_player_title)
        binding.emptySubtitle.setText(if (isOwner) R.string.chat_empty_owner_subtitle else R.string.chat_empty_player_subtitle)
        binding.emptyJoinGroupButton.isVisible = !isOwner
        binding.emptyFindVenueButton.isVisible = !isOwner
        binding.emptyJoinGroupButton.setOnClickListener { viewModel.onJoinGroupClicked() }
        binding.emptyFindVenueButton.setOnClickListener { viewModel.onFindVenueClicked() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch { viewModel.ownerFilters.collect(::renderOwnerFilters) }
                launch { viewModel.events.collect(::handle) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setActive(true)
    }

    override fun onStop() {
        viewModel.setActive(false)
        super.onStop()
    }

    override fun onDestroyView() {
        binding.chatList.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun render(state: UiState<List<ChatSummary>>) {
        val isEmpty = state is UiState.Empty
        binding.emptyContainer.isVisible = isEmpty
        binding.stateViews.root.isVisible = !isEmpty
        binding.listFooter.isVisible = (isEmbedded || viewModel.mode == ChatMode.OWNER) && state is UiState.Content

        if (isEmpty) {
            val filtered = viewModel.mode == ChatMode.OWNER && viewModel.ownerFilters.value.isFiltered
            binding.emptyTitle.setText(when {
                filtered -> R.string.chat_owner_filtered_empty_title
                viewModel.mode == ChatMode.OWNER -> R.string.chat_empty_owner_title
                else -> R.string.chat_empty_player_title
            })
            binding.emptySubtitle.setText(when {
                filtered -> R.string.chat_owner_filtered_empty_subtitle
                viewModel.mode == ChatMode.OWNER -> R.string.chat_empty_owner_subtitle
                else -> R.string.chat_empty_player_subtitle
            })
            binding.chatList.isVisible = false
            adapter.submitList(emptyList())
            return
        }

        val coreState: UiState<Unit> = when (state) {
            UiState.Loading -> UiState.Loading
            is UiState.Content -> UiState.Content(Unit)
            UiState.Empty -> UiState.Empty
            is UiState.Error -> UiState.Error(
                message = ChatUiText.error(requireContext(), chatErrorOf(state.message)),
                retry = state.retry,
            )
        }
        binding.stateViews.render(
            coreState,
            binding.chatList,
            EmptyStateSpec(message = R.string.chat_empty_player_title, icon = R.drawable.ic_chat_24),
        )
        adapter.submitList((state as? UiState.Content)?.data.orEmpty())
    }

    private fun renderOwnerFilters(filters: OwnerInboxFilters) {
        if (viewModel.mode != ChatMode.OWNER) return
        binding.ownerFilters.removeAllViews()
        fun add(label: String, selected: Boolean, select: () -> Unit) {
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = label
                isCheckable = true
                isChecked = selected
                setEnsureMinTouchTargetSize(true)
                setOnClickListener { select() }
            }
            binding.ownerFilters.addView(chip)
        }
        add(getString(R.string.chat_owner_filter_all), !filters.isFiltered) { viewModel.selectOwnerFilter() }
        add(getString(R.string.chat_owner_filter_unread, filters.unreadCount), filters.unreadOnly) {
            viewModel.selectOwnerFilter(unreadOnly = true)
        }
        filters.venues.forEach { venue ->
            add(venue.name.ifBlank { venue.id }, filters.venueId == venue.id) {
                viewModel.selectOwnerFilter(venueId = venue.id)
            }
        }
        if (viewModel.state.value is UiState.Empty) render(viewModel.state.value)
    }

    protected open fun openChat(chatId: String) {
        val nav = findNavController()
        when (nav.currentDestination?.id) {
            R.id.chatListFragment -> nav.navigate(ChatListFragmentDirections.actionChatListToChat(chatId = chatId))
            R.id.communityHomeFragment -> nav.navigate(Uri.parse("smashnow://chat/${Uri.encode(chatId)}"))
        }
    }

    private fun handle(event: ChatListEvent) {
        when (event) {
            is ChatListEvent.OpenChat -> openChat(event.chatId)
            is ChatListEvent.RequireLogin -> {
                val returnTo = if (isEmbedded) "smashnow://community" else event.returnTo
                authNavigator.openLogin(findNavController(), returnTo = Uri.parse(returnTo))
            }
            ChatListEvent.OpenJoinGroup -> {
                if (isEmbedded) {
                    setFragmentResult(RESULT_KEY_OPEN_DISCOVER, bundleOf())
                } else {
                    findNavController().navigate(Uri.parse("smashnow://community"))
                }
            }
            ChatListEvent.OpenFindVenue -> {
                val nav = findNavController()
                if (!nav.popBackStack(R.id.courtSearchFragment, false)) {
                    nav.navigate(Uri.parse("smashnow://search"))
                }
            }
        }
    }

    companion object {
        const val ARG_EMBEDDED = "embedded"
        const val RESULT_KEY_OPEN_DISCOVER = "chat_list_open_discover"

        /** Bản nhúng trong mục "Tin nhắn" của màn Cộng đồng (chế độ PLAYER, không hiện toolbar riêng). */
        fun newEmbeddedPlayer(): ChatListFragment = ChatListFragment().apply {
            arguments = bundleOf(
                ChatListViewModel.ARG_MODE to ChatMode.PLAYER.name,
                ARG_EMBEDDED to true,
            )
        }
    }
}

/** Subclass riêng cho destination `@+id/ownerChatListFragment` để tránh xung đột sinh mã Safe Args. */
@AndroidEntryPoint
class OwnerChatListFragment : ChatListFragment() {
    override fun openChat(chatId: String) {
        val nav = findNavController()
        if (nav.currentDestination?.id == R.id.ownerChatListFragment) {
            nav.navigate(OwnerChatListFragmentDirections.actionOwnerChatListToChat(chatId = chatId))
        }
    }
}
