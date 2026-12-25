package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarGold
import com.example.ui.theme.SwarStageIndigo

@Composable
fun AuthScreen(
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) {
    runCatching { CredentialManager.create(context) }.getOrNull()
  }
  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = onAuthSuccess,
      onUnauthenticated = {},
      scope = scope,
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(SwarDeepNight, SwarStageIndigo, Color(0xFF0E0820))
        )
      )
      .safeDrawingPadding()
      .padding(horizontal = 28.dp, vertical = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      // 1. App / Room Name
      Text(
        text = stringResource(id = R.string.app_name),
        style = MaterialTheme.typography.displaySmall.copy(
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 1.sp,
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("auth_app_name"),
      )

      Spacer(modifier = Modifier.height(32.dp))

      // 2. App Logo
      Surface(
        shape = CircleShape,
        color = Color(0xFF140D2A),
        border = BorderStroke(
          width = 2.5.dp,
          brush = Brush.linearGradient(listOf(SwarCyan, SwarGold)),
        ),
        shadowElevation = 14.dp,
        modifier = Modifier
          .size(176.dp)
          .testTag("auth_logo"),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_launcher_emblem),
          contentDescription = stringResource(id = R.string.app_name),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .padding(6.dp)
            .clip(CircleShape),
        )
      }

      Spacer(modifier = Modifier.height(32.dp))

      // 3. Welcome Message
      Text(
        text = stringResource(id = R.string.welcome_title),
        style = MaterialTheme.typography.headlineMedium.copy(
          fontWeight = FontWeight.Bold,
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("auth_welcome_text"),
      )

      Spacer(modifier = Modifier.height(36.dp))

      if (errorMessage != null) {
        Surface(
          color = Color(0x33FF4D8D),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
        ) {
          Text(
            text = errorMessage.orEmpty(),
            color = Color(0xFFFFB4CC),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      // 4. Google Sign-In Button
      Button(
        onClick = {
          errorMessage = null
          isLoading = true
          onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
              isLoading = false
              onAuthSuccess()
            },
            onAuthError = { msg ->
              isLoading = false
              errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
              isLoading = false
            },
          )
        },
        enabled = !isLoading,
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp)
          .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = SwarCyan,
          contentColor = SwarDeepNight,
        ),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = SwarDeepNight,
            strokeWidth = 2.5.dp,
          )
        } else {
          Text(
            text = stringResource(id = R.string.sign_in_google),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}
