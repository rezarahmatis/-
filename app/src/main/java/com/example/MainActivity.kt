package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CheshmehRepository
import com.example.data.Habit
import com.example.reminders.ReminderScheduler
import com.example.ui.CheshmehUiState
import com.example.ui.CheshmehViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.HabitEditorDialog
import com.example.ui.screens.HydrationScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.StreaksScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.CheshmehTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CheshmehTheme {
                AppContent()
            }
        }
    }
}

private enum class CheshmehTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY("today", R.string.nav_today, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    HYDRATION("hydration", R.string.nav_hydration, Icons.Rounded.WaterDrop, Icons.Outlined.WaterDrop),
    STREAKS("streaks", R.string.nav_streaks, Icons.Rounded.AutoGraph, Icons.Outlined.AutoGraph),
    REMINDERS("reminders", R.string.nav_reminders, Icons.Rounded.Notifications, Icons.Outlined.Notifications),
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            CheshmehAppShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun CheshmehAppShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CheshmehViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CheshmehViewModel(
                    repository = CheshmehRepository(db),
                    currentUserId = currentUserId,
                    reminderScheduler = ReminderScheduler(app.applicationContext),
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTabName by rememberSaveable { mutableStateOf(CheshmehTab.TODAY.name) }
    val activeTab = CheshmehTab.entries.firstOrNull { it.name == activeTabName } ?: CheshmehTab.TODAY

    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    // Return to Today tab on system Back press when on secondary tabs
    BackHandler(enabled = activeTab != CheshmehTab.TODAY) {
        activeTabName = CheshmehTab.TODAY.name
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Spacer(Modifier.height(16.dp))
                    CheshmehTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { activeTabName = tab.name },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            modifier = Modifier.testTag("nav_${tab.route}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (activeTab == CheshmehTab.TODAY && uiState is CheshmehUiState.Success) {
                        FloatingActionButton(
                            onClick = {
                                editingHabit = null
                                showHabitDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("fab_add_habit"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.today_add_habit),
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            CheshmehTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTabName = tab.name },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_${tab.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                when (val state = uiState) {
                    CheshmehUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = stringResource(R.string.loading_data),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    is CheshmehUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.error_load_failed),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    is CheshmehUiState.Success -> {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                        when (activeTab) {
                            CheshmehTab.TODAY -> TodayScreen(
                                data = state.data,
                                onToggleHabit = viewModel::toggleHabitToday,
                                onQuickLogWater = viewModel::logWater,
                                onOpenHydrationTab = { activeTabName = CheshmehTab.HYDRATION.name },
                                onAddHabitClick = {
                                    editingHabit = null
                                    showHabitDialog = true
                                },
                                onEditHabit = { habit ->
                                    editingHabit = habit
                                    showHabitDialog = true
                                },
                                onDeleteHabit = viewModel::deleteHabit,
                                onAddStarterHabits = viewModel::addStarterHabits,
                                onSignOutClick = { showSignOutDialog = true },
                                modifier = contentModifier,
                            )

                            CheshmehTab.HYDRATION -> HydrationScreen(
                                data = state.data,
                                onLogWater = viewModel::logWater,
                                onUndoLastWater = viewModel::undoLastWater,
                                onUpdateGoal = viewModel::updateHydrationGoal,
                                modifier = contentModifier,
                            )

                            CheshmehTab.STREAKS -> StreaksScreen(
                                data = state.data,
                                modifier = contentModifier,
                            )

                            CheshmehTab.REMINDERS -> RemindersScreen(
                                reminders = state.data.reminders,
                                onSaveReminder = viewModel::saveReminder,
                                onToggleReminder = viewModel::toggleReminder,
                                onDeleteReminder = viewModel::deleteReminder,
                                onAddStarterReminders = viewModel::addStarterReminders,
                                onSendTestNotification = viewModel::sendTestNotification,
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHabitDialog) {
        HabitEditorDialog(
            initialHabit = editingHabit,
            onDismiss = { showHabitDialog = false },
            onSave = { title, category, icon, color, targetDays ->
                viewModel.saveHabit(
                    existingHabitId = editingHabit?.id,
                    title = title,
                    category = category,
                    icon = icon,
                    color = color,
                    targetDaysPerWeek = targetDays,
                )
                showHabitDialog = false
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.auth_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.auth_sign_out_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(stringResource(R.string.auth_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
