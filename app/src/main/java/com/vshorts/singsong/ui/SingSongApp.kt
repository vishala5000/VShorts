package com.vshorts.singsong.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun SingSongApp() {
    SingSongTheme {
        val navController = rememberNavController()
        NavHost(
            navController = navController,
            startDestination = "splash"
        ) {
            composable("splash") { SplashScreen(navController) }
            composable("home") { HomeScreen(navController) }
            composable("record") { RecordScreen(navController) }
            composable("import") { ImportScreen(navController) }
            composable("analysis") { AnalysisScreen(navController) }
            composable("autotune") { AutoTuneScreen(navController) }
            composable("music") { MusicScreen(navController) }
            composable("mix") { MixScreen(navController) }
            composable("preview") { PreviewScreen(navController) }
            composable("library") { LibraryScreen(navController) }
            composable("settings") { SettingsScreen(navController) }
        }
    }
}
