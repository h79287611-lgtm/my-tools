package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AuthScreen
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.MainApp
import com.example.ui.theme.MyToolsProTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember(context) { ThemePreferences(context) }
    val themeMode by themePrefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val isGuestMode by themePrefs.isGuestMode.collectAsStateWithLifecycle(initialValue = false)
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    MyToolsProTheme(darkTheme = darkTheme) {
        val user = currentUser
        when {
            user != null -> {
                key(user.uid) {
                    MainApp(
                        currentUser = user,
                        isGuestMode = false,
                        isDarkTheme = darkTheme,
                        themeMode = themeMode,
                        onSetThemeMode = { next ->
                            scope.launch { themePrefs.setThemeMode(next) }
                        },
                        onSignedInFromGuest = {},
                        onSignedOut = { currentUser = null }
                    )
                }
            }
            isGuestMode -> {
                key("local_guest") {
                    MainApp(
                        currentUser = null,
                        isGuestMode = true,
                        isDarkTheme = darkTheme,
                        themeMode = themeMode,
                        onSetThemeMode = { next ->
                            scope.launch { themePrefs.setThemeMode(next) }
                        },
                        onSignedInFromGuest = {
                            scope.launch {
                                themePrefs.setGuestMode(false)
                                currentUser = Firebase.auth.currentUser
                            }
                        },
                        onSignedOut = {
                            scope.launch { themePrefs.setGuestMode(false) }
                        }
                    )
                }
            }
            else -> {
                AuthScreen(
                    onAuthSuccess = {
                        scope.launch {
                            themePrefs.setGuestMode(false)
                            currentUser = Firebase.auth.currentUser
                        }
                    },
                    onContinueAsGuest = {
                        scope.launch { themePrefs.setGuestMode(true) }
                    }
                )
            }
        }
    }
}
