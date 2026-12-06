package com.example.fightec.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.R
import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.LoginError
import com.example.fightec.viewmodels.AuthViewModel
import com.example.fightec.viewmodels.LoginUiState

@Composable
fun LoginScreen(vm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val loading = state == LoginUiState.Loading

    // The same title screen as the menu (and-007, MENU-06)
    val arena = remember { GameCatalog.randomArena() }
    val fighters = remember { GameCatalog.characters.shuffled().take(2) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF14121F))) {
        val logoWidth = maxWidth * 0.52f
        RetroBackdrop(arena)
        TitleFighter(fighters[0], facingRight = true, Modifier.align(Alignment.BottomStart))
        TitleFighter(fighters[1], facingRight = false, Modifier.align(Alignment.BottomEnd))

        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PixelLogo(maxWidth = logoWidth)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.game_subtitle), style = pixelTextStyle(12.sp, PixelYellow))
            Spacer(Modifier.height(36.dp))
            PixelButton(
                stringResource(R.string.login_google),
                onClick = { vm.signIn(context) },
                enabled = !loading,
                face = PixelRed,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier.height(56.dp).widthIn(max = 420.dp).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                when (val current = state) {
                    LoginUiState.Loading -> PixelLoader()
                    is LoginUiState.Error -> Text(
                        stringResource(errorMessage(current.reason)),
                        style = pixelTextStyle(10.sp, Color(0xFFFF6B5E)),
                        textAlign = TextAlign.Center
                    )
                    LoginUiState.Idle -> Unit
                }
            }
        }
    }
}

@StringRes
private fun errorMessage(reason: LoginError) = when (reason) {
    // Google also answers "no credential" when an account needs attention or the Cloud
    // project is misconfigured, so the text must not claim that there is no account.
    LoginError.NO_ACCOUNT -> R.string.login_error_no_account
    LoginError.UNVERIFIED -> R.string.login_error_unverified
    LoginError.OFFLINE -> R.string.login_error_offline
    LoginError.UNKNOWN -> R.string.login_error_unknown
}
