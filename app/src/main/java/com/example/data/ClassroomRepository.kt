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

class ClassroomRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun scopedQuery(classId: String, subcollection: String, uid: String, role: UserRole) =
        db.collection("classrooms").document(classId).collection(subcollection).let { col ->
            when (role) {
                UserRole.ADMIN -> col
                UserRole.TEACHER -> col.whereEqualTo("teacherUid", uid)
                UserRole.STUDENT, UserRole.CLASS_REP -> col.whereArrayContains("memberUids", uid)
            }
        }

    private fun privateScopedQuery(classId: String, subcollection: String, uid: String, role: UserRole) =
        db.collection("classrooms").document(classId).collection(subcollection).let { col ->
            when (role) {
                UserRole.ADMIN -> col
                UserRole.TEACHER -> col.whereEqualTo("teacherUid", uid)
                UserRole.STUDENT, UserRole.CLASS_REP -> col.whereEqualTo("studentUid", uid)
            }
        }

    fun observeClassroom(classId: String): Flow<Classroom?> =
        db.collection("classrooms").document(classId).snapshots()
            .map { it.toObject(Classroom::class.java, ServerTimestampBehavior.ESTIMATE) }

    // --- MATERIALS ---
    fun observeMaterials(classId: String, uid: String, role: UserRole): Flow<List<StudyMaterial>> =
        scopedQuery(classId, "materials", uid, role).snapshots().map { snap ->
            snap.toObjects(StudyMaterial::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    suspend fun addMaterial(
        classroom: Classroom,
        uploader: UserAccount,
        title: String,
        description: String,
        category: String,
        linkUrl: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(title.trim().length in 2..120) { "Title must be 2–120 characters." }
        val cleanUrl = linkUrl.trim()
        require(cleanUrl.isEmpty() || cleanUrl.startsWith("https://")) {
            "Resource URL must start with https://"
        }
        db.collection("classrooms").document(classroom.id).collection("materials").document().set(
            mapOf(
                "title" to title.trim().take(120),
                "description" to description.trim().take(1000),
                "category" to category.trim().take(40).ifBlank { "Notes" },
                "linkUrl" to cleanUrl.take(500),
                "uploadedByUid" to uid,
                "uploadedByName" to uploader.fullName.take(100),
                "teacherUid" to classroom.teacherUid,
                "memberUids" to classroom.memberUids.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classrooms/${classroom.id}/materials")
        Result.failure(e)
    }

    suspend fun deleteMaterial(classId: String, materialId: String): Result<Unit> = try {
        db.collection("classrooms").document(classId).collection("materials").document(materialId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "classrooms/$classId/materials/$materialId")
        Result.failure(e)
    }

    // --- ASSESSMENTS (Tests & Exams) ---
    fun observeAssessments(classId: String, uid: String, role: UserRole): Flow<List<Assessment>> =
        scopedQuery(classId, "assessments", uid, role).snapshots().map { snap ->
            snap.toObjects(Assessment::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    suspend fun addAssessment(
        classroom: Classroom,
        title: String,
        description: String,
        kind: String,
        totalMarks: Long,
        durationMinutes: Long,
        dueDateText: String,
        instructions: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(title.trim().length in 2..120) { "Title must be 2–120 characters." }
        require(totalMarks in 1..1000) { "Total marks must be 1–1000." }
        require(durationMinutes in 5..600) { "Duration must be 5–600 minutes." }
        db.collection("classrooms").document(classroom.id).collection("assessments").document().set(
            mapOf(
                "title" to title.trim().take(120),
                "description" to description.trim().take(1000),
                "kind" to if (kind == "EXAM") "EXAM" else "TEST",
                "totalMarks" to totalMarks,
                "durationMinutes" to durationMinutes,
                "dueDateText" to dueDateText.trim().take(80),
                "instructions" to instructions.trim().take(1500),
                "teacherUid" to classroom.teacherUid,
                "memberUids" to classroom.memberUids.take(200),
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classrooms/${classroom.id}/assessments")
        Result.failure(e)
    }

    suspend fun deleteAssessment(classId: String, assessmentId: String): Result<Unit> = try {
        db.collection("classrooms").document(classId).collection("assessments").document(assessmentId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "classrooms/$classId/assessments/$assessmentId")
        Result.failure(e)
    }

    // --- MARKS (Private per student) ---
    fun observeMarks(classId: String, uid: String, role: UserRole): Flow<List<MarkRecord>> =
        privateScopedQuery(classId, "marks", uid, role).snapshots().map { snap ->
            snap.toObjects(MarkRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }

    suspend fun saveMark(
        classroom: Classroom,
        assessment: Assessment,
        studentUid: String,
        studentName: String,
        score: Long,
        feedback: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(score in 0..assessment.totalMarks) { "Score must be between 0 and ${assessment.totalMarks}." }
        val docId = "${assessment.id}_$studentUid".take(128)
        val docRef = db.collection("classrooms").document(classroom.id).collection("marks").document(docId)
        if (docRef.get().await().exists()) {
            docRef.update(
                mapOf(
                    "assessmentTitle" to assessment.title.take(120),
                    "studentName" to studentName.take(100),
                    "score" to score,
                    "totalMarks" to assessment.totalMarks,
                    "feedback" to feedback.trim().take(500),
                    "gradedByUid" to uid,
                    "teacherUid" to classroom.teacherUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "assessmentId" to assessment.id,
                    "assessmentTitle" to assessment.title.take(120),
                    "studentUid" to studentUid,
                    "studentName" to studentName.take(100),
                    "score" to score,
                    "totalMarks" to assessment.totalMarks,
                    "feedback" to feedback.trim().take(500),
                    "gradedByUid" to uid,
                    "teacherUid" to classroom.teacherUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "classrooms/${classroom.id}/marks")
        Result.failure(e)
    }

    // --- ANNOUNCEMENTS ---
    fun observeAnnouncements(classId: String, uid: String, role: UserRole): Flow<List<Announcement>> =
        scopedQuery(classId, "announcements", uid, role).snapshots().map { snap ->
            snap.toObjects(Announcement::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }

    suspend fun addAnnouncement(
        classroom: Classroom,
        author: UserAccount,
        title: String,
        body: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(title.trim().length in 2..120) { "Title must be 2–120 characters." }
        require(body.trim().isNotEmpty()) { "Announcement body is required." }
        db.collection("classrooms").document(classroom.id).collection("announcements").document().set(
            mapOf(
                "title" to title.trim().take(120),
                "body" to body.trim().take(2000),
                "authorUid" to uid,
                "authorName" to author.fullName.take(100),
                "authorRole" to author.role,
                "teacherUid" to classroom.teacherUid,
                "memberUids" to classroom.memberUids.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classrooms/${classroom.id}/announcements")
        Result.failure(e)
    }

    // --- ATTENDANCE ---
    fun observeAttendance(classId: String, uid: String, role: UserRole): Flow<List<AttendanceRecord>> =
        privateScopedQuery(classId, "attendance", uid, role).snapshots().map { snap ->
            snap.toObjects(AttendanceRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.dateKey }
        }

    suspend fun markAttendance(
        classroom: Classroom,
        dateKey: String,
        studentUid: String,
        studentName: String,
        status: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val safeStatus = if (status in listOf("PRESENT", "ABSENT", "LATE")) status else "PRESENT"
        val docId = "${dateKey}_$studentUid".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docRef = db.collection("classrooms").document(classroom.id).collection("attendance").document(docId)
        if (docRef.get().await().exists()) {
            docRef.update(
                mapOf(
                    "status" to safeStatus,
                    "markedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "dateKey" to dateKey.take(20),
                    "studentUid" to studentUid,
                    "studentName" to studentName.take(100),
                    "status" to safeStatus,
                    "markedByUid" to uid,
                    "teacherUid" to classroom.teacherUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "classrooms/${classroom.id}/attendance")
        Result.failure(e)
    }

    // --- COLLABORATIVE WHITEBOARD ---
    fun observeWhiteboardStrokes(classId: String, uid: String, role: UserRole): Flow<List<WhiteboardStroke>> =
        scopedQuery(classId, "whiteboard_strokes", uid, role).snapshots().map { snap ->
            snap.toObjects(WhiteboardStroke::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.createdAt?.seconds ?: 0L }
        }

    suspend fun addWhiteboardStroke(
        classroom: Classroom,
        author: UserAccount,
        colorHex: String,
        strokeWidth: Double,
        pointsEncoded: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(pointsEncoded.isNotBlank() && pointsEncoded.length <= 4000) { "Stroke data out of bounds." }
        db.collection("classrooms").document(classroom.id).collection("whiteboard_strokes").document().set(
            mapOf(
                "authorUid" to uid,
                "authorName" to author.fullName.take(100),
                "colorHex" to colorHex,
                "strokeWidth" to strokeWidth.coerceIn(1.0, 24.0),
                "pointsEncoded" to pointsEncoded,
                "teacherUid" to classroom.teacherUid,
                "memberUids" to classroom.memberUids.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "classrooms/${classroom.id}/whiteboard_strokes")
        Result.failure(e)
    }

    suspend fun deleteStroke(classId: String, strokeId: String): Result<Unit> = try {
        db.collection("classrooms").document(classId).collection("whiteboard_strokes").document(strokeId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "classrooms/$classId/whiteboard_strokes/$strokeId")
        Result.failure(e)
    }

    suspend fun clearWhiteboard(classId: String, strokes: List<WhiteboardStroke>): Result<Unit> = try {
        val batch = db.batch()
        strokes.take(400).forEach { stroke ->
            if (stroke.id.isNotBlank()) {
                val ref = db.collection("classrooms").document(classId)
                    .collection("whiteboard_strokes").document(stroke.id)
                batch.delete(ref)
            }
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "classrooms/$classId/whiteboard_strokes")
        Result.failure(e)
    }
}
