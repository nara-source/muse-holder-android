package com.sbmedia.museholder

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sbmedia.museholder.api.ApiClient
import com.sbmedia.museholder.api.ApiException
import com.sbmedia.museholder.api.InboxItem
import com.sbmedia.museholder.api.InboxLogic
import com.sbmedia.museholder.api.InboxReadStore
import com.sbmedia.museholder.api.MuseAccount
import com.sbmedia.museholder.api.MuseAccountStore
import com.sbmedia.museholder.api.Room
import com.sbmedia.museholder.api.RoomInboxData
import com.sbmedia.museholder.api.SessionStore
import com.sbmedia.museholder.ui.AccountsScreen
import com.sbmedia.museholder.ui.AddEditAccountScreen
import com.sbmedia.museholder.ui.AgentWorkspaceScreen
import com.sbmedia.museholder.ui.AuthScreen
import com.sbmedia.museholder.ui.ChatScreen
import com.sbmedia.museholder.ui.ChatViewModel
import com.sbmedia.museholder.ui.InboxScreen
import com.sbmedia.museholder.ui.LogoMonogram
import com.sbmedia.museholder.ui.LogoSizeSmall
import com.sbmedia.museholder.ui.MuseHolderTheme
import com.sbmedia.museholder.ui.RoomListScreen
import com.sbmedia.museholder.ui.RoomsViewModel
import com.sbmedia.museholder.ui.SettingsScreen
import kotlinx.coroutines.launch

enum class MainTab { ACCOUNTS, ROOMS, INBOX, SETTINGS }

sealed interface Screen {
    data object Loading : Screen
    data object Auth : Screen
    data class Main(val tab: MainTab) : Screen
    data class Chat(val room: Room) : Screen
    data class AddEdit(val accountId: String?) : Screen
    data class Workspace(val accountId: String) : Screen
}

class AppViewModel(
    private val session: SessionStore,
    private val museStore: MuseAccountStore,
    private val inboxRead: InboxReadStore,
    private val appContext: Context
) : ViewModel() {
    var screen by mutableStateOf<Screen>(Screen.Loading)
        private set
    var authBusy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set

    var token by mutableStateOf<String?>(null)
        private set
    var userId by mutableStateOf("")
        private set
    var userName by mutableStateOf("")
        private set
    var userEmail by mutableStateOf("")
        private set

    var museAccounts by mutableStateOf<List<MuseAccount>>(emptyList())
        private set
    var roomsData by mutableStateOf<List<RoomInboxData>>(emptyList())
        private set
    var inboxItems by mutableStateOf<List<InboxItem>>(emptyList())
        private set
    var inboxLoading by mutableStateOf(false)
        private set

    var serverStatus by mutableStateOf<String?>(null)
        private set
    var checkingServer by mutableStateOf(false)
        private set

    var accountBusy by mutableStateOf(false)
        private set
    var accountError by mutableStateOf<String?>(null)
        private set

    val unreadCount: Int get() = inboxItems.count { !it.read }
    val rooms: List<Room> get() = roomsData.map { it.room }

    init {
        checkSession()
    }

    private fun syncOwnerState() {
        token = session.token
        userId = session.userId
        userName = session.userName
        userEmail = session.userEmail
    }

    /** Verifikasi token pemilik lewat /auth/me; bila mati, kembali ke layar masuk. */
    fun checkSession() {
        viewModelScope.launch {
            val t = session.token
            if (t.isNullOrBlank()) {
                syncOwnerState()
                screen = Screen.Auth
                return@launch
            }
            try {
                val me = ApiClient.me(t)
                session.userName = me.name
                session.userEmail = me.email
                session.userId = me.id
                syncOwnerState()
                museAccounts = museStore.loadAll()
                screen = Screen.Main(MainTab.ACCOUNTS)
                refreshInboxData()
            } catch (_: Exception) {
                session.clear()
                syncOwnerState()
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
                syncOwnerState()
                museAccounts = museStore.loadAll()
                screen = Screen.Main(MainTab.ACCOUNTS)
                refreshInboxData()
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
                syncOwnerState()
                museAccounts = museStore.loadAll()
                screen = Screen.Main(MainTab.ACCOUNTS)
                refreshInboxData()
            } catch (e: ApiException) {
                authError = e.message ?: "Gagal daftar"
            } catch (_: Exception) {
                authError = "Tidak bisa terhubung ke server"
            } finally {
                authBusy = false
            }
        }
    }

    /** Keluar: hanya sesi PEMILIK yang dihapus — Akun Muse tetap tersimpan. */
    fun logout() {
        val t = token
        if (t != null) viewModelScope.launch { ApiClient.logout(t) }
        session.clear()
        syncOwnerState()
        screen = Screen.Auth
    }

    /** Hapus semua data lokal: sesi pemilik + Akun Muse + status baca inbox + foto avatar. */
    fun wipeAll() {
        session.clear()
        museStore.clearAll()
        inboxRead.clearAll()
        museAccounts = emptyList()
        roomsData = emptyList()
        inboxItems = emptyList()
        syncOwnerState()
        screen = Screen.Auth
    }

    // ---- Inbox (dihitung dari data server) ----

    fun refreshInboxData() {
        val t = token ?: return
        viewModelScope.launch {
            inboxLoading = true
            try {
                val rooms = ApiClient.listRooms(t)
                val data = rooms.map { room ->
                    val messages = try {
                        ApiClient.listMessages(t, room.id)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val tasks = try {
                        ApiClient.listTasks(t, room.id)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    RoomInboxData(room, messages, tasks)
                }
                roomsData = data
                recomputeInbox()
            } catch (_: Exception) {
                // Gagal total — data lama tetap tampil.
            } finally {
                inboxLoading = false
            }
        }
    }

    private fun recomputeInbox() {
        inboxItems = InboxLogic.computeInbox(
            roomsData, museAccounts, userName, inboxRead.readIds()
        )
    }

    fun markInboxRead(item: InboxItem) {
        inboxRead.markRead(item.id)
        inboxItems = inboxItems.map { if (it.id == item.id) it.copy(read = true) else it }
    }

    fun markAllInboxRead() {
        inboxRead.markAllRead(inboxItems.map { it.id })
        inboxItems = inboxItems.map { it.copy(read = true) }
    }

    // ---- Akun Muse ----

    /**
     * Simpan Akun Muse baru / edit. Sesudah simpan: sync ke server;
     * bila sync sukses, akun ditandai hasSession=true (Aktif).
     * [onSaved] dipanggil dengan akun hasil simpan (untuk dibuka workspace-nya).
     */
    fun saveAccount(
        existing: MuseAccount?,
        name: String,
        email: String,
        colorIndex: Int,
        avatarUri: Uri?,
        clearPhoto: Boolean,
        onSaved: (MuseAccount) -> Unit
    ) {
        viewModelScope.launch {
            accountBusy = true
            accountError = null
            try {
                val account: MuseAccount
                if (existing == null) {
                    val created = museStore.add(name, email, colorIndex)
                    if (created == null) {
                        accountError = "Maksimal 10 akun — hapus satu akun dulu"
                        return@launch
                    }
                    var path = ""
                    if (avatarUri != null) {
                        path = MuseAccountStore.saveAvatarFile(appContext, avatarUri, created.id) ?: ""
                        if (path.isNotBlank()) museStore.update(created.copy(avatarPath = path))
                    }
                    account = museStore.loadAll().firstOrNull { it.id == created.id } ?: created
                } else {
                    var path = if (clearPhoto) "" else existing.avatarPath
                    if (avatarUri != null) {
                        path = MuseAccountStore.saveAvatarFile(appContext, avatarUri, existing.id)
                            ?: existing.avatarPath
                    }
                    val updated = existing.copy(
                        name = name, email = email,
                        colorIndex = colorIndex, avatarPath = path
                    )
                    museStore.update(updated)
                    account = updated
                }
                val t = token
                if (t != null) {
                    try {
                        ApiClient.syncAccounts(t, museStore.loadAll())
                        museStore.setHasSession(account.id, true)
                    } catch (_: Exception) {
                        // Sync gagal — akun tetap tersimpan lokal, belum Aktif.
                    }
                }
                museAccounts = museStore.loadAll()
                recomputeInbox()
                onSaved(museAccounts.firstOrNull { it.id == account.id } ?: account)
            } finally {
                accountBusy = false
            }
        }
    }

    /** Hapus Akun Muse (lokal + server). Slot bebas dipakai akun baru. */
    fun deleteAccount(account: MuseAccount) {
        museStore.delete(account.id)
        museAccounts = museStore.loadAll()
        recomputeInbox()
        val t = token
        if (t != null) {
            viewModelScope.launch {
                try {
                    ApiClient.deleteServerAccount(t, account.id)
                } catch (_: Exception) {
                    // Hapus lokal sudah jalan; sync ulang terjadi saat simpan akun lain.
                }
            }
        }
    }

    /** "Keluar sesi": hasSession=false + lastActive=0, akun TETAP ada. Lalu sync ke server. */
    fun logoutSession(account: MuseAccount) {
        museStore.clearSessionFlags(account.id)
        museAccounts = museStore.loadAll()
        recomputeInbox()
        val t = token
        if (t != null) {
            viewModelScope.launch {
                try {
                    ApiClient.syncAccounts(t, museStore.loadAll())
                } catch (_: Exception) {
                    // Abaikan — status lokal sudah benar.
                }
            }
        }
    }

    /** Buka ruang kerja agent: perbarui lastActive + sync, lalu tampilkan workspace. */
    fun openWorkspace(account: MuseAccount) {
        museStore.touchOpened(account.id)
        museAccounts = museStore.loadAll()
        screen = Screen.Workspace(account.id)
        val t = token
        if (t != null) {
            viewModelScope.launch {
                try {
                    ApiClient.syncAccounts(t, museStore.loadAll())
                    // Sync sukses = akun terdaftar di server → Aktif lagi
                    // (termasuk sesudah "Keluar sesi").
                    museStore.setHasSession(account.id, true)
                    museAccounts = museStore.loadAll()
                } catch (_: Exception) {
                    // Abaikan — lastActive lokal sudah benar.
                }
            }
        }
        refreshInboxData()
    }

    // ---- Server (Pengaturan) ----

    fun checkServerHealth() {
        viewModelScope.launch {
            checkingServer = true
            try {
                val h = ApiClient.health()
                val version = h.optString("version")
                val store = h.optString("store")
                serverStatus = "Online" +
                    (if (version.isNotBlank()) " — v$version" else "") +
                    (if (store.isNotBlank()) " ($store)" else "")
            } catch (_: Exception) {
                serverStatus = "Tidak bisa terhubung"
            } finally {
                checkingServer = false
            }
        }
    }

    // ---- Navigasi ----

    fun goToTab(tab: MainTab) {
        screen = Screen.Main(tab)
    }

    fun backToMain(tab: MainTab = MainTab.ACCOUNTS) {
        screen = Screen.Main(tab)
    }

    fun openRoom(room: Room) {
        screen = Screen.Chat(room)
    }

    fun openAddAccount() {
        accountError = null
        screen = Screen.AddEdit(null)
    }

    fun openEditAccount(id: String) {
        accountError = null
        screen = Screen.AddEdit(id)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionStore(applicationContext)
        val museStore = MuseAccountStore(applicationContext)
        val inboxRead = InboxReadStore(applicationContext)
        val appContext = applicationContext
        setContent {
            MuseHolderTheme {
                val vm: AppViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            AppViewModel(session, museStore, inboxRead, appContext) as T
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
                    is Screen.Main -> MainScaffold(vm = vm, tab = s.tab)
                    is Screen.Chat -> {
                        val token = vm.token
                        if (token == null) {
                            LoadingScreen()
                        } else {
                            val chatVm: ChatViewModel = viewModel(
                                key = "chat-${s.room.id}",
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
                                isOwner = s.room.ownerId == vm.userId,
                                onBack = {
                                    vm.refreshInboxData()
                                    vm.backToMain(MainTab.ROOMS)
                                },
                                onDeleteRoom = {
                                    vm.refreshInboxData()
                                    vm.backToMain(MainTab.ROOMS)
                                }
                            )
                        }
                    }
                    is Screen.AddEdit -> {
                        val account = s.accountId?.let { id ->
                            vm.museAccounts.firstOrNull { it.id == id }
                        }
                        AddEditAccountScreen(
                            account = account,
                            busy = vm.accountBusy,
                            error = vm.accountError,
                            onSave = { name, email, colorIndex, uri, clearPhoto ->
                                vm.saveAccount(account, name, email, colorIndex, uri, clearPhoto) { saved ->
                                    vm.openWorkspace(saved)
                                }
                            },
                            onCancel = { vm.backToMain() }
                        )
                    }
                    is Screen.Workspace -> {
                        val account = vm.museAccounts.firstOrNull { it.id == s.accountId }
                        if (account == null) {
                            LoadingScreen()
                        } else {
                            val myTasks = vm.roomsData.flatMap { data ->
                                data.tasks.filter { it.owner == account.name }
                                    .map { task -> data.room to task }
                            }
                            AgentWorkspaceScreen(
                                account = account,
                                inbox = vm.inboxItems.filter { it.accountId == account.id },
                                myTasks = myTasks,
                                rooms = vm.rooms,
                                onOpenRoom = { vm.openRoom(it) },
                                onBack = { vm.backToMain() }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Kerangka utama: TopAppBar TETAP di atas + BottomNavigation TETAP di
 * bawah; HANYA isi konten tiap tab yang scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(vm: AppViewModel, tab: MainTab) {
    val token = vm.token ?: return
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (tab) {
                            MainTab.ACCOUNTS -> "Akun Muse"
                            MainTab.ROOMS -> "Room"
                            MainTab.INBOX -> "Inbox"
                            MainTab.SETTINGS -> "Pengaturan"
                        }
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 12.dp)) {
                        LogoMonogram(size = LogoSizeSmall)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == MainTab.ACCOUNTS,
                    onClick = { vm.goToTab(MainTab.ACCOUNTS) },
                    icon = { Text("Akun") },
                    label = { Text("Akun") }
                )
                NavigationBarItem(
                    selected = tab == MainTab.ROOMS,
                    onClick = { vm.goToTab(MainTab.ROOMS) },
                    icon = { Text("Room") },
                    label = { Text("Room") }
                )
                NavigationBarItem(
                    selected = tab == MainTab.INBOX,
                    onClick = { vm.goToTab(MainTab.INBOX) },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (vm.unreadCount > 0) {
                                    Badge { Text(vm.unreadCount.toString()) }
                                }
                            }
                        ) { Text("Inbox") }
                    },
                    label = { Text("Inbox") }
                )
                NavigationBarItem(
                    selected = tab == MainTab.SETTINGS,
                    onClick = { vm.goToTab(MainTab.SETTINGS) },
                    icon = { Text("Atur") },
                    label = { Text("Pengaturan") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (tab) {
                MainTab.ACCOUNTS -> AccountsScreen(
                    accounts = vm.museAccounts,
                    unreadCount = vm.unreadCount,
                    ownerEmail = vm.userEmail,
                    refreshing = vm.inboxLoading,
                    onRefresh = { vm.refreshInboxData() },
                    onAdd = { vm.openAddAccount() },
                    onOpen = { vm.openWorkspace(it) },
                    onEdit = { vm.openEditAccount(it.id) },
                    onDelete = { vm.deleteAccount(it) },
                    onLogoutSession = { vm.logoutSession(it) },
                    onOpenInbox = { vm.goToTab(MainTab.INBOX) }
                )
                MainTab.ROOMS -> {
                    val roomsVm: RoomsViewModel = viewModel(
                        key = "rooms",
                        factory = object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                RoomsViewModel(token) as T
                        }
                    )
                    RoomListScreen(
                        vm = roomsVm,
                        museAccounts = vm.museAccounts,
                        onOpenRoom = { vm.openRoom(it) }
                    )
                }
                MainTab.INBOX -> InboxScreen(
                    items = vm.inboxItems,
                    rooms = vm.rooms,
                    loading = vm.inboxLoading,
                    onRefresh = { vm.refreshInboxData() },
                    onMarkAllRead = { vm.markAllInboxRead() },
                    onOpenRoom = { room, item ->
                        vm.markInboxRead(item)
                        vm.openRoom(room)
                    }
                )
                MainTab.SETTINGS -> SettingsScreen(
                    ownerName = vm.userName,
                    ownerEmail = vm.userEmail,
                    serverStatus = vm.serverStatus,
                    checkingServer = vm.checkingServer,
                    onCheckServer = { vm.checkServerHealth() },
                    onLogout = { vm.logout() },
                    onWipeAll = { vm.wipeAll() }
                )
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
