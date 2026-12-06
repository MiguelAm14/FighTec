package com.example.fightec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fightec.entities.LoginError
import com.example.fightec.viewmodels.AuthViewModel
import com.example.fightec.viewmodels.LoginUiState

@Composable
fun LoginScreen(vm: AuthViewModel = viewModel(factory = AuthViewModel.Factory)) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val loading = state == LoginUiState.Loading

    Box(
        Modifier.fillMaxSize().background(Color(0xFF14121F)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("FIGHTEC", color = Color(0xFFFFC107), fontSize = 56.sp, fontWeight = FontWeight.Bold)
            Text("Torneo Arcade Escolar", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(32.dp))
            Button(onClick = { vm.signIn(context) }, enabled = !loading) {
                Text("Iniciar sesión con Google", fontSize = 18.sp)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.height(48.dp).padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
                when (val current = state) {
                    LoginUiState.Loading -> CircularProgressIndicator(color = Color(0xFFFFC107))
                    is LoginUiState.Error -> Text(
                        errorMessage(current.reason),
                        color = Color(0xFFE53935),
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    LoginUiState.Idle -> Unit
                }
            }
        }
    }
}

private fun errorMessage(reason: LoginError) = when (reason) {
    // Google also answers "no credential" when an account needs attention or the Cloud
    // project is misconfigured, so the text must not claim that there is no account.
    LoginError.NO_ACCOUNT -> "No se pudo usar una cuenta de Google. Revisa las cuentas del teléfono e intenta de nuevo."
    LoginError.UNVERIFIED -> "No se pudo verificar tu cuenta"
    LoginError.OFFLINE -> "Sin conexión"
    LoginError.UNKNOWN -> "Algo salió mal"
}
