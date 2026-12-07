package com.example.fightec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.Soundtrack
import com.example.fightec.viewmodels.AuthViewModel
import com.example.fightec.viewmodels.SessionState
import com.example.fightec.viewmodels.SettingsViewModel

@Composable
fun AppNavigation(
    auth: AuthViewModel = viewModel(factory = AuthViewModel.Factory),
    settings: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val session by auth.session.collectAsState()
    val settingsLoaded by settings.isLoaded.collectAsState()

    // Wait for the stored token, so the login does not flash for a signed-in user (ops-001, GSI-06),
    // and for the sound settings, so the first sound already has their volume (and-009, TUNE-10).
    if (session == SessionState.LOADING || !settingsLoaded) {
        Box(
            Modifier.fillMaxSize().background(Color(0xFF14121F)),
            contentAlignment = Alignment.Center
        ) { PixelLoader() }
        return
    }

    val nav = rememberNavController()
    val startDestination = rememberSaveable {
        if (session == SessionState.SIGNED_IN) "menu" else "login"
    }

    NavHost(navController = nav, startDestination = startDestination) {

        composable("login") {
            LoginScreen()
        }

        composable("menu") {
            MenuScreen(
                onPlay = { nav.navigate("select") },
                onRanking = { nav.navigate("ranking") { launchSingleTop = true } },
                onHistory = { nav.navigate("history") { launchSingleTop = true } },
                onProfile = { nav.navigate("profile") { launchSingleTop = true } },
                onSettings = { nav.navigate("settings") { launchSingleTop = true } }
            )
        }

        // "Atrás" names the menu, so a double tap cannot pop it too (and-003, SCREENS-01).
        val backToMenu: () -> Unit = { nav.popBackStack("menu", inclusive = false) }

        composable("ranking") {
            RankingScreen(onBack = backToMenu)
        }

        composable("history") {
            HistoryScreen(onBack = backToMenu)
        }

        composable("profile") {
            ProfileScreen(onBack = backToMenu)
        }

        composable("settings") {
            SettingsScreen(onBack = backToMenu)
        }

        composable("select") {
            CharacterSelectScreen(
                onFight = { playerId, chosenArenaId ->
                    val enemyId = GameCatalog.characters.filter { it.id != playerId }.random().id
                    // "Al azar" is resolved here, so the route and the API get a real arenaId
                    // and the rematch repeats it (and-006, ARENA-04 and ARENA-05).
                    val arenaId = chosenArenaId ?: GameCatalog.randomArena().id
                    nav.navigate("fight/$playerId/$enemyId/$arenaId")
                },
                onBack = { nav.popBackStack() }
            )
        }

        composable(
            route = "fight/{playerId}/{enemyId}/{arenaId}",
            arguments = listOf(
                navArgument("playerId") { type = NavType.IntType },
                navArgument("enemyId") { type = NavType.IntType },
                navArgument("arenaId") { type = NavType.IntType }
            )
        ) { entry ->
            val playerId = entry.arguments!!.getInt("playerId")
            val enemyId = entry.arguments!!.getInt("enemyId")
            val arenaId = entry.arguments!!.getInt("arenaId")

            FightArenaScreen(
                playerChar = GameCatalog.character(playerId),
                enemyChar = GameCatalog.character(enemyId),
                arena = GameCatalog.arena(arenaId),
                onFightEnd = { playerWon ->
                    nav.navigate("victory/$playerWon/$playerId/$enemyId/$arenaId") {
                        popUpTo("select")          // quita la pelea de la pila
                    }
                }
            )
        }

        composable(
            route = "victory/{playerWon}/{playerId}/{enemyId}/{arenaId}",
            arguments = listOf(
                navArgument("playerWon") { type = NavType.BoolType },
                navArgument("playerId") { type = NavType.IntType },
                navArgument("enemyId") { type = NavType.IntType },
                navArgument("arenaId") { type = NavType.IntType }
            )
        ) { entry ->
            val playerWon = entry.arguments!!.getBoolean("playerWon")
            val playerId = entry.arguments!!.getInt("playerId")
            val enemyId = entry.arguments!!.getInt("enemyId")
            val arenaId = entry.arguments!!.getInt("arenaId")

            VictoryScreen(
                playerChar = GameCatalog.character(playerId),
                enemyChar = GameCatalog.character(enemyId),
                arena = GameCatalog.arena(arenaId),
                playerWon = playerWon,
                onRematch = {
                    nav.navigate("fight/$playerId/$enemyId/$arenaId") { popUpTo("select") }
                },
                onMenu = { nav.popBackStack("menu", inclusive = false) }
            )
        }
    }

    // The music follows the screen (and-008): the arena's loop in the fight, nothing on the result
    // (it has its jingle) and the menu theme everywhere else. play() does not restart the track
    // that is already on, so the theme goes on from the menu to the ranking and back (SOUND-05).
    val music = LocalMusicPlayer.current
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val arenaId = entry?.arguments?.getInt("arenaId")
    LaunchedEffect(route, arenaId) {
        when {
            music == null || route == null -> Unit
            route.startsWith("fight/") -> music.play(Soundtrack.forArena(arenaId ?: 1))
            route.startsWith("victory/") -> music.stop()
            else -> music.play(Soundtrack.menu)
        }
    }

    // Keeps the screen in step with the session: signing in opens the menu, and a 401 or a
    // sign-out goes back to the login with an empty back stack (GSI-04 and GSI-07).
    LaunchedEffect(session) {
        val route = nav.currentDestination?.route
        val target = when {
            session == SessionState.SIGNED_OUT && route != "login" -> "login"
            session == SessionState.SIGNED_IN && route == "login" -> "menu"
            else -> return@LaunchedEffect
        }
        nav.navigate(target) {
            popUpTo(nav.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
}
