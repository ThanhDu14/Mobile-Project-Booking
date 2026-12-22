package com.example.booking_app.feature.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.LinearLayoutManager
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
