package com.example.booking_app.feature.community

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.BuildConfig
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.testing.EmulatorAdmin
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * T070 (spec 090): tạo nhóm công khai (không ảnh) → mở trang nhóm → tạo sự kiện 8 người → tài khoản khác tham gia
 * nhóm và sự kiện (gọi thẳng Edge Function) → màn hình của chủ nhóm đổi từ "0/8 người tham gia" sang "1/8 người
 * tham gia" sau khi mở lại trang nhóm (bảng tin không lắng nghe số người tham gia của bài cũ).
 * Chủ nhóm KHÔNG tự được tính là người tham gia (`attendeeCount` khởi tạo 0, group-post/posts.ts).
 *
 * Yêu cầu khi chạy (test tự bỏ qua nếu `USE_EMULATOR != "true"`), giống [com.example.booking_app.feature.dropin.WaitlistFlowTest]:
 * - `local.properties`: `USE_EMULATOR=true`, `SUPABASE_URL=http://10.0.2.2:8787`, rồi cài lại app debug.
 * - Firebase Emulator: `firebase emulators:start --only auth,firestore` (Auth 9099, Firestore 8080, qua 10.0.2.2).
 * - Router Deno cục bộ cổng 8787 phục vụ `/functions/v1/<name>` cho `group-manage` và `group-post` (trỏ vào Emulator):
 *   app gọi `create` (group-manage) và `create` (group-post); test gọi `join` và `attend`.
 * - Chạy: `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=` + tên lớp này.
 *
 * Dữ liệu (REST, bỏ qua Rules): hai tài khoản PLAYER, một `districts/{DISTRICT}`. Nhóm/bài do app tạo với id ngẫu
 * nhiên nên tìm lại bằng `runQuery` rồi dọn ở `@After` (subcollection `notificationCommands`... để Emulator dọn).
 */
@RunWith(AndroidJUnit4::class)
class CreateGroupAndEventFlowTest {

    private class Account(val email: String, val uid: String)

    private lateinit var admin: EmulatorAdmin
    private lateinit var projectId: String
    private var autofillService: String? = null
    private var scenario: ActivityScenario<MainActivity>? = null
    private var owner: Account? = null
    private var guest: Account? = null
    private val stamp = System.currentTimeMillis()
    private val groupName = "Nhóm T090 $stamp"
    private val eventTitle = "Giao lưu T090 $stamp"

    @Before
    fun setUp() {
        assumeTrue("Chỉ chạy với Firebase Emulator (USE_EMULATOR=true)", BuildConfig.USE_EMULATOR == "true")
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Bỏ qua màn hình chào; tắt autofill để hộp thoại mật khẩu không che app.
        File(context.filesDir, "datastore/session_prefs.preferences_pb").delete()
        autofillService = shell("settings get secure autofill_service")
        shell("settings put secure autofill_service null")
        projectId = (FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()).options.projectId!!
        admin = EmulatorAdmin(projectId)
        owner = createPlayerAccount("owner")
        guest = createPlayerAccount("guest")
        admin.put("districts/$DISTRICT", mapOf("name" to DISTRICT_NAME, "sortOrder" to 0L, "isActive" to true))
        listOf(owner!! to "Chủ Nhóm T090", guest!! to "Khách T090").forEach { (account, name) ->
            admin.put(
                "users/${account.uid}",
                mapOf(
                    "displayName" to name,
                    "email" to account.email,
                    "role" to "PLAYER",
                    "accountStatus" to "ACTIVE",
                    "level" to "INTERMEDIATE",
                    "favoriteDistrictIds" to emptyList<String>(),
                    "walletBalance" to 0L,
                    "ownerStatus" to "NONE",
                ),
            )
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { FirebaseAuth.getInstance().signOut() }
        if (::admin.isInitialized) {
            runCatching {
                queryIds("documents", "groups", "name", groupName).forEach { groupId ->
                    queryIds("documents/groups/$groupId", "posts", null, null).forEach { postId ->
                        listOfNotNull(owner, guest).forEach { admin.delete("groups/$groupId/posts/$postId/attendees/${it.uid}") }
                        admin.delete("groups/$groupId/posts/$postId")
                    }
                    listOfNotNull(owner, guest).forEach { admin.delete("groups/$groupId/members/${it.uid}") }
                    admin.delete("groups/$groupId")
                }
            }
            listOfNotNull(owner, guest).forEach {
                runCatching { admin.delete("users/${it.uid}") }
                deleteAccount(it.uid)
            }
            runCatching { admin.delete("districts/$DISTRICT") }
        }
        autofillService?.takeIf { it.isNotBlank() && it != "null" }
            ?.let { shell("settings put secure autofill_service $it") }
    }

    @Test
    fun taoNhomRoiTaoSuKien_nguoiKhacThamGia_chuNhomThayMotTrenTam() {
        signIn(owner!!)
        open("smashnow://community")

        // 1. Cộng đồng → "Tạo nhóm" (nút ở header, tránh trùng nút của màn hình rỗng) → điền form, công khai, không ảnh.
        waitUntil(allOf(withText(R.string.community_action_create_group), isDescendantOfA(withId(R.id.tabActions))))
        onView(allOf(withText(R.string.community_action_create_group), isDescendantOfA(withId(R.id.tabActions)))).perform(click())
        waitUntil(withId(R.id.nameInput))
        onView(withId(R.id.nameInput)).perform(replaceText(groupName), closeSoftKeyboard())
        onView(withId(R.id.descriptionInput)).perform(replaceText("Nhóm thử nghiệm T090"), closeSoftKeyboard())
        // Danh sách khu vực tải từ Firestore. Espresso click vào exposed dropdown và item trong popup không ổn định
        // (popup ở touch mode bỏ qua listSelection), nên gọi thẳng OnItemClickListener của app khi item đã có.
        waitUntil(withId(R.id.districtInput))
        val deadline = System.currentTimeMillis() + 20_000
        var picked = false
        while (!picked) {
            scenario!!.onActivity { activity ->
                val input = activity.findViewById<android.widget.AutoCompleteTextView>(R.id.districtInput)
                val index = (0 until (input.adapter?.count ?: 0)).firstOrNull { input.adapter.getItem(it) == DISTRICT_NAME }
                if (index != null) {
                    // GroupFormFragment chỉ dùng position trong listener.
                    input.onItemClickListener.onItemClick(null, input, index, index.toLong())
                    picked = true
                }
            }
            if (!picked) {
                if (System.currentTimeMillis() > deadline) throw AssertionError("Không chọn được khu vực")
                Thread.sleep(500)
            }
        }
        onView(withId(R.id.visibilityPublic)).perform(scrollTo(), click())
        onView(withId(R.id.saveButton)).perform(scrollTo(), click())

        // 2. Trang nhóm vừa tạo: có tên nhóm và nút "Tạo sự kiện" (chủ nhóm).
        waitUntil(allOf(withId(R.id.groupName), withText(groupName)), 30_000)
        waitUntil(withId(R.id.newEventButton))
        val groupId = queryIds("documents", "groups", "name", groupName).single()

        // 3. Tạo sự kiện: tiêu đề, địa điểm, 8 người; giờ lấy mặc định của hộp chọn (bây giờ + 1 giờ, tương lai).
        onView(withId(R.id.newEventButton)).perform(click())
        waitUntil(withId(R.id.eventTitleInput))
        onView(withId(R.id.eventTitleInput)).perform(replaceText(eventTitle), closeSoftKeyboard())
        onView(withId(R.id.eventLocationInput)).perform(replaceText("Sân T090"), closeSoftKeyboard())
        onView(withId(R.id.eventExpectedInput)).perform(replaceText("8"), closeSoftKeyboard())
        onView(withId(R.id.eventTimeButton)).perform(scrollTo(), click())
        waitUntil(withId(com.google.android.material.R.id.confirm_button))
        onView(withId(com.google.android.material.R.id.confirm_button)).inRoot(isDialog()).perform(click())
        waitUntil(withId(com.google.android.material.R.id.material_timepicker_ok_button))
        onView(withId(com.google.android.material.R.id.material_timepicker_ok_button)).inRoot(isDialog()).perform(click())
        onView(withId(R.id.publishButton)).perform(scrollTo(), click())

        // 4. Về trang nhóm: thẻ sự kiện "0/8 người tham gia" (chủ nhóm chưa được tính).
        waitUntil(allOf(withId(R.id.eventTitle), withText(eventTitle)), 30_000)
        waitUntil(allOf(withId(R.id.attendeeCountText), withText(progress(0))))

        // 5. Khách tham gia nhóm (công khai → JOINED) rồi tham gia sự kiện.
        val postId = queryIds("documents/groups/$groupId", "posts", null, null).single()
        val token = idToken(guest!!)
        callFunction("group-manage", token, JSONObject().put("action", "join").put("groupId", groupId).put("requestId", UUID.randomUUID().toString()))
        callFunction("group-post", token, JSONObject().put("action", "attend").put("groupId", groupId).put("postId", postId))
        // Bảng tin tải theo trang, chỉ bài mới có listener realtime (SC-005): mở lại trang nhóm để thấy số mới.
        scenario?.close()
        open("smashnow://community/group/$groupId")
        waitUntil(allOf(withId(R.id.attendeeCountText), withText(progress(1))), 30_000)
    }

    /** "1/8 người tham gia" theo plural của app. */
    private fun progress(count: Int): String =
        context().resources.getQuantityString(R.plurals.community_attendee_progress, count, count, 8)

    // ---------- Điều hướng, Espresso ----------

    private fun open(uri: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .setClass(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        scenario = ActivityScenario.launch(intent)
    }

    private fun context(): Context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Hỏi lại tới khi view hiện, tối đa [timeoutMs]; [beforeEachTry] chạy trước mỗi lần hỏi. */
    private fun waitUntil(matcher: Matcher<View>, timeoutMs: Long = 15_000, beforeEachTry: (() -> Unit)? = null) {
        val deadline = System.currentTimeMillis() + timeoutMs
        var last: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            try {
                beforeEachTry?.invoke()
                onView(matcher).check(matches(isDisplayed()))
                return
            } catch (e: NoMatchingViewException) {
                last = e
            } catch (e: AssertionError) {
                last = e
            }
            Thread.sleep(250)
        }
        throw AssertionError("Hết ${timeoutMs}ms mà chưa thấy view", last)
    }

    // ---------- Edge Function và Auth Emulator ----------

    private fun signIn(account: Account) {
        val auth = FirebaseAuth.getInstance()
        Tasks.await(auth.signInWithEmailAndPassword(account.email, PASSWORD), 20, TimeUnit.SECONDS)
        Tasks.await(auth.currentUser!!.getIdToken(true), 20, TimeUnit.SECONDS)
        Thread.sleep(1_500)
    }

    private fun idToken(account: Account): String = authRequest(
        "identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key",
        JSONObject().put("email", account.email).put("password", PASSWORD).put("returnSecureToken", true),
        admin = false,
    ).getString("idToken")

    private fun callFunction(name: String, idToken: String, body: JSONObject) {
        val connection = URL("${BuildConfig.SUPABASE_URL}/functions/v1/$name").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Authorization", "Bearer $idToken")
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            check(code in 200..299) { "$name ${body.optString("action")} → $code $text" }
        } finally {
            connection.disconnect()
        }
    }

    private fun createPlayerAccount(name: String): Account {
        val email = "t090.$name.$stamp@example.com"
        val signUp = authRequest(
            "identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key",
            JSONObject().put("email", email).put("password", PASSWORD).put("returnSecureToken", true),
            admin = false,
        )
        val localId = signUp.getString("localId")
        authRequest(
            "identitytoolkit.googleapis.com/v1/projects/$projectId/accounts:update",
            JSONObject()
                .put("localId", localId)
                .put("emailVerified", true)
                .put("customAttributes", JSONObject().put("appRole", "PLAYER").toString()),
            admin = true,
        )
        return Account(email, localId)
    }

    private fun deleteAccount(localId: String) {
        runCatching {
            authRequest(
                "identitytoolkit.googleapis.com/v1/projects/$projectId/accounts:delete",
                JSONObject().put("localId", localId),
                admin = true,
            )
        }
    }

    private fun authRequest(path: String, body: JSONObject, admin: Boolean): JSONObject {
        val connection = URL("http://10.0.2.2:9099/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            if (admin) connection.setRequestProperty("Authorization", "Bearer owner")
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            check(code in 200..299) { "Auth Emulator $path → $code $text" }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    // ---------- Firestore Emulator ----------

    /**
     * Id các document của [collection] dưới [parent] (`documents` hoặc `documents/groups/{id}`), lọc `field == value`
     * nếu có (REST `runQuery`, bỏ qua Rules). Dùng để tìm nhóm/bài do app tạo với id ngẫu nhiên.
     */
    private fun queryIds(parent: String, collection: String, field: String?, value: String?): List<String> {
        val query = JSONObject().put("from", JSONArray().put(JSONObject().put("collectionId", collection)))
        if (field != null) {
            query.put(
                "where",
                JSONObject().put(
                    "fieldFilter",
                    JSONObject()
                        .put("field", JSONObject().put("fieldPath", field))
                        .put("op", "EQUAL")
                        .put("value", JSONObject().put("stringValue", value)),
                ),
            )
        }
        val url = "http://10.0.2.2:8080/v1/projects/$projectId/databases/(default)/$parent:runQuery"
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer owner")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.use { it.write(JSONObject().put("structuredQuery", query).toString().toByteArray()) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.readText().orEmpty()
            check(code in 200..299) { "runQuery $collection → $code $text" }
            val rows = JSONArray(text)
            return (0 until rows.length()).mapNotNull {
                rows.getJSONObject(it).optJSONObject("document")?.getString("name")?.substringAfterLast('/')
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun shell(command: String): String =
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command).use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().readText().trim()
        }

    private companion object {
        const val DISTRICT = "t090-d1"
        const val DISTRICT_NAME = "Quận T090"
        const val PASSWORD = "abc12345"
    }
}
