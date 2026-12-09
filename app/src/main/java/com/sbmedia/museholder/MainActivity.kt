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
import com.sbmedia.museholder.api.Account
import com.sbmedia.museholder.api.AccountStore
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
import com.sbmedia.museholder.api.Room
import com.sbmedia.museholder.ui.AuthScreen
import com.sbmedia.museholder.ui.ChatScreen
import com.sbmedia.museholder.ui.ChatViewModel
import com.sbmedia.museholder.ui.MuseHolderTheme
import com.sbmedia.museholder.ui.RoomListScreen
import com.sbmedia.museholder.ui.RoomsViewModel
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    /** Layar masuk; [addAccount] = tambah akun baru di samping akun yang sudah ada. */
    data class Auth(val addAccount: Boolean = false) : Screen
    data object Rooms : Screen
    data class Chat(val room: Room) : Screen
}

class AppViewModel(private val accounts: AccountStore) : ViewModel() {
    var screen by mutableStateOf<Screen>(Screen.Loading)
        private set
    var savedAccounts by mutableStateOf<List<Account>>(accounts.accounts)
        private set
    var activeAccount by mutableStateOf<Account?>(accounts.active)
        private set
    var authBusy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set

    val token: String? get() = activeAccount?.token
    val userName: String get() = activeAccount?.name ?: ""

    init {
        checkSession()
    }

    private fun syncFromStore() {
        savedAccounts = accounts.accounts
        activeAccount = accounts.active
    }

    /**
     * Verifikasi token akun aktif lewat /auth/me. Bila token mati, akun itu
     * dihapus dan dicoba akun berikutnya (bila ada); bila tidak ada akun
     * yang valid, kembali ke layar masuk.
     */
    fun checkSession() {
        viewModelScope.launch {
            while (true) {
                val acc = accounts.active
                if (acc == null) {
                    syncFromStore()
                    screen = Screen.Auth(false)
                    return@launch
                }
                try {
                    val me = ApiClient.me(acc.token)
                    accounts.updateProfile(acc.id, me.name, me.email)
                    syncFromStore()
                    screen = Screen.Rooms
                    return@launch
                } catch (_: Exception) {
                    accounts.remove(acc.id)
                    syncFromStore()
                    // Ulangi dengan akun berikutnya (bila ada).
                }
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            authBusy = true
            authError = null
            try {
                val r = ApiClient.login(email, password)
                val added = accounts.addOrUpdate(r)
                if (added == null) {
                    authError = "Maksimal ${accounts.maxAccounts} akun — hapus satu akun dulu"
                } else {
                    syncFromStore()
                    screen = Screen.Rooms
                }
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
                val added = accounts.addOrUpdate(r)
                if (added == null) {
                    authError = "Maksimal ${accounts.maxAccounts} akun — hapus satu akun dulu"
                } else {
                    syncFromStore()
                    screen = Screen.Rooms
                }
            } catch (e: ApiException) {
                authError = e.message ?: "Gagal daftar"
            } catch (_: Exception) {
                authError = "Tidak bisa terhubung ke server"
            } finally {
                authBusy = false
            }
        }
    }

    /** Ganti akun aktif, lalu verifikasi tokennya (bila mati, akun itu dihapus). */
    fun switchAccount(id: String) {
        if (id == activeAccount?.id) return
        if (!accounts.switchTo(id)) return
        syncFromStore()
        screen = Screen.Loading
        checkSession()
    }

    /** Buka layar masuk dalam mode tambah akun. */
    fun addAccount() {
        authError = null
        screen = Screen.Auth(addAccount = true)
    }

    /** Batal tambah akun — kembali ke daftar room (bila ada akun aktif). */
    fun cancelAddAccount() {
        screen = if (activeAccount != null) Screen.Rooms else Screen.Auth(false)
    }

    /** Hapus satu akun (logout best-effort di server). Akun lain jadi aktif bila ada. */
    fun removeAccount(id: String) {
        val acc = savedAccounts.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { ApiClient.logout(acc.token) }
        accounts.remove(id)
        syncFromStore()
        screen = if (activeAccount != null) Screen.Rooms else Screen.Auth(false)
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
        val store = AccountStore(this)
        setContent {
            MuseHolderTheme {
                val vm: AppViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            AppViewModel(store) as T
                    }
                )
                when (val s = vm.screen) {
                    Screen.Loading -> LoadingScreen()
                    is Screen.Auth -> AuthScreen(
                        busy = vm.authBusy,
                        error = vm.authError,
                        isAddAccount = s.addAccount,
                        showCancel = s.addAccount && vm.activeAccount != null,
                        onCancelAdd = { vm.cancelAddAccount() },
                        onLogin = { email, password -> vm.login(email, password) },
                        onRegister = { name, email, password -> vm.register(name, email, password) }
                    )
                    Screen.Rooms -> {
                        val acc = vm.activeAccount
                        if (acc == null) {
                            LoadingScreen()
                        } else {
                            // ViewModel di-key oleh id akun aktif supaya ganti
                            // akun selalu membuat ViewModel baru dengan token baru.
                            val roomsVm: RoomsViewModel = viewModel(
                                key = "rooms-${acc.id}",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        RoomsViewModel(acc.token) as T
                                }
                            )
                            RoomListScreen(
                                vm = roomsVm,
                                userName = vm.userName,
                                accounts = vm.savedAccounts,
                                activeAccountId = acc.id,
                                onOpenRoom = { vm.openRoom(it) },
                                onSwitchAccount = { vm.switchAccount(it) },
                                onAddAccount = { vm.addAccount() },
                                onRemoveAccount = { vm.removeAccount(it) }
                            )
                        }
                    }
                    is Screen.Chat -> {
                        val acc = vm.activeAccount
                        if (acc == null) {
                            LoadingScreen()
                        } else {
                            val chatVm: ChatViewModel = viewModel(
                                key = "chat-${acc.id}-${s.room.id}",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ChatViewModel(acc.token, s.room, acc.name) as T
                                }
                            )
                            ChatScreen(
                                vm = chatVm,
                                room = s.room,
                                userName = acc.name,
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
