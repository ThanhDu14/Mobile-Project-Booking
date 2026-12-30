package com.example.booking_app.feature.assistant

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import com.example.booking_app.R
import dagger.hilt.android.testing.HiltAndroidTest
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class AssistantPolicyFlowTest : AssistantOrderFixture() {
    @Test fun recheckEstimateAfterReturningFromNativeDetail() = scenario { scenario ->
        ask("Lịch sắp tới")
        ask("Hủy đơn này được hoàn bao nhiêu?")
        onView(withText(containsString("Hủy sớm"))).check(matches(isDisplayed()))
        onView(allOf(withText(R.string.assistant_detail), isDescendantOfA(allOf(
            withId(R.id.messageRow), hasDescendant(withText(containsString("Hủy sớm")))
        )))).perform(click())
        onView(withId(R.id.buttonCancelBooking)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)))
        pressBack()
        late = true
        scenario.onActivity { openChat(it) }
        ask("Hủy đơn này được hoàn bao nhiêu?")
        onView(withText(containsString("Trễ hạn"))).check(matches(isDisplayed()))
        assertEquals(2, quotes)
    }
}
