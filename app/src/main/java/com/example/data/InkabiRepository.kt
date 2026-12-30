package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class InkabiRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    // --- USER PROFILE & BOOTSTRAP ---
    suspend fun getUserAccount(uid: String): Result<UserAccount?> = try {
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        Result.success(snap.toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$uid")
        Result.failure(e)
    }

    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE) }

    suspend fun getInviteByEmail(emailLower: String): Result<AccountInvite?> = try {
        val clean = emailLower.trim().lowercase(Locale.ROOT)
        val snap = db.collection("invites").document(clean).get().await()
        Result.success(snap.toObject(AccountInvite::class.java, ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "invites/$emailLower")
        Result.failure(e)
    }

    suspend fun ensureBootstrapAdmin(
        uid: String,
        emailLower: String,
        username: String,
        fullName: String
    ): Result<UserAccount> = try {
        val cleanEmail = emailLower.trim().lowercase(Locale.ROOT)
        val cleanUser = username.trim().take(60).ifBlank { "inkabi_admin" }
        val cleanName = fullName.trim().take(100).ifBlank { "Inkabi Administrator" }

        val adminRef = db.collection("admins").document(uid)
        if (!adminRef.get().await().exists()) {
            adminRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to cleanEmail,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val userRef = db.collection("users").document(uid)
        val existingSnap = userRef.get().await()
        if (!existingSnap.exists()) {
            userRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to cleanEmail,
                    "username" to cleanUser,
                    "fullName" to cleanName,
                    "role" to UserRole.ADMIN.name,
                    "active" to true,
                    "locked" to false,
                    "failedAttempts" to 0L,
                    "registeredDeviceId" to "",
                    "registeredDeviceName" to "",
                    "assignedClassIds" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val settingsRef = db.collection("settings").document("platform")
        if (!settingsRef.get().await().exists()) {
            settingsRef.set(
                mapOf(
                    "platformName" to PLATFORM_NAME,
                    "slogan" to PLATFORM_SLOGAN,
                    "motto" to PLATFORM_MOTTO,
                    "allowStudentJoinRequests" to true,
                    "maxFailedAttempts" to MAX_FAILED_ATTEMPTS.toLong(),
                    "requireDeviceBinding" to true,
                    "supportContact" to cleanEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val account = userRef.get().await()
            .toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE)
            ?: error("Could not read initialized Admin account.")
        logActivity(uid, account.fullName, account.role, "ADMIN_SIGN_IN", "Verified protected Admin session.")
        Result.success(account)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        Result.failure(e)
    }

    suspend fun registerFromInvite(
        uid: String,
        invite: AccountInvite
    ): Result<UserAccount> = try {
        val userRef = db.collection("users").document(uid)
        userRef.set(
            mapOf(
                "uid" to uid,
                "email" to invite.email.trim().lowercase(Locale.ROOT),
                "username" to invite.username.trim().take(60),
                "fullName" to invite.fullName.trim().take(100),
                "role" to invite.role,
                "active" to true,
                "locked" to false,
                "failedAttempts" to 0L,
                "registeredDeviceId" to "",
                "registeredDeviceName" to "",
                "assignedClassIds" to invite.assignedClassIds,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val created = userRef.get().await()
            .toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE)
            ?: error("Failed to load registered account.")
        logActivity(uid, created.fullName, created.role, "ACCOUNT_ACTIVATED", "Activated ${created.role} account via invite.")
        Result.success(created)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$uid")
        Result.failure(e)
    }

    suspend fun recordFailedAttempt(uid: String, currentAttempts: Long): Result<Long> = try {
        val next = (currentAttempts + 1L).coerceAtMost(100L)
        val shouldLock = next >= MAX_FAILED_ATTEMPTS
        db.collection("users").document(uid).update(
            mapOf(
                "failedAttempts" to next,
                "locked" to shouldLock,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(next)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    suspend fun clearFailedAttempts(uid: String): Result<Unit> = try {
        db.collection("users").document(uid).update(
            mapOf(
                "failedAttempts" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    suspend fun bindDeviceOnce(uid: String, deviceId: String, deviceName: String): Result<Unit> = try {
        require(deviceId.length >= 8) { "Invalid device identifier." }
        db.collection("users").document(uid).update(
            mapOf(
                "registeredDeviceId" to deviceId.take(128),
                "registeredDeviceName" to deviceName.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    // --- ADMIN USER & INVITE MANAGEMENT ---
    fun observeAllUsers(): Flow<List<UserAccount>> =
        db.collection("users").snapshots().map { snap ->
            snap.toObjects(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.fullName.lowercase(Locale.ROOT) }
        }

    fun observeAllInvites(): Flow<List<AccountInvite>> =
        db.collection("invites").snapshots().map { snap ->
            snap.toObjects(AccountInvite::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.email }
        }

    suspend fun saveInvite(
        email: String,
        username: String,
        fullName: String,
        role: UserRole,
        assignedClassIds: List<String>,
        active: Boolean = true
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        require(cleanEmail.matches(Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$"))) {
            "Enter a valid email address."
        }
        require(username.trim().length in 2..60) { "Username must be 2–60 characters." }
        require(fullName.trim().length in 2..100) { "Full name must be 2–100 characters." }
        val inviteRole = if (role == UserRole.ADMIN) UserRole.TEACHER else role

        val docRef = db.collection("invites").document(cleanEmail)
        val existing = docRef.get().await()
        if (existing.exists()) {
            docRef.update(
                mapOf(
                    "username" to username.trim(),
                    "fullName" to fullName.trim(),
                    "role" to inviteRole.name,
                    "assignedClassIds" to assignedClassIds.take(100),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "email" to cleanEmail,
                    "username" to username.trim(),
                    "fullName" to fullName.trim(),
                    "role" to inviteRole.name,
                    "assignedClassIds" to assignedClassIds.take(100),
                    "active" to active,
                    "createdByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "INVITE_SAVED", "Configured ${inviteRole.label} invite for $cleanEmail")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "invites/$email")
        Result.failure(e)
    }

    suspend fun deleteInvite(email: String): Result<Unit> = try {
        val clean = email.trim().lowercase(Locale.ROOT)
        db.collection("invites").document(clean).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "invites/$email")
        Result.failure(e)
    }

    suspend fun adminResetDevice(user: UserAccount): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("users").document(user.uid).update(
            mapOf(
                "registeredDeviceId" to "",
                "registeredDeviceName" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "DEVICE_RESET", "Reset registered device for ${user.fullName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
        Result.failure(e)
    }

    suspend fun adminUnlockAccount(user: UserAccount): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("users").document(user.uid).update(
            mapOf(
                "locked" to false,
                "failedAttempts" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "ACCOUNT_UNLOCKED", "Unlocked account for ${user.fullName}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
        Result.failure(e)
    }

    suspend fun adminSetUserRole(user: UserAccount, newRole: UserRole): Result<Unit> = try {
        val adminUid = requireUserId()
        require(user.uid != adminUid || newRole == UserRole.ADMIN) { "Cannot demote your own Admin account." }
        db.collection("users").document(user.uid).update(
            mapOf(
                "role" to newRole.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "ROLE_UPDATED", "Set ${user.fullName} role to ${newRole.label}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
        Result.failure(e)
    }

    suspend fun adminToggleUserActive(user: UserAccount, active: Boolean): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("users").document(user.uid).update(
            mapOf(
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "USER_STATUS", "Set ${user.fullName} active=$active")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
        Result.failure(e)
    }

    // --- CLASSROOMS (Role-aligned queries!) ---
    fun observeClassroomsForRole(uid: String, role: UserRole): Flow<List<Classroom>> {
        val query = when (role) {
            UserRole.ADMIN -> db.collection("classrooms")
            UserRole.TEACHER -> db.collection("classrooms").whereEqualTo("teacherUid", uid)
            UserRole.STUDENT, UserRole.CLASS_REP ->
                db.collection("classrooms").whereArrayContains("memberUids", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(Classroom::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    suspend fun saveClassroom(
        existingId: String?,
        name: String,
        grade: String,
        subject: String,
        description: String,
        teacherUid: String,
        teacherName: String,
        scheduleText: String,
        liveRoomUrl: String,
        liveRoomTitle: String
    ): Result<String> = try {
        val adminUid = requireUserId()
        require(name.trim().length in 2..100) { "Class name must be 2–100 characters." }
        require(grade.trim().isNotEmpty()) { "Grade is required." }
        val cleanUrl = liveRoomUrl.trim()
        require(cleanUrl.isEmpty() || cleanUrl.startsWith("https://")) {
            "Live video link must start with https://"
        }

        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("classrooms").document()
        } else {
            db.collection("classrooms").document(existingId)
        }

        if (existingId.isNullOrBlank()) {
            docRef.set(
                mapOf(
                    "name" to name.trim().take(100),
                    "grade" to grade.trim().take(40),
                    "subject" to subject.trim().take(80).ifBlank { "Mathematics" },
                    "description" to description.trim().take(600),
                    "teacherUid" to teacherUid.trim().take(128),
                    "teacherName" to teacherName.trim().take(100),
                    "classRepUid" to "",
                    "classRepName" to "",
                    "memberUids" to emptyList<String>(),
                    "liveRoomUrl" to cleanUrl.take(500),
                    "liveRoomTitle" to liveRoomTitle.trim().take(120),
                    "liveActive" to false,
                    "scheduleText" to scheduleText.trim().take(120),
                    "createdByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.update(
                mapOf(
                    "name" to name.trim().take(100),
                    "grade" to grade.trim().take(40),
                    "subject" to subject.trim().take(80).ifBlank { "Mathematics" },
                    "description" to description.trim().take(600),
                    "teacherUid" to teacherUid.trim().take(128),
                    "teacherName" to teacherName.trim().take(100),
                    "liveRoomUrl" to cleanUrl.take(500),
                    "liveRoomTitle" to liveRoomTitle.trim().take(120),
                    "scheduleText" to scheduleText.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "CLASS_SAVED", "Saved classroom '${name.trim()}'")
        Result.success(docRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "classrooms/${existingId ?: "new"}")
        Result.failure(e)
    }

    suspend fun deleteClassroom(classId: String, name: String): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("classrooms").document(classId).delete().await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "CLASS_DELETED", "Deleted classroom '$name'")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "classrooms/$classId")
        Result.failure(e)
    }

    suspend fun updateClassroomMembers(classroom: Classroom, newMemberUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val deduped = newMemberUids.distinct().take(200)
        db.collection("classrooms").document(classroom.id).update(
            mapOf(
                "memberUids" to deduped,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logActivity(uid, "Staff", UserRole.ADMIN.name, "CLASS_ROSTER", "Updated roster for '${classroom.name}' (${deduped.size} students)")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "classrooms/${classroom.id}")
        Result.failure(e)
    }

    suspend fun assignClassRep(classroom: Classroom, rep: UserAccount?): Result<Unit> = try {
        val adminUid = requireUserId()
        val members = if (rep != null && rep.uid !in classroom.memberUids) {
            (classroom.memberUids + rep.uid).take(200)
        } else {
            classroom.memberUids
        }
        db.collection("classrooms").document(classroom.id).update(
            mapOf(
                "classRepUid" to (rep?.uid ?: ""),
                "classRepName" to (rep?.fullName ?: ""),
                "memberUids" to members,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (rep != null && rep.parsedRole == UserRole.STUDENT) {
            db.collection("users").document(rep.uid).update(
                mapOf("role" to UserRole.CLASS_REP.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "CLASS_REP_ASSIGNED", "Assigned ${rep?.fullName ?: "None"} as rep for ${classroom.name}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "classrooms/${classroom.id}")
        Result.failure(e)
    }

    suspend fun updateLiveRoom(
        classId: String,
        url: String,
        title: String,
        active: Boolean
    ): Result<Unit> = try {
        val cleanUrl = url.trim()
        require(cleanUrl.isEmpty() || cleanUrl.startsWith("https://")) {
            "Live room link must start with https://"
        }
        db.collection("classrooms").document(classId).update(
            mapOf(
                "liveRoomUrl" to cleanUrl.take(500),
                "liveRoomTitle" to title.trim().take(120),
                "liveActive" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "classrooms/$classId")
        Result.failure(e)
    }

    // --- COMPETITIONS ---
    fun observeCompetitions(): Flow<List<Competition>> =
        db.collection("competitions").snapshots().map { snap ->
            snap.toObjects(Competition::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    suspend fun saveCompetition(
        existingId: String?,
        title: String,
        description: String,
        gradeBand: String,
        deadlineText: String,
        status: String,
        entryInstructions: String
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        require(title.trim().length in 2..120) { "Title must be 2–120 characters." }
        require(description.trim().isNotEmpty()) { "Description is required." }

        val docRef = if (existingId.isNullOrBlank()) {
            db.collection("competitions").document()
        } else {
            db.collection("competitions").document(existingId)
        }
        if (existingId.isNullOrBlank()) {
            docRef.set(
                mapOf(
                    "title" to title.trim().take(120),
                    "description" to description.trim().take(1500),
                    "gradeBand" to gradeBand.trim().take(60).ifBlank { "All Grades" },
                    "deadlineText" to deadlineText.trim().take(80).ifBlank { "Open" },
                    "status" to if (status == "CLOSED") "CLOSED" else "OPEN",
                    "entryInstructions" to entryInstructions.trim().take(1000),
                    "createdByUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.update(
                mapOf(
                    "title" to title.trim().take(120),
                    "description" to description.trim().take(1500),
                    "gradeBand" to gradeBand.trim().take(60),
                    "deadlineText" to deadlineText.trim().take(80),
                    "status" to if (status == "CLOSED") "CLOSED" else "OPEN",
                    "entryInstructions" to entryInstructions.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "COMPETITION_SAVED", "Saved competition '${title.trim()}'")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "competitions/${existingId ?: "new"}")
        Result.failure(e)
    }

    suspend fun deleteCompetition(competitionId: String, title: String): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("competitions").document(competitionId).delete().await()
        logActivity(adminUid, "Admin", UserRole.ADMIN.name, "COMPETITION_DELETED", "Deleted competition '$title'")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "competitions/$competitionId")
        Result.failure(e)
    }

    fun observeCompetitionEntries(competitionId: String, role: UserRole, uid: String): Flow<List<CompetitionEntry>> {
        val col = db.collection("competitions").document(competitionId).collection("entries")
        val query = if (role == UserRole.ADMIN) col else col.whereEqualTo("studentUid", uid)
        return query.snapshots().map { snap ->
            snap.toObjects(CompetitionEntry::class.java, ServerTimestampBehavior.ESTIMATE)
        }
    }

    suspend fun submitCompetitionEntry(
        competitionId: String,
        student: UserAccount,
        solutionText: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(solutionText.trim().length in 3..3000) { "Solution must be 3–3000 characters." }
        val docRef = db.collection("competitions").document(competitionId).collection("entries").document(uid)
        val snap = docRef.get().await()
        if (snap.exists()) {
            docRef.update(
                mapOf(
                    "solutionText" to solutionText.trim().take(3000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "studentUid" to uid,
                    "studentName" to student.fullName.take(100),
                    "solutionText" to solutionText.trim().take(3000),
                    "status" to "SUBMITTED",
                    "score" to 0L,
                    "feedback" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "competitions/$competitionId/entries")
        Result.failure(e)
    }

    suspend fun reviewCompetitionEntry(
        competitionId: String,
        studentUid: String,
        score: Long,
        feedback: String
    ): Result<Unit> = try {
        require(score in 0..1000) { "Score must be between 0 and 1000." }
        db.collection("competitions").document(competitionId).collection("entries").document(studentUid)
            .update(
                mapOf(
                    "score" to score,
                    "feedback" to feedback.trim().take(500),
                    "status" to "REVIEWED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "competitions/$competitionId/entries/$studentUid")
        Result.failure(e)
    }

    // --- MESSAGES ---
    fun observeMessages(uid: String, role: UserRole): Flow<List<ChatMessage>> {
        val query = if (role == UserRole.ADMIN) {
            db.collection("messages")
        } else {
            db.collection("messages").whereArrayContains("participants", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    suspend fun sendMessage(
        channel: String,
        sender: UserAccount,
        recipientUid: String,
        recipientName: String,
        subject: String,
        body: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(subject.trim().length in 1..120) { "Subject is required (max 120 chars)." }
        require(body.trim().length in 1..2000) { "Message body is required (max 2000 chars)." }
        val safeChannel = if (channel == "CLASS_REP_ADMIN") "CLASS_REP_ADMIN" else "PRIVATE_ADMIN"
        val cleanRecipientUid = if (sender.parsedRole == UserRole.ADMIN) recipientUid else "ADMIN"
        val cleanRecipientName = if (sender.parsedRole == UserRole.ADMIN) recipientName else "Admin"

        db.collection("messages").document().set(
            mapOf(
                "channel" to safeChannel,
                "senderUid" to uid,
                "senderName" to sender.fullName.take(100),
                "senderRole" to sender.role,
                "recipientUid" to cleanRecipientUid,
                "recipientName" to cleanRecipientName.take(100),
                "participants" to listOf(uid, cleanRecipientUid),
                "subject" to subject.trim().take(120),
                "body" to body.trim().take(2000),
                "readByRecipient" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "messages")
        Result.failure(e)
    }

    suspend fun markMessageRead(messageId: String): Result<Unit> = try {
        db.collection("messages").document(messageId).update(
            mapOf("readByRecipient" to true)
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
        Result.failure(e)
    }

    // --- SETTINGS & ACTIVITY LOGS ---
    fun observeSettings(): Flow<PlatformSettings> =
        db.collection("settings").document("platform").snapshots().map { snap ->
            snap.toObject(PlatformSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: PlatformSettings()
        }

    suspend fun updateSettings(settings: PlatformSettings): Result<Unit> = try {
        db.collection("settings").document("platform").set(
            mapOf(
                "platformName" to settings.platformName.trim().take(100).ifBlank { PLATFORM_NAME },
                "slogan" to settings.slogan.trim().take(140).ifBlank { PLATFORM_SLOGAN },
                "motto" to settings.motto.trim().take(100).ifBlank { PLATFORM_MOTTO },
                "allowStudentJoinRequests" to settings.allowStudentJoinRequests,
                "maxFailedAttempts" to settings.maxFailedAttempts.coerceIn(3L, 20L),
                "requireDeviceBinding" to settings.requireDeviceBinding,
                "supportContact" to settings.supportContact.trim().take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "settings/platform")
        Result.failure(e)
    }

    fun observeActivityLogs(): Flow<List<ActivityLog>> =
        db.collection("activity_logs").snapshots().map { snap ->
            snap.toObjects(ActivityLog::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
                .take(60)
        }

    suspend fun logActivity(
        actorUid: String,
        actorName: String,
        actorRole: String,
        action: String,
        details: String
    ) {
        try {
            db.collection("activity_logs").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "actorName" to actorName.take(100),
                    "actorRole" to actorRole,
                    "action" to action.take(80),
                    "details" to details.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "activity_logs")
        }
    }
}
