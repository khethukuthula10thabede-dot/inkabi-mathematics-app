package com.example.ui.classroom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.Assessment
import com.example.data.AttendanceRecord
import com.example.data.Classroom
import com.example.data.ClassroomRepository
import com.example.data.InkabiRepository
import com.example.data.MarkRecord
import com.example.data.StudyMaterial
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.data.WhiteboardStroke
import com.example.data.friendlyErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ClassroomViewModel(
    private val classRepo: ClassroomRepository,
    private val inkabiRepo: InkabiRepository,
    initialClassroom: Classroom,
    val account: UserAccount
) : ViewModel() {

    private val classId = initialClassroom.id
    private val uid = account.uid
    private val role = account.parsedRole

    private fun <T> Flow<List<T>>.safeListState(): StateFlow<List<T>> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val classroom: StateFlow<Classroom> =
        classRepo.observeClassroom(classId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(initialClassroom)
            }
            .let { flow ->
                MutableStateFlow(initialClassroom).also { state ->
                    viewModelScope.launch {
                        flow.collect { updated -> if (updated != null) state.value = updated }
                    }
                }.asStateFlow()
            }

    val materials: StateFlow<List<StudyMaterial>> =
        classRepo.observeMaterials(classId, uid, role).safeListState()

    val assessments: StateFlow<List<Assessment>> =
        classRepo.observeAssessments(classId, uid, role).safeListState()

    val marks: StateFlow<List<MarkRecord>> =
        classRepo.observeMarks(classId, uid, role).safeListState()

    val announcements: StateFlow<List<Announcement>> =
        classRepo.observeAnnouncements(classId, uid, role).safeListState()

    val attendance: StateFlow<List<AttendanceRecord>> =
        classRepo.observeAttendance(classId, uid, role).safeListState()

    val strokes: StateFlow<List<WhiteboardStroke>> =
        classRepo.observeWhiteboardStrokes(classId, uid, role).safeListState()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    fun consumeToast() {
        _toast.value = null
    }

    private fun postResult(result: Result<*>, ok: String, fail: String) {
        result.fold(
            onSuccess = { _toast.value = ok },
            onFailure = { _toast.value = friendlyErrorMessage(it, fail) }
        )
    }

    val canManageClass: Boolean
        get() = role == UserRole.ADMIN || classroom.value.teacherUid == uid

    fun updateLiveRoom(url: String, title: String, active: Boolean) = viewModelScope.launch {
        postResult(
            inkabiRepo.updateLiveRoom(classId, url, title, active),
            if (active) "Live classroom is now active!" else "Live room updated.",
            "Failed to update live room."
        )
    }

    fun removeStudent(studentUid: String) = viewModelScope.launch {
        val current = classroom.value
        val updated = current.memberUids.filterNot { it == studentUid }
        postResult(
            inkabiRepo.updateClassroomMembers(current, updated),
            "Student removed from classroom.",
            "Could not remove student."
        )
    }

    fun addMaterial(title: String, description: String, category: String, linkUrl: String) =
        viewModelScope.launch {
            postResult(
                classRepo.addMaterial(classroom.value, account, title, description, category, linkUrl),
                "Study material added.",
                "Failed to add material."
            )
        }

    fun deleteMaterial(materialId: String) = viewModelScope.launch {
        postResult(classRepo.deleteMaterial(classId, materialId), "Material removed.", "Failed to remove material.")
    }

    fun addAssessment(
        title: String,
        description: String,
        kind: String,
        totalMarks: Long,
        durationMinutes: Long,
        dueDateText: String,
        instructions: String
    ) = viewModelScope.launch {
        postResult(
            classRepo.addAssessment(classroom.value, title, description, kind, totalMarks, durationMinutes, dueDateText, instructions),
            "Assessment created.",
            "Failed to create assessment."
        )
    }

    fun saveMark(assessment: Assessment, studentUid: String, studentName: String, score: Long, feedback: String) =
        viewModelScope.launch {
            postResult(
                classRepo.saveMark(classroom.value, assessment, studentUid, studentName, score, feedback),
                "Mark saved.",
                "Failed to save mark."
            )
        }

    fun addAnnouncement(title: String, body: String) = viewModelScope.launch {
        postResult(
            classRepo.addAnnouncement(classroom.value, account, title, body),
            "Announcement posted.",
            "Failed to post announcement."
        )
    }

    fun markAttendance(dateKey: String, studentUid: String, studentName: String, status: String) =
        viewModelScope.launch {
            postResult(
                classRepo.markAttendance(classroom.value, dateKey, studentUid, studentName, status),
                "Attendance recorded ($status).",
                "Failed to record attendance."
            )
        }

    fun addStroke(colorHex: String, width: Double, encoded: String) = viewModelScope.launch {
        classRepo.addWhiteboardStroke(classroom.value, account, colorHex, width, encoded)
            .onFailure { _toast.value = friendlyErrorMessage(it, "Could not sync stroke.") }
    }

    fun undoMyLastStroke() = viewModelScope.launch {
        val lastMine = strokes.value.lastOrNull { it.authorUid == uid } ?: return@launch
        classRepo.deleteStroke(classId, lastMine.id)
    }

    fun clearBoard() = viewModelScope.launch {
        postResult(
            classRepo.clearWhiteboard(classId, strokes.value),
            "Whiteboard cleared.",
            "Failed to clear whiteboard."
        )
    }
}
