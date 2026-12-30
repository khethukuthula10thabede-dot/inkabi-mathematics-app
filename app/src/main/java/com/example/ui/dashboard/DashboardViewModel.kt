package com.example.ui.dashboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountInvite
import com.example.data.ActivityLog
import com.example.data.ChatMessage
import com.example.data.Classroom
import com.example.data.Competition
import com.example.data.CompetitionEntry
import com.example.data.InkabiRepository
import com.example.data.PlatformSettings
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.data.friendlyErrorMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(
    val repository: InkabiRepository,
    val account: UserAccount
) : ViewModel() {

    private val uid = account.uid
    private val role = account.parsedRole

    private fun <T> Flow<T>.toUiState(tag: String, fallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("DashboardVM", "Error observing $tag", root)
                emit(UiState.Error(friendlyErrorMessage(root, fallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfile: StateFlow<UserAccount> =
        repository.observeUserAccount(uid)
            .map { it ?: account }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(account)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), account)

    val classroomsState: StateFlow<UiState<List<Classroom>>> =
        repository.observeClassroomsForRole(uid, role)
            .toUiState("classrooms", "Failed to load classrooms.")

    val competitionsState: StateFlow<UiState<List<Competition>>> =
        repository.observeCompetitions()
            .toUiState("competitions", "Failed to load competitions.")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(uid, role)
            .toUiState("messages", "Failed to load messages.")

    val settingsState: StateFlow<PlatformSettings> =
        repository.observeSettings()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(PlatformSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    // Admin-only live streams (empty flow for non-admins to guarantee zero PERMISSION_DENIED)
    val allUsersState: StateFlow<UiState<List<UserAccount>>> =
        (if (role == UserRole.ADMIN) repository.observeAllUsers() else flowOf(emptyList()))
            .toUiState("users", "Failed to load users.")

    val allInvitesState: StateFlow<UiState<List<AccountInvite>>> =
        (if (role == UserRole.ADMIN) repository.observeAllInvites() else flowOf(emptyList()))
            .toUiState("invites", "Failed to load invites.")

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> =
        (if (role == UserRole.ADMIN) repository.observeActivityLogs() else flowOf(emptyList()))
            .toUiState("activity_logs", "Failed to load activity logs.")

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun consumeToast() {
        _toastMessage.value = null
    }

    private fun postResult(result: Result<*>, successText: String, failText: String) {
        result.fold(
            onSuccess = { _toastMessage.value = successText },
            onFailure = { _toastMessage.value = friendlyErrorMessage(it, failText) }
        )
    }

    // --- ADMIN ACTIONS ---
    fun saveInvite(
        email: String,
        username: String,
        fullName: String,
        targetRole: UserRole,
        classIds: List<String>
    ) = viewModelScope.launch {
        postResult(
            repository.saveInvite(email, username, fullName, targetRole, classIds),
            "Account invite saved for $email.",
            "Could not save account invite."
        )
    }

    fun deleteInvite(email: String) = viewModelScope.launch {
        postResult(repository.deleteInvite(email), "Invite removed.", "Could not remove invite.")
    }

    fun resetStudentDevice(user: UserAccount) = viewModelScope.launch {
        postResult(
            repository.adminResetDevice(user),
            "Device reset for ${user.fullName}. They can sign in on a new device now.",
            "Failed to reset device."
        )
    }

    fun unlockUser(user: UserAccount) = viewModelScope.launch {
        postResult(
            repository.adminUnlockAccount(user),
            "Unlocked ${user.fullName}'s account.",
            "Failed to unlock account."
        )
    }

    fun updateUserRole(user: UserAccount, newRole: UserRole) = viewModelScope.launch {
        postResult(
            repository.adminSetUserRole(user, newRole),
            "Updated ${user.fullName} to ${newRole.label}.",
            "Failed to update role."
        )
    }

    fun toggleUserActive(user: UserAccount, active: Boolean) = viewModelScope.launch {
        postResult(
            repository.adminToggleUserActive(user, active),
            if (active) "Account activated." else "Account deactivated.",
            "Failed to update account status."
        )
    }

    fun saveClassroom(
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
    ) = viewModelScope.launch {
        postResult(
            repository.saveClassroom(
                existingId, name, grade, subject, description,
                teacherUid, teacherName, scheduleText, liveRoomUrl, liveRoomTitle
            ),
            "Classroom '$name' saved.",
            "Failed to save classroom."
        )
    }

    fun deleteClassroom(classroom: Classroom) = viewModelScope.launch {
        postResult(
            repository.deleteClassroom(classroom.id, classroom.name),
            "Classroom deleted.",
            "Failed to delete classroom."
        )
    }

    fun updateClassroomMembers(classroom: Classroom, memberUids: List<String>) = viewModelScope.launch {
        postResult(
            repository.updateClassroomMembers(classroom, memberUids),
            "Class roster updated.",
            "Failed to update roster."
        )
    }

    fun assignClassRep(classroom: Classroom, rep: UserAccount?) = viewModelScope.launch {
        postResult(
            repository.assignClassRep(classroom, rep),
            "Class Representative updated.",
            "Failed to assign Class Representative."
        )
    }

    fun saveCompetition(
        existingId: String?,
        title: String,
        description: String,
        gradeBand: String,
        deadlineText: String,
        status: String,
        instructions: String
    ) = viewModelScope.launch {
        postResult(
            repository.saveCompetition(existingId, title, description, gradeBand, deadlineText, status, instructions),
            "Competition '$title' saved.",
            "Failed to save competition."
        )
    }

    fun deleteCompetition(competition: Competition) = viewModelScope.launch {
        postResult(
            repository.deleteCompetition(competition.id, competition.title),
            "Competition removed.",
            "Failed to remove competition."
        )
    }

    fun observeCompetitionEntries(competitionId: String): Flow<List<CompetitionEntry>> =
        repository.observeCompetitionEntries(competitionId, role, uid)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }

    fun submitCompetitionEntry(competitionId: String, solutionText: String) = viewModelScope.launch {
        postResult(
            repository.submitCompetitionEntry(competitionId, userProfile.value, solutionText),
            "Competition entry submitted!",
            "Could not submit entry."
        )
    }

    fun reviewCompetitionEntry(competitionId: String, studentUid: String, score: Long, feedback: String) =
        viewModelScope.launch {
            postResult(
                repository.reviewCompetitionEntry(competitionId, studentUid, score, feedback),
                "Entry reviewed and scored.",
                "Could not review entry."
            )
        }

    fun sendMessage(
        channel: String,
        recipientUid: String,
        recipientName: String,
        subject: String,
        body: String
    ) = viewModelScope.launch {
        postResult(
            repository.sendMessage(channel, userProfile.value, recipientUid, recipientName, subject, body),
            "Message sent.",
            "Could not send message."
        )
    }

    fun markMessageRead(messageId: String) = viewModelScope.launch {
        repository.markMessageRead(messageId)
    }

    fun updateSettings(settings: PlatformSettings) = viewModelScope.launch {
        postResult(
            repository.updateSettings(settings),
            "System settings saved.",
            "Could not save settings."
        )
    }
}
