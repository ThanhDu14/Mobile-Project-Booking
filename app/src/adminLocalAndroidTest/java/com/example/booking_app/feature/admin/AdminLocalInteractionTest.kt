package com.example.booking_app.feature.admin

import android.graphics.Bitmap
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.ViewAction
import androidx.test.espresso.UiController
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.util.TreeIterables
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.feature.admin.data.AdminApplicationRepositoryImpl
import com.example.booking_app.feature.admin.domain.model.ApplicationReviewDecision
import com.example.booking_app.feature.admin.domain.model.ReviewAction
import com.example.booking_app.feature.admin.domain.repository.AdminApplicationRepository
import kotlinx.coroutines.async
import com.example.booking_app.MainActivity
import com.example.booking_app.R
import com.example.booking_app.feature.admin.domain.repository.AdminToolsRepository
import com.example.booking_app.feature.admin.domain.model.AdminCategoryKind
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.hamcrest.Matcher
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import javax.inject.Inject

/** Opt-in real fragments/repositories with local services; no view inflation substitutes. */
@HiltAndroidTest
class AdminLocalInteractionTest {
    @get:Rule val hilt = HiltAndroidRule(this)
    @Inject lateinit var auth: FirebaseAuth
    @Inject lateinit var firestore: FirebaseFirestore
    @Inject lateinit var tools: AdminToolsRepository
    @Inject lateinit var applications: AdminApplicationRepository
    @Inject lateinit var functionErrors: FunctionErrors
    @Inject lateinit var session: com.example.booking_app.core.session.SessionManager

    private var documentIntentsInitialized = false

    private fun stubDocumentIntents() {
        Intents.init()
        documentIntentsInitialized = true
        Intents.intending(hasAction(Intent.ACTION_VIEW))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
    }

    @After fun releaseDocumentIntents() {
        if (documentIntentsInitialized) Intents.release()
    }
    @Test fun resumeCommittedCommandsAfterProcessStop() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val phase = requireNotNull(arguments.getString("recoveryPhase"))
        val run = requireNotNull(arguments.getString("recoveryRun"))
        val title = "R120 recovery broadcast $run"
        val body = "Chỉ gửi trên Emulator"
        val reason = "R120 recovery revoke $run"
        val source = com.google.firebase.firestore.Source.SERVER
        val target = "ui-addition"
        val targetEmail = "$target@example.test"
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
        val owner = firestore.document("users/$target")
        val inbox = firestore.collection("users/admin-local/notifications").whereEqualTo("title", title)
        val commands = com.example.booking_app.feature.admin.data.AdminPendingCommands(
            InstrumentationRegistry.getInstrumentation().targetContext, session,
        )
        suspend fun pendingCommand(operation: String, targetUid: String = "") = kotlinx.coroutines.withTimeout(15000) {
            var saved = commands.read(operation, targetUid)
            while (saved == null) {
                kotlinx.coroutines.delay(100)
                saved = commands.read(operation, targetUid)
            }
            saved
        }
        suspend fun setEdgeLink(operation: String, connected: Boolean) {
            android.util.Log.i("AdminValidation", "EdgeLink $run $operation ${if (connected) "up" else "down"}")
            kotlinx.coroutines.withTimeout(15000) {
                do {
                    val responds = runCatching {
                        val connection = java.net.URL("http://127.0.0.1:54321/").openConnection() as java.net.HttpURLConnection
                        connection.connectTimeout = 500
                        connection.readTimeout = 500
                        connection.setRequestProperty("Connection", "close")
                        try { connection.responseCode > 0 } finally { connection.disconnect() }
                    }.getOrDefault(false)
                    if (responds == connected) break
                    kotlinx.coroutines.delay(150)
                } while (true)
            }
        }
        try {
            if (phase == "resume") {
                assertEquals("PLAYER", owner.get(source).await().getString("role"))
                com.example.booking_app.testing.EmulatorAdmin("demo-admin-repair", "127.0.0.1:18080")
                    .put("users/$target", mapOf(
                        "role" to "OWNER", "ownerStatus" to "APPROVED", "accountStatus" to "ACTIVE",
                        "email" to targetEmail, "displayName" to "Demo Venue Owner",
                    ))
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.tab_admin_tools))
                onView(withId(R.id.tab_admin_tools)).perform(click())
                waitFor(withId(R.id.cardNavBroadcast))
                onView(withId(R.id.cardNavBroadcast)).perform(scrollTo(), click())
                waitFor(withId(R.id.inputBroadcastTitle))
                fun enterBroadcast() {
                    onView(withId(R.id.inputBroadcastTitle)).perform(replaceText(title), closeSoftKeyboard())
                    onView(withId(R.id.inputBroadcastBody)).perform(replaceText(body), closeSoftKeyboard())
                }
                fun sendBroadcast() {
                    onView(withId(R.id.buttonSendBroadcast)).perform(click())
                    onView(withId(android.R.id.button1)).perform(click())
                }
                if (phase == "offline") {
                    enterBroadcast()
                    setEdgeLink("broadcast", connected = false)
                    sendBroadcast()
                    val command = pendingCommand("broadcast")
                    waitFor(allOf(withId(R.id.buttonSendBroadcast), isEnabled()))
                    assertEquals(listOf(title, body), command.drop(1))
                    assertTrue(inbox.get(source).await().isEmpty)
                    androidx.test.espresso.Espresso.pressBack()
                    waitFor(withId(R.id.cardNavBroadcast))
                    onView(withId(R.id.cardNavBroadcast)).perform(scrollTo(), click())
                    waitFor(allOf(withId(R.id.inputBroadcastTitle), withText(title)))
                    onView(withId(R.id.inputBroadcastBody)).check(matches(withText(body)))
                    android.util.Log.i("AdminValidation", "Offline broadcast $run requestId=${command.first()}")
                    screenshot("26-recovery-offline-broadcast")
                    setEdgeLink("broadcast", connected = true)
                } else {
                    if (phase == "send") {
                        enterBroadcast()
                    } else {
                        waitFor(allOf(withId(R.id.inputBroadcastTitle), withText(title)))
                        onView(withId(R.id.inputBroadcastBody)).check(matches(withText(body)))
                        assertEquals(1, inbox.get(source).await().size())
                        screenshot("20-recovery-restored-broadcast")
                    }
                    sendBroadcast()
                    if (phase == "send") {
                        onView(withId(R.id.buttonSendBroadcast))
                            .check(matches(org.hamcrest.Matchers.not(isEnabled())))
                            .perform(click())
                        val first = kotlinx.coroutines.withTimeout(20000) {
                            var rows = inbox.get(source).await()
                            while (rows.isEmpty) {
                                kotlinx.coroutines.delay(150)
                                rows = inbox.get(source).await()
                            }
                            rows
                        }
                        assertEquals(1, first.size())
                        waitFor(allOf(withId(R.id.buttonSendBroadcast), isEnabled()))
                        onView(withId(R.id.inputBroadcastTitle)).check(matches(withText(title)))
                    } else {
                        waitFor(allOf(withId(R.id.inputBroadcastTitle), withText("")))
                        assertEquals(1, inbox.get(source).await().size())
                        enterBroadcast()
                        sendBroadcast()
                        waitFor(allOf(withId(R.id.inputBroadcastTitle), withText("")))
                        assertEquals(2, inbox.get(source).await().size())
                    }
                }
                androidx.test.espresso.Espresso.pressBack()
                onView(withId(R.id.tab_admin_users)).perform(click())
                waitFor(withId(R.id.inputUserSearch))
                onView(withId(R.id.inputUserSearch)).perform(replaceText(targetEmail), pressImeActionButton(), closeSoftKeyboard())
                val row = allOf(withId(R.id.layoutUserItem),
                    hasDescendant(allOf(withId(R.id.textUserContact), withText(org.hamcrest.Matchers.containsString(targetEmail)))))
                waitFor(row)
                fun openRevocation() {
                    onView(row).perform(click())
                    waitFor(withId(android.R.id.button3))
                    onView(withId(android.R.id.button3)).perform(click())
                    waitFor(withId(R.id.inputRevokeReason))
                }
                openRevocation()
                if (phase != "resume") {
                    onView(withId(R.id.inputRevokeReason)).perform(replaceText(reason), closeSoftKeyboard())
                } else {
                    onView(withId(R.id.inputRevokeReason)).check(matches(withText(reason)))
                    screenshot("21-recovery-restored-revocation")
                }
                if (phase == "offline") setEdgeLink("revocation", connected = false)
                onView(withId(R.id.buttonConfirmRevoke)).perform(click())
                if (phase == "offline") {
                    val command = pendingCommand("revoke_owner", target)
                    assertEquals(listOf(reason), command.drop(1))
                    assertEquals("OWNER", owner.get(source).await().getString("role"))
                    assertEquals(null, owner.get(source).await().getString("ownerRevokedReason"))
                    openRevocation()
                    onView(withId(R.id.inputRevokeReason)).check(matches(withText(reason)))
                    android.util.Log.i("AdminValidation", "Offline revocation $run requestId=${command.first()}")
                    screenshot("27-recovery-offline-revocation")
                    setEdgeLink("revocation", connected = true)
                    return@use
                }
                if (phase == "send") {
                    onView(row).perform(click())
                    onView(withText(R.string.admin_user_detail_title)).check(
                        androidx.test.espresso.assertion.ViewAssertions.doesNotExist(),
                    )
                    kotlinx.coroutines.withTimeout(20000) {
                        while (owner.get(source).await().getString("role") != "PLAYER") kotlinx.coroutines.delay(150)
                    }
                    assertEquals(reason, owner.get(source).await().getString("ownerRevokedReason"))
                    screenshot("19-recovery-awaiting-retry")
                } else {
                    val ownerRow = allOf(row, hasDescendant(allOf(withId(R.id.textUserTag), withText(R.string.admin_user_tag_owner))))
                    waitFor(ownerRow)
                    kotlinx.coroutines.withTimeout(15000) {
                        while (commands.read("revoke_owner", target) != null) kotlinx.coroutines.delay(100)
                    }
                    assertEquals("OWNER", owner.get(source).await().getString("role"))
                    screenshot("22-recovery-owner-preserved")
                }
            }
            val account = auth.signInWithEmailAndPassword(targetEmail, "Test123456").await().user!!
            assertEquals(if (phase == "send") "PLAYER" else "OWNER", account.getIdToken(true).await().claims["appRole"])
            val notice = firestore.collection("users/$target/notifications").whereEqualTo("type", "OWNER_REVOKED")
                .get(source).await().documents.filter { it.getString("data.reason") == reason }
            assertEquals(if (phase == "offline") 0 else 1, notice.size)
        } finally {
            auth.signOut()
        }
    }

    @Test fun approvesAdditionalVenueAndReadsBackAsApplicant() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val appId = "00000000-0000-4000-8000-000000000121"
        val source = com.google.firebase.firestore.Source.SERVER
        val inbox = firestore.collection("users/ui-addition/notifications")
            .whereEqualTo("data.applicationId", appId)
        stubDocumentIntents()
        try {
            auth.signInWithEmailAndPassword("ui-addition@example.test", "Test123456").await()
            val before = inbox.get(source).await().size()
            auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.cardPendingApplications))
                onView(withId(R.id.cardPendingApplications)).perform(click())
                waitFor(withText("UI Additional Venue"))
                onView(withText("UI Additional Venue")).perform(click())
                waitFor(withText("ui-addition@example.test"))
                fun openLicense(count: Int): android.net.Uri {
                    onView(withId(R.id.cardDocBusinessLicense)).perform(scrollTo(), click())
                    waitForIntentCount(count)
                    return Intents.getIntents().filter { it.action == Intent.ACTION_VIEW }.last().data!!
                }
                fun download(uri: android.net.Uri): Int {
                    assertEquals("127.0.0.1", uri.host)
                    val connection = java.net.URL(uri.toString()).openConnection() as java.net.HttpURLConnection
                    connection.connectTimeout = 5000
                    connection.readTimeout = 5000
                    return try {
                        connection.responseCode.also { code ->
                            if (code == 200) connection.inputStream.use { assertTrue(it.readBytes().isNotEmpty()) }
                        }
                    } finally {
                        connection.disconnect()
                    }
                }
                val original = openLicense(1)
                assertEquals(200, download(original))
                kotlinx.coroutines.delay(4500)
                assertTrue(download(original) >= 400)
                val renewed = openLicense(2)
                assertTrue(original.getQueryParameter("token") != renewed.getQueryParameter("token"))
                assertEquals(200, download(renewed))
                screenshot("16-additional-venue-before-approval")
                onView(withId(R.id.buttonApprove)).perform(click())
                onView(withId(android.R.id.button1)).perform(click())
                waitFor(withId(R.id.chipApproved))
                onView(withId(R.id.chipApproved)).perform(click())
                waitFor(withText("UI Additional Venue"))
                screenshot("17-additional-venue-approved")
            }
            val applicant = auth.signInWithEmailAndPassword("ui-addition@example.test", "Test123456").await().user!!
            val application = firestore.document("ownerApplications/$appId").get(source).await()
            assertEquals(applicant.uid, application.getString("uid"))
            assertEquals("VENUE_ADDITION", application.getString("purpose"))
            assertEquals("APPROVED", application.getString("status"))
            assertEquals("admin-local", application.getString("reviewedBy"))
            val added = firestore.document("venues/$appId").get(source).await()
            assertEquals(applicant.uid, added.getString("ownerId"))
            assertEquals("UI Additional Venue", added.getString("name"))
            assertEquals("ACTIVE", added.getString("status"))
            assertEquals("UI Existing Venue", firestore.document("venues/ui-existing-venue").get(source).await().getString("name"))
            assertEquals("OWNER", applicant.getIdToken(true).await().claims["appRole"])
            assertEquals(before + 1, inbox.get(source).await().size())
            val license = "ui-addition/$appId/license.jpg"
            assertEquals("127.0.0.1", android.net.Uri.parse(applications.getSignedDocumentUrl(appId, license).getOrThrow()).host)
            auth.signInWithEmailAndPassword("ui-reject@example.test", "Test123456").await()
            val denied = applications.getSignedDocumentUrl(appId, license).exceptionOrNull()
            assertEquals(403, (denied?.cause as? com.example.booking_app.core.network.FunctionHttpException)?.status)
        } finally {
            auth.signOut()
        }
    }

    @Test fun competingAdminsDecideTheSameApplicationFromThePhone() = runBlocking<Unit> {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val source = com.google.firebase.firestore.Source.SERVER
        val appId = "00000000-0000-4000-8000-000000000123"
        val email = "ui-race@example.test"
        val inbox = firestore.collection("users/ui-race/notifications").whereEqualTo("data.applicationId", appId)
        val arguments = InstrumentationRegistry.getArguments()
        val secondApp = com.google.firebase.FirebaseApp.initializeApp(
            InstrumentationRegistry.getInstrumentation().targetContext, auth.app.options, "admin-local-competitor",
        )
        val secondAuth = FirebaseAuth.getInstance(secondApp).apply { useEmulator("127.0.0.1", 19099) }
        val secondClient = io.github.jan.supabase.createSupabaseClient(
            "http://127.0.0.1:54321", requireNotNull(arguments.getString("localSupabaseKey")),
        ) {
            accessToken = { secondAuth.currentUser?.getIdToken(false)?.await()?.token }
            install(io.github.jan.supabase.functions.Functions)
        }
        val secondRepository = AdminApplicationRepositoryImpl(firestore, secondClient, functionErrors)
        try {
            auth.signInWithEmailAndPassword(email, "Test123456").await()
            val before = inbox.get(source).await().size()
            auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
            secondAuth.signInWithEmailAndPassword("admin-competitor@example.test", "Test123456").await()
            val initial = applications.getApplication(appId).getOrThrow()
            assertEquals("PENDING", initial.status)
            val approve = ApplicationReviewDecision(appId, ReviewAction.APPROVE, expectedSubmittedAt = initial.submittedAt)
            val reject = ApplicationReviewDecision(appId, ReviewAction.REJECT, "Demo competing decision", initial.submittedAt)
            val start = kotlinx.coroutines.CompletableDeferred<Unit>()
            val first = async {
                start.await()
                applications.reviewApplication(approve)
            }
            val second = async {
                start.await()
                secondRepository.reviewApplication(reject)
            }
            start.complete(Unit)
            val approved = first.await()
            val rejected = second.await()
            assertTrue(approved.isSuccess != rejected.isSuccess)
            val loser = approved.exceptionOrNull() ?: rejected.exceptionOrNull()
            assertEquals(409, (loser?.cause as? com.example.booking_app.core.network.FunctionHttpException)?.status)
            val final = applications.getApplication(appId).getOrThrow()
            assertEquals(if (approved.isSuccess) "APPROVED" else "REJECTED", final.status)
            val application = firestore.document("ownerApplications/$appId").get(source).await()
            assertEquals(if (approved.isSuccess) "admin-local" else "admin-competitor", application.getString("reviewedBy"))
            assertEquals(approved.isSuccess, firestore.document("venues/$appId").get(source).await().exists())
            val applicant = auth.signInWithEmailAndPassword(email, "Test123456").await().user!!
            assertEquals(applicant.uid, firestore.document("ownerApplications/$appId").get(source).await().getString("uid"))
            assertEquals(if (approved.isSuccess) "OWNER" else "PLAYER", applicant.getIdToken(true).await().claims["appRole"])
            assertEquals(before + 1, inbox.get(source).await().size())
            android.util.Log.i("AdminValidation", "Competing decisions: ${final.status}, loser HTTP 409, one applicant notice")
        } finally {
            auth.signOut()
            secondAuth.signOut()
        }
    }

    @Test fun staleApprovalThenRecoversClaimWithoutRepeatingEffects() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val source = com.google.firebase.firestore.Source.SERVER
        val appId = "00000000-0000-4000-8000-000000000122"
        val application = firestore.document("ownerApplications/$appId")
        val venue = firestore.document("venues/$appId")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val applicantApp = com.google.firebase.FirebaseApp.initializeApp(context, auth.app.options, "admin-local-claim")
        val applicantAuth = FirebaseAuth.getInstance(applicantApp).apply { useEmulator("127.0.0.1", 19099) }
        val applicantFirestore = FirebaseFirestore.getInstance(applicantApp).apply { useEmulator("127.0.0.1", 18080) }
        val inbox = applicantFirestore.collection("users/ui-claim/notifications").whereEqualTo("data.applicationId", appId)
        val competingApp = com.google.firebase.FirebaseApp.initializeApp(context, auth.app.options, "admin-local-other-reviewer")
        val competingAuth = FirebaseAuth.getInstance(competingApp).apply { useEmulator("127.0.0.1", 19099) }
        val competingRepository = AdminApplicationRepositoryImpl(
            firestore, AdminLocalBackendModule.supabase(competingAuth), functionErrors,
        )
        val applicantRepository = com.example.booking_app.feature.owner.data.OwnerOnboardingDataSource(
            AdminLocalBackendModule.supabase(applicantAuth), functionErrors, applicantAuth, context,
        )
        try {
            val applicant = applicantAuth.signInWithEmailAndPassword("ui-claim@example.test", "Test123456").await().user!!
            assertEquals("PLAYER", applicant.getIdToken(true).await().claims["appRole"])
            auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
            competingAuth.signInWithEmailAndPassword("admin-competitor@example.test", "Test123456").await()
            val before = inbox.get(source).await().size()
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.cardPendingApplications))
                onView(withId(R.id.cardPendingApplications)).perform(click())
                waitFor(withText("UI Claim Venue"))
                onView(withText("UI Claim Venue")).perform(click())
                val approve = allOf(withId(R.id.buttonApprove), isEnabled())
                waitFor(approve)
                val initial = applications.getApplication(appId).getOrThrow()
                val rejectedReason = "Bổ sung địa chỉ cơ sở demo"
                competingRepository.reviewApplication(
                    ApplicationReviewDecision(appId, ReviewAction.REJECT, rejectedReason, initial.submittedAt),
                ).getOrThrow()
                val rejected = applicantRepository.refreshStatus().getOrThrow()
                assertEquals(rejectedReason, rejected.application?.rejectReason)
                val correctedDraft = com.example.booking_app.feature.owner.domain.OwnerApplicationDraft(
                    venue = com.example.booking_app.feature.owner.domain.OwnerVenueDraft(
                        name = "UI Updated Claim Venue",
                        address = "Local test address",
                        districtId = "ui-district",
                        location = com.google.firebase.firestore.GeoPoint(10.7, 106.6),
                        phone = "0900000003",
                        courtCount = 2,
                        openTime = "06:00",
                        closeTime = "22:00",
                        photoPaths = listOf("ui-claim/$appId/venue.jpg"),
                    ),
                    representativeName = "Demo Claim Applicant",
                    representativePhone = "0900000003",
                    documentPaths = listOf("ui-claim/$appId/license.jpg"),
                )
                val resubmitted = applicantRepository.submit(appId, correctedDraft).getOrThrow()
                assertEquals("PENDING", application.get(source).await().getString("status"))
                assertEquals(null, resubmitted.application?.rejectReason)
                assertEquals(before + 1, inbox.get(source).await().size())
                                fun confirm() {
                    onView(approve).perform(click())
                    onView(withId(android.R.id.button1)).perform(click())
                }
                confirm()
                waitFor(withText("Hồ sơ đã được nộp lại. Vui lòng tải trạng thái mới."))
                waitFor(allOf(withId(R.id.detailVenueName), withText("UI Updated Claim Venue")))
                assertEquals("PENDING", application.get(source).await().getString("status"))
                assertTrue(!venue.get(source).await().exists())
                assertEquals(before + 1, inbox.get(source).await().size())
                screenshot("24-application-stale-version")
                confirm()
                waitFor(withText("Quyết định đã được lưu nhưng quyền chưa đồng bộ. Vui lòng thử lại để đồng bộ quyền."))
                assertEquals("APPROVED", application.get(source).await().getString("status"))
                assertEquals("PLAYER", applicant.getIdToken(true).await().claims["appRole"])
                val published = venue.get(source).await()
                assertEquals("UI Updated Claim Venue", published.getString("name"))
                assertEquals(before + 2, inbox.get(source).await().size())
                screenshot("25-application-claim-pending")
                val recover = allOf(withId(R.id.buttonApprove), withText(R.string.admin_recover_claims), isEnabled())
                waitFor(recover)
                onView(recover).perform(click())
                waitFor(withId(R.id.chipApproved))
                assertEquals(published.data, venue.get(source).await().data)
                assertEquals(before + 2, inbox.get(source).await().size())
            }
            assertEquals("OWNER", applicant.getIdToken(true).await().claims["appRole"])
            auth.signInWithEmailAndPassword("ui-claim@example.test", "Test123456").await()
            assertEquals("APPROVED", application.get(source).await().getString("status"))
            assertEquals(applicant.uid, venue.get(source).await().getString("ownerId"))
            assertEquals(before + 2, inbox.get(source).await().size())
        } finally {
            auth.signOut()
            applicantAuth.signOut()
            competingAuth.signOut()
        }
    }

    @Test fun specialEmailWithPlayerClaimDoesNotEnterAdmin() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        auth.signInWithEmailAndPassword("eganvenven@gmail.com", "Test123456").await()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var graph = 0
            val deadline = System.currentTimeMillis() + 25000
            while (System.currentTimeMillis() < deadline) {
                scenario.onActivity { activity ->
                    val controller = (activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as androidx.navigation.fragment.NavHostFragment).navController
                    graph = generateSequence<androidx.navigation.NavDestination>(controller.currentDestination) { it.parent }
                        .firstOrNull { it.id in setOf(R.id.nav_player, R.id.nav_owner, R.id.nav_admin) }?.id ?: 0
                }
                if (graph == R.id.nav_player) break
                Thread.sleep(100)
            }
            assertEquals(R.id.nav_player, graph)
            assertEquals(com.example.booking_app.core.session.AppRole.PLAYER, session.currentAppRole())
            scenario.onActivity { activity ->
                assertTrue("PLAYER must not initialize admin query ViewModels",
                    activity.viewModelStore.keys().none { it.toString().contains("feature.admin") })
            }
            onView(withId(R.id.cardPendingApplications)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist())
            try {
                firestore.collection("ownerApplications").get(com.google.firebase.firestore.Source.SERVER).await()
                throw AssertionError("PLAYER unexpectedly read admin applications")
            } catch (error: com.google.firebase.firestore.FirebaseFirestoreException) {
                assertEquals(com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED, error.code)
            }
            screenshot("00-player-no-admin")
        }
        auth.signOut()
    }

    @Test fun approveAndCategoryAndVenueNavigation() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
        val variant = InstrumentationRegistry.getArguments().getString("captureVariant").orEmpty()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                if (variant.contains("dark")) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            )
        }
        stubDocumentIntents()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(withId(R.id.cardPendingApplications))
            screenshot("01-home")
            onView(withId(R.id.cardPendingApplications)).perform(click())
            waitFor(withText("UI Local Venue"))
            screenshot("02-queue")
            val reviewStarted = android.os.SystemClock.elapsedRealtime()
            onView(withText("UI Local Venue")).perform(click())
            waitFor(withText("ui-player@example.test"))
            screenshot("03-detail")
            onView(withId(R.id.cardDocBusinessLicense)).perform(scrollTo(), click())
            waitForIntentCount(1)
            onView(withId(R.id.cardDocSignage)).perform(scrollTo(), click())
            waitForIntentCount(2)
            val documents = Intents.getIntents().filter { it.action == Intent.ACTION_VIEW }.mapNotNull { it.data }
            assertTrue(documents.any { it.path?.endsWith("/one.jpg") == true && it.getQueryParameter("token") != null })
            assertTrue(documents.any { it.path?.endsWith("/two.jpg") == true && it.getQueryParameter("token") != null })
            for (document in documents) {
                assertEquals("127.0.0.1", document.host)
                val connection = java.net.URL(document.toString()).openConnection() as java.net.HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                assertEquals(200, connection.responseCode)
                connection.inputStream.use { assertTrue(it.readBytes().isNotEmpty()) }
                connection.disconnect()
            }
            screenshot("03-documents")
            onView(withId(R.id.buttonReject)).perform(click())
            waitFor(withId(R.id.inputRejectReason))
            onView(withId(R.id.inputRejectReason)).perform(replaceText("Retained local draft"), closeSoftKeyboard())
            screenshot("04-rejection-draft")
            onView(withId(R.id.buttonCloseDialog)).perform(click())
            onView(withId(R.id.buttonReject)).perform(click())
            onView(withId(R.id.inputRejectReason)).check(matches(withText("Retained local draft")))
            onView(withId(R.id.buttonCloseDialog)).perform(click())
            onView(withId(R.id.buttonApprove)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(withId(R.id.chipApproved))
            assertEquals("APPROVED", firestore.collection("ownerApplications").document("ui-application").get().await().getString("status"))
            val elapsed = android.os.SystemClock.elapsedRealtime() - reviewStarted
            android.util.Log.i("AdminAcceptance", "Approve elapsedMs=$elapsed")
            assertTrue(elapsed <= 120_000)
            onView(withId(R.id.chipApproved)).perform(click())
            waitFor(withText("UI Local Venue"))
            screenshot("05-approved")
            onView(withId(R.id.tab_admin_reports)).perform(click())
            waitFor(withText("UI Local Report"))
            screenshot("05-reports")
            onView(withText("UI Local Report")).perform(click())
            waitFor(withId(R.id.radioActionDismiss))
            onView(withId(R.id.layoutSameTargetNotice)).check(matches(org.hamcrest.Matchers.not(isDisplayed())))
            screenshot("06-report-detail")
            onView(withId(R.id.radioActionDismiss)).perform(scrollTo(), click())
            onView(withId(R.id.buttonSubmitConclusion)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(allOf(withId(R.id.buttonTabClosed), isDisplayingAtLeast(90)))
            onView(withId(R.id.buttonTabClosed)).perform(click())
            waitFor(withText("UI Local Report"))
            val dismissed = firestore.document("reports/ui-report").get().await()
            assertEquals("DISMISSED", dismissed.getString("status"))
            assertEquals("NONE", dismissed.getString("action"))
            assertEquals("admin-local", dismissed.getString("handledBy"))
            assertTrue(dismissed.get("handledAt") != null)
            onView(withId(R.id.tab_admin_users)).perform(click())
            waitFor(withId(R.id.inputUserSearch))
            onView(withId(R.id.inputUserSearch)).perform(replaceText("ui-player@example.test"), pressImeActionButton(), closeSoftKeyboard())
            val ownerRow = applicantRow(R.string.admin_user_tag_owner)
            waitFor(ownerRow)
            screenshot("07-users-search")
            onView(ownerRow).perform(click())
            waitFor(withText(R.string.admin_user_detail_title))
            screenshot("08-user-detail")
            androidx.test.espresso.Espresso.pressBack()
            onView(withId(R.id.tab_admin_tools)).perform(click())
            waitFor(withId(R.id.chipCategoryAmenities))
            onView(withId(R.id.chipCategoryAmenities)).perform(click())
            waitFor(withText("UI Local Amenity"))
            assertAmenityHint()
            screenshot("10-amenities")
            onView(withId(R.id.inputAddCategory)).perform(scrollTo(), replaceText("UI Added Amenity"), closeSoftKeyboard())
            onView(withId(R.id.buttonAddCategory)).perform(scrollTo(), click())
            waitFor(withText("UI Added Amenity"))
            assertTrue(firestore.collection("districts").whereEqualTo("name", "UI Added Amenity").get().await().isEmpty)
            val fixtureAmenityName = allOf(withId(R.id.textCategoryName), withText("UI Local Amenity"))
            waitFor(fixtureAmenityName)
            onView(fixtureAmenityName).perform(click())
            onView(withText(R.string.admin_category_disable)).perform(click())
            val disabledAmenity = allOf(fixtureAmenityName, hasSibling(withText(R.string.admin_category_disabled)))
            waitFor(disabledAmenity)
            assertEquals(false, firestore.document("amenities/ui-amenity").get().await().getBoolean("isActive"))
            onView(disabledAmenity).perform(click())
            onView(withText(R.string.admin_category_enable)).perform(click())
            waitFor(allOf(fixtureAmenityName, org.hamcrest.Matchers.not(hasSibling(withText(R.string.admin_category_disabled)))))
            for (kind in AdminCategoryKind.entries) {
                val id = if (kind == AdminCategoryKind.DISTRICTS) "ui-district" else "ui-amenity"
                val row = tools.getCategories(kind).getOrThrow().first { it.id == id }
                assertEquals(kind, row.kind)
                tools.saveDistrict(row.copy(name = row.name + " edited")).getOrThrow()
                assertEquals(row.name + " edited", firestore.collection(kind.collection).document(id).get().await().getString("name"))
                tools.saveDistrict(row).getOrThrow()
            }
            onView(withId(R.id.cardNavBroadcast)).perform(scrollTo(), click())
            waitFor(withId(R.id.inputBroadcastTitle))
            onView(withId(R.id.inputBroadcastTitle)).perform(replaceText("UI local broadcast"), closeSoftKeyboard())
            onView(withId(R.id.inputBroadcastBody)).perform(replaceText("Local only"), closeSoftKeyboard())
            screenshot("11-broadcast")
            onView(withId(R.id.buttonSendBroadcast)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(allOf(withId(R.id.inputBroadcastTitle), withText("")))
            val inbox = firestore.collection("users/admin-local/notifications")
                .whereEqualTo("type", "SYSTEM").whereEqualTo("title", "UI local broadcast")
                .get(com.google.firebase.firestore.Source.SERVER).await()
            assertTrue(inbox.documents.any { it.getString("body") == "Local only" })
            androidx.test.espresso.Espresso.pressBack()
            waitFor(withId(R.id.cardNavVouchers))
            onView(withId(R.id.chipCategoryAmenities)).check(matches(isChecked()))
            assertAmenityHint()
            onView(withId(R.id.cardNavVouchers)).perform(scrollTo(), click())
            waitFor(withId(R.id.inputVoucherCode))
            screenshot("12-voucher-form")
            onView(withId(R.id.inputVoucherPerUserLimit)).perform(scrollTo())
            screenshot("12-voucher-validation-fields")
            val code = "UI" + java.util.UUID.randomUUID().toString().take(8).uppercase()
            fun enterVoucherValue(id: Int, value: String) {
                onView(withId(id)).perform(scrollTo(), replaceText(value), closeSoftKeyboard())
            }
            enterVoucherValue(R.id.inputVoucherCode, code)
            onView(withId(R.id.switchVoucherPercent)).perform(scrollTo(), click())
            enterVoucherValue(R.id.inputVoucherDiscount, "10")
            enterVoucherValue(R.id.inputVoucherMaxDiscount, "50000")
            enterVoucherValue(R.id.inputVoucherMinOrder, "100000")
            enterVoucherValue(R.id.inputVoucherValidFrom, "2026-11-28T00:00:00+07:00")
            enterVoucherValue(R.id.inputVoucherValidTo, "2027-11-28T00:00:00+07:00")
            enterVoucherValue(R.id.inputVoucherUsageLimit, "10")
            enterVoucherValue(R.id.inputVoucherPerUserLimit, "1")
            onView(withId(R.id.buttonCreateVoucher)).perform(scrollTo(), click())
            waitFor(allOf(withId(R.id.inputVoucherCode), withText("")))
            val saved = firestore.document("systemVouchers/$code").get(com.google.firebase.firestore.Source.SERVER).await()
            assertEquals("PERCENT", saved.getString("type"))
            assertEquals(50000L, saved.getLong("maxDiscount"))
            assertEquals(0L, saved.getLong("usedCount"))
            assertTrue(saved.getTimestamp("validFrom") != null)
            assertTrue(saved.getTimestamp("validTo") != null)
            androidx.test.espresso.Espresso.pressBack()
            onView(withId(R.id.buttonManageVenues)).perform(scrollTo(), click())
            waitFor(withId(R.id.inputVenueSearch))
            onView(withId(R.id.inputVenueSearch)).perform(replaceText("ui-application"), closeSoftKeyboard())
            onView(withId(R.id.buttonSearchVenue)).perform(click())
            waitFor(withId(R.id.buttonLockVenue))
            onView(withId(R.id.buttonVenueStats)).perform(scrollTo(), click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(withText(org.hamcrest.Matchers.containsString("Số đơn đặt sân · 2")))
            screenshot("09-venue-stats")
            onView(withId(R.id.buttonVenueStats)).perform(scrollTo(), click())
            val noStatsDay = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).minusDays(2)
            onView(isAssignableFrom(android.widget.DatePicker::class.java)).perform(object : ViewAction {
                override fun getConstraints(): Matcher<View> = isAssignableFrom(android.widget.DatePicker::class.java)
                override fun getDescription() = "Select a day without a dailyStats snapshot"
                override fun perform(uiController: UiController, view: View) {
                    (view as android.widget.DatePicker).updateDate(noStatsDay.year, noStatsDay.monthValue - 1, noStatsDay.dayOfMonth)
                }
            })
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(withText(org.hamcrest.Matchers.containsString("Chưa có số liệu cơ sở ngày")))
            screenshot("09-venue-stats-empty")
            onView(withId(R.id.buttonLockVenue)).perform(scrollTo(), click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(withId(R.id.buttonUnlockActive))
            onView(withId(R.id.buttonUnlockActive)).perform(scrollTo(), click())
            waitFor(withId(R.id.buttonConfirmUnlock))
            screenshot("09-venue-unlock")
            onView(withId(R.id.radioOptionActive)).perform(click())
            onView(withId(R.id.buttonConfirmUnlock)).perform(click())
            waitFor(withId(R.id.buttonLockVenue))

            androidx.test.espresso.Espresso.pressBack()
            onView(withId(R.id.tab_admin_users)).perform(click())
            waitFor(withId(R.id.inputUserSearch))
            onView(withId(R.id.inputUserSearch)).perform(replaceText("ui-player@example.test"), pressImeActionButton(), closeSoftKeyboard())
            waitFor(ownerRow)
            onView(ownerRow).perform(click())
            waitFor(withText(R.string.admin_user_detail_title))
            onView(withId(android.R.id.button1)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            val lockedRow = applicantRow(R.string.admin_user_tag_locked)
            waitFor(lockedRow)
            assertEquals("LOCKED", firestore.document("users/ui-player").get().await().getString("accountStatus"))
            onView(lockedRow).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            onView(withId(android.R.id.button1)).perform(click())
            waitFor(ownerRow)
            onView(ownerRow).perform(click())
            onView(withId(android.R.id.button3)).perform(click())
            waitFor(withId(R.id.inputRevokeReason))
            onView(withId(R.id.inputRevokeReason)).perform(replaceText("Lý do kiểm thử"), closeSoftKeyboard())
            onView(withId(R.id.buttonConfirmRevoke)).perform(click())
            val applicant = kotlinx.coroutines.withTimeout(15_000) {
                val ref = firestore.document("users/ui-player")
                var snapshot = ref.get(com.google.firebase.firestore.Source.SERVER).await()
                while (snapshot.getString("role") != "PLAYER") {
                    kotlinx.coroutines.delay(100)
                    snapshot = ref.get(com.google.firebase.firestore.Source.SERVER).await()
                }
                snapshot
            }
            assertEquals("PLAYER", applicant.getString("role"))
            assertEquals("NONE", applicant.getString("ownerStatus"))
            assertEquals("Lý do kiểm thử", applicant.getString("ownerRevokedReason"))
            assertEquals("APPROVED", firestore.document("ownerApplications/ui-application").get().await().getString("status"))
            assertEquals("ACTIVE", firestore.document("venues/ui-application").get().await().getString("status"))
        }
        auth.signOut()
        val affected = auth.signInWithEmailAndPassword("ui-player@example.test", "Test123456").await().user!!
        assertEquals("PLAYER", affected.getIdToken(true).await().claims["appRole"])
        val notices = firestore.collection("users/ui-player/notifications").get(com.google.firebase.firestore.Source.SERVER).await()
        assertTrue(notices.documents.any { it.getString("type") == "OWNER_APPROVED" })
        assertTrue(notices.documents.any { it.getString("type") == "OWNER_REVOKED" })
        auth.signOut()
    }

    @Test fun rejectApplicationAndExitWhenAdminProfileIsRemoved() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        auth.signInWithEmailAndPassword("admin-expiring@example.test", "Test123456").await()
        val variant = InstrumentationRegistry.getArguments().getString("captureVariant").orEmpty()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                if (variant.contains("dark")) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            )
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(withId(R.id.cardPendingApplications))
            onView(withId(R.id.cardPendingApplications)).perform(click())
            waitFor(withText("UI Reject Venue"))
            val started = android.os.SystemClock.elapsedRealtime()
            onView(withText("UI Reject Venue")).perform(click())
            waitFor(allOf(withId(R.id.buttonReject), isEnabled()))
            onView(withId(R.id.buttonReject)).perform(click())
            waitFor(withId(R.id.inputRejectReason))
            onView(withId(R.id.inputRejectReason)).perform(replaceText("Giấy tờ cần bổ sung"), closeSoftKeyboard())
            onView(withId(R.id.buttonConfirmReject)).perform(click())
            waitFor(withId(R.id.chipRejected))
            val elapsed = android.os.SystemClock.elapsedRealtime() - started
            android.util.Log.i("AdminAcceptance", "Reject elapsedMs=$elapsed")
            assertTrue(elapsed <= 120_000)
            val applicant = firestore.document("users/ui-reject").get(com.google.firebase.firestore.Source.SERVER).await()
            val reviewed = firestore.document("ownerApplications/00000000-0000-4000-8000-000000000120")
                .get(com.google.firebase.firestore.Source.SERVER).await()
            assertEquals("REJECTED", reviewed.getString("status"))
            assertEquals("Giấy tờ cần bổ sung", reviewed.getString("rejectReason"))
            assertEquals("PLAYER", applicant.getString("role"))
            assertEquals("REJECTED", applicant.getString("ownerStatus"))
            onView(withId(R.id.chipRejected)).perform(click())
            waitFor(withText("UI Reject Venue"))
            screenshot("04-rejected")

            com.example.booking_app.testing.EmulatorAdmin("demo-admin-repair", "127.0.0.1:18080")
                .delete("users/admin-expiring")
            kotlinx.coroutines.withTimeout(15_000) {
                session.sessionState.first { it is com.example.booking_app.core.session.SessionState.SignedOut }
            }
            onView(withId(R.id.tab_admin_reports)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist())
        }
        auth.signOut()
        val applicant = auth.signInWithEmailAndPassword("ui-reject@example.test", "Test123456").await().user!!
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.accountAvatar))
                onView(withId(R.id.accountAvatar)).perform(click())
                waitFor(allOf(withId(R.id.ownerBody), withText(org.hamcrest.Matchers.containsString("Giấy tờ cần bổ sung"))))
                val inbox = firestore.collection("users/ui-reject/notifications")
                    .whereEqualTo("type", "OWNER_REJECTED")
                    .get(com.google.firebase.firestore.Source.SERVER).await()
                assertTrue(inbox.documents.any { it.getString("body").orEmpty().contains("Giấy tờ cần bổ sung") })
                onView(withId(R.id.ownerActionButton)).perform(scrollTo(), click())
                val venueName = allOf(withId(R.id.venueName), withText("UI Reject Venue"), isEnabled())
                waitFor(venueName)
                onView(withId(R.id.venueName))
                    .perform(scrollTo(), replaceText("UI Venue Updated After Rejection"), closeSoftKeyboard())
                onView(withId(R.id.reviewButton)).perform(click())
                waitFor(withId(R.id.submitButton))
                onView(withId(R.id.submitButton)).perform(click())
                waitFor(allOf(withId(R.id.statusAction), withText(R.string.owner_continue_player)))
                onView(withId(R.id.rejectReason)).check(matches(org.hamcrest.Matchers.not(isDisplayed())))
                val application = firestore.document("ownerApplications/00000000-0000-4000-8000-000000000120")
                    .get(com.google.firebase.firestore.Source.SERVER).await()
                assertEquals("PENDING", application.getString("status"))
                assertEquals(null, application.getString("rejectReason"))
                assertEquals("UI Venue Updated After Rejection", application.getString("venueDraft.name"))
                assertEquals("PLAYER", applicant.getIdToken(true).await().claims["appRole"])
                screenshot("15-applicant-resubmitted")
            }
        } finally {
            auth.signOut()
        }
    }

    private fun applicantRow(statusLabel: Int): Matcher<View> = allOf(
        withId(R.id.layoutUserItem),
        hasDescendant(allOf(withId(R.id.textUserContact), withText(org.hamcrest.Matchers.containsString("ui-player@example.test")))),
        hasDescendant(allOf(withId(R.id.textUserTag), withText(statusLabel), isDisplayed())),
    )

    @Test fun paginateRejectedQueueAndModerateStaleVenues() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val variant = InstrumentationRegistry.getArguments().getString("captureVariant").orEmpty()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
                if (variant.contains("dark")) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            )
        }
        auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.cardPendingApplications))
                onView(withId(R.id.cardPendingApplications)).perform(click())
                onView(withId(R.id.chipRejected)).perform(click())
                val queue = withId(R.id.recyclerApplications)
                waitFor(allOf(queue, queueRows(30..30)))
                onView(queue).perform(scrollQueueTo(29))
                waitFor(allOf(queue, queueRows(31..32)))
                onView(queue).perform(scrollQueueTo())
                waitFor(withText("UI Page Venue 31"))
                onView(withText("UI Page Venue 31")).check(matches(isDisplayed()))
                screenshot("13-queue-second-page")

                onView(withId(R.id.tab_admin_reports)).perform(click())
                fun openReport(label: String) {
                    waitFor(withText(label))
                    onView(withText(label)).perform(click())
                    waitFor(withId(R.id.radioActionTarget))
                }
                fun confirmTargetAction() {
                    onView(withId(R.id.radioActionTarget)).perform(scrollTo(), click())
                    onView(withId(R.id.buttonSubmitConclusion)).perform(click())
                    onView(withId(android.R.id.button1)).perform(click())
                }
                suspend fun report(id: String) = firestore.document("reports/ui-report-$id")
                    .get(com.google.firebase.firestore.Source.SERVER).await()

                openReport("UI Resolve Venue Report")
                waitFor(withText("UI Report Target"))
                confirmTargetAction()
                waitFor(withId(R.id.buttonTabClosed))
                val resolved = report("resolve")
                assertEquals("RESOLVED", resolved.getString("status"))
                assertEquals("LOCK_VENUE", resolved.getString("action"))
                assertEquals("admin-local", resolved.getString("handledBy"))
                assertTrue(resolved.getTimestamp("handledAt") != null)
                assertEquals("LOCKED", firestore.document("venues/ui-report-venue")
                    .get(com.google.firebase.firestore.Source.SERVER).await().getString("status"))

                for ((id, label, targetLabel, message) in listOf(
                    ModerationConflict("missing", "UI Missing Venue Report", "UI Missing Target",
                        "Đối tượng báo cáo không còn tồn tại"),
                    ModerationConflict("changed", "UI Deleted Venue Report", "UI Deleted Target",
                        "Đối tượng báo cáo đã bị xóa hoặc đang được xóa"),
                )) {
                    openReport(label)
                    waitFor(withText(targetLabel))
                    val emulator = com.example.booking_app.testing.EmulatorAdmin("demo-admin-repair", "127.0.0.1:18080")
                    if (id == "missing") {
                        emulator.delete("venues/ui-missing-venue")
                    } else {
                        emulator.put("venues/ui-deleted-venue", mapOf("name" to targetLabel, "status" to "DELETED"))
                    }
                    confirmTargetAction()
                    waitFor(withText(message))
                    waitFor(withText(R.string.admin_report_target_unavailable))
                    onView(withId(R.id.radioActionTarget)).check(matches(org.hamcrest.Matchers.not(isDisplayed())))
                    assertEquals("OPEN", report(id).getString("status"))
                    onView(withId(R.id.radioActionDismiss)).perform(scrollTo(), click())
                    onView(withId(R.id.buttonSubmitConclusion)).perform(click())
                    onView(withId(android.R.id.button1)).perform(click())
                    waitFor(withId(R.id.buttonTabClosed))
                    val dismissed = report(id)
                    assertEquals("DISMISSED", dismissed.getString("status"))
                    assertEquals("NONE", dismissed.getString("action"))
                    assertTrue(dismissed.getTimestamp("handledAt") != null)
                }
                onView(withId(R.id.buttonTabClosed)).perform(click())
                waitFor(withText("UI Deleted Venue Report"))
                screenshot("14-moderation-conflicts-completed")
            }
        } finally {
            auth.signOut()
        }
    }

    @Test fun moderatesSupportedTargetsAndRecoversAccountLock() = runBlocking {
        hilt.inject()
        assertEquals("demo-admin-repair", auth.app.options.projectId)
        val source = com.google.firebase.firestore.Source.SERVER
        val emulator = com.example.booking_app.testing.EmulatorAdmin("demo-admin-repair", "127.0.0.1:18080")
        val run = java.util.UUID.randomUUID().toString()
        val email = "ui-moderation-$run@example.test"
        val uid = auth.createUserWithEmailAndPassword(email, "Test123456").await().user!!.uid
        val group = "groups/ui-$run"
        val post = "$group/posts/first"
        val parentPost = "$group/posts/second"
        val message = "chats/ui-$run/messages/first"
        val review = "reviews/ui-$run"
        val dropIn = "dropInSessions/ui-$run"
        val user = "users/$uid"
        val cases = listOf(
            ModerationTarget("POST", post, "HIDE_CONTENT", "HIDDEN"),
            ModerationTarget("POST", parentPost, "LOCK_GROUP", "VISIBLE", group),
            ModerationTarget("MESSAGE", message, "HIDE_CONTENT", "HIDDEN"),
            ModerationTarget("REVIEW", review, "HIDE_CONTENT", "HIDDEN"),
            ModerationTarget("GROUP", "groups/ui-direct-$run", "LOCK_GROUP", "LOCKED"),
            ModerationTarget("DROP_IN", dropIn, "NONE", "OPEN"),
        )
        emulator.put(group, mapOf("status" to "ACTIVE", "name" to "Demo parent"))
        emulator.put(user, mapOf("role" to "PLAYER", "accountStatus" to "LOCKED", "displayName" to "Demo report account"))
        val closedUserReport = "reports/ui-sync-$run"
        fun reportFields(type: String, path: String, label: String) = mapOf(
            "targetType" to type, "targetPath" to path, "reason" to label,
            "reporterId" to "ui-player", "createdAt" to java.time.Instant.now().plusSeconds(86400).toString(),
        )
        auth.signInWithEmailAndPassword("admin-local@example.test", "Test123456").await()
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor(withId(R.id.tab_admin_reports))
                onView(withId(R.id.tab_admin_reports)).perform(click())
                emulator.put(closedUserReport, reportFields("USER", user, "Demo sync account") +
                    mapOf("status" to "RESOLVED", "action" to "LOCK_USER", "handledBy" to "admin-local"))
                onView(withId(R.id.buttonTabClosed)).perform(click())
                openModerationReport("Demo sync account")
                waitFor(withText("Demo report account"))
                onView(withId(R.id.buttonSubmitConclusion)).check(matches(withText(R.string.admin_report_sync_account)))
                screenshot("23-report-account-auth-sync")
                onView(withId(R.id.buttonSubmitConclusion)).perform(click())
                waitFor(withId(R.id.buttonTabClosed))
                assertEquals("LOCKED", firestore.document(user).get(source).await().getString("accountStatus"))
                assertEquals("LOCK_USER", firestore.document(closedUserReport).get(source).await().getString("action"))
                onView(withId(R.id.buttonTabOpen)).perform(click())
                for ((index, target) in cases.withIndex()) {
                    val report = "reports/ui-moderation-$run-$index"
                    val label = "Demo moderation ${target.type} ${target.action}"
                    val title = "Demo target $index"
                    val initialStatus = when (target.type) {
                        "GROUP" -> "ACTIVE"
                        "DROP_IN" -> "OPEN"
                        else -> "VISIBLE"
                    }
                    emulator.put(target.path, mapOf("status" to initialStatus, "name" to title, "text" to "Demo target text"))
                    emulator.put(report, reportFields(target.type, target.path, label) +
                        mapOf("status" to "OPEN", "action" to "NONE"))
                    openModerationReport(label)
                    waitFor(withText(title))
                    val radio = if (target.action == "NONE") R.id.radioActionDismiss else R.id.radioActionTarget
                    onView(withId(radio)).perform(scrollTo(), click())
                    onView(withId(R.id.buttonSubmitConclusion)).perform(click())
                    if (target.type == "POST") {
                        val choice = if (target.action == "HIDE_CONTENT") R.string.admin_report_action_hide_post
                            else R.string.admin_report_action_lock_group
                        onView(withText(choice)).perform(click())
                    }
                    onView(withId(android.R.id.button1)).perform(click())
                    waitFor(withId(R.id.buttonTabClosed))
                    val outcome = firestore.document(report).get(source).await()
                    assertEquals(if (target.action == "NONE") "DISMISSED" else "RESOLVED", outcome.getString("status"))
                    assertEquals(target.action, outcome.getString("action"))
                    assertEquals("admin-local", outcome.getString("handledBy"))
                    assertTrue(outcome.getTimestamp("handledAt") != null)
                    val updated = firestore.document(target.path).get(source).await()
                    assertEquals(target.status, updated.getString("status"))
                    if (target.type == "MESSAGE") assertEquals("", updated.getString("text"))
                    target.parent?.let { assertEquals("LOCKED", firestore.document(it).get(source).await().getString("status")) }
                }
            }
            val denied = runCatching { auth.signInWithEmailAndPassword(email, "Test123456").await() }.exceptionOrNull()
            assertEquals("ERROR_USER_DISABLED", (denied as? com.google.firebase.auth.FirebaseAuthException)?.errorCode)
            auth.signInWithEmailAndPassword("ui-reject@example.test", "Test123456").await()
            for (path in listOf(post, message, review, user)) {
                val deniedRead = runCatching { firestore.document(path).get(source).await() }.exceptionOrNull()
                assertEquals(
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    (deniedRead as? com.google.firebase.firestore.FirebaseFirestoreException)?.code,
                )
            }
        } finally {
            auth.signOut()
            cases.forEachIndexed { index, target ->
                emulator.delete(target.path)
                emulator.delete("reports/ui-moderation-$run-$index")
            }
            emulator.delete(closedUserReport)
            emulator.delete(group)
            emulator.delete(user)
        }
    }

    private fun openModerationReport(reason: String) {
        val recycler = withId(R.id.recyclerReports)
        val hasReport = object : org.hamcrest.TypeSafeMatcher<View>() {
            override fun describeTo(description: org.hamcrest.Description) {
                description.appendText("report queue containing $reason")
            }

            override fun matchesSafely(view: View): Boolean {
                val adapter = (view as? androidx.recyclerview.widget.RecyclerView)?.adapter
                    as? com.example.booking_app.feature.admin.ui.AdminReportAdapter
                return adapter?.currentList?.any { it.reason == reason } == true
            }
        }
        waitFor(allOf(recycler, hasReport))
        onView(recycler).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isAssignableFrom(androidx.recyclerview.widget.RecyclerView::class.java)
            override fun getDescription() = "Scroll to report $reason"
            override fun perform(uiController: UiController, view: View) {
                val list = view as androidx.recyclerview.widget.RecyclerView
                val adapter = list.adapter as com.example.booking_app.feature.admin.ui.AdminReportAdapter
                val position = adapter.currentList.indexOfFirst { it.reason == reason }
                check(position >= 0)
                (list.layoutManager as androidx.recyclerview.widget.LinearLayoutManager)
                    .scrollToPositionWithOffset(position, 0)
                uiController.loopMainThreadUntilIdle()
            }
        })
        val card = allOf(withId(R.id.cardReport), hasDescendant(withText(reason)))
        waitFor(allOf(card, isCompletelyDisplayed()))
        onView(card).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isDisplayed()
            override fun getDescription() = "Open the selected report card"
            override fun perform(uiController: UiController, view: View) {
                check(view.performClick())
            }
        })
    }

    private data class ModerationTarget(
        val type: String,
        val path: String,
        val action: String,
        val status: String,
        val parent: String? = null,
    )

    private data class ModerationConflict(
        val id: String,
        val label: String,
        val targetLabel: String,
        val message: String,
    )

    private fun scrollQueueTo(position: Int? = null) = object : ViewAction {
        override fun getConstraints(): Matcher<View> = isAssignableFrom(androidx.recyclerview.widget.RecyclerView::class.java)
        override fun getDescription() = "Scroll the application queue to ${position ?: "the last row"}"
        override fun perform(uiController: UiController, view: View) {
            val recycler = view as androidx.recyclerview.widget.RecyclerView
            recycler.smoothScrollToPosition(position ?: requireNotNull(recycler.adapter).itemCount - 1)
        }
    }

    private fun queueRows(counts: IntRange) = object : org.hamcrest.TypeSafeMatcher<View>() {
        override fun describeTo(description: org.hamcrest.Description) {
            description.appendText("application queue with $counts rows")
        }
        override fun matchesSafely(view: View): Boolean =
            (view as? androidx.recyclerview.widget.RecyclerView)?.adapter?.itemCount?.let { it in counts } == true
    }

    private fun waitForIntentCount(count: Int) {
        val end = System.currentTimeMillis() + 20000
        do {
            if (Intents.getIntents().count { it.action == Intent.ACTION_VIEW } >= count) return
            Thread.sleep(100)
        } while (System.currentTimeMillis() < end)
        throw AssertionError("Signed document intent did not arrive")
    }

    private fun waitFor(matcher: Matcher<View>) {
        onView(isRoot()).perform(object : ViewAction {
            override fun getConstraints(): Matcher<View> = isRoot()
            override fun getDescription() = "Wait for local backend UI: $matcher"
            override fun perform(uiController: UiController, view: View) {
                val end = System.currentTimeMillis() + 25000
                do {
                    if (TreeIterables.breadthFirstViewTraversal(view).any { matcher.matches(it) && it.isShown }) return
                    uiController.loopMainThreadForAtLeast(100)
                } while (System.currentTimeMillis() < end)
                throw AssertionError("Missing local UI: $matcher")
            }
        })
    }

    private fun assertAmenityHint() {
        onView(withId(R.id.layoutAddCategory)).check { view, error ->
            if (error != null) throw error
            assertEquals(view.context.getString(R.string.admin_tools_category_add_amenity_hint),
                (view as com.google.android.material.textfield.TextInputLayout).hint.toString())
        }
    }

    private fun screenshot(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        // Let transient success toasts expire so comparison images show the controls.
        android.os.SystemClock.sleep(3600)
        val suffix = InstrumentationRegistry.getArguments().getString("captureVariant") ?: "phone-light"
        val directory = File(instrumentation.targetContext.getExternalFilesDir(null), "admin-validation/$suffix").apply { mkdirs() }
        instrumentation.uiAutomation.takeScreenshot().let { bitmap ->
            File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
