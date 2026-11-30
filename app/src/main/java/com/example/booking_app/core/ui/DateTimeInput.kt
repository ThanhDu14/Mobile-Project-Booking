package com.example.booking_app.core.ui

import android.text.InputType
import android.view.View
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.booking_app.R
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

object FormDateTime {
    val vietnamZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    val dateFormat: DateTimeFormatter = strict("dd/MM/uuuu")
    val timeFormat: DateTimeFormatter = strict("HH:mm")
    val slotTimeFormat: DateTimeFormatter = strict("HHmm")

    fun date(text: CharSequence?): LocalDate? = try {
        LocalDate.parse(text?.toString()?.trim().orEmpty(), dateFormat).takeIf { it.year in 1..9999 }
    } catch (_: DateTimeParseException) {
        null
    }

    fun time(text: CharSequence?): LocalTime? = try {
        LocalTime.parse(text?.toString()?.trim().orEmpty(), timeFormat)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun strict(pattern: String) =
        DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)
}

fun Fragment.bindDateInput(field: TextInputEditText) {
    val tag = "date-input-${field.id}"
    val manager = childFragmentManager
    fun listen(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { millis ->
            field.setText(Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate().format(FormDateTime.dateFormat))
        }
    }
    @Suppress("UNCHECKED_CAST")
    (manager.findFragmentByTag(tag) as? MaterialDatePicker<Long>)?.let(::listen)
    field.setupPicker(R.drawable.ic_calendar_24, R.string.form_choose_date, R.string.form_invalid_date, FormDateTime::date) {
        if (manager.findFragmentByTag(tag) != null) return@setupPicker
        val date = FormDateTime.date(field.text) ?: LocalDate.now(FormDateTime.vietnamZone)
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.form_choose_date)
            .setSelection(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .build()
        listen(picker)
        picker.showNow(manager, tag)
    }
}

fun Fragment.bindTimeInput(
    field: TextInputEditText,
    fallback: LocalTime = LocalTime.of(8, 0),
    allowEndOfDay: Boolean = false,
) {
    val tag = "time-input-${field.id}"
    val manager = childFragmentManager
    fun listen(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener {
            field.setText(LocalTime.of(picker.hour, picker.minute).format(FormDateTime.timeFormat))
        }
        picker.addOnNegativeButtonClickListener { if (allowEndOfDay) field.setText("24:00") }
    }
    (manager.findFragmentByTag(tag) as? MaterialTimePicker)?.let(::listen)
    field.setupPicker(R.drawable.ic_schedule_24, R.string.form_choose_time, R.string.form_invalid_time,
        { text -> FormDateTime.time(text) ?: text?.trim()?.takeIf { allowEndOfDay && it == "24:00" } },
    ) {
        if (manager.findFragmentByTag(tag) != null) return@setupPicker
        val time = FormDateTime.time(field.text) ?: if (allowEndOfDay && field.text?.trim()?.toString() == "24:00") LocalTime.MIDNIGHT else fallback
        val builder = MaterialTimePicker.Builder()
            .setTitleText(R.string.form_choose_time)
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(time.hour)
            .setMinute(time.minute)
        if (allowEndOfDay) builder.setNegativeButtonText(R.string.form_end_of_day)
        val picker = builder.build()
        listen(picker)
        picker.showNow(manager, tag)
    }
}

fun TextInputEditText.readFormDate(): LocalDate? =
    FormDateTime.date(text).also { showFormError(if (it == null) R.string.form_invalid_date else null) }

fun TextInputEditText.readFormTime(): LocalTime? =
    FormDateTime.time(text).also { showFormError(if (it == null) R.string.form_invalid_time else null) }

fun TextInputEditText.showFormError(message: Int?) {
    inputLayout().error = message?.let(context::getString)
}

private fun TextInputEditText.inputLayout(): TextInputLayout =
    generateSequence(parent) { it.parent }.filterIsInstance<TextInputLayout>().first()

private fun TextInputEditText.setupPicker(
    icon: Int,
    description: Int,
    invalid: Int,
    parse: (CharSequence?) -> Any?,
    open: () -> Unit,
) {
    inputType = InputType.TYPE_CLASS_DATETIME or
        if (icon == R.drawable.ic_calendar_24) InputType.TYPE_DATETIME_VARIATION_DATE else InputType.TYPE_DATETIME_VARIATION_TIME
    isFocusableInTouchMode = true
    isClickable = true
    isCursorVisible = true
    showSoftInputOnFocus = true
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
    val layout = inputLayout()
    // The picker replaces the decorative icon already present in older layouts.
    layout.startIconDrawable = null
    layout.errorIconDrawable = null
    layout.endIconMode = TextInputLayout.END_ICON_CUSTOM
    layout.setEndIconDrawable(icon)
    layout.setEndIconContentDescription(description)
    layout.setEndIconOnClickListener { if (isEnabled) open() }
    setOnFocusChangeListener { _, focused ->
        if (!focused && !text.isNullOrBlank()) showFormError(if (parse(text) == null) invalid else null)
    }
    doAfterTextChanged { showFormError(null) }
}
