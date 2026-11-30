package com.example.booking_app.feature.admin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.session.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Đăng xuất cho giao diện quản trị: `nav_admin` không include `nav_account`, nên nút đăng xuất nằm ở tab Công cụ.
 * `MainActivity` tự đưa về chế độ khách khi `sessionState` thành `SignedOut`, như ở màn Tài khoản.
 */
@HiltViewModel
class AdminSessionViewModel @Inject constructor(
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _isSigningOut = MutableStateFlow(false)
    val isSigningOut: StateFlow<Boolean> = _isSigningOut.asStateFlow()

    /** Gọi `SessionManager.signOut()` đúng một lần dù bấm lặp. */
    fun signOut() {
        if (_isSigningOut.value) return
        _isSigningOut.value = true
        viewModelScope.launch {
            try {
                sessionManager.signOut()
            } finally {
                _isSigningOut.value = false
            }
        }
    }
}
