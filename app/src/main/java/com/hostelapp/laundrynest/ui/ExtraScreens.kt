@file:OptIn(ExperimentalMaterial3Api::class)

package com.hostelapp.laundrynest.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hostelapp.laundrynest.data.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val GREEN = Color(0xFF2E9E5B)

private fun dateText(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))

// ======================= AI assistant =======================
@Composable
fun AssistantScreen(
    vm: AppViewModel,
    suggestions: List<String> = listOf(
        "When is my next drop-off?",
        "Where are my clothes now?",
        "How do I remove a stain from a white shirt?",
        "Give me tips to study for exams"
    ),
    intro: String = "Ask me anything: studies, general questions, or the laundry. " +
        "I know your drop-off days and where your clothes are. " +
        "You can write in English, Hindi or Punjabi."
) {
    val messages by vm.chat.collectAsState()
    val busy by vm.chatBusy.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val cs = MaterialTheme.colorScheme

    val total = 1 + (if (messages.isEmpty()) 1 else 0) + messages.size + (if (busy) 1 else 0)
    LaunchedEffect(total) { listState.animateScrollToItem(total - 1) }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AppCard(container = cs.primaryContainer) {
                    Text("Ask LaundryNest", fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                    Text(intro, color = cs.onPrimaryContainer)
                    if (messages.isNotEmpty()) {
                        TextButton(onClick = { vm.resetAssistant() }) { Text("Start a new chat") }
                    }
                }
            }
            if (messages.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { q ->
                            OutlinedButton(onClick = { vm.askAssistant(q) }, modifier = Modifier.fillMaxWidth()) {
                                Text(q)
                            }
                        }
                    }
                }
            }
            items(messages.size) { i -> ChatBubble(messages[i]) }
            if (busy) item { Text("Thinking...", color = cs.onSurfaceVariant) }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 300) input = it },
                placeholder = { Text("Ask me anything") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 3,
                modifier = Modifier.weight(1f)
            )
            FilledIconButton(
                onClick = { vm.askAssistant(input); input = "" },
                enabled = input.isNotBlank() && !busy
            ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send") }
        }
    }
}

@Composable
private fun ChatBubble(m: ChatMsg) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (m.fromUser) cs.primary else cs.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                m.text,
                color = if (m.fromUser) cs.onPrimary else cs.onSurface,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

// ======================= Announcements =======================
@Composable
fun AnnouncementsScreen(list: List<Announcement>) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Announcements") }
        if (list.isEmpty()) item { EmptyNote("No announcements right now.") }
        items(list, key = { it.id }) { a ->
            AppCard {
                Text(a.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(a.message)
                Text(
                    "Posted by ${a.author}, ${dateText(a.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StaffAnnouncementsScreen(vm: AppViewModel, list: List<Announcement>) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var posting by remember { mutableStateOf(false) }
    var posted by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Post announcement") }
        item {
            AppCard {
                OutlinedTextField(
                    title, { title = it; posted = false }, label = { Text("Title (e.g. Laundry closed on Monday)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    message, { message = it; posted = false }, label = { Text("Message") },
                    minLines = 3, modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (posted) Text("Announcement posted", color = GREEN, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = {
                        posting = true
                        error = null
                        vm.postAnnouncement(title, message) { e ->
                            posting = false
                            error = e
                            if (e == null) { title = ""; message = ""; posted = true }
                        }
                    },
                    enabled = !posting,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (posting) "Posting..." else "Post to all students") }
            }
        }
        item { SectionTitle("Recent announcements") }
        if (list.isEmpty()) item { EmptyNote("Nothing posted yet.") }
        items(list, key = { it.id }) { a ->
            AppCard {
                Text(a.title, fontWeight = FontWeight.Bold)
                Text(a.message)
                Text(
                    dateText(a.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { vm.deleteAnnouncement(a.id) }) { Text("Delete") }
            }
        }
    }
}

// ======================= FAQ =======================
private val FAQS = listOf(
    "When can I give my clothes?" to
        "Only on your block's days. Block A: Monday and Thursday. Block B: Tuesday and Friday. Block C: Wednesday and Saturday. Sunday is closed.",
    "How many clothes can I give?" to
        "Between $MIN_ITEMS and $MAX_ITEMS items each time: shirts, T-shirts, pants, shorts, bedsheets, towels. Innerwear is not accepted.",
    "How long does washing take?" to
        "Usually 3 to 6 days. The expected return date is shown on your token.",
    "How will I know my clothes are back?" to
        "You get a notification and a message in the Alerts tab. Then collect them from the hostel laundry room.",
    "What is a token?" to
        "Staff create a digital token when you hand over clothes. It lists your items and shows the status. Keep the token number until you collect your clothes and check the items.",
    "Some clothes are missing, wrong or damaged." to
        "Open Tokens and tap Report a problem on that token. Staff will check and update you. You can also call the laundry office.",
    "I forgot my password." to
        "Ask the admin to reset it. The laundry staff of your hostel can help you reach the admin. Your password will become your registration number. Then log in and change it from the menu.",
    "Can I give clothes on Sunday?" to
        "No. The laundry is closed on Sundays."
)

@Composable
private fun FaqItem(question: String, answer: String) {
    var open by remember { mutableStateOf(false) }
    AppCard(modifier = Modifier.clickable { open = !open }) {
        Text(question, fontWeight = FontWeight.SemiBold)
        if (open) Text(answer, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else Text("Tap to read", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun FaqScreen() {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Laundry rules and FAQ") }
        items(FAQS.size) { i -> FaqItem(FAQS[i].first, FAQS[i].second) }
    }
}

// ======================= Contact =======================
@Composable
fun ContactScreen() {
    val context = LocalContext.current
    val number = LAUNDRY_OFFICE_PHONE.filter { it.isDigit() || it == '+' }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("Contact laundry office")
        AppCard {
            Text("Phone", fontWeight = FontWeight.Bold)
            Text(LAUNDRY_OFFICE_PHONE)
            Text("Working hours", fontWeight = FontWeight.Bold)
            Text(LAUNDRY_OFFICE_HOURS)
            Text("Where", fontWeight = FontWeight.Bold)
            Text(LAUNDRY_OFFICE_PLACE)
        }
        Button(
            onClick = {
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Call the laundry office") }
    }
}

// ======================= Feedback =======================
@Composable
fun FeedbackScreen(vm: AppViewModel) {
    var rating by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("Send feedback")
        Text("How is the laundry service?")
        Row {
            (1..5).forEach { n ->
                IconButton(onClick = { rating = n; done = false }) {
                    Icon(
                        Icons.Default.Star, contentDescription = "$n stars",
                        tint = if (n <= rating) Color(0xFFF2B01E) else cs.outline
                    )
                }
            }
        }
        OutlinedTextField(
            message, { message = it; done = false }, label = { Text("Your comments (optional)") },
            minLines = 3, modifier = Modifier.fillMaxWidth()
        )
        error?.let { Text(it, color = cs.error) }
        if (done) Text("Thank you for your feedback!", color = GREEN, fontWeight = FontWeight.SemiBold)
        Button(
            onClick = {
                sending = true
                error = null
                vm.sendFeedback(rating, message) { e ->
                    sending = false
                    error = e
                    if (e == null) { done = true; rating = 0; message = "" }
                }
            },
            enabled = !sending,
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (sending) "Sending..." else "Submit feedback") }
    }
}

@Composable
fun StaffFeedbackScreen(list: List<FeedbackItem>) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Student feedback") }
        if (list.isNotEmpty()) {
            item {
                val avg = list.map { it.rating }.average()
                AppCard(container = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "Average rating: ${"%.1f".format(avg)} out of 5",
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text("${list.size} responses", color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        } else item { EmptyNote("No feedback yet.") }
        items(list, key = { it.id }) { f ->
            AppCard {
                Text("${"★".repeat(f.rating)}${"☆".repeat(5 - f.rating)}", color = Color(0xFFF2B01E))
                if (f.message.isNotBlank()) Text(f.message)
                Text(
                    "${f.studentName} (${f.rollNo}), ${dateText(f.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ======================= About =======================
@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        AppLogo(88.dp)
        Text("LaundryNest", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppCard {
            Text(
                "LaundryNest helps hostel students and the laundry staff keep track of clothes: " +
                    "block-wise drop-off days, digital tokens, live status, alerts when clothes are back, " +
                    "and a helper to answer laundry questions."
            )
            Text("Built with Kotlin, Jetpack Compose and Firebase.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Developed by $DEVELOPER_NAME", fontWeight = FontWeight.SemiBold)
        }
    }
}
