package com.example.booking_app.feature.assistant

import com.example.booking_app.core.session.*
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.assistant.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AssistantConversationTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun twentyPlayerConversations() = runTest {
        data class Case(val next: String, val area: String?, val min: Long? = null, val max: Long? = null)
        // Each conversation starts in Q12 with a strict hourly cap.
        val cases = listOf(
            Case("Đổi sang Tân Bình", "tb", max = 99999),
            Case("Chuyển qua quận 10", "q10", max = 99999),
            Case("Chuyển sang Q.3", "q3", max = 99999),
            Case("Sân khác", "q12", max = 99999),
            Case("Dưới 80k/giờ", "q12", max = 79999),
            Case("Tối đa 80k/h", "q12", max = 80000),
            Case("Trên 100k/giờ", "q12", min = 100001),
            Case("Từ 100k/h", "q12", min = 100000),
            Case("Tìm sân ở Q1", "q1"),
            Case("Chọn sân Tân Bình", "tb"),
            Case("Tìm sân Tân Bình dưới 80k/h", "tb", max = 79999),
            Case("Tìm sân q10 tối đa 100k/h", "q10", max = 100000),
            Case("Tối đa 75k|Theo giờ", "q12", max = 75000),
            Case("Tối đa 75k|Đổi sang Tân Bình|Mỗi giờ", "tb", max = 75000),
            Case("Lịch sắp tới|Dưới 60k/h", null, max = 59999),
            Case("xin chào|Dưới 60k/h", null, max = 59999),
            Case("CLEAR|Dưới 60k/h", null, max = 59999),
            Case("SWITCH|Dưới 60k/h", null, max = 59999),
            Case("Tìm sân gần tôi|Dưới 60k/h", null, max = 59999),
            Case("Tôi muốn đánh cầu sân ngẫu nhiên", null)
        )
        val failures = mutableListOf<String>()
        for (case in cases) {
            val states = MutableStateFlow<SessionState>(SessionState.SignedIn("a", AppRole.PLAYER, true))
            val basic = AssistantViewModelGuideTest.Reader()
            val seen = mutableListOf<AssistantPatch>()
            val reader = object : AssistantReader by basic {
                override suspend fun namedDistrictId(name: String) = if (name == "tan binh") "tb" else null
                override suspend fun search(patch: AssistantPatch, options: AssistantSearchOptions): AssistantPresentation {
                    seen += patch
                    return basic.search(patch, options)
                }
            }
            val (vm, api) = AssistantViewModelGuideTest().setup(states = states, reader = reader)
            runCurrent()
            vm.send("Tìm sân Quận 12 dưới 100k/giờ")
            runCurrent()
            for (next in case.next.split('|')) {
                when (next) {
                    "CLEAR" -> vm.clearHistory()
                    "SWITCH" -> states.value = SessionState.SignedIn("b", AppRole.PLAYER, true)
                    else -> vm.send(next)
                }
                runCurrent()
            }
            val result = seen.last()
            if (seen.size < 2 || api.calls.isNotEmpty() || result.districtId != case.area ||
                result.priceMin != case.min || result.priceMax != case.max) failures.add(case.next)
        }
        assertEquals(emptyList<String>(), failures)
    }
}
