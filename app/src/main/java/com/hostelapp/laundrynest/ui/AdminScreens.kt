@file:OptIn(ExperimentalMaterial3Api::class)

package com.hostelapp.laundrynest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.hostelapp.laundrynest.data.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val ADMIN_AI_SUGGESTIONS = listOf(
    "How do I reset a student's password?",
    "Summarise how the laundry workflow works",
    "Write an announcement about a holiday",
    "How should I handle a complaint about missing clothes?"
)

const val ADMIN_AI_INTRO = "Ask me anything: running the laundry system, writing notices, or general questions. " +
    "I can see the numbers for all hostels."

// ======================= Admin shell =======================
@Composable
fun AdminShell(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    val user by vm.user.collectAsState()
    val tokens by vm.tokens.collectAsState()
    val complaints by vm.complaints.collectAsState()
    val announcements by vm.announcements.collectAsState()
    val feedback by vm.feedback.collectAsState()
    val users by vm.users.collectAsState()
    val u = user ?: return
    val openComplaints = complaints.count { !it.resolved }

    BackHandler(enabled = page != null) { page = null }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    if (showPassword) {
        ChangePasswordDialog(onDismiss = { showPassword = false }) { current, new, done ->
            vm.changePassword(current, new) { e ->
                if (e == null) Toast.makeText(context, "Password changed", Toast.LENGTH_SHORT).show()
                done(e)
            }
        }
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("You will need the admin ID and password to log in again.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Stay logged in") }
            }
        )
    }

    val titles = mapOf(
        "newtoken" to "New token",
        "ai" to "Ask LaundryNest",
        "calendar" to "Calendar",
        "announce" to "Announcements",
        "feedback" to "Student feedback",
        "about" to "About"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                name = u.name,
                subtitle = "Full access to everything",
                role = "Admin",
                items = listOf(
                    DrawerEntry("newtoken", "New token", Icons.Default.Add, "Work"),
                    DrawerEntry("ai", "Ask LaundryNest (AI)", Icons.Outlined.AutoAwesome, "Work"),
                    DrawerEntry("calendar", "Calendar", Icons.Outlined.CalendarMonth, "Work"),
                    DrawerEntry("announce", "Post announcement", Icons.Outlined.Campaign, "Work"),
                    DrawerEntry("feedback", "Student feedback", Icons.Outlined.Star, "Work"),
                    DrawerEntry("password", "Change password", Icons.Outlined.Lock, "Account"),
                    DrawerEntry("about", "About the app", Icons.Outlined.Favorite, "Account")
                ),
                onItem = { key ->
                    scope.launch { drawerState.close() }
                    if (key == "password") showPassword = true else page = key
                },
                onLogout = {
                    scope.launch { drawerState.close() }
                    confirmLogout = true
                }
            )
        }
    ) {
        Scaffold(
            containerColor = cs.background,
            topBar = {
                TopAppBar(
                    title = { Text(titles[page] ?: "LaundryNest Admin", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (page != null) {
                            IconButton(onClick = { page = null }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = cs.background, titleContentColor = cs.primary,
                        navigationIconContentColor = cs.primary
                    )
                )
            },
            bottomBar = {
                if (page == null) {
                    NavigationBar(containerColor = cs.surface) {
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Overview") })
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Person, null) }, label = { Text("Users") })
                        NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Tokens") })
                        NavigationBarItem(
                            tab == 3, { tab = 3 },
                            {
                                BadgedBox(badge = { if (openComplaints > 0) Badge { Text("$openComplaints") } }) {
                                    Icon(Icons.Default.Warning, null)
                                }
                            },
                            label = { Text("Complaints") }
                        )
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when (page) {
                    "newtoken" -> CreateTokenScreen(vm)
                    "ai" -> AssistantScreen(vm, ADMIN_AI_SUGGESTIONS, ADMIN_AI_INTRO)
                    "calendar" -> CalendarScreen(u, tokens)
                    "announce" -> StaffAnnouncementsScreen(vm, announcements)
                    "feedback" -> StaffFeedbackScreen(feedback)
                    "about" -> AboutScreen()
                    else -> when (tab) {
                        0 -> AdminDashboard(u, tokens, users, openComplaints, vm, { tab = it }, { page = it })
                        1 -> UsersScreen(vm, users)
                        2 -> StaffTokens(vm, tokens)
                        else -> ComplaintsScreen(vm, complaints)
                    }
                }
            }
        }
    }
}

// ======================= Overview =======================
@Composable
private fun AdminDashboard(
    user: User,
    tokens: List<Token>,
    users: List<User>,
    openComplaints: Int,
    vm: AppViewModel,
    onOpenTab: (Int) -> Unit,
    onOpenPage: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val import by vm.importState.collectAsState()
    var showReset by remember { mutableStateOf(false) }
    var resetBusy by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }
    var resetFailed by remember { mutableStateOf(false) }

    if (showReset) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset all student data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This permanently deletes every student, token, complaint, message and feedback. " +
                            "Staff and announcements stay. Type RESET to confirm."
                    )
                    OutlinedTextField(typed, { typed = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(
                    enabled = typed.trim() == "RESET",
                    onClick = {
                        showReset = false
                        resetBusy = true
                        resetMessage = null
                        vm.resetStudentData { e ->
                            resetBusy = false
                            resetFailed = e != null
                            resetMessage = e ?: "All student data was removed. You can import the students again."
                        }
                    }
                ) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0B3F4D), Color(0xFF127287))))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    color = Color(0xFFBFE6EE), style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Hello, ${user.name.substringBefore(' ')}",
                    color = Color.White, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.18f)) {
                    Text(
                        "Admin, all hostels",
                        color = Color.White, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("Users", Icons.Outlined.Person, Modifier.weight(1f)) { onOpenTab(1) }
            QuickAction("New token", Icons.Default.Add, Modifier.weight(1f)) { onOpenPage("newtoken") }
            QuickAction("Tokens", Icons.AutoMirrored.Filled.List, Modifier.weight(1f)) { onOpenTab(2) }
            QuickAction("Calendar", Icons.Outlined.CalendarMonth, Modifier.weight(1f)) { onOpenPage("calendar") }
        }

        SectionHeader("Everyone and everything")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Students", users.count { it.role == Role.STUDENT },
                Color(0xFF2F80ED), Icons.Outlined.Person, Modifier.weight(1f)
            )
            StatTile(
                "Staff", users.count { it.role == Role.STAFF },
                Color(0xFF8B5CF6), Icons.Outlined.SupportAgent, Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Submitted today", tokens.count { it.submittedAt == today },
                Color(0xFF0EA5E9), Icons.Outlined.Today, Modifier.weight(1f)
            )
            StatTile(
                "In laundry", tokens.count { it.status == Status.IN_LAUNDRY },
                Color(0xFFD98E04), Icons.Outlined.LocalLaundryService, Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Ready for pickup", tokens.count { it.status == Status.RETURNED },
                Color(0xFF2E9E5B), Icons.Outlined.CheckCircle, Modifier.weight(1f)
            )
            StatTile(
                "Open complaints", openComplaints,
                Color(0xFFC0392B), Icons.Outlined.Warning, Modifier.weight(1f)
            )
        }

        SectionHeader("Accounts", "Create the logins for everyone in the university lists")
        AppCard {
            Text(
                "Students: ${SEED_STUDENTS.size} in the list. Staff: ${SEED_STAFF.size} in the list, one for each hostel. " +
                    "The starting password is the registration number or the staff ID. " +
                    "Safe to press again: people who already exist are skipped.",
                style = MaterialTheme.typography.bodySmall
            )
            if (import.total > 0) {
                Text(
                    "Created ${import.created}, already existed ${import.skipped}, failed ${import.failed} (of ${import.total})",
                    fontWeight = FontWeight.SemiBold
                )
            }
            import.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Button(
                onClick = { vm.importStudents() }, enabled = !import.running,
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            ) { Text(if (import.running) "Importing..." else "Import students") }
            Button(
                onClick = { vm.importStaff() }, enabled = !import.running,
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            ) { Text(if (import.running) "Importing..." else "Import hostel staff") }
        }

        SectionHeader("Start fresh", "Removes test data before the real start")
        AppCard {
            Text(
                "Deletes every student, token, complaint, message and feedback. Staff and announcements stay.",
                style = MaterialTheme.typography.bodySmall
            )
            resetMessage?.let {
                Text(it, color = if (resetFailed) cs.error else Color(0xFF2E9E5B), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { showReset = true }, enabled = !resetBusy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            ) { Text(if (resetBusy) "Deleting..." else "Reset all student data") }
        }
    }
}

// ======================= Users =======================
@Composable
fun UsersScreen(vm: AppViewModel, users: List<User>) {
    val cs = MaterialTheme.colorScheme
    var filter by remember { mutableStateOf(Role.STUDENT) }
    var query by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<User?>(null) }
    var resetTarget by remember { mutableStateOf<User?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val students = users.filter { it.role == Role.STUDENT }
    val staff = users.filter { it.role == Role.STAFF }
    val shown = (if (filter == Role.STUDENT) students else staff).filter { p ->
        query.isBlank() || p.name.contains(query, true) || p.rollNo.contains(query, true) ||
            p.hostel.contains(query, true)
    }

    if (showAdd) {
        AddUserDialog(vm, onDismiss = { showAdd = false }) { text ->
            failed = false
            message = text
        }
    }
    removeTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove ${t.name}?") },
            text = {
                Text(
                    "${t.name} will no longer be able to log in. Their old tokens stay for the records. " +
                        "You can add them again later."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    removeTarget = null
                    busy = true
                    vm.removeUser(t) { e ->
                        busy = false
                        failed = e != null
                        message = e ?: "Removed ${t.name}. They can no longer log in."
                    }
                }) { Text("Remove", color = cs.error) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } }
        )
    }
    resetTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Reset password of ${t.name}?") },
            text = {
                Text(
                    "Their password will become ${t.rollNo}. Tell them to log in and change it from the menu."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    resetTarget = null
                    busy = true
                    vm.resetPassword(t) { e ->
                        busy = false
                        failed = e != null
                        message = e ?: "Password reset. ${t.name} can log in with the password ${t.rollNo}."
                    }
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { resetTarget = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ScreenTitle("Users")
                Text(
                    "${students.size} students, ${staff.size} staff",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
            }
        }
        item {
            Button(
                onClick = { showAdd = true }, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Add a user", fontWeight = FontWeight.SemiBold) }
        }
        message?.let { text ->
            item {
                AppCard(container = (if (failed) cs.error else Color(0xFF2E9E5B)).copy(alpha = 0.15f)) {
                    Text(text, color = if (failed) cs.error else Color(0xFF2E9E5B), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (busy) item { Text("Working...", color = cs.onSurfaceVariant) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(filter == Role.STUDENT, { filter = Role.STUDENT }, label = { Text("Students (${students.size})") })
                FilterChip(filter == Role.STAFF, { filter = Role.STAFF }, label = { Text("Staff (${staff.size})") })
            }
        }
        item {
            OutlinedTextField(
                query, { query = it }, placeholder = { Text("Search name, ID or hostel") },
                singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
        }
        if (shown.isEmpty()) item { EmptyNote("No users match.") }
        items(shown, key = { it.uid }) { p ->
            AppCard {
                Text(p.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    "ID ${p.rollNo}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    if (p.role == Role.STUDENT) "${p.hostel}, Block ${p.block}, Room ${p.room}"
                    else if (p.hostel.length > 1) "Looks after ${p.hostel}"
                    else "All hostels",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { resetTarget = p },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                    ) { Text("Reset password") }
                    OutlinedButton(
                        onClick = { removeTarget = p },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)
                    ) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
private fun AddUserDialog(vm: AppViewModel, onDismiss: () -> Unit, onAdded: (String) -> Unit) {
    var role by remember { mutableStateOf(Role.STUDENT) }
    var name by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var hostel by remember { mutableStateOf(HOSTELS.first()) }
    var block by remember { mutableStateOf(BLOCKS.first()) }
    var room by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var pickHostel by remember { mutableStateOf(false) }

    if (pickHostel) {
        val options = if (role == Role.STAFF) listOf("-" to "All hostels") + HOSTELS.map { it to it }
        else HOSTELS.map { it to it }
        AlertDialog(
            onDismissRequest = { pickHostel = false },
            title = { Text("Choose the hostel") },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(options, key = { it.first }) { (value, label) ->
                        Text(
                            label,
                            fontWeight = if (value == hostel) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.fillMaxWidth()
                                .clickable { hostel = value; pickHostel = false }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickHostel = false }) { Text("Close") } }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a user") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        role == Role.STUDENT,
                        { role = Role.STUDENT; if (hostel == "-") hostel = HOSTELS.first() },
                        label = { Text("Student") }
                    )
                    FilterChip(role == Role.STAFF, { role = Role.STAFF }, label = { Text("Staff") })
                }
                OutlinedTextField(
                    name, { name = it }, label = { Text("Full name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    id, { id = it },
                    label = { Text(if (role == Role.STUDENT) "Registration number" else "Staff ID (4 digits)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    pw, { pw = it }, label = { Text("Starting password (4+ characters)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (role == Role.STUDENT) "Hostel" else "Hostel this staff member looks after",
                    style = MaterialTheme.typography.labelMedium
                )
                OutlinedButton(
                    onClick = { pickHostel = true }, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (hostel == "-") "All hostels" else hostel) }
                if (role == Role.STUDENT) {
                    Text("Block", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BLOCKS.forEach { b ->
                            FilterChip(block == b, { block = b }, label = { Text("Block $b") })
                        }
                    }
                    OutlinedTextField(
                        room, { room = it }, label = { Text("Room number") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    error = null
                    val addedName = name.trim()
                    val addedId = id.trim().uppercase()
                    vm.addUser(role, name, id, pw, hostel, block, room) { e ->
                        saving = false
                        if (e == null) {
                            onAdded("Added $addedName (ID $addedId).")
                            onDismiss()
                        } else {
                            error = e
                        }
                    }
                }
            ) { Text(if (saving) "Adding..." else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
