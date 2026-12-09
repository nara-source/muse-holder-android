package com.sbmedia.museholder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
import com.sbmedia.museholder.api.Room
import com.sbmedia.museholder.api.SessionStore
import com.sbmedia.museholder.ui.AuthScreen
import com.sbmedia.museholder.ui.ChatScreen
import com.sbmedia.museholder.ui.ChatViewModel
import com.sbmedia.museholder.ui.MuseHolderTheme
import com.sbmedia.museholder.ui.RoomListScreen
import com.sbmedia.museholder.ui.RoomsViewModel
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    data object Auth : Screen
    data object Rooms : Screen
    data class Chat(val room: Room) : Screen
}

class AppViewModel(private val session: SessionStore) : ViewModel() {
    var screen by mutableStateOf<Screen>(Screen.Loading)
        private set
    var userName by mutableStateOf(session.userName)
        private set
    var authBusy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set

    val token: String? get() = session.token

    init {
        checkSession()
    }

    fun checkSession() {
        val t = session.token
        if (t.isNullOrBlank()) {
            screen = Screen.Auth
            return
        }
        viewModelScope.launch {
            try {
                val me = ApiClient.me(t)
                session.userName = me.name
                session.userEmail = me.email
                session.userId = me.id
                userName = me.name
                screen = Screen.Rooms
            } catch (_: Exception) {
                session.clear()
                screen = Screen.Auth
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            authBusy = true
            authError = null
            try {
                val r = ApiClient.login(email, password)
                session.saveAuth(r)
                userName = r.user.name
                screen = Screen.Rooms
            } catch (e: ApiException) {
                authError = e.message ?: "Gagal masuk"
            } catch (_: Exception) {
                authError = "Tidak bisa terhubung ke server"
            } finally {
                authBusy = false
            }
        }
    }

    fun register(name: String, email: String, password: String) {
        viewModelScope.launch {
            authBusy = true
            authError = null
            try {
                val r = ApiClient.register(name, email, password)
                session.saveAuth(r)
                userName = r.user.name
                screen = Screen.Rooms
            } catch (e: ApiException) {
                authError = e.message ?: "Gagal daftar"
            } catch (_: Exception) {
                authError = "Tidak bisa terhubung ke server"
            } finally {
                authBusy = false
            }
        }
    }

    fun logout() {
        val t = session.token
        if (t != null) {
            viewModelScope.launch { ApiClient.logout(t) }
        }
        session.clear()
        userName = ""
        screen = Screen.Auth
    }

    fun openRoom(room: Room) {
        screen = Screen.Chat(room)
    }

    fun backToRooms() {
        screen = Screen.Rooms
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionStore(this)
        setContent {
            MuseHolderTheme {
                val vm: AppViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            AppViewModel(session) as T
                    }
                )
                when (val s = vm.screen) {
                    Screen.Loading -> LoadingScreen()
                    Screen.Auth -> AuthScreen(
                        busy = vm.authBusy,
                        error = vm.authError,
                        onLogin = { email, password -> vm.login(email, password) },
                        onRegister = { name, email, password -> vm.register(name, email, password) }
                    )
                    Screen.Rooms -> {
                        val token = vm.token
                        if (token == null) {
                            LoadingScreen()
                        } else {
                            val roomsVm: RoomsViewModel = viewModel(
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        RoomsViewModel(token) as T
                                }
                            )
                            RoomListScreen(
                                vm = roomsVm,
                                userName = vm.userName,
                                onOpenRoom = { vm.openRoom(it) },
                                onLogout = { vm.logout() }
                            )
                        }
                    }
                    is Screen.Chat -> {
                        val token = vm.token
                        if (token == null) {
                            LoadingScreen()
                        } else {
                            val chatVm: ChatViewModel = viewModel(
                                key = s.room.id,
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ChatViewModel(token, s.room, vm.userName) as T
                                }
                            )
                            ChatScreen(
                                vm = chatVm,
                                room = s.room,
                                userName = vm.userName,
                                onBack = { vm.backToRooms() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
