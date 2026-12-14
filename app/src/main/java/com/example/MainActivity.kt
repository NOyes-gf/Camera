package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.PhotoRepository
import com.example.ui.LumaCamViewModelFactory
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.editor.EditorScreen
import com.example.ui.editor.EditorViewModel
import com.example.ui.gallery.GalleryScreen
import com.example.ui.gallery.GalleryViewModel
import com.example.ui.theme.LumaCamTheme

private const val ROUTE_CAMERA = "camera"
private const val ROUTE_GALLERY = "gallery"
private const val ROUTE_EDITOR_PHOTO = "editor/photo/{photoId}"
private const val ROUTE_EDITOR_URI = "editor/uri/{encodedUri}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            LumaCamTheme {
                LumaCamApp()
            }
        }
    }
}

@Composable
fun LumaCamApp() {
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application
    val repository = remember { PhotoRepository(application) }
    val factory = remember { LumaCamViewModelFactory(application, repository) }
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_CAMERA,
    ) {
        composable(ROUTE_CAMERA) {
            val cameraViewModel: CameraViewModel = viewModel(factory = factory)
            CameraScreen(
                viewModel = cameraViewModel,
                onOpenGallery = {
                    navController.navigate(ROUTE_GALLERY)
                },
                onEditCapturedPhoto = { photoId ->
                    navController.navigate("editor/photo/${Uri.encode(photoId)}")
                },
                onEditExternalUri = { uriString ->
                    navController.navigate("editor/uri/${Uri.encode(uriString)}")
                },
            )
        }

        composable(ROUTE_GALLERY) {
            val galleryViewModel: GalleryViewModel = viewModel(factory = factory)
            GalleryScreen(
                viewModel = galleryViewModel,
                onBack = { navController.popBackStack() },
                onSelectPhoto = { photoId ->
                    navController.navigate("editor/photo/${Uri.encode(photoId)}")
                },
                onPickExternalUri = { uriString ->
                    navController.navigate("editor/uri/${Uri.encode(uriString)}")
                },
            )
        }

        composable(
            route = ROUTE_EDITOR_PHOTO,
            arguments = listOf(navArgument("photoId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val photoId = backStackEntry.arguments?.getString("photoId")?.let(Uri::decode)
            val editorViewModel: EditorViewModel = viewModel(factory = factory)
            val galleryViewModel: GalleryViewModel = viewModel(factory = factory)
            EditorScreen(
                viewModel = editorViewModel,
                photoId = photoId,
                externalUri = null,
                onBack = { navController.popBackStack() },
                onDeletePhoto = galleryViewModel::deletePhoto,
            )
        }

        composable(
            route = ROUTE_EDITOR_URI,
            arguments = listOf(navArgument("encodedUri") { type = NavType.StringType }),
        ) { backStackEntry ->
            val encodedUri = backStackEntry.arguments?.getString("encodedUri")?.let(Uri::decode)
            val editorViewModel: EditorViewModel = viewModel(factory = factory)
            val galleryViewModel: GalleryViewModel = viewModel(factory = factory)
            EditorScreen(
                viewModel = editorViewModel,
                photoId = null,
                externalUri = encodedUri,
                onBack = { navController.popBackStack() },
                onDeletePhoto = galleryViewModel::deletePhoto,
            )
        }
    }
}
