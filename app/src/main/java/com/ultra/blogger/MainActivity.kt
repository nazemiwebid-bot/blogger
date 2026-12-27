package com.ultra.blogger

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ultra.blogger.auth.BloggerAuthManager
import com.ultra.blogger.ui.screens.AiComposerScreen
import com.ultra.blogger.ui.screens.AiSettingsScreen
import com.ultra.blogger.ui.screens.EditorScreen
import com.ultra.blogger.ui.screens.HtmlEditorScreen
import com.ultra.blogger.ui.screens.LoginScreen
import com.ultra.blogger.ui.screens.MainDashboardScreen
import com.ultra.blogger.ui.theme.BloggerStudioTheme
import com.ultra.blogger.ui.viewmodel.BloggerViewModel

class MainActivity : ComponentActivity() {
    private lateinit var authManager: BloggerAuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        authManager = BloggerAuthManager(this)

        setContent {
            BloggerStudioTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val viewModel: BloggerViewModel = viewModel()
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    val navController = rememberNavController()
                    var triedSilentAuth by remember { mutableStateOf(false) }

                    val authLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartIntentSenderForResult()
                    ) { result ->
                        val parsed = authManager.parseAuthorizationResult(result.data)
                        if (result.resultCode == Activity.RESULT_OK) {
                            parsed.onSuccess { token ->
                                triedSilentAuth = false
                                viewModel.onAccessTokenReceived(token)
                            }.onFailure { err ->
                                viewModel.setError(err.message ?: "Gagal mendapatkan token akses dari Google.")
                            }
                        } else {
                            parsed.onFailure { err ->
                                viewModel.setError(err.message ?: "Masuk dengan akun Google dibatalkan.")
                            }
                        }
                    }

                    fun startGoogleAuth(interactive: Boolean) {
                        authManager.requestBloggerAuthorization(
                            activity = this@MainActivity,
                            onSuccess = { token ->
                                triedSilentAuth = false
                                viewModel.onAccessTokenReceived(token)
                            },
                            onResolutionRequired = { pendingIntent ->
                                if (interactive) {
                                    authLauncher.launch(
                                        IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                    )
                                } else {
                                    viewModel.onSilentAuthResolutionRequired()
                                }
                            },
                            onError = { message ->
                                if (interactive) {
                                    viewModel.setError(message)
                                } else {
                                    viewModel.onSilentAuthFailed()
                                }
                            }
                        )
                    }

                    // Perbarui sesi secara senyap melalui Google Play Services tanpa menyimpan token plaintext
                    LaunchedEffect(uiState.needsSilentAuth) {
                        if (uiState.needsSilentAuth && !triedSilentAuth) {
                            triedSilentAuth = true
                            startGoogleAuth(interactive = false)
                        } else if (uiState.needsSilentAuth && triedSilentAuth) {
                            viewModel.onSilentAuthFailed()
                        }
                    }

                    LaunchedEffect(uiState.isAuthenticated, uiState.isCheckingSession) {
                        if (uiState.isCheckingSession) return@LaunchedEffect
                        val currentRoute = navController.currentDestination?.route
                        if (uiState.isAuthenticated && currentRoute == "login") {
                            navController.navigate("dashboard") {
                                popUpTo("login") { inclusive = true }
                            }
                        } else if (!uiState.isAuthenticated && currentRoute != "login") {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }

                    if (uiState.isCheckingSession) {
                        // Tunggu pembacaan DataStore (<5 ms) tanpa menampilkan layar loading "Memulihkan sesi…".
                        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize())
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = if (uiState.isAuthenticated) "dashboard" else "login"
                        ) {
                            composable("login") {
                                LoginScreen(
                                    isLoading = uiState.isLoading,
                                    errorMessage = uiState.errorMessage,
                                    onSignInClick = {
                                        triedSilentAuth = false
                                        startGoogleAuth(interactive = true)
                                    }
                                )
                            }

                            composable("dashboard") {
                                MainDashboardScreen(
                                    viewModel = viewModel,
                                    onCreatePost = {
                                        viewModel.prepareNewPostEditor()
                                        navController.navigate("editor/post")
                                    },
                                    onOpenAiComposer = {
                                        navController.navigate("ai_composer")
                                    },
                                    onOpenAiSettings = {
                                        navController.navigate("ai_settings")
                                    },
                                    onEditPost = { post ->
                                        viewModel.prepareEditPostEditor(post)
                                        navController.navigate("editor/post")
                                    },
                                    onCreatePage = {
                                        viewModel.prepareNewPageEditor()
                                        navController.navigate("editor/page")
                                    },
                                    onEditPage = { page ->
                                        viewModel.prepareEditPageEditor(page)
                                        navController.navigate("editor/page")
                                    },
                                    onLogout = {
                                        triedSilentAuth = true
                                        viewModel.logout()
                                    }
                                )
                            }

                            composable(
                                route = "editor/{type}",
                                arguments = listOf(navArgument("type") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val isPage = backStackEntry.arguments?.getString("type") == "page"
                                EditorScreen(
                                    viewModel = viewModel,
                                    isPage = isPage,
                                    onOpenHtmlEditor = { navController.navigate("editor_html") },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable("editor_html") {
                                HtmlEditorScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable("ai_composer") {
                                AiComposerScreen(
                                    viewModel = viewModel,
                                    onOpenSettings = { navController.navigate("ai_settings") },
                                    onEditDraft = { navController.navigate("editor/post") },
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            composable("ai_settings") {
                                AiSettingsScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
