@file:OptIn(ExperimentalMaterial3Api::class)

package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hostelapp.laundrynest.data.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun StudentShell(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var reportFor by remember { mutableStateOf<Token?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    val user by vm.user.collectAsState()
    val tokens by vm.tokens.collectAsState()
    val complaints by vm.complaints.collectAsState()
    val notifications by vm.notifications.collectAsState()
    val announcements by vm.announcements.collectAsState()
    val u = user ?: return

    val mine = tokens.filter { it.studentRoll == u.rollNo }
    val myComplaints = complaints.filter { it.studentRoll == u.rollNo }
    val unread = notifications.count { !it.read }

    BackHandler(enabled = page != null) { page = null }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    reportFor?.let { t ->
        ComplaintDialog(t, onDismiss = { reportFor = null }) { type, details, done ->
            vm.raiseComplaint(t, type, details, done)
        }
    }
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
            text = { Text("You will need your registration number and password to log in again.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Stay logged in") }
            }
        )
    }

    val titles = mapOf(
        "ai" to "Ask LaundryNest",
        "announcements" to "Announcements",
        "faq" to "Rules and FAQ",
        "contact" to "Contact office",
        "feedback" to "Send feedback",
        "messages" to "Messages",
        "calendar" to "Calendar",
        "about" to "About"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                name = u.name,
                subtitle = "${u.hostel}, Block ${u.block}",
                role = "Student",
                items = listOf(
                    DrawerEntry("ai", "Ask LaundryNest (AI)", Icons.Outlined.AutoAwesome, "Services"),
                    DrawerEntry("calendar", "Calendar", Icons.Outlined.CalendarMonth, "Services"),
                    DrawerEntry("announcements", "Announcements", Icons.Outlined.Campaign, "Services"),
                    DrawerEntry("faq", "Rules and FAQ", Icons.Outlined.Info, "Help"),
                    DrawerEntry("contact", "Contact laundry office", Icons.Outlined.SupportAgent, "Help"),
                    DrawerEntry("feedback", "Send feedback", Icons.Outlined.Star, "Help"),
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
                    title = { Text(titles[page] ?: "LaundryNest", fontWeight = FontWeight.Bold) },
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
                    actions = {
                        if (page != "messages") {
                            IconButton(onClick = { page = "messages" }) {
                                BadgedBox(badge = { if (unread > 0) Badge { Text("$unread") } }) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Messages")
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = cs.background, titleContentColor = cs.primary,
                        navigationIconContentColor = cs.primary, actionIconContentColor = cs.primary
                    )
                )
            },
            bottomBar = {
                if (page == null) {
                    NavigationBar(containerColor = cs.surface) {
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.DateRange, null) }, label = { Text("Schedule") })
                        NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("Tokens") })
                        NavigationBarItem(
                            tab == 3, { tab = 3 },
                            {
                                BadgedBox(badge = { if (unread > 0) Badge { Text("$unread") } }) {
                                    Icon(Icons.Default.Notifications, null)
                                }
                            },
                            label = { Text("Alerts") }
                        )
                        NavigationBarItem(tab == 4, { tab = 4 }, { Icon(Icons.Default.Person, null) }, label = { Text("Profile") })
                    }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when (page) {
                    "ai" -> AssistantScreen(vm)
                    "announcements" -> AnnouncementsScreen(announcements)
                    "faq" -> FaqScreen()
                    "contact" -> ContactScreen()
                    "feedback" -> FeedbackScreen(vm)
                    "calendar" -> CalendarScreen(u, mine)
                    "messages" -> MessagesScreen(notifications) { vm.markNotificationsRead() }
                    "about" -> AboutScreen()
                    else -> when (tab) {
                        0 -> StudentHome(u, mine, announcements.firstOrNull(), { page = "calendar" }) { reportFor = it }
                        1 -> ScheduleScreen(u)
                        2 -> MyTokensScreen(mine, myComplaints) { reportFor = it }
                        3 -> AlertsScreen(notifications) { vm.markNotificationsRead() }
                        else -> ProfileScreen(u, vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentTokenCard(token: Token, onReport: (Token) -> Unit) {
    TokenCard(token) {
        if (token.status == Status.RETURNED || token.status == Status.COLLECTED) {
            OutlinedButton(onClick = { onReport(token) }, modifier = Modifier.fillMaxWidth()) {
                Text("Report a problem")
            }
        }
    }
}

@Composable
fun StudentHome(
    user: User, mine: List<Token>, latest: Announcement?,
    onCalendar: () -> Unit, onReport: (Token) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val active = mine.filter { it.status != Status.COLLECTED }
    val ready = mine.count { it.status == Status.RETURNED }
    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0B3F4D), Color(0xFF127287))))
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "$greeting, ${user.name.substringBefore(' ')}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold, color = Color.White
                    )
                    Text(
                        "${user.hostel}, Block ${user.block}, Room ${user.room}",
                        color = Color(0xFFBFE6EE)
                    )
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                        color = Color(0xFFBFE6EE), style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        item { DropDayCard(user.block) }
        item {
            OutlinedButton(
                onClick = onCalendar, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Open calendar") }
        }
        if (latest != null) item {
            AppCard(container = cs.secondaryContainer) {
                Text("Notice: ${latest.title}", fontWeight = FontWeight.Bold, color = cs.onSecondaryContainer)
                Text(latest.message, color = cs.onSecondaryContainer)
            }
        }
        if (ready > 0) item {
            AppCard(container = cs.secondaryContainer) {
                Text(
                    if (ready == 1) "Your clothes are back" else "$ready orders are back",
                    fontWeight = FontWeight.Bold, color = cs.onSecondaryContainer
                )
                Text(
                    "Collect from the hostel laundry room and check the items against your token.",
                    color = cs.onSecondaryContainer
                )
            }
        }
        item { SectionTitle("Active orders") }
        if (active.isEmpty()) item { EmptyNote("No active orders. Drop your clothes on your block's day.") }
        items(active, key = { it.id }) { StudentTokenCard(it, onReport) }
    }
}

@Composable
private fun DropDayCard(block: String) {
    val cs = MaterialTheme.colorScheme
    val isDay = Schedule.isDropDay(block)
    val closed = LocalDate.now().dayOfWeek == DayOfWeek.SUNDAY
    val next = Schedule.nextDropDay(block)

    AppCard(container = if (isDay) cs.primaryContainer else cs.surface) {
        Text(
            when {
                isDay -> "Today is your drop-off day"
                closed -> "Laundry is closed today"
                else -> "Not your drop-off day"
            },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
        )
        if (isDay) Text("Submit $MIN_ITEMS to $MAX_ITEMS items at the hostel laundry room.")
        else if (next != null) Text("Next drop-off: ${Schedule.dayName(next)}, ${Schedule.fmt(next)}")
    }
}

@Composable
fun ScheduleScreen(user: User) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Drop-off schedule") }
        items(Schedule.days.entries.toList(), key = { it.key }) { (block, days) ->
            val mine = block == user.block
            AppCard(container = if (mine) cs.primaryContainer else cs.surface) {
                Text(
                    "Block $block" + if (mine) " (your block)" else "",
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium
                )
                Text(days.joinToString(" and ") { Schedule.dayName(it) })
            }
        }
        item {
            AppCard {
                Text("Good to know", fontWeight = FontWeight.Bold)
                Text("Sunday: laundry is closed")
                Text("Each submission: $MIN_ITEMS to $MAX_ITEMS items, no innerwear")
                Text("Clothes come back in 3 to 6 days")
                Text("Keep your token number until you collect")
            }
        }
    }
}

@Composable
fun MyTokensScreen(mine: List<Token>, complaints: List<Complaint>, onReport: (Token) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("My tokens") }
        if (mine.isEmpty()) item { EmptyNote("No tokens yet. Staff create one when you submit clothes.") }
        items(mine, key = { it.id }) { StudentTokenCard(it, onReport) }
        if (complaints.isNotEmpty()) {
            item { SectionTitle("My complaints") }
            items(complaints, key = { "c${it.id}" }) { c ->
                AppCard {
                    Text("${c.type.label} (token ${c.tokenId})", fontWeight = FontWeight.SemiBold)
                    Text(c.details)
                    Text(
                        (if (c.resolved) "Resolved" else "Open, staff will check") + ", raised " + Schedule.fmt(c.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AlertsScreen(notifications: List<AppNotification>, onSeen: () -> Unit) {
    val newIds = remember { notifications.filter { !it.read }.map { it.id }.toSet() }
    LaunchedEffect(Unit) { onSeen() }
    val cs = MaterialTheme.colorScheme
    val format = remember { DateTimeFormatter.ofPattern("d MMM, h:mm a") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Alerts") }
        if (notifications.isEmpty()) item { EmptyNote("Nothing yet. You will see a message here when your clothes are back.") }
        items(notifications, key = { it.id }) { n ->
            AppCard(container = if (n.id in newIds) cs.secondaryContainer else cs.surface) {
                Text(n.title, fontWeight = FontWeight.Bold)
                Text(n.body)
                Text(
                    Instant.ofEpochMilli(n.createdAt).atZone(ZoneId.systemDefault()).format(format),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ProfileScreen(user: User, vm: AppViewModel) {
    val cs = MaterialTheme.colorScheme
    var showPassword by remember { mutableStateOf(false) }
    var changed by remember { mutableStateOf(false) }

    if (showPassword) {
        ChangePasswordDialog(onDismiss = { showPassword = false }) { current, new, done ->
            vm.changePassword(current, new) { e ->
                if (e == null) changed = true
                done(e)
            }
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle("Profile")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(56.dp).background(cs.primary, CircleShape), contentAlignment = Alignment.Center) {
                Text(
                    user.name.first().uppercase(), color = cs.onPrimary,
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
                )
            }
            Text(user.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        AppCard {
            Text("Registration number: ${user.rollNo}")
            Text("Hostel: ${user.hostel}")
            Text("Block: ${user.block}")
            Text("Room: ${user.room}")
        }
        AppCard {
            Text("Your laundry QR code", fontWeight = FontWeight.Bold)
            Text(
                "Show this to the laundry desk when you give your clothes. They scan it instead of typing your roll number.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
            )
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QrCode(QR_PREFIX + user.rollNo)
            }
        }
        OutlinedButton(onClick = { showPassword = true; changed = false }, modifier = Modifier.fillMaxWidth()) {
            Text("Change password")
        }
        if (changed) Text("Password changed", color = Color(0xFF2E9E5B), fontWeight = FontWeight.SemiBold)
        Text(
            "The app follows your phone's light or dark mode.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
        )
    }
}

@Composable
fun ComplaintDialog(
    token: Token,
    onDismiss: () -> Unit,
    onSubmit: (ComplaintType, String, (String?) -> Unit) -> Unit
) {
    var type by remember { mutableStateOf(ComplaintType.MISSING) }
    var details by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report a problem with ${token.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ComplaintType.entries.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = type == t, onClick = { type = t })
                        Text(t.label)
                    }
                }
                OutlinedTextField(
                    details, { details = it }, label = { Text("What went wrong?") },
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sending,
                onClick = {
                    sending = true
                    error = null
                    onSubmit(type, details) { e ->
                        sending = false
                        if (e == null) onDismiss() else error = e
                    }
                }
            ) { Text(if (sending) "Sending..." else "Submit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
