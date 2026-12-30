package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_ADMIN_EMAIL = "khethukuthula10thabede@gmail.com"
const val PLATFORM_NAME = "INKABI MATHEMATICS 23RD"
const val PLATFORM_SLOGAN = "Sinqobile Sisazonqoba Futhi!!!"
const val PLATFORM_MOTTO = "Educate • Learn • Excel"
const val MAX_FAILED_ATTEMPTS = 7

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val label: String) {
    ADMIN("Admin"),
    TEACHER("Teacher"),
    STUDENT("Student"),
    CLASS_REP("Class Rep");

    companion object {
        fun fromString(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class LoginRoleChoice(val label: String, val subtitle: String) {
    ADMIN("Admin", "Protected platform control"),
    TEACHER("Teacher", "Assigned classrooms & grading"),
    STUDENT("Student", "Learners & Class Representatives")
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val username: String = "",
    val fullName: String = "",
    val role: String = UserRole.STUDENT.name,
    val active: Boolean = true,
    val locked: Boolean = false,
    val failedAttempts: Long = 0L,
    val registeredDeviceId: String = "",
    val registeredDeviceName: String = "",
    val assignedClassIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromString(role)
}

@Keep
@IgnoreExtraProperties
data class AccountInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val username: String = "",
    val fullName: String = "",
    val role: String = UserRole.STUDENT.name,
    val assignedClassIds: List<String> = emptyList(),
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromString(role)
}

@Keep
@IgnoreExtraProperties
data class Classroom(
    @DocumentId val id: String = "",
    val name: String = "",
    val grade: String = "",
    val subject: String = "Mathematics",
    val description: String = "",
    val teacherUid: String = "",
    val teacherName: String = "",
    val classRepUid: String = "",
    val classRepName: String = "",
    val memberUids: List<String> = emptyList(),
    val liveRoomUrl: String = "",
    val liveRoomTitle: String = "",
    val liveActive: Boolean = false,
    val scheduleText: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Notes",
    val linkUrl: String = "",
    val uploadedByUid: String = "",
    val uploadedByName: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Assessment(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val kind: String = "TEST",
    val totalMarks: Long = 50L,
    val durationMinutes: Long = 60L,
    val dueDateText: String = "",
    val instructions: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarkRecord(
    @DocumentId val id: String = "",
    val assessmentId: String = "",
    val assessmentTitle: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val score: Long = 0L,
    val totalMarks: Long = 50L,
    val feedback: String = "",
    val gradedByUid: String = "",
    val teacherUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = UserRole.TEACHER.name,
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val status: String = "PRESENT",
    val markedByUid: String = "",
    val teacherUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhiteboardStroke(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val colorHex: String = "#0B2244",
    val strokeWidth: Double = 4.0,
    val pointsEncoded: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Competition(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val gradeBand: String = "Grades 8–12",
    val deadlineText: String = "",
    val status: String = "OPEN",
    val entryInstructions: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CompetitionEntry(
    @DocumentId val id: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val solutionText: String = "",
    val status: String = "SUBMITTED",
    val score: Long = 0L,
    val feedback: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val channel: String = "PRIVATE_ADMIN",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = UserRole.STUDENT.name,
    val recipientUid: String = "ADMIN",
    val recipientName: String = "Admin",
    val participants: List<String> = emptyList(),
    val subject: String = "",
    val body: String = "",
    val readByRecipient: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "platform",
    val platformName: String = PLATFORM_NAME,
    val slogan: String = PLATFORM_SLOGAN,
    val motto: String = PLATFORM_MOTTO,
    val allowStudentJoinRequests: Boolean = true,
    val maxFailedAttempts: Long = 7L,
    val requireDeviceBinding: Boolean = true,
    val supportContact: String = BOOTSTRAP_ADMIN_EMAIL,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.ADMIN.name,
    val action: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
