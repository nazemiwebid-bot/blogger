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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ultra.blogger.auth.BloggerAuthManager
import com.ultra.blogger.ui.screens.EditorScreen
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
                    val uiState by viewModel.uiState.collectAsState()
                    val navController = rememberNavController()
                    val installedSha1 = remember { authManager.getInstalledApkSha1() }

                    val authLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartIntentSenderForResult()
                    ) { result ->
                        val parsed = authManager.parseAuthorizationResult(result.data)
                        if (result.resultCode == Activity.RESULT_OK) {
                            parsed.onSuccess { token ->
                                viewModel.onAccessTokenReceived(token)
                            }.onFailure { err ->
                                viewModel.setError(err.message ?: "Gagal mendapatkan token OAuth dari Google.")
                            }
                        } else {
                            parsed.onFailure { err ->
                                viewModel.setError(err.message ?: "Otorisasi akun Google dibatalkan (resultCode=${result.resultCode}).")
                            }
                        }
                    }

                    fun startGoogleAuth() {
                        authManager.requestBloggerAuthorization(
                            activity = this@MainActivity,
                            onSuccess = { token -> viewModel.onAccessTokenReceived(token) },
                            onResolutionRequired = { pendingIntent ->
                                authLauncher.launch(
                                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                )
                            },
                            onError = { message -> viewModel.setError(message) }
                        )
                    }

                    LaunchedEffect(uiState.isAuthenticated) {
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

                    NavHost(
                        navController = navController,
                        startDestination = if (uiState.isAuthenticated) "dashboard" else "login"
                    ) {
                        composable("login") {
                            LoginScreen(
                                isLoading = uiState.isLoading,
                                errorMessage = uiState.errorMessage,
                                installedSha1 = installedSha1,
                                onSignInClick = { startGoogleAuth() },
                                onManualTokenSubmit = { manualToken ->
                                    viewModel.onAccessTokenReceived(manualToken.trim())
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
                                    val currentToken = viewModel.getCurrentToken()
                                    if (!currentToken.isNullOrBlank()) {
                                        authManager.clearToken(currentToken)
                                    }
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
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
