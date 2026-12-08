@file:OptIn(ExperimentalMaterial3Api::class)

package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hostelapp.laundrynest.data.*
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable
fun StaffShell(vm: AppViewModel) {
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
    val allComplaints by vm.complaints.collectAsState()
    val announcements by vm.announcements.collectAsState()
    val feedback by vm.feedback.collectAsState()
    val u = user ?: return
    // A hostel's staff member only sees complaints about that hostel's tokens.
    val hostelStaff = u.hostel.length > 1
    val tokenIds = tokens.map { it.id }.toSet()
    val complaints = if (hostelStaff) allComplaints.filter { it.tokenId in tokenIds } else allComplaints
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
            text = { Text("You will need your staff ID and password to log in again.") },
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
        "announce" to "Announcements",
        "feedback" to "Student feedback",
        "calendar" to "Calendar",
        "about" to "About"
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawer(
                name = u.name,
                subtitle = if (hostelStaff) u.hostel else "All hostels",
                role = "Laundry staff",
                items = listOf(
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
                    title = { Text(titles[page] ?: "LaundryNest Staff", fontWeight = FontWeight.Bold) },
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
                        NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Today") })
                        NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Add, null) }, label = { Text("New token") })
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
                    "announce" -> StaffAnnouncementsScreen(vm, announcements)
                    "ai" -> AssistantScreen(vm, STAFF_AI_SUGGESTIONS, STAFF_AI_INTRO)
                    "calendar" -> CalendarScreen(u, tokens)
                    "feedback" -> StaffFeedbackScreen(feedback)
                    "about" -> AboutScreen()
                    else -> when (tab) {
                        0 -> StaffDashboard(u, tokens, openComplaints, vm, { tab = it }, { page = "calendar" })
                        1 -> CreateTokenScreen(vm)
                        2 -> StaffTokens(vm, tokens)
                        else -> ComplaintsScreen(vm, complaints)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    AppCard(modifier = modifier) {
        Text(value.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun StaffDashboard(
    user: User, tokens: List<Token>, openComplaints: Int, vm: AppViewModel,
    onOpenTab: (Int) -> Unit, onCalendar: () -> Unit
) {
    val today = LocalDate.now()
    val blocks = Schedule.blocksToday(today)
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ---- welcome card ----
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
                if (user.hostel.length > 1) {
                    Text(user.hostel, color = Color(0xFFBFE6EE), style = MaterialTheme.typography.bodyMedium)
                }
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.18f)) {
                    Text(
                        if (blocks.isEmpty()) "Laundry closed today"
                        else "Accepting: Block ${blocks.joinToString(", ")}",
                        color = Color.White, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // ---- quick actions ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("New token", Icons.Default.Add, Modifier.weight(1f)) { onOpenTab(1) }
            QuickAction("Tokens", Icons.AutoMirrored.Filled.List, Modifier.weight(1f)) { onOpenTab(2) }
            QuickAction("Complaints", Icons.Outlined.Warning, Modifier.weight(1f)) { onOpenTab(3) }
            QuickAction("Calendar", Icons.Outlined.CalendarMonth, Modifier.weight(1f)) { onCalendar() }
        }

        // ---- numbers ----
        SectionHeader("Today at a glance")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "Submitted today", tokens.count { it.submittedAt == today },
                Color(0xFF2F80ED), Icons.Outlined.Today, Modifier.weight(1f)
            )
            StatTile(
                "Waiting to go out", tokens.count { it.status == Status.SUBMITTED },
                Color(0xFF8B5CF6), Icons.Outlined.Schedule, Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                "In laundry", tokens.count { it.status == Status.IN_LAUNDRY },
                Color(0xFF0EA5E9), Icons.Outlined.LocalLaundryService, Modifier.weight(1f)
            )
            StatTile(
                "Ready for pickup", tokens.count { it.status == Status.RETURNED },
                Color(0xFF2E9E5B), Icons.Outlined.CheckCircle, Modifier.weight(1f)
            )
        }
        StatTile(
            "Open complaints", openComplaints,
            Color(0xFFD98E04), Icons.Outlined.Warning, Modifier.fillMaxWidth()
        )

        OutlinedButton(
            onClick = { showPassword = true; changed = false },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
        ) { Text("Change my password") }
        if (changed) {
            Text("Password changed", color = Color(0xFF2E9E5B), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun CreateTokenScreen(vm: AppViewModel) {
    var roll by remember { mutableStateOf("") }
    val counts = remember { mutableStateMapOf<String, Int>() }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }
    var student by remember { mutableStateOf<User?>(null) }
    var lookedUp by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var instant by remember { mutableStateOf(false) }
    val total = counts.values.sum()
    val okRange = total in MIN_ITEMS..MAX_ITEMS
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val green = Color(0xFF2E9E5B)
    val me by vm.user.collectAsState()
    val isAdmin = me?.role == Role.ADMIN

    LaunchedEffect(roll) {
        counts.clear()          // a different student: always start the counts from zero
        student = null
        if (roll.trim().length >= 3) {
            if (!instant) delay(500)
            instant = false
            student = vm.findStudent(roll)
            lookedUp = roll
        }
    }

    // Opens Google's built-in QR scanner (no camera permission needed).
    fun scanStudent() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { code ->
                val raw = code.rawValue.orEmpty()
                if (raw.startsWith(QR_PREFIX)) {
                    instant = true
                    roll = raw.removePrefix(QR_PREFIX).trim()
                    success = null
                    error = null
                } else {
                    error = "This is not a LaundryNest student QR code"
                }
            }
            .addOnFailureListener {
                error = "Could not open the scanner. Check the internet, or type the registration number."
            }
    }

    val found = student
    // Staff cannot take clothes from a student whose block is not scheduled today. The admin can.
    val blocked = found != null && !isAdmin && !Schedule.isDropDay(found.block)
    val types = if (found != null) clothTypesFor(found.hostel) else emptyList()

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenTitle("New token")
            Text(
                "Scan the student's QR code, then enter the clothes received.",
                color = cs.onSurfaceVariant
            )

            success?.let { msg ->
                AppCard(container = green.copy(alpha = 0.15f)) {
                    Text(msg, color = green, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { scanStudent() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Scan next student")
                    }
                }
            }

            // ---- find the student ----
            AppCard {
                Button(
                    onClick = { scanStudent() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Scan student QR code", fontWeight = FontWeight.SemiBold) }
                Text(
                    "or enter the registration number",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                OutlinedTextField(
                    value = roll,
                    onValueChange = { roll = it; success = null; error = null },
                    label = { Text("Registration number") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (found != null) {
                AppCard(container = cs.primaryContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(48.dp).background(cs.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                found.name.first().uppercase(), color = cs.onPrimary,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                found.name, color = cs.onPrimaryContainer,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${found.hostel}, Block ${found.block}, Room ${found.room}",
                                color = cs.onPrimaryContainer, style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Reg. no. ${found.rollNo}",
                                color = cs.onPrimaryContainer, style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                if (!Schedule.isDropDay(found.block)) {
                    val days = Schedule.days[found.block]?.joinToString(" and ") { Schedule.dayName(it) } ?: ""
                    AppCard(container = cs.error.copy(alpha = 0.12f)) {
                        Text(
                            if (isAdmin) "Not Block ${found.block}'s day today. As admin you can still create this token."
                            else "Not eligible today. Block ${found.block} students can submit on $days.",
                            color = cs.error, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (roll.isNotBlank() && lookedUp == roll) {
                AppCard {
                    Text("No student found with this registration number", color = cs.error, fontWeight = FontWeight.SemiBold)
                }
            }

            // ---- clothes (boys or girls list) ----
            if (found != null && !blocked) {
                SectionTitle(if (isGirlsHostel(found.hostel)) "Clothes received (girls)" else "Clothes received (boys)")
                AppCard {
                    types.forEachIndexed { i, type ->
                        val n = counts[type] ?: 0
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                type, Modifier.weight(1f),
                                fontWeight = if (n > 0) FontWeight.SemiBold else FontWeight.Normal
                            )
                            FilledTonalIconButton(
                                onClick = { if (n > 0) counts[type] = n - 1; success = null },
                                enabled = n > 0,
                                modifier = Modifier.size(38.dp)
                            ) { Text("-", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                            Text(
                                n.toString(), Modifier.width(44.dp), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                            )
                            FilledTonalIconButton(
                                onClick = { counts[type] = n + 1; success = null },
                                enabled = total < MAX_ITEMS,
                                modifier = Modifier.size(38.dp)
                            ) { Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        }
                        if (i < types.lastIndex) HorizontalDivider()
                    }
                }
            } else if (found == null) {
                EmptyNote("The clothes list appears after you scan or enter a student.")
            }
        }

        // ---- total and create button ----
        Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total items", fontWeight = FontWeight.SemiBold)
                    Text(
                        "$total of $MAX_ITEMS (allowed $MIN_ITEMS to $MAX_ITEMS)",
                        color = if (okRange) green else cs.error, fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { total.coerceAtMost(MAX_ITEMS).toFloat() / MAX_ITEMS },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = if (okRange) green else cs.primary,
                    trackColor = cs.surfaceVariant
                )
                error?.let { Text(it, color = cs.error) }
                Button(
                    onClick = {
                        saving = true
                        error = null
                        vm.createToken(roll, counts.map { ClothItem(it.key, it.value) }) { token, err ->
                            saving = false
                            error = err
                            if (token != null) {
                                success = "Token ${token.id} created for ${token.studentName}"
                                counts.clear()
                                roll = ""
                            } else {
                                success = null
                            }
                        }
                    },
                    enabled = !saving && found != null && !blocked,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text(if (saving) "Creating..." else "Create token", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun StaffTokens(vm: AppViewModel, tokens: List<Token>) {
    var filter by remember { mutableStateOf<Status?>(null) }
    var query by remember { mutableStateOf("") }
    val shown = tokens.filter { t ->
        (filter == null || t.status == filter) &&
            (query.isBlank() || t.id.contains(query, true) ||
                t.studentRoll.contains(query, true) || t.studentName.contains(query, true))
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ScreenTitle("All tokens")
                Text(
                    "Showing ${shown.size} of ${tokens.size}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            OutlinedTextField(
                query, { query = it }, placeholder = { Text("Search token, roll number or name") },
                singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(filter == null, { filter = null }, label = { Text("All") }) }
                items(Status.entries.toList()) { s ->
                    FilterChip(filter == s, { filter = s }, label = { Text(s.short) })
                }
            }
        }
        if (tokens.any { it.status == Status.SUBMITTED }) item {
            FilledTonalButton(
                onClick = { vm.sendAllNewToLaundry() }, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Send all new tokens to laundry") }
        }
        if (shown.isEmpty()) item { EmptyNote("No tokens match.") }
        items(shown, key = { it.id }) { t ->
            TokenCard(t, showStudent = true) {
                val next: Pair<Status, String>? = when (t.status) {
                    Status.SUBMITTED -> Status.IN_LAUNDRY to "Send to laundry"
                    Status.IN_LAUNDRY -> Status.RETURNED to "Mark returned to hostel"
                    Status.RETURNED -> Status.COLLECTED to "Mark collected"
                    Status.COLLECTED -> null
                }
                if (next != null) {
                    Button(
                        onClick = { vm.updateStatus(t, next.first) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text(next.second) }
                }
            }
        }
    }
}

@Composable
fun ComplaintsScreen(vm: AppViewModel, complaints: List<Complaint>) {
    val cs = MaterialTheme.colorScheme
    val sorted = complaints.sortedBy { it.resolved }
    val green = Color(0xFF2E9E5B)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ScreenTitle("Complaints")
                Text(
                    "${complaints.count { !it.resolved }} open, ${complaints.count { it.resolved }} resolved",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
            }
        }
        if (sorted.isEmpty()) item { EmptyNote("No complaints. Students can report problems from their token.") }
        items(sorted, key = { it.id }) { c ->
            val open = !c.resolved
            val textColor = if (open) cs.onSecondaryContainer else cs.onSurface
            AppCard(container = if (open) cs.secondaryContainer else cs.surface) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        c.type.label, fontWeight = FontWeight.Bold, color = textColor,
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (open) cs.secondary.copy(alpha = 0.2f) else green.copy(alpha = 0.15f)
                    ) {
                        Text(
                            if (open) "Open" else "Resolved",
                            color = if (open) cs.onSecondaryContainer else green,
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                Text("Token ${c.tokenId}, ${c.studentName} (${c.studentRoll})", color = textColor)
                Text(c.details, color = textColor)
                Text(
                    "Raised ${Schedule.fmt(c.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (open) cs.onSecondaryContainer else cs.onSurfaceVariant
                )
                if (open) {
                    Button(
                        onClick = { vm.resolveComplaint(c.id) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Mark resolved") }
                }
            }
        }
    }
}

val STAFF_AI_SUGGESTIONS = listOf(
    "How many tokens are waiting to go to the laundry?",
    "How do I scan a student's QR code?",
    "Write a short announcement about a holiday",
    "A student says clothes are missing. What should I do?"
)

const val STAFF_AI_INTRO = "Ask me anything: your work, writing messages, or general questions. " +
    "I can see today's numbers for your hostel."
