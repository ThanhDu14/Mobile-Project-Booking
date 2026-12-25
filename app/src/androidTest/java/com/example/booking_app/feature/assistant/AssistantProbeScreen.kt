package com.example.booking_app.feature.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.core.view.doOnPreDraw
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import com.example.booking_app.feature.assistant.ui.bindAssistantComposer
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.schedule.BookingSearchWindow
import com.example.booking_app.feature.booking.domain.model.Court
import com.example.booking_app.feature.booking.domain.model.SlotStatus
import com.example.booking_app.feature.booking.domain.model.TimeSlot
import com.example.booking_app.feature.booking.ui.BookingSlotUiState
import com.example.booking_app.feature.booking.ui.SlotMatrixRow
import com.example.booking_app.feature.booking.ui.assistantProposal
import com.example.booking_app.feature.booking.ui.adapter.SlotMatrixRowAdapter
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentAssistantBinding
import com.example.booking_app.feature.assistant.domain.AssistantMessage
import com.example.booking_app.feature.assistant.ui.AssistantMessageAdapter
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import com.example.booking_app.feature.assistant.ui.renderAssistantStatus
import com.example.booking_app.feature.assistant.domain.AssistantPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Instrumentation-only host. No production session, Hilt graph or navigation. */
internal class AssistantProbeScreen : AutoCloseable {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val activity = instrumentation.startActivitySync(
        Intent().setClassName(isolatedFixtureContext(), Activity::class.java.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    private val adapter = AssistantMessageAdapter { error("No navigation during a probe") }
    private lateinit var binding: FragmentAssistantBinding

    init {
        instrumentation.runOnMainSync {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            binding = FragmentAssistantBinding.inflate(activity.layoutInflater)
            binding.empty.visibility = View.GONE
            binding.messages.layoutManager = LinearLayoutManager(activity).apply { stackFromEnd = true }
            binding.messages.itemAnimator = null
            binding.messages.adapter = adapter
            activity.setContentView(binding.root)
        }
        instrumentation.waitForIdleSync()
    }

    /** The isolated Activity ends at the navigation effect. Never open a real booking. */
    suspend fun verifyKeyboardAndCard(vm: AssistantViewModel, question: String) = withContext(Dispatchers.Main) {
        val count = vm.uiState.value.messages.size
        val ime = WindowInsetsCompat.Type.ime()
        val window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        binding.bindAssistantComposer(vm::send)
        val cards = AssistantMessageAdapter(vm::open)
        binding.messages.adapter = cards
        ViewCompat.requestApplyInsets(binding.root)
        while (!activity.hasWindowFocus()) delay(32)
        check(binding.input.requestFocus())
        val controller = WindowCompat.getInsetsController(window, binding.input)
        controller.show(ime)
        fun keyboardTop(): Int? {
            val insets = ViewCompat.getRootWindowInsets(binding.root) ?: return null
            if (!insets.isVisible(ime) || insets.getInsets(ime).bottom <= 0) return null
            return window.decorView.height - insets.getInsets(ime).bottom
        }
        // TextInputEditText may expose the larger TextInputLayout as its global
        // rectangle. Check containment, not equality, in the root window frame.
        suspend fun awaitVisible(vararg views: View) {
            val deadline = SystemClock.elapsedRealtime() + 3_000
            var last = ""
            var stableFrames = 0
            while (SystemClock.elapsedRealtime() < deadline) {
                delay(32)
                val top = keyboardTop() ?: continue
                val facts = mutableListOf<String>()
                var fits = true
                for (view in views) {
                    val xy = IntArray(2)
                    view.getLocationInWindow(xy)
                    val actual = Rect(xy[0], xy[1], xy[0] + view.width, xy[1] + view.height)
                    val visible = Rect()
                    val shown = view.isShown && view.getGlobalVisibleRect(visible)
                    facts.add("${view.resources.getResourceEntryName(view.id)}=$actual visible=$visible")
                    if (!shown || actual.isEmpty || !visible.contains(actual) || actual.bottom > top) fits = false
                }
                val measurement = "imeTop=$top " + facts.joinToString()
                stableFrames = if (fits && last == measurement) stableFrames + 1 else 0
                last = measurement
                if (stableFrames >= 3) {
                    android.util.Log.i("DuBaiQA", "T051 $measurement")
                    return
                }
            }
            error("Not fully visible above IME. $last")
        }
        try {
            while (keyboardTop() == null) delay(32)
            binding.input.setText(question)
            awaitVisible(binding.input, binding.send)
            check(binding.input.nextFocusForwardId == binding.send.id)
            val submittedAt = SystemClock.elapsedRealtime()
            binding.input.onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_SEND)
            val reply = vm.uiState.first { it.messages.size >= count + 2 }
            check(reply.messages.size == count + 2 && binding.input.text.isNullOrEmpty())
            val submitted = CompletableDeferred<Unit>()
            cards.submitList(reply.messages) { submitted.complete(Unit) }
            submitted.await()
            binding.messages.scrollToPosition(count + 1)
            var holder: AssistantMessageAdapter.Holder?
            do {
                delay(32)
                holder = binding.messages.findViewHolderForAdapterPosition(count + 1) as? AssistantMessageAdapter.Holder
            } while (holder == null)
            val button = requireNotNull(holder).binding.cards.getChildAt(0).findViewById<View>(R.id.action)
            awaitVisible(button)
            val node = button.createAccessibilityNodeInfo()
            check(node.isClickable && node.contentDescription.toString().contains("Cơ sở A"))
            cardClickedAt = SystemClock.elapsedRealtime()
            android.util.Log.i("DuBaiQA", "imeToStableCardMs=${cardClickedAt - submittedAt}")
            check(button.performClick())
            val effect = vm.effects.first()
            check(vm.accepts(effect))
            effect.action
        } finally {
            controller.hide(ime)
        }
    }

    private var cardClickedAt = 0L

    /** Actual grid adapter and proposal validation on four public half-hour fixtures.
     * Does not start a production fragment, fetch bookings, select slots or create holds. */
    suspend fun showFixtureGrid(action: AssistantAction, session: Int) = withContext(Dispatchers.Main) {
        val window = requireNotNull(BookingSearchWindow.parse(action.date, action.startTime, action.endTime))
        val times = listOf("1800", "1830", "1900", "1930", "2000")
        val rows = times.zipWithNext().map { (start, end) ->
            val slot = TimeSlot("fixture-$start", "c1", window.dateKey(), start, end, 40000L, SlotStatus.AVAILABLE)
            SlotMatrixRow(start.take(2) + ":" + start.takeLast(2), start, listOf(slot))
        }
        val state = BookingSlotUiState(courts = listOf(Court("c1", "Sân 1", "", true, 1)),
            selectedDate = window.date, matrixRows = rows)
        val proposal = requireNotNull(state.assistantProposal(window, action.courtId, action.quotedHourly))
        check(!proposal.priceChanged && proposal.slots.size == 4 && proposal.total == 160000L)
        val matrix = SlotMatrixRowAdapter { error("Read-only fixture") }
        matrix.setCourtNames(state.courts.associate { it.id to it.name })
        val list = RecyclerView(activity).apply {
            layoutManager = LinearLayoutManager(activity)
            adapter = matrix
            itemAnimator = null
        }
        activity.setContentView(list)
        val frame = CompletableDeferred<Long>()
        matrix.submitList(rows)
        list.doOnPreDraw {
            check(it.isHardwareAccelerated)
            it.viewTreeObserver.registerFrameCommitCallback { frame.complete(SystemClock.elapsedRealtime()) }
        }
        val elapsed = frame.await() - cardClickedAt
        val minimum = 48 * list.resources.displayMetrics.density
        for ((index, row) in rows.withIndex()) {
            val item = requireNotNull(list.findViewHolderForAdapterPosition(index)).itemView
            val cell = item.findViewById<View>(R.id.cardSlotCell)
            val rect = Rect()
            check(cell.isClickable && cell.getGlobalVisibleRect(rect))
            check(rect.width() >= minimum && rect.height() >= minimum)
            val label = cell.createAccessibilityNodeInfo().contentDescription.toString()
            check(label.contains(proposal.courtName) && label.contains(row.timeRaw.chunked(2).joinToString(":")))
            check(label.contains(activity.getString(R.string.booking_legend_available)))
        }
        android.util.Log.i("DuBaiQA", "fixture=$session gridMs=$elapsed slots=4 selected=0 holds=0")
        check(elapsed in 1L..2999L)
    }

    suspend fun waitForQuotaWindow() {
        withContext(Dispatchers.Main) {
            binding.send.isEnabled = false
            binding.input.setText("Đang nghỉ 61 giây, vui lòng giữ màn hình thử")
        }
        delay(61_000)
        withContext(Dispatchers.Main) {
            binding.input.text?.clear()
            binding.send.isEnabled = true
        }
    }

    suspend fun send(vm: AssistantViewModel, question: String): Pair<AssistantMessage, Long> =
        withContext(Dispatchers.Main) {
            val count = vm.uiState.value.messages.size
            binding.input.setText(question)
            var start = 0L
            binding.send.setOnClickListener {
                start = SystemClock.elapsedRealtime()
                check(vm.send(binding.input.text.toString()))
                binding.input.text?.clear()
            }
            check(binding.send.isShown && binding.send.performClick())
            withTimeout(10500) {
                val state = vm.uiState.first { it.messages.size >= count + 2 || it.phase == AssistantPhase.FAILED }
                binding.renderAssistantStatus(state)
                if (state.phase == AssistantPhase.FAILED) {
                    val committed = CompletableDeferred<Long>()
                    binding.error.doOnPreDraw {
                        it.viewTreeObserver.registerFrameCommitCallback {
                            committed.complete(SystemClock.elapsedRealtime())
                        }
                    }
                    binding.error.invalidate()
                    val elapsed = committed.await() - start
                    check(binding.error.getGlobalVisibleRect(Rect()) && binding.error.text.isNotBlank())
                    android.util.Log.i("DuBaiQA", "group=error ms=$elapsed correct=false frame=true recovered=false")
                    error("Probe displayed a failure notice")
                }
                val answer = state.messages.last()
                check(!answer.fromUser && state.retryText == null) { "Probe did not produce an answer" }
                val submitted = CompletableDeferred<Unit>()
                adapter.submitList(state.messages) { submitted.complete(Unit) }
                submitted.await()
                val last = adapter.itemCount - 1
                // Launch transitions can temporarily take focus. Charge every extra frame to the same send.
                var holder: AssistantMessageAdapter.Holder?
                var elapsed: Long
                do {
                    while (!activity.hasWindowFocus()) delay(16)
                    val frame = CompletableDeferred<Long>()
                    binding.messages.scrollToPosition(last)
                    binding.messages.doOnPreDraw {
                        check(it.isHardwareAccelerated)
                        it.viewTreeObserver.registerFrameCommitCallback {
                            frame.complete(SystemClock.elapsedRealtime())
                        }
                    }
                    binding.messages.invalidate()
                    elapsed = frame.await() - start
                    holder = binding.messages.findViewHolderForAdapterPosition(last) as? AssistantMessageAdapter.Holder
                } while (!activity.hasWindowFocus() || holder?.itemView?.getGlobalVisibleRect(Rect()) != true)
                val row = requireNotNull(holder).binding
                check(row.text.text.toString() == answer.text && row.cards.childCount == answer.cards.size)
                for ((i, card) in answer.cards.withIndex()) {
                    val item = row.cards.getChildAt(i)
                    check(item.findViewById<android.widget.TextView>(R.id.title).text.toString() == card.title)
                    check(item.getGlobalVisibleRect(Rect()))
                }
                check(row.actions.childCount == answer.actions.size)
                answer to elapsed
            }
        }

    override fun close() = instrumentation.runOnMainSync { activity.finish() }
}
