package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.Classroom
import com.example.data.ClassroomRepository
import com.example.data.DeviceIdentityManager
import com.example.data.InkabiRepository
import com.example.data.UserRole
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.classroom.ClassroomDetailScreen
import com.example.ui.classroom.ClassroomViewModel
import com.example.ui.dashboard.AdminDashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.dashboard.StudentDashboardScreen
import com.example.ui.dashboard.TeacherDashboardScreen
import com.example.ui.theme.InkabiMathTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InkabiMathTheme {
                InkabiAppRoot()
            }
        }
    }
}

@Composable
private fun InkabiAppRoot() {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val authViewModel: AuthViewModel = viewModel(
        key = "inkabi_auth_vm",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AuthViewModel(
                    repository = InkabiRepository(db),
                    deviceManager = DeviceIdentityManager(app)
                )
            }
        }
    )

    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val verifiedAccount = authState.verifiedAccount

    if (currentUser == null || verifiedAccount == null || verifiedAccount.uid != currentUser?.uid) {
        AuthScreen(
            uiState = authState,
            authViewModel = authViewModel
        )
    } else {
        key(verifiedAccount.uid) {
            val dashboardViewModel: DashboardViewModel = viewModel(
                key = verifiedAccount.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        DashboardViewModel(InkabiRepository(db), verifiedAccount)
                    }
                }
            )

            var activeClassroom by remember { mutableStateOf<Classroom?>(null) }

            val currentClassroom = activeClassroom
            if (currentClassroom != null) {
                key(currentClassroom.id) {
                    val classroomViewModel: ClassroomViewModel = viewModel(
                        key = "${verifiedAccount.uid}_${currentClassroom.id}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                ClassroomViewModel(
                                    classRepo = ClassroomRepository(db),
                                    inkabiRepo = InkabiRepository(db),
                                    initialClassroom = currentClassroom,
                                    account = verifiedAccount
                                )
                            }
                        }
                    )
                    ClassroomDetailScreen(
                        viewModel = classroomViewModel,
                        onBack = { activeClassroom = null }
                    )
                }
            } else {
                val onSignOut: () -> Unit = {
                    activeClassroom = null
                    authViewModel.signOut(context)
                }
                when (verifiedAccount.parsedRole) {
                    UserRole.ADMIN -> AdminDashboardScreen(
                        viewModel = dashboardViewModel,
                        onOpenClassroom = { activeClassroom = it },
                        onSignOut = onSignOut
                    )
                    UserRole.TEACHER -> TeacherDashboardScreen(
                        viewModel = dashboardViewModel,
                        onOpenClassroom = { activeClassroom = it },
                        onSignOut = onSignOut
                    )
                    UserRole.STUDENT, UserRole.CLASS_REP -> StudentDashboardScreen(
                        viewModel = dashboardViewModel,
                        onOpenClassroom = { activeClassroom = it },
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}
