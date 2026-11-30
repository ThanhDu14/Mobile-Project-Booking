package com.example.booking_app.feature.admin

import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.booking_app.feature.admin.data.AdminToolsRepositoryImpl
import com.example.booking_app.feature.admin.domain.model.AdminCategoryKind
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.QuerySnapshot
import com.google.android.gms.tasks.Tasks
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminCategoryRoutingTest {
    @Test fun amenities_readTheirOwnCollection() = runTest {
        val firestore = mockk<FirebaseFirestore>()
        val collection = mockk<CollectionReference>()
        val snapshot = mockk<QuerySnapshot>()
        every { firestore.collection(any()) } returns collection
        every { collection.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(snapshot)
        every { snapshot.documents } returns emptyList()
        val session = mockk<SessionManager>()
        every { session.sessionState } returns MutableStateFlow(SessionState.SignedIn("admin", AppRole.ADMIN, true))
        val repository = AdminToolsRepositoryImpl(firestore, mockk(), mockk(), session, backgroundScope)
        assertTrue(repository.getCategories(AdminCategoryKind.AMENITIES).isSuccess)
        verify(exactly = 1) { firestore.collection("amenities") }
        verify(exactly = 0) { firestore.collection("districts") }
    }
}
