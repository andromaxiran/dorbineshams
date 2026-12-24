package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.MediaType
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ShamsCamTheme
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SolarAmber
import com.example.viewmodel.ShamsCamViewModel

private const val ROUTE_CAMERA = "camera"
private const val ROUTE_GALLERY = "gallery"
private const val ROUTE_VIEWER = "viewer/{mediaType}/{mediaId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ShamsCamTheme {
                ShamsCamApp()
            }
        }
    }
}

@Composable
fun ShamsCamApp(
    viewModel: ShamsCamViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Start/stop foreground GPS & geologist compass sensors strictly with lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startFieldSensors()
                Lifecycle.Event.ON_PAUSE -> viewModel.stopFieldSensors()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_CAMERA,
        ) {
            composable(ROUTE_CAMERA) {
                CameraScreen(
                    viewModel = viewModel,
                    onOpenGallery = { navController.navigate(ROUTE_GALLERY) },
                )
            }
            composable(ROUTE_GALLERY) {
                GalleryScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenMedia = { item ->
                        navController.navigate("viewer/${item.type.name}/${item.id}")
                    },
                )
            }
            composable(
                route = ROUTE_VIEWER,
                arguments = listOf(
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("mediaId") { type = NavType.LongType },
                ),
            ) { backStackEntry ->
                val typeName = backStackEntry.arguments?.getString("mediaType")
                val mediaType = runCatching { MediaType.valueOf(typeName ?: "") }
                    .getOrDefault(MediaType.PHOTO)
                val mediaId = backStackEntry.arguments?.getLong("mediaId") ?: -1L
                MediaViewerScreen(
                    mediaType = mediaType,
                    mediaId = mediaId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 110.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ObsidianSurfaceHigh,
                contentColor = SlateTextPrimary,
                actionColor = SolarAmber,
                dismissActionContentColor = Color.White,
            )
        }
    }
}
