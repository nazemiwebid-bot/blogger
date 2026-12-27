package com.example.bloggerstudio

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
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.bloggerstudio.auth.BloggerAuthManager
import com.example.bloggerstudio.ui.screens.EditorScreen
import com.example.bloggerstudio.ui.screens.LoginScreen
import com.example.bloggerstudio.ui.screens.MainDashboardScreen
import com.example.bloggerstudio.ui.theme.BloggerStudioTheme
import com.example.bloggerstudio.ui.viewmodel.BloggerViewModel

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

                    val authLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartIntentSenderForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                            val token = authManager.getAccessTokenFromIntent(result.data!!)
                            if (!token.isNullOrBlank()) {
                                viewModel.onAccessTokenReceived(token)
                            } else {
                                viewModel.setError("Gagal mendapatkan token OAuth dari Google.")
                            }
                        } else {
                            viewModel.setError("Otorisasi akun Google dibatalkan.")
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
                        if (uiState.isAuthenticated) {
                            navController.navigate("dashboard") {
                                popUpTo("login") { inclusive = true }
                            }
                        } else {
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
