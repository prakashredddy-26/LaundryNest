package com.hostelapp.laundrynest.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.hostelapp.laundrynest.Notifier
import com.hostelapp.laundrynest.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Waits for a Google Tasks result inside a coroutine. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
}

/** Gemini model used by the assistant. Change this name if Google retires it. */
/** Gemini models the assistant tries, in order. If Google retires one, the next one is used. */
val AI_MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-3.5-flash")
const val AI_MODEL = "gemini-3.5-flash-lite"

/** Shows the technical reason under AI error messages. Set to false once everything works. */
const val SHOW_AI_ERROR_DETAILS = true

/** A person can have up to this many logins over time (a password reset creates the next one). */
private const val LOGIN_VARIANTS = 4

data class ChatMsg(val text: String, val fromUser: Boolean, val error: Boolean = false)

data class ImportState(
    val running: Boolean = false,
    val total: Int = 0,
    val created: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val message: String? = null
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val prefs = app.getSharedPreferences("notified", Context.MODE_PRIVATE)
    private val listeners = mutableListOf<ListenerRegistration>()

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _import = MutableStateFlow(ImportState())
    val importState: StateFlow<ImportState> = _import.asStateFlow()

    private val _announcements = MutableStateFlow<List<Announcement>>(emptyList())
    val announcements: StateFlow<List<Announcement>> = _announcements.asStateFlow()

    private val _feedback = MutableStateFlow<List<FeedbackItem>>(emptyList())
    val feedback: StateFlow<List<FeedbackItem>> = _feedback.asStateFlow()

    private val _chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    val chat: StateFlow<List<ChatMsg>> = _chat.asStateFlow()

    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private var chatSession: Chat? = null
    private var chatContext: String? = null
    private var modelIndex = 0
    private var sessionModelIndex = -1

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()

    private val _tokens = MutableStateFlow<List<Token>>(emptyList())
    val tokens: StateFlow<List<Token>> = _tokens.asStateFlow()

    private val _complaints = MutableStateFlow<List<Complaint>>(emptyList())
    val complaints: StateFlow<List<Complaint>> = _complaints.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    init {
        val current = auth.currentUser
        if (current == null) {
            _loading.value = false
        } else {
            viewModelScope.launch {
                try {
                    val profile = loadProfile(current.uid)
                    if (profile != null) setUser(profile) else auth.signOut()
                } catch (e: Exception) {
                    // offline or rules problem: the person simply sees the login screen
                }
                _loading.value = false
            }
        }
    }

    fun clearMessage() { _message.value = null }

    // ---------- helpers ----------
    private fun emailFor(id: String) = "${id.trim().lowercase()}@laundrynest.app"

    private val idPattern = Regex("^[A-Za-z0-9._-]{3,30}$")

    private fun friendly(e: Exception): String = when (e) {
        is FirebaseAuthUserCollisionException -> "This roll number is already registered"
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters"
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> "Wrong ID or password"
        is FirebaseNetworkException -> "No internet connection"
        is FirebaseTooManyRequestsException -> "Too many attempts. Please wait a few minutes and try again"
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Not allowed. Check the Firestore rules"
            FirebaseFirestoreException.Code.UNAVAILABLE -> "No internet connection"
            else -> "Database error: ${e.message}"
        }
        else -> "Something went wrong: ${e.message}"
    }

    private fun userFrom(d: DocumentSnapshot): User? {
        val role = d.getString("role")?.let { runCatching { Role.valueOf(it) }.getOrNull() } ?: return null
        return User(
            uid = d.id,
            rollNo = d.getString("rollNo") ?: "",
            name = d.getString("name") ?: "",
            role = role,
            hostel = d.getString("hostel") ?: "-",
            block = d.getString("block") ?: "-",
            room = d.getString("room") ?: "-"
        )
    }

    private fun tokenFrom(d: DocumentSnapshot): Token? {
        val status = d.getString("status")?.let { runCatching { Status.valueOf(it) }.getOrNull() } ?: return null
        val items = (d.get("items") as? List<*>)?.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            ClothItem(map["type"] as? String ?: "Other", (map["count"] as? Number)?.toInt() ?: 0)
        } ?: emptyList()
        return Token(
            id = d.id,
            studentUid = d.getString("studentUid") ?: "",
            studentRoll = d.getString("studentRoll") ?: "",
            studentName = d.getString("studentName") ?: "",
            hostel = d.getString("hostel") ?: "",
            block = d.getString("block") ?: "",
            items = items,
            status = status,
            submittedAt = LocalDate.ofEpochDay(d.getLong("submittedDay") ?: 0L),
            expectedReturn = LocalDate.ofEpochDay(d.getLong("expectedDay") ?: 0L)
        )
    }

    private fun complaintFrom(d: DocumentSnapshot): Complaint? {
        val type = d.getString("type")?.let { runCatching { ComplaintType.valueOf(it) }.getOrNull() } ?: return null
        return Complaint(
            id = d.id,
            tokenId = d.getString("tokenId") ?: "",
            studentUid = d.getString("studentUid") ?: "",
            studentRoll = d.getString("studentRoll") ?: "",
            studentName = d.getString("studentName") ?: "",
            type = type,
            details = d.getString("details") ?: "",
            resolved = d.getBoolean("resolved") ?: false,
            createdAt = LocalDate.ofEpochDay(d.getLong("createdDay") ?: 0L),
            createdMillis = d.getLong("createdMillis") ?: 0L
        )
    }

    private fun notificationFrom(d: DocumentSnapshot) = AppNotification(
        id = d.id,
        title = d.getString("title") ?: "",
        body = d.getString("body") ?: "",
        createdAt = d.getLong("createdAt") ?: 0L,
        read = d.getBoolean("read") ?: false
    )

    private fun announcementFrom(d: DocumentSnapshot) = Announcement(
        id = d.id,
        title = d.getString("title") ?: "",
        message = d.getString("message") ?: "",
        author = d.getString("author") ?: "Laundry office",
        createdAt = d.getLong("createdAt") ?: 0L
    )

    private fun feedbackFrom(d: DocumentSnapshot) = FeedbackItem(
        id = d.id,
        studentName = d.getString("studentName") ?: "",
        rollNo = d.getString("studentRoll") ?: "",
        rating = (d.getLong("rating") ?: 0L).toInt(),
        message = d.getString("message") ?: "",
        createdAt = d.getLong("createdAt") ?: 0L
    )

    private suspend fun loadProfile(uid: String): User? {
        val doc = db.collection("users").document(uid).get().await()
        return if (doc.exists()) userFrom(doc) else null
    }

    // ---------- live data ----------
    private fun setUser(u: User) {
        _user.value = u
        startListening(u)
    }

    private fun stopListening() {
        listeners.forEach { it.remove() }
        listeners.clear()
    }

    private fun startListening(u: User) {
        stopListening()

        // A hostel's staff member only sees that hostel. The general staff account and the admin see all.
        val hostelStaff = u.role == Role.STAFF && u.hostel.length > 1
        val tokenQuery = when {
            hostelStaff -> db.collection("tokens").whereEqualTo("hostel", u.hostel)
            u.role != Role.STUDENT -> db.collection("tokens")
            else -> db.collection("tokens").whereEqualTo("studentUid", u.uid)
        }
        listeners += tokenQuery.addSnapshotListener { snap, _ ->
            if (snap != null) {
                _tokens.value = snap.documents.mapNotNull { tokenFrom(it) }.sortedByDescending { it.number }
            }
        }

        val complaintQuery = if (u.role != Role.STUDENT) db.collection("complaints")
        else db.collection("complaints").whereEqualTo("studentUid", u.uid)
        listeners += complaintQuery.addSnapshotListener { snap, _ ->
            if (snap != null) {
                _complaints.value = snap.documents.mapNotNull { complaintFrom(it) }.sortedByDescending { it.createdMillis }
            }
        }

        listeners += db.collection("announcements").addSnapshotListener { snap, _ ->
            if (snap != null) {
                val list = snap.documents.map { announcementFrom(it) }.sortedByDescending { it.createdAt }
                _announcements.value = list
                if (u.role == Role.STUDENT) showSystemAnnouncements(list)
            }
        }

        if (u.role == Role.ADMIN) {
            listeners += db.collection("users").addSnapshotListener { snap, _ ->
                if (snap != null) {
                    _users.value = snap.documents.mapNotNull { userFrom(it) }.sortedBy { it.name.lowercase() }
                }
            }
        }

        if (u.role != Role.STUDENT) {
            listeners += db.collection("feedback").addSnapshotListener { snap, _ ->
                if (snap != null) {
                    _feedback.value = snap.documents.map { feedbackFrom(it) }.sortedByDescending { it.createdAt }
                }
            }
        }

        if (u.role == Role.STUDENT) {
            listeners += db.collection("notifications").whereEqualTo("studentUid", u.uid)
                .addSnapshotListener { snap, _ ->
                    if (snap != null) {
                        val list = snap.documents.map { notificationFrom(it) }.sortedByDescending { it.createdAt }
                        _notifications.value = list
                        showSystemNotifications(list)
                    }
                }
        }
    }

    /** Shows a phone notification once for every new unread alert. */
    private fun showSystemNotifications(list: List<AppNotification>) {
        val done = prefs.getStringSet("ids", emptySet()) ?: emptySet()
        val fresh = list.filter { !it.read && it.id !in done }
        if (fresh.isEmpty()) return
        fresh.forEach { Notifier.show(getApplication<Application>(), it.id.hashCode(), it.title, it.body) }
        val updated = HashSet<String>(done)
        updated.addAll(fresh.map { it.id })
        prefs.edit().putStringSet("ids", updated).apply()
    }

    /** Phone notification for announcements posted in the last 2 days (once each). */
    private fun showSystemAnnouncements(list: List<Announcement>) {
        val done = prefs.getStringSet("ann_ids", emptySet()) ?: emptySet()
        val cutoff = System.currentTimeMillis() - 48L * 60L * 60L * 1000L
        val fresh = list.filter { it.createdAt >= cutoff && it.id !in done }
        if (fresh.isEmpty()) return
        fresh.forEach {
            Notifier.show(getApplication<Application>(), it.id.hashCode(), "Laundry notice: ${it.title}", it.message)
        }
        val updated = HashSet<String>(done)
        updated.addAll(fresh.map { it.id })
        prefs.edit().putStringSet("ann_ids", updated).apply()
    }

    // ---------- account ----------
    private fun emailVariant(id: String, n: Int): String {
        val base = id.trim().lowercase()
        return if (n <= 1) "$base@laundrynest.app" else "$base-$n@laundrynest.app"
    }

    /** Firebase needs 6+ characters. Short passwords (such as 4-digit staff IDs) get a fixed ending. */
    private fun authPw(password: String): String = if (password.length >= 6) password else password + "@LN#"

    /**
     * The one admin login (ID ADMIN) creates its own profile the first time it logs in,
     * so no manual Firestore step is needed and a wrong document ID cannot lock the admin out.
     */
    private suspend fun bootstrapAdminProfile(id: String, variant: Int, role: Role, uid: String): User? {
        if (role != Role.ADMIN || variant != 1 || !id.trim().equals("ADMIN", ignoreCase = true)) return null
        return try {
            db.collection("users").document(uid).set(
                hashMapOf(
                    "rollNo" to "ADMIN",
                    "name" to "Administrator",
                    "role" to Role.ADMIN.name,
                    "hostel" to "-",
                    "block" to "-",
                    "room" to "-"
                )
            ).await()
            loadProfile(uid)
        } catch (e: Exception) {
            null
        }
    }

    fun login(id: String, password: String, role: Role, onResult: (String?) -> Unit) {
        if (!idPattern.matches(id.trim())) { onResult("Enter a valid ID (letters and numbers)"); return }
        if (password.isBlank()) { onResult("Enter your password"); return }
        viewModelScope.launch {
            try {
                var profile: User? = null
                var wrongRole: Role? = null
                var noProfile = false
                for (n in 1..LOGIN_VARIANTS) {
                    val res = try {
                        auth.signInWithEmailAndPassword(emailVariant(id, n), authPw(password)).await()
                    } catch (e: FirebaseAuthInvalidCredentialsException) {
                        null
                    } catch (e: FirebaseAuthInvalidUserException) {
                        null
                    }
                    val uid = res?.user?.uid ?: continue
                    val p = loadProfile(uid) ?: bootstrapAdminProfile(id, n, role, uid)
                    if (p == null) {
                        auth.signOut()
                        noProfile = true
                        continue
                    }
                    if (p.role != role) {
                        auth.signOut()
                        wrongRole = p.role
                        break
                    }
                    profile = p
                    break
                }
                val found = profile
                when {
                    found != null -> {
                        setUser(found)
                        onResult(null)
                    }
                    wrongRole != null -> onResult(
                        when (wrongRole) {
                            Role.STUDENT -> "This is a student account. Choose Student."
                            Role.STAFF -> "This is a staff account. Choose Staff."
                            else -> "This is the admin account. Choose Admin."
                        }
                    )
                    noProfile -> onResult(
                        if (role == Role.ADMIN) "The admin profile could not be created. Publish the latest Firestore rules, then try again."
                        else "This account is no longer active. Please contact the laundry office."
                    )
                    else -> onResult("Wrong ID or password")
                }
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    /** Changes the password of the person who is logged in. */
    fun changePassword(current: String, new: String, onResult: (String?) -> Unit) {
        val fu = auth.currentUser
        val email = fu?.email
        if (fu == null || email == null) { onResult("Please log in again"); return }
        if (new.length < 6) { onResult("New password must be at least 6 characters"); return }
        if (new == current) { onResult("Choose a password different from the current one"); return }
        viewModelScope.launch {
            try {
                fu.reauthenticate(EmailAuthProvider.getCredential(email, authPw(current))).await()
                fu.updatePassword(new).await()
                onResult(null)
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                onResult("Current password is wrong")
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    private fun importAuth(): FirebaseAuth {
        val ctx = getApplication<Application>()
        val app = try {
            FirebaseApp.getInstance("import")
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(ctx, FirebaseApp.getInstance().options, "import")
        }
        return FirebaseAuth.getInstance(app)
    }

    /**
     * Creates a login for [id] with [password] (using a second Firebase connection, so the admin stays
     * logged in) and returns its uid. If an old login for this ID already uses this password it is reused;
     * if it uses another password, the next version of the login is created.
     */
    private suspend fun createOrReuseLogin(id: String, password: String): String {
        val sAuth = importAuth()
        for (n in 1..LOGIN_VARIANTS) {
            val email = emailVariant(id, n)
            try {
                val uid = sAuth.createUserWithEmailAndPassword(email, authPw(password)).await().user?.uid
                sAuth.signOut()
                if (uid != null) return uid
            } catch (e: FirebaseAuthUserCollisionException) {
                try {
                    val uid = sAuth.signInWithEmailAndPassword(email, authPw(password)).await().user?.uid
                    sAuth.signOut()
                    if (uid != null) return uid
                } catch (e2: FirebaseAuthInvalidCredentialsException) {
                    // That old login uses another password: try the next version.
                }
            }
        }
        throw IllegalStateException("Too many old logins exist for ID ${id.trim()}. Delete them in the Firebase console first.")
    }

    private suspend fun profileExists(rollNo: String): Boolean =
        !db.collection("users").whereEqualTo("rollNo", rollNo.trim().uppercase()).limit(1).get().await().isEmpty

    private data class NewAccount(
        val id: String, val password: String, val name: String, val role: Role,
        val hostel: String, val block: String, val room: String
    )

    private fun profileMap(a: NewAccount) = hashMapOf(
        "rollNo" to a.id.trim().uppercase(),
        "name" to a.name.trim(),
        "role" to a.role.name,
        "hostel" to a.hostel,
        "block" to a.block,
        "room" to a.room
    )

    /** Admin only. Safe to run again: people who already exist are skipped. */
    private fun runImport(list: List<NewAccount>, what: String) {
        val me = _user.value
        if (me == null || me.role != Role.ADMIN) return
        if (_import.value.running) return
        _import.value = ImportState(running = true, total = list.size)
        viewModelScope.launch {
            var created = 0
            var skipped = 0
            var failed = 0
            var note: String? = null
            for (a in list) {
                try {
                    if (profileExists(a.id)) {
                        skipped++
                    } else {
                        val uid = createOrReuseLogin(a.id, a.password)
                        db.collection("users").document(uid).set(profileMap(a)).await()
                        created++
                    }
                } catch (e: FirebaseTooManyRequestsException) {
                    failed++
                    note = "Firebase paused new sign-ups for a while. Wait about an hour, then press the button again. Finished $what are skipped."
                    break
                } catch (e: Exception) {
                    failed++
                    note = friendly(e)
                }
                _import.value = ImportState(true, list.size, created, skipped, failed, note)
                delay(250)
            }
            _import.value = ImportState(false, list.size, created, skipped, failed, note ?: "Finished")
        }
    }

    fun importStudents() = runImport(
        SEED_STUDENTS.map { NewAccount(it.reg, it.reg, it.name, Role.STUDENT, it.hostel, it.block, it.room) },
        "students"
    )

    fun importStaff() = runImport(
        SEED_STAFF.map { NewAccount(it.id, it.id, it.name, Role.STAFF, it.hostel, "-", "-") },
        "staff"
    )

    // ---------- admin: manage users ----------
    private fun isAdmin(): Boolean = _user.value?.role == Role.ADMIN

    fun addUser(
        role: Role, name: String, id: String, password: String,
        hostel: String, block: String, room: String, onResult: (String?) -> Unit
    ) {
        if (!isAdmin()) { onResult("Only the admin can add users"); return }
        if (role == Role.ADMIN) { onResult("There is only one admin"); return }
        if (name.isBlank()) { onResult("Enter the full name"); return }
        if (!idPattern.matches(id.trim())) {
            onResult("ID can have letters, numbers, dot, dash and underscore only (3 to 30 characters)")
            return
        }
        if (password.length < 4) { onResult("Password must be at least 4 characters"); return }
        if (role == Role.STUDENT && (hostel.length < 2 || block.isBlank() || room.isBlank())) {
            onResult("Choose the hostel and block, and enter the room number")
            return
        }
        viewModelScope.launch {
            try {
                if (profileExists(id)) { onResult("This ID is already in use"); return@launch }
                val uid = createOrReuseLogin(id, password)
                val account = NewAccount(
                    id, password, name, role,
                    if (hostel.isBlank()) "-" else hostel,
                    if (role == Role.STUDENT) block else "-",
                    if (role == Role.STUDENT) room.trim() else "-"
                )
                db.collection("users").document(uid).set(profileMap(account)).await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    /** The person can no longer log in. Their old tokens stay for the records. */
    fun removeUser(target: User, onResult: (String?) -> Unit) {
        if (!isAdmin()) { onResult("Only the admin can remove users"); return }
        if (target.role == Role.ADMIN) { onResult("The admin cannot be removed"); return }
        viewModelScope.launch {
            try {
                db.collection("users").document(target.uid).delete().await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    private suspend fun moveStudentData(collection: String, oldUid: String, newUid: String) {
        val snap = db.collection(collection).whereEqualTo("studentUid", oldUid).get().await()
        snap.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.update(it.reference, "studentUid", newUid) }
            batch.commit().await()
        }
    }

    /**
     * For someone who forgot their password: gives them a fresh login whose password is their
     * registration number (staff: their staff ID), and moves their tokens and messages to it.
     */
    fun resetPassword(target: User, onResult: (String?) -> Unit) {
        if (!isAdmin()) { onResult("Only the admin can reset passwords"); return }
        if (target.role == Role.ADMIN) { onResult("Reset the admin password from Change password"); return }
        viewModelScope.launch {
            try {
                val newUid = createOrReuseLogin(target.rollNo, target.rollNo)
                if (newUid != target.uid) {
                    db.collection("users").document(newUid).set(
                        profileMap(
                            NewAccount(target.rollNo, "", target.name, target.role, target.hostel, target.block, target.room)
                        )
                    ).await()
                    if (target.role == Role.STUDENT) {
                        moveStudentData("tokens", target.uid, newUid)
                        moveStudentData("complaints", target.uid, newUid)
                        moveStudentData("notifications", target.uid, newUid)
                    }
                    db.collection("users").document(target.uid).delete().await()
                }
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    private suspend fun deleteAll(query: Query) {
        val snap = query.get().await()
        snap.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    /** Removes every student, token, complaint, message and feedback. Staff and announcements stay. */
    fun resetStudentData(onResult: (String?) -> Unit) {
        if (!isAdmin()) { onResult("Only the admin can do this"); return }
        viewModelScope.launch {
            try {
                for (c in listOf("tokens", "complaints", "notifications", "feedback")) {
                    deleteAll(db.collection(c))
                }
                deleteAll(db.collection("users").whereEqualTo("role", Role.STUDENT.name))
                db.collection("meta").document("counters").delete().await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    fun logout() {
        stopListening()
        auth.signOut()
        _user.value = null
        _tokens.value = emptyList()
        _complaints.value = emptyList()
        _notifications.value = emptyList()
        _announcements.value = emptyList()
        _feedback.value = emptyList()
        _users.value = emptyList()
        resetAssistant()
    }

    // ---------- staff actions ----------
    suspend fun findStudent(roll: String): User? {
        val r = roll.trim().uppercase()
        if (r.length < 3) return null
        return try {
            val snap = db.collection("users")
                .whereEqualTo("rollNo", r).whereEqualTo("role", Role.STUDENT.name)
                .limit(1).get().await()
            snap.documents.firstOrNull()?.let { userFrom(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    // ---------- personal messages (shown under the bell icon) ----------
    private suspend fun sendMessage(studentUid: String, title: String, body: String) {
        db.collection("notifications").add(
            hashMapOf(
                "studentUid" to studentUid,
                "title" to title,
                "body" to body,
                "createdAt" to System.currentTimeMillis(),
                "read" to false
            )
        ).await()
    }

    private fun submittedBody(
        student: User, staffName: String, id: String, items: List<ClothItem>, today: LocalDate
    ): String {
        val total = items.sumOf { it.count }
        val list = items.joinToString(", ") { "${it.count} ${it.type.lowercase()}" }
        val time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
        return "We received your clothes at the ${student.hostel} laundry room.\n\n" +
            "Token: $id\n" +
            "Items ($total): $list\n" +
            "Received by: $staffName\n" +
            "Date and time: ${Schedule.fmt(today)}, $time\n" +
            "Expected back: between ${Schedule.fmt(today.plusDays(3))} and ${Schedule.fmt(today.plusDays(6))} (usually 3 to 6 days)."
    }

    private fun statusMessage(t: Token, status: Status): Pair<String, String>? = when (status) {
        Status.IN_LAUNDRY ->
            "Clothes sent for washing" to
                "Token ${t.id} (${t.total} items) has been sent to the laundry for washing and ironing.\n\n" +
                "Expected back around ${Schedule.fmt(t.expectedReturn)}. We will message you as soon as it reaches your hostel."
        Status.RETURNED ->
            "Your clothes are back" to
                "Token ${t.id} (${t.total} items) is ready. Collect it from the hostel laundry room.\n\n" +
                "Please check every item against your token before you leave the desk. " +
                "If anything is missing or damaged, open the Tokens tab and use Report a problem."
        Status.COLLECTED ->
            "Clothes collected" to
                "You collected token ${t.id} (${t.total} items). Thank you!\n\n" +
                "If something is missing or damaged, you can still use Report a problem on that token. " +
                "We would love your feedback: open the menu and choose Send feedback."
        else -> null
    }

    fun createToken(roll: String, items: List<ClothItem>, onResult: (Token?, String?) -> Unit) {
        val clean = items.filter { it.count > 0 }
        val total = clean.sumOf { it.count }
        if (total !in MIN_ITEMS..MAX_ITEMS) {
            onResult(null, "A submission must have $MIN_ITEMS to $MAX_ITEMS items. You entered $total.")
            return
        }
        viewModelScope.launch {
            try {
                val student = findStudent(roll)
                if (student == null) {
                    onResult(null, "No student found with ID \"${roll.trim()}\"")
                    return@launch
                }
                val staff = _user.value
                if (staff != null && staff.role == Role.STAFF && staff.hostel.length > 1 &&
                    student.hostel != staff.hostel
                ) {
                    onResult(null, "${student.name} lives in ${student.hostel}. You handle ${staff.hostel}.")
                    return@launch
                }
                val today = LocalDate.now()
                // Students can only hand over clothes on their own block's days. Only the admin may make an exception.
                if ((staff == null || staff.role != Role.ADMIN) && !Schedule.isDropDay(student.block, today)) {
                    val days = Schedule.days[student.block]?.joinToString(" and ") { Schedule.dayName(it) }
                        ?: "its own days"
                    onResult(
                        null,
                        "Today is not Block ${student.block}'s day. Block ${student.block} students can submit on $days."
                    )
                    return@launch
                }
                val dup = db.collection("tokens")
                    .whereEqualTo("studentUid", student.uid)
                    .whereEqualTo("submittedDay", today.toEpochDay())
                    .limit(1).get().await()
                if (!dup.isEmpty) {
                    onResult(null, "${student.name} has already submitted clothes today")
                    return@launch
                }

                val expected = today.plusDays(4)   // laundry takes 3 to 6 days
                val data = hashMapOf<String, Any>(
                    "studentUid" to student.uid,
                    "studentRoll" to student.rollNo,
                    "studentName" to student.name,
                    "hostel" to student.hostel,
                    "block" to student.block,
                    "items" to clean.map { hashMapOf("type" to it.type, "count" to it.count) },
                    "status" to Status.SUBMITTED.name,
                    "submittedDay" to today.toEpochDay(),
                    "expectedDay" to expected.toEpochDay(),
                    "createdAt" to System.currentTimeMillis()
                )
                val counterRef = db.collection("meta").document("counters")
                val newId = db.runTransaction { tx ->
                    val next = (tx.get(counterRef).getLong("token") ?: 1000L) + 1L
                    tx.set(counterRef, hashMapOf("token" to next))
                    val id = "T$next"
                    tx.set(db.collection("tokens").document(id), data)
                    id
                }.await()

                // Tell the student straight away (shown under the bell icon).
                runCatching {
                    sendMessage(
                        student.uid,
                        "Clothes submitted (token $newId)",
                        submittedBody(student, _user.value?.name ?: "Laundry staff", newId, clean, today)
                    )
                }

                onResult(
                    Token(
                        newId, student.uid, student.rollNo, student.name, student.hostel, student.block,
                        clean, Status.SUBMITTED, today, expected
                    ),
                    null
                )
            } catch (e: Exception) {
                onResult(null, friendly(e))
            }
        }
    }

    fun updateStatus(token: Token, status: Status) {
        viewModelScope.launch {
            try {
                db.collection("tokens").document(token.id).update("status", status.name).await()
                statusMessage(token, status)?.let { (title, body) ->
                    sendMessage(token.studentUid, title, body)
                }
            } catch (e: Exception) {
                _message.value = friendly(e)
            }
        }
    }

    fun sendAllNewToLaundry() {
        viewModelScope.launch {
            try {
                // A hostel's staff member only sends that hostel's tokens.
                val me = _user.value
                var query: Query = db.collection("tokens").whereEqualTo("status", Status.SUBMITTED.name)
                if (me != null && me.role == Role.STAFF && me.hostel.length > 1) {
                    query = query.whereEqualTo("hostel", me.hostel)
                }
                val snap = query.get().await()
                snap.documents.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { d ->
                        batch.update(d.reference, "status", Status.IN_LAUNDRY.name)
                        val t = tokenFrom(d)
                        val msg = if (t != null) statusMessage(t, Status.IN_LAUNDRY) else null
                        if (t != null && msg != null) {
                            batch.set(
                                db.collection("notifications").document(),
                                hashMapOf(
                                    "studentUid" to t.studentUid,
                                    "title" to msg.first,
                                    "body" to msg.second,
                                    "createdAt" to System.currentTimeMillis(),
                                    "read" to false
                                )
                            )
                        }
                    }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                _message.value = friendly(e)
            }
        }
    }

    fun resolveComplaint(id: String) {
        viewModelScope.launch {
            try {
                db.collection("complaints").document(id).update("resolved", true).await()
                _complaints.value.firstOrNull { it.id == id }?.let { c ->
                    sendMessage(
                        c.studentUid,
                        "Your complaint was resolved",
                        "Staff marked your complaint about token ${c.tokenId} (${c.type.label}) as resolved.\n\n" +
                            "If it is still not fixed, you can report it again from the Tokens tab or contact the laundry office."
                    )
                }
            } catch (e: Exception) {
                _message.value = friendly(e)
            }
        }
    }

    // ---------- student actions ----------
    fun raiseComplaint(token: Token, type: ComplaintType, details: String, onResult: (String?) -> Unit) {
        val u = _user.value
        if (u == null) { onResult("Please log in again"); return }
        if (details.isBlank()) { onResult("Describe the problem so staff can check"); return }
        viewModelScope.launch {
            try {
                db.collection("complaints").add(
                    hashMapOf(
                        "tokenId" to token.id,
                        "studentUid" to u.uid,
                        "studentRoll" to u.rollNo,
                        "studentName" to u.name,
                        "type" to type.name,
                        "details" to details.trim(),
                        "resolved" to false,
                        "createdDay" to LocalDate.now().toEpochDay(),
                        "createdMillis" to System.currentTimeMillis()
                    )
                ).await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    fun markNotificationsRead() {
        val u = _user.value ?: return
        viewModelScope.launch {
            try {
                val snap = db.collection("notifications")
                    .whereEqualTo("studentUid", u.uid).whereEqualTo("read", false).get().await()
                if (snap.isEmpty) return@launch
                val batch = db.batch()
                snap.documents.forEach { batch.update(it.reference, "read", true) }
                batch.commit().await()
            } catch (e: Exception) {
                // not important enough to show
            }
        }
    }

    // ---------- announcements and feedback ----------
    fun postAnnouncement(title: String, message: String, onResult: (String?) -> Unit) {
        val u = _user.value
        if (u == null || u.role == Role.STUDENT) { onResult("Only staff can post announcements"); return }
        if (title.isBlank() || message.isBlank()) { onResult("Write a title and a message"); return }
        viewModelScope.launch {
            try {
                db.collection("announcements").add(
                    hashMapOf(
                        "title" to title.trim(),
                        "message" to message.trim(),
                        "author" to u.name,
                        "createdAt" to System.currentTimeMillis()
                    )
                ).await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            try {
                db.collection("announcements").document(id).delete().await()
            } catch (e: Exception) {
                _message.value = friendly(e)
            }
        }
    }

    fun sendFeedback(rating: Int, message: String, onResult: (String?) -> Unit) {
        val u = _user.value
        if (u == null) { onResult("Please log in again"); return }
        if (rating !in 1..5) { onResult("Tap the stars to give a rating"); return }
        viewModelScope.launch {
            try {
                db.collection("feedback").add(
                    hashMapOf(
                        "studentUid" to u.uid,
                        "studentRoll" to u.rollNo,
                        "studentName" to u.name,
                        "rating" to rating,
                        "message" to message.trim(),
                        "createdAt" to System.currentTimeMillis()
                    )
                ).await()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            }
        }
    }

    // ---------- AI assistant (students, staff and admin) ----------
    fun resetAssistant() {
        chatSession = null
        chatContext = null
        _chat.value = emptyList()
        _chatBusy.value = false
    }

    fun askAssistant(question: String) {
        val q = question.trim()
        if (q.isEmpty() || _chatBusy.value) return
        _chat.value = _chat.value + ChatMsg(q, true)
        _chatBusy.value = true
        viewModelScope.launch {
            try {
                val reply = askWithFallback(q)
                _chat.value = _chat.value + ChatMsg(reply, false)
            } catch (e: Exception) {
                android.util.Log.e("LaundryAI", "Assistant error", e)
                _chat.value = _chat.value + ChatMsg(aiError(e), false, error = true)
            }
            _chatBusy.value = false
        }
    }

    /** Tries the models in order. A retired or overloaded model is skipped. */
    private suspend fun askWithFallback(q: String): String {
        var lastError: Exception = IllegalStateException("No AI model is available")
        var tries = 0
        var busyCount = 0
        while (modelIndex < AI_MODELS.size && tries < 6) {
            tries++
            try {
                val prompt = assistantPrompt()
                if (chatSession == null || prompt != chatContext || sessionModelIndex != modelIndex) {
                    chatSession = buildChat(AI_MODELS[modelIndex], prompt, chatHistory())
                    chatContext = prompt
                    sessionModelIndex = modelIndex
                }
                val text = withTimeoutOrNull(45_000L) { chatSession!!.sendMessage(q).text }
                    ?: throw java.util.concurrent.TimeoutException("The AI took too long to answer")
                val reply = text.trim()
                if (reply.isNotEmpty()) return reply
                throw IllegalStateException("The AI sent an empty answer")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                chatSession = null
                val m = (e.message ?: "").lowercase()
                val modelProblem = "not found" in m || "404" in m || "no longer" in m || "deprecat" in m ||
                    "retired" in m || "not supported" in m || "unsupported" in m || "invalid model" in m
                val busy = e is java.util.concurrent.TimeoutException || "503" in m || "500" in m ||
                    "overload" in m || "unavailable" in m || "timed out" in m || "timeout" in m ||
                    "internal" in m || "empty answer" in m
                when {
                    modelProblem -> modelIndex++
                    busy -> {
                        busyCount++
                        if (busyCount % 2 == 0) modelIndex++ else delay(1500)
                    }
                    else -> throw e
                }
            }
        }
        modelIndex = 0
        throw lastError
    }

    /** Earlier question-and-answer pairs, so the AI remembers the conversation. */
    private fun chatHistory(): List<Content> {
        val msgs = _chat.value.dropLast(1)   // the newest question is sent separately
        val out = mutableListOf<Content>()
        var i = 0
        while (i + 1 < msgs.size) {
            val a = msgs[i]
            val b = msgs[i + 1]
            if (a.fromUser && !b.fromUser && !b.error) {
                out.add(content("user") { text(a.text) })
                out.add(content("model") { text(b.text) })
                i += 2
            } else {
                i += 1
            }
        }
        return out
    }

    private fun buildChat(modelName: String, prompt: String, history: List<Content>): Chat {
        val model = Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = modelName,
                systemInstruction = content { text(prompt) }
            )
        return model.startChat(history)
    }

    private fun aiError(e: Exception): String {
        val m = (e.message ?: "").lowercase()
        val base = when {
            "app check" in m || "403" in m || "permission" in m || "not enabled" in m ||
                "has not been used" in m || "api key" in m ->
                "The AI helper is not switched on yet. Please contact the app owner."
            "quota" in m || "429" in m || "exhausted" in m || ("rate" in m && "limit" in m) ->
                "The AI helper is busy right now. Please try again in a minute."
            e is FirebaseNetworkException || "network" in m || "unable to resolve" in m ->
                "No internet connection."
            e is java.util.concurrent.TimeoutException || "took too long" in m || "timed out" in m ->
                "The AI took too long to answer. Please try again."
            else -> "Sorry, I could not answer that. Please try again."
        }
        return if (SHOW_AI_ERROR_DETAILS) {
            base + "\n\n(" + e.javaClass.simpleName + ": " + (e.message ?: "no message").take(160) + ")"
        } else {
            base
        }
    }

    private fun assistantPrompt(): String {
        val u = _user.value
        return if (u != null && u.role != Role.STUDENT) staffPrompt(u) else studentPrompt(u)
    }

    private fun staffPrompt(u: User): String {
        val today = LocalDate.now()
        val tokens = _tokens.value
        val hostelStaff = u.role == Role.STAFF && u.hostel.length > 1
        val scope = if (hostelStaff) u.hostel else "all hostels"
        val perStage = Status.entries.joinToString("\n") { st -> "- ${st.label}: ${tokens.count { it.status == st }}" }
        val blocks = Schedule.blocksToday(today)
        val openComplaints = if (hostelStaff) {
            _complaints.value.count { c -> !c.resolved && tokens.any { it.id == c.tokenId } }
        } else {
            _complaints.value.count { !it.resolved }
        }
        val who = if (u.role == Role.ADMIN) "the admin of the laundry system" else "a laundry staff member"
        val notices = _announcements.value.take(3).joinToString("\n") { "- ${it.title}: ${it.message}" }
            .ifBlank { "- None" }

        val summary =
            "THIS PERSON:\n" +
                "- First name: ${u.name.substringBefore(' ')}\n" +
                "- Works for: $scope\n" +
                "- Today is ${Schedule.dayName(today)}, ${Schedule.fmt(today)}. " +
                (if (blocks.isEmpty()) "Laundry is closed today.\n" else "Clothes are collected from Block ${blocks.joinToString(", ")} today.\n") +
                "- Open complaints: $openComplaints\n" +
                "- Tokens by stage:\n$perStage"

        return """
            You are LaundryNest Assistant, a smart and friendly AI assistant inside a university hostel laundry app, similar to ChatGPT or Gemini.
            You are talking to $who. You can answer ANY question: work questions, writing messages or announcements, general knowledge, translations, studies, everyday advice and more. Be accurate and helpful.
            When a question is about the laundry app or their work, use the FACTS and the summary below. Never invent token or student details; if you do not know, say so.
            Style: clear, friendly and concise, usually under 150 words unless asked for detail. Use plain text only: no markdown symbols such as asterisks or hashes. For lists use simple numbers or dashes.
            Reply in the language the person writes in (English, Hindi, Punjabi or others).
            Safety: do not help with anything harmful, illegal, sexual or hateful, and never share private information about students. Decline politely and suggest a safer alternative.
            You are an AI, not a person.

            FACTS ABOUT THE LAUNDRY SYSTEM:
            - Drop-off days: Block A Monday and Thursday. Block B Tuesday and Friday. Block C Wednesday and Saturday. Sunday is closed.
            - Each submission must be $MIN_ITEMS to $MAX_ITEMS items. Innerwear is not accepted.
            - Clothes come back in 3 to 6 days. Students get a message and a phone notification at each important step.
            - Staff app guide: Today shows the numbers. New token: tap Scan student QR code (or type the registration number), choose the clothes, press Create token. Tokens: search, filter, and press the button on a token to move it to the next stage (Send to laundry, Mark returned to hostel, Mark collected). Complaints: read a complaint and press Mark resolved. The menu has Calendar, Post announcement, Student feedback, Ask LaundryNest, Change password.
            - A student who forgot their password should ask the admin. The admin opens Users, finds the student and presses Reset password. Their password becomes their registration number.
            - The admin has Overview, Users (add, remove, reset password), Tokens and Complaints tabs, plus tools to import accounts.

            LATEST NOTICES FROM THE OFFICE:
            $notices

        """.trimIndent() + "\n" + summary
    }

    private fun studentPrompt(u: User?): String {
        val today = LocalDate.now()
        val office = if (LAUNDRY_OFFICE_PHONE.all { it == '0' }) "the laundry office"
        else "the laundry office on $LAUNDRY_OFFICE_PHONE"

        val student = if (u == null) "" else {
            val isDay = Schedule.isDropDay(u.block)
            val next = Schedule.nextDropDay(u.block)
            val tokenLines = _tokens.value.take(5).joinToString("\n") {
                "- ${it.id}: ${it.status.label}. ${it.total} items (" +
                    it.items.joinToString { i -> "${i.count} ${i.type.lowercase()}" } +
                    "). Submitted ${Schedule.fmt(it.submittedAt)}, expected back around ${Schedule.fmt(it.expectedReturn)}"
            }.ifBlank { "- No tokens yet" }
            val openComplaints = _complaints.value.count { !it.resolved && it.studentUid == u.uid }
            "THIS STUDENT (use only their first name):\n" +
                "- First name: ${u.name.substringBefore(' ')}\n" +
                "- ${u.hostel}, Block ${u.block}, Room ${u.room}\n" +
                "- Today is ${Schedule.dayName(today)}, ${Schedule.fmt(today)}. Today ${if (isDay) "IS" else "is NOT"} their drop-off day.\n" +
                "- Next drop-off day: ${if (next != null) Schedule.dayName(next) + ", " + Schedule.fmt(next) else "unknown"}\n" +
                "- Open complaints: $openComplaints\n" +
                "- Their latest tokens:\n$tokenLines"
        }

        val notices = _announcements.value.take(3).joinToString("\n") { "- ${it.title}: ${it.message}" }
            .ifBlank { "- None" }

        return """
            You are LaundryNest Assistant, a smart and friendly AI assistant inside a university hostel laundry app, similar to ChatGPT or Gemini.
            You can answer ANY question the student asks: studies, general knowledge, coding, career, wellbeing, writing help, translations, everyday advice and more. Be accurate and helpful.
            You also know this app and the student's laundry details below. When a question is about laundry, the app, drop-off days or their clothes, use the FACTS and the STUDENT information. Never invent laundry facts or token details; if you are not sure, tell them to contact $office.
            Style: clear, friendly and concise, usually under 150 words unless the student asks for detail. Use plain text only: no markdown symbols such as asterisks or hashes. For lists use simple numbers or dashes.
            Reply in the language the student writes in (English, Hindi, Punjabi or others).
            Safety: do not help with anything harmful, illegal, sexual or hateful, and never share private information about other students. Decline politely and suggest a safer alternative. For medical, legal or money questions give general information and suggest a professional.
            You are an AI, not a person.

            FACTS ABOUT THE LAUNDRY SYSTEM:
            - Drop-off days: Block A Monday and Thursday. Block B Tuesday and Friday. Block C Wednesday and Saturday. Sunday is closed.
            - Each submission must be $MIN_ITEMS to $MAX_ITEMS items (shirts, T-shirts, pants, shorts, bedsheets, towels). Innerwear is not accepted.
            - Clothes come back in 3 to 6 days. The student gets an alert in the app and a phone notification, then collects them from the hostel laundry room.
            - Staff create a digital token when clothes are handed over. Statuses: Submitted, In laundry, Returned to hostel, Collected. Keep the token number until you collect and check the items.
            - The student shows the QR code on the Profile tab to the laundry desk when handing over clothes.
            - Missing, wrong or damaged clothes: open the Tokens tab and tap Report a problem on that token. Staff review it.
            - App guide: Home shows today's drop-off status and active orders. Schedule shows block days. Tokens lists all tokens. Alerts shows messages. The bell icon opens personal messages. The menu at the top left has Ask LaundryNest, Calendar, Announcements, Laundry rules and FAQ, Contact laundry office, Send feedback and Change password.
            - Laundry office: $LAUNDRY_OFFICE_HOURS, at: $LAUNDRY_OFFICE_PLACE.
            - If a student forgets their password, they should ask the admin to reset it (the hostel's laundry staff can help them reach the admin). The new password will be their registration number, and they can change it after logging in.

            LATEST NOTICES FROM THE OFFICE:
            $notices

        """.trimIndent() + "\n" + student
    }

    override fun onCleared() {
        stopListening()
        super.onCleared()
    }
}
