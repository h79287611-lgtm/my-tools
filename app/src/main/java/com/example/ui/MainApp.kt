package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.GuestPayrollRepository
import com.example.data.PayrollRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.ConverterScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SalaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.GradientEndDark
import com.example.ui.theme.GradientEndLight
import com.example.ui.theme.GradientMidDark
import com.example.ui.theme.GradientMidLight
import com.example.ui.theme.GradientStartDark
import com.example.ui.theme.GradientStartLight
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val label: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", "Dashboard", Icons.Rounded.PieChart, Icons.Outlined.PieChart),
    ATTENDANCE("Attend.", "Attendance", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    SALARY("Salary", "Salary & OT", Icons.Rounded.Wallet, Icons.Outlined.Wallet),
    CONVERTER("Convert", "SAR ⇄ PKR", Icons.Rounded.CurrencyExchange, Icons.Outlined.CurrencyExchange),
    SETTINGS("Settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    currentUser: FirebaseUser?,
    isGuestMode: Boolean,
    isDarkTheme: Boolean,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSignedInFromGuest: () -> Unit,
    onSignedOut: () -> Unit
) {
    val uid = if (isGuestMode) GuestPayrollRepository.GUEST_USER_ID
        else currentUser?.uid ?: GuestPayrollRepository.GUEST_USER_ID
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PayrollViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isGuestMode) {
                    GuestPayrollRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    PayrollRepository(db)
                }
                PayrollViewModel(dataSource, uid)
            }
        }
    )

    val dashboardUi by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(AppTab.HOME) }

    // Back press on secondary tabs returns to Dashboard
    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val onSyncAction: () -> Unit = {
        if (isGuestMode) {
            scope.launch {
                snackbarHostState.showSnackbar("Guest Mode saves locally. Sign in with Google for cloud sync.")
            }
        } else {
            viewModel.syncNow()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            val text = when (msg) {
                is SnackbarMessage.Success -> msg.text
                is SnackbarMessage.Error -> msg.text
                is SnackbarMessage.Info -> msg.text
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = if (isDarkTheme) {
                        listOf(GradientStartDark, GradientMidDark, GradientEndDark)
                    } else {
                        listOf(GradientStartLight, GradientMidLight, GradientEndLight)
                    }
                )
            )
    ) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Text(
                            text = currentTab.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        // Sync status pill
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isGuestMode -> AppTheme.semantic.warning
                                                isSyncing -> AppTheme.semantic.warning
                                                else -> AppTheme.semantic.success
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isGuestMode -> "Guest"
                                        isSyncing -> "Syncing"
                                        else -> "Synced"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Reactive Theme toggle button (fixes HTML bug!)
                        IconButton(
                            onClick = {
                                onSetThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val ui = dashboardUi) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.size(12.dp))
                                Text(
                                    text = "Syncing your payroll data...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Could not load cloud data",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = ui.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.size(16.dp))
                                Button(onClick = { viewModel.syncNow() }) {
                                    Text("Retry Sync")
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = ui.data
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "tab_content"
                            ) { tab ->
                                when (tab) {
                                    AppTab.HOME -> DashboardScreen(
                                        state = data,
                                        onSelectMonth = viewModel::selectMonth,
                                        onShiftMonth = viewModel::shiftMonth,
                                        onNavigateAttendance = { currentTab = AppTab.ATTENDANCE },
                                        onNavigateSalary = { currentTab = AppTab.SALARY },
                                        onNavigateConverter = { currentTab = AppTab.CONVERTER },
                                        onSyncNow = onSyncAction
                                    )

                                    AppTab.ATTENDANCE -> AttendanceScreen(
                                        state = data,
                                        onSelectMonth = viewModel::selectMonth,
                                        onShiftMonth = viewModel::shiftMonth,
                                        onSaveDay = viewModel::saveDayAttendance
                                    )

                                    AppTab.SALARY -> SalaryScreen(
                                        state = data,
                                        onSelectMonth = viewModel::selectMonth,
                                        onShiftMonth = viewModel::shiftMonth,
                                        onSaveSettings = { b, a, r, m, g, od, bn ->
                                            viewModel.saveSalarySettings(b, a, r, m, g, od, bn)
                                        }
                                    )

                                    AppTab.CONVERTER -> ConverterScreen(
                                        state = data,
                                        onSaveRate = viewModel::saveConvRate
                                    )

                                    AppTab.SETTINGS -> SettingsScreen(
                                        currentUser = currentUser,
                                        isGuestMode = isGuestMode,
                                        themeMode = themeMode,
                                        recordCount = data.attendanceByDate.size,
                                        onSetThemeMode = onSetThemeMode,
                                        onSyncNow = onSyncAction,
                                        onBuildExportJson = viewModel::buildExportJson,
                                        onImportJson = viewModel::importBackupJson,
                                        onResetData = viewModel::resetAllData,
                                        onSignInGoogle = {
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = onSignedInFromGuest,
                                                onAuthError = { err ->
                                                    scope.launch { snackbarHostState.showSnackbar(err) }
                                                },
                                                scope = scope
                                            )
                                        },
                                        onSignOut = {
                                            if (isGuestMode) {
                                                onSignedOut()
                                            } else {
                                                signOutUser(credentialManager, scope, onSignedOut)
                                            }
                                        },
                                        onShowMessage = { text, _ ->
                                            scope.launch { snackbarHostState.showSnackbar(text) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
