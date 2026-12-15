package de.grabermusik.zifferblatt.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioApp() }
    }
}

@Composable
fun StudioApp(vm: StudioViewModel = viewModel()) {
    MaterialTheme {
        AppScaffold {
            val nav = rememberSwipeDismissableNavController()
            SwipeDismissableNavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        vm = vm,
                        onTemplates = { nav.navigate("templates") },
                        onOpen = { nav.navigate("edit") },
                    )
                }
                composable("templates") {
                    TemplatesScreen(vm = vm, onCreated = {
                        nav.popBackStack()
                        nav.navigate("edit")
                    })
                }
                composable("edit") {
                    EditorScreen(
                        vm = vm,
                        onChoice = { nav.navigate("choice/$it") },
                        onColor = { nav.navigate("color/$it") },
                        onPreview = { nav.navigate("preview") },
                        onInstall = { nav.navigate("install") },
                        onClose = { nav.popBackStack() },
                    )
                }
                composable("choice/{key}") { entry ->
                    ChoiceScreen(vm = vm, key = entry.arguments?.getString("key").orEmpty())
                }
                composable("color/{key}") { entry ->
                    ColorScreen(vm = vm, key = entry.arguments?.getString("key").orEmpty(), onDone = { nav.popBackStack() })
                }
                composable("preview") { PreviewScreen(vm = vm) }
                composable("install") { InstallScreen(vm = vm, onClose = { nav.popBackStack() }) }
            }
        }
    }
}
