package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.UUID
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.audio.VoiceAudioEngine
import com.example.data.model.SvipSystem
import com.example.data.model.SwarUserIdentity
import com.example.data.repository.LocalMediaCacheManager
import com.example.data.repository.SupabaseNetworkClient
import com.example.data.repository.SupabaseStorageRepository
import com.example.data.repository.SwarRoomRepository
import com.example.ui.util.EnhancedMediaQualityInterceptor
import java.io.File
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.components.AccountBlockedScreen
import com.example.ui.components.AppUpdateAvailableDialog
import com.example.ui.components.CreateRoomDialog
import com.example.ui.components.FirstTimeOnboardingScreen
import com.example.ui.components.IncomingCpNotificationDialog
import com.example.ui.components.MinimizedRoomFloatingBar
import com.example.ui.screens.GuestPreviewSwarRoomApp
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.VoiceRoomScreen
import com.example.ui.theme.SwarCoral
import com.example.ui.theme.SwarCyan
import com.example.ui.theme.SwarDeepNight
import com.example.ui.theme.SwarRoomTheme
import com.example.ui.theme.SwarStageIndigo
import com.example.ui.theme.SwarViolet
import com.example.ui.viewmodel.SwarRoomViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(val route: String) {
  ROOMS("rooms"),
  MESSAGES("messages"),
  PROFILE("profile"),
}

private fun ensureFirebaseAuth(context: Context): FirebaseAuth? {
  return runCatching {
    val appReady = if (FirebaseApp.getApps(context).isNotEmpty()) {
      true
    } else {
      FirebaseApp.initializeApp(context) != null
    }
    if (appReady) Firebase.auth else null
  }.getOrNull()
}

internal fun extractSharedImageUri(intent: Intent?): Uri? {
  if (intent == null || intent.action != Intent.ACTION_SEND) return null
  val mime = intent.type.orEmpty()
  if (!mime.startsWith("image/", ignoreCase = true) && mime != "*/*") return null
  val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
  if (streamUri != null) return streamUri
  val clipCount = intent.clipData?.itemCount ?: 0
  if (clipCount > 0) {
    return intent.clipData?.getItemAt(0)?.uri
  }
  return null
}

class MainActivity : ComponentActivity() {
  private val _pendingSharedReceipt = MutableStateFlow<Pair<Uri, File>?>(null)
  private var isSeatServiceBound = false
  private val seatServiceConnection = object : ServiceConnection {
    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
    override fun onServiceDisconnected(name: ComponentName?) {
      isSeatServiceBound = false
    }
  }

  private fun handleIncomingShareIntent(incomingIntent: Intent?) {
    val sourceUri = extractSharedImageUri(incomingIntent) ?: return
    incomingIntent?.action = null
    incomingIntent?.removeExtra(Intent.EXTRA_STREAM)
    val appCtx = applicationContext
    lifecycleScope.launch(Dispatchers.IO) {
      val cachedFile = runCatching {
        val tempFile = File(appCtx.cacheDir, "shared_receipt_${UUID.randomUUID()}.jpg")
        appCtx.contentResolver.openInputStream(sourceUri)?.use { input ->
          tempFile.outputStream().use { output -> input.copyTo(output) }
        }
        if (tempFile.exists() && tempFile.length() > 0L) tempFile else {
          runCatching { tempFile.delete() }
          null
        }
      }.getOrNull()
      if (cachedFile != null) {
        _pendingSharedReceipt.value = Uri.fromFile(cachedFile) to cachedFile
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleIncomingShareIntent(intent)
    val appCtx = applicationContext
    Coil.setImageLoader {
      ImageLoader.Builder(appCtx)
        .okHttpClient { SupabaseNetworkClient.sharedOkHttpClient }
        .respectCacheHeaders(false)
        .memoryCache {
          MemoryCache.Builder(appCtx)
            .maxSizePercent(0.22)
            .build()
        }
        .diskCache {
          DiskCache.Builder()
            .directory(File(appCtx.cacheDir, LocalMediaCacheManager.IMAGE_CACHE_DIR_NAME))
            .maxSizeBytes(200L * 1024L * 1024L)
            .build()
        }
        .components {
          add(EnhancedMediaQualityInterceptor())
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            add(ImageDecoderDecoder.Factory())
          } else {
            add(GifDecoder.Factory())
          }
        }
        .build()
    }
    lifecycleScope.launch(Dispatchers.IO) {
      runCatching {
        SupabaseNetworkClient.initialize(appCtx.cacheDir)
        Coil.imageLoader(appCtx)
      }
    }
    lifecycleScope.launch {
      yield()
      val cleanupIntent = Intent(this@MainActivity, SeatCleanupService::class.java)
      isSeatServiceBound = runCatching {
        bindService(cleanupIntent, seatServiceConnection, Context.BIND_AUTO_CREATE)
      }.getOrDefault(false)
    }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
      navigationBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
    )
    setContent {
      val pendingSharedReceipt by _pendingSharedReceipt.collectAsStateWithLifecycle()
      SwarRoomTheme {
        SwarRoomAppRoot(
          pendingSharedReceipt = pendingSharedReceipt,
          onConsumePendingSharedReceipt = { _pendingSharedReceipt.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIncomingShareIntent(intent)
  }

  override fun onDestroy() {
    if (!isChangingConfigurations) {
      SeatPresenceTracker.cleanupSynchronously(applicationContext, timeoutMs = 900L)
    }
    if (isSeatServiceBound) {
      runCatching { unbindService(seatServiceConnection) }
      isSeatServiceBound = false
    }
    super.onDestroy()
  }
}

@Composable
fun SwarRoomAppRoot(
  firebaseAuthProvider: ((Context) -> FirebaseAuth?)? = null,
  pendingSharedReceipt: Pair<Uri, File>? = null,
  onConsumePendingSharedReceipt: () -> Unit = {},
) {
  val context = LocalContext.current
  var retryCount by remember { mutableIntStateOf(0) }

  val auth: FirebaseAuth? = if (firebaseAuthProvider != null) {
    remember(context, retryCount, firebaseAuthProvider) { firebaseAuthProvider(context) }
  } else {
    var isBootstrapping by remember(retryCount) { mutableStateOf(true) }
    var asyncAuth by remember(retryCount) { mutableStateOf<FirebaseAuth?>(null) }

    LaunchedEffect(context, retryCount) {
      isBootstrapping = true
      val appCtx = context.applicationContext
      asyncAuth = withContext(Dispatchers.IO) {
        val resolved = ensureFirebaseAuth(appCtx)
        val user = resolved?.currentUser
        if (user != null) {
          runCatching {
            val databaseId = appCtx.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(databaseId)
          }
          runCatching {
            LocalMediaCacheManager.isEntryVideoMuted(appCtx)
            appCtx.getSharedPreferences("swarroom_updates", Context.MODE_PRIVATE)
            appCtx.getSharedPreferences("swarroom_music_trees", Context.MODE_PRIVATE)
            appCtx.getSharedPreferences("swarroom_blocks_${user.uid}", Context.MODE_PRIVATE)
            appCtx.getSharedPreferences("swarroom_catalog_hidden_${user.uid}", Context.MODE_PRIVATE)
          }
        }
        resolved
      }
      isBootstrapping = false
    }

    if (isBootstrapping) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(SwarDeepNight, SwarStageIndigo, Color(0xFF0E0820)),
            ),
          ),
        contentAlignment = Alignment.Center,
      ) {
        androidx.compose.material3.CircularProgressIndicator(color = SwarCyan)
      }
      return
    }
    asyncAuth
  }

  if (auth == null) {
    FirebaseSetupRequiredScreen(onRetry = { retryCount++ })
    return
  }

  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

  val user = currentUser
  if (user == null) {
    Box(modifier = Modifier.fillMaxSize()) {
      com.example.ui.auth.AuthScreen(
        onAuthSuccess = {},
      )
      if (pendingSharedReceipt != null) {
        Surface(
          color = Color(0xFF0B72E7),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(horizontal = 16.dp, vertical = 48.dp)
            .testTag("guest_pending_shared_receipt_banner"),
        ) {
          Text(
            text = "पेमेंट स्क्रीनशॉट तैयार है — एडमिन पैनल तक भेजने के लिए कृपया Google से साइन इन करें।",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }
    }
  } else {
    key(user.uid) {
      AuthenticatedSwarRoomApp(
        user = user,
        pendingSharedReceipt = pendingSharedReceipt,
        onConsumePendingSharedReceipt = onConsumePendingSharedReceipt,
      )
    }
  }
}

@Composable
private fun FirebaseSetupRequiredScreen(
  onRetry: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(SwarDeepNight, SwarStageIndigo, Color(0xFF0E0820))
        )
      )
      .safeDrawingPadding()
      .padding(horizontal = 24.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 460.dp)
        .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(SwarCoral, SwarViolet))),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.CloudOff,
          contentDescription = "Firebase कॉन्फ़िगरेशन आवश्यक",
          tint = Color.White,
          modifier = Modifier.size(36.dp),
        )
      }

      Text(
        text = "Firebase सेटअप अधूरा है",
        style = MaterialTheme.typography.headlineSmall,
        color = Color.White,
        textAlign = TextAlign.Center,
      )

      Text(
        text = "इस APK को बनाते समय google-services.json फ़ाइल शामिल नहीं हो सकी, इसलिए ऐप ने क्रैश होने से पहले सुरक्षित रूप से रोका है।",
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFFC5BFE2),
        textAlign = TextAlign.Center,
      )

      Surface(
        color = Color(0x22FFFFFF),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "सही APK बनाने के 3 आसान चरण:",
            style = MaterialTheme.typography.titleSmall,
            color = SwarCyan,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "1. GitHub रिपॉजिटरी के Settings → Secrets and variables → Actions खोलें।",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
          )
          Text(
            text = "2. GOOGLE_SERVICES_JSON नाम का Secret जोड़कर अपने प्रोजेक्ट की google-services.json फ़ाइल पेस्ट करें।",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
          )
          Text(
            text = "3. GitHub Actions दोबारा चलाएं और नया SwarRoom.apk इंस्टॉल करें।",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
          )
        }
      }

      Button(
        onClick = onRetry,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("retry_firebase_init_button"),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = SwarCyan,
          contentColor = SwarDeepNight,
        ),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "पुनः जांचें",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}

@Composable
private fun AuthenticatedSwarRoomApp(
  user: FirebaseUser,
  pendingSharedReceipt: Pair<Uri, File>? = null,
  onConsumePendingSharedReceipt: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManagerDelegate = remember(context) {
    lazy { runCatching { CredentialManager.create(context) }.getOrNull() }
  }

  val viewModel: SwarRoomViewModel = viewModel(
    key = user.uid,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        SwarRoomViewModel(
          repository = SwarRoomRepository(db, Firebase.auth),
          supabaseStorage = SupabaseStorageRepository(app),
          audioEngine = VoiceAudioEngine(app),
          currentUserId = user.uid,
          initialDisplayName = SwarUserIdentity.sanitizePublicDisplayName(user.displayName.orEmpty(), ""),
          initialAvatarUrl = user.photoUrl?.toString().orEmpty(),
          currentUserEmail = user.email.orEmpty(),
          isEmailVerified = user.isEmailVerified,
          appContext = app,
        )
      }
    },
  )

  val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
  val roomsState by viewModel.rooms.collectAsStateWithLifecycle()
  val momentsState by viewModel.moments.collectAsStateWithLifecycle()
  val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
  val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
  val activeRoomSeats by viewModel.activeRoomSeats.collectAsStateWithLifecycle()
  val activeRoomMessages by viewModel.activeRoomMessages.collectAsStateWithLifecycle()
  val emojiCatalog by viewModel.emojiCatalog.collectAsStateWithLifecycle()
  val giftCatalog by viewModel.giftCatalog.collectAsStateWithLifecycle()
  val latestMarqueeGift by viewModel.latestMarqueeGift.collectAsStateWithLifecycle()
  val activeFullScreenGift by viewModel.activeFullScreenGift.collectAsStateWithLifecycle()
  val activeRoomRocket by viewModel.activeRoomRocket.collectAsStateWithLifecycle()
  val syncedClockNowMs by viewModel.syncedClockNowMs.collectAsStateWithLifecycle()
  val activeRocketLaunchEvent by viewModel.activeRocketLaunchEvent.collectAsStateWithLifecycle()
  val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
  val activeDirectMessages by viewModel.activeDirectMessages.collectAsStateWithLifecycle()
  val isUploadingMedia by viewModel.isUploadingMedia.collectAsStateWithLifecycle()
  val isMicMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
  val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
  val activeAudioRoute by viewModel.activeAudioRoute.collectAsStateWithLifecycle()
  val isMonitorLoopbackOn by viewModel.isMonitorLoopbackOn.collectAsStateWithLifecycle()
  val micAudioLevel by viewModel.micAudioLevel.collectAsStateWithLifecycle()
  val isRoomMinimized by viewModel.isRoomMinimized.collectAsStateWithLifecycle()
  val memberProfiles by viewModel.memberProfiles.collectAsStateWithLifecycle()
  val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
  val blockedByUserIds by viewModel.blockedByUserIds.collectAsStateWithLifecycle()
  val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
  val isAgoraConnected by viewModel.isAgoraConnected.collectAsStateWithLifecycle()
  val agoraStatusText by viewModel.agoraStatusText.collectAsStateWithLifecycle()
  val giftUploadError by viewModel.giftUploadError.collectAsStateWithLifecycle()
  val emojiUploadError by viewModel.emojiUploadError.collectAsStateWithLifecycle()
  val levelConfigs by viewModel.levelConfigs.collectAsStateWithLifecycle()
  val svipConfigs by viewModel.svipConfigs.collectAsStateWithLifecycle()
  val cpLevelConfigs by viewModel.cpLevelConfigs.collectAsStateWithLifecycle()
  val rocketTierConfigs by viewModel.rocketTierConfigs.collectAsStateWithLifecycle()
  val claimedLevelTiers by viewModel.claimedLevelTiers.collectAsStateWithLifecycle()
  val activeRoomPresence by viewModel.activeRoomPresence.collectAsStateWithLifecycle()
  val configuredGithubRepo by viewModel.configuredGithubRepo.collectAsStateWithLifecycle()
  val appUpdateInfo by viewModel.appUpdateInfo.collectAsStateWithLifecycle()
  val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
  val updateCheckError by viewModel.updateCheckError.collectAsStateWithLifecycle()
  val showUpdatePrompt by viewModel.showUpdatePrompt.collectAsStateWithLifecycle()
  val ownAuditProfileState by viewModel.ownAuditProfile.collectAsStateWithLifecycle()
  val isSyncingCanonicalAccount by viewModel.isSyncingCanonicalAccount.collectAsStateWithLifecycle()
  val isSubmittingOnboarding by viewModel.isSubmittingOnboarding.collectAsStateWithLifecycle()
  val adminAuditProfiles by viewModel.adminAuditProfiles.collectAsStateWithLifecycle()
  val adminActivityLogs by viewModel.adminActivityLogs.collectAsStateWithLifecycle()
  val isPurgingExpiredLogs by viewModel.isPurgingExpiredLogs.collectAsStateWithLifecycle()
  val isGrantingAdminCoins by viewModel.isGrantingAdminCoins.collectAsStateWithLifecycle()
  val lastAdminCoinGrant by viewModel.lastAdminCoinGrant.collectAsStateWithLifecycle()
  val isUpdatingAdminLevel by viewModel.isUpdatingAdminLevel.collectAsStateWithLifecycle()
  val lastAdminLevelUpdate by viewModel.lastAdminLevelUpdate.collectAsStateWithLifecycle()
  val isResettingTestData by viewModel.isResettingTestData.collectAsStateWithLifecycle()
  val isEntryVideoMuted by viewModel.isEntryVideoMuted.collectAsStateWithLifecycle()
  val isServerSaverEnabled by viewModel.isServerSaverEnabled.collectAsStateWithLifecycle()
  val localCacheStats by viewModel.localCacheStats.collectAsStateWithLifecycle()
  val isClearingCache by viewModel.isClearingCache.collectAsStateWithLifecycle()
  val activeRoomKickLogs by viewModel.activeRoomKickLogs.collectAsStateWithLifecycle()
  val roomMusicState by viewModel.roomMusicState.collectAsStateWithLifecycle()
  val scannedMusicTracks by viewModel.scannedMusicTracks.collectAsStateWithLifecycle()
  val isScanningMusic by viewModel.isScanningMusic.collectAsStateWithLifecycle()
  val activeCpLink by viewModel.activeCpLink.collectAsStateWithLifecycle()
  val acceptedCpLinks by viewModel.acceptedCpLinks.collectAsStateWithLifecycle()
  val incomingCpRequests by viewModel.incomingCpRequests.collectAsStateWithLifecycle()
  val outgoingCpRequests by viewModel.outgoingCpRequests.collectAsStateWithLifecycle()
  val isSubmittingCpAction by viewModel.isSubmittingCpAction.collectAsStateWithLifecycle()
  val svipRecharges by viewModel.svipRecharges.collectAsStateWithLifecycle()
  val isRecordingSvipRecharge by viewModel.isRecordingSvipRecharge.collectAsStateWithLifecycle()
  val isClaimingSvipReward by viewModel.isClaimingSvipReward.collectAsStateWithLifecycle()
  val isRechargingCoins by viewModel.isRechargingCoins.collectAsStateWithLifecycle()
  val isExchangingDiamonds by viewModel.isExchangingDiamonds.collectAsStateWithLifecycle()
  val lastDiamondExchange by viewModel.lastDiamondExchange.collectAsStateWithLifecycle()
  val adminRechargeReceipts by viewModel.adminRechargeReceipts.collectAsStateWithLifecycle()
  val isUploadingRechargeScreenshot by viewModel.isUploadingRechargeScreenshot.collectAsStateWithLifecycle()
  val lastUploadedReceipt by viewModel.lastUploadedReceipt.collectAsStateWithLifecycle()
  val myReceivedGifts by viewModel.myReceivedGifts.collectAsStateWithLifecycle()
  val userReceivedGiftsMap by viewModel.userReceivedGiftsMap.collectAsStateWithLifecycle()
  val protectedAdminUids by viewModel.protectedAdminUids.collectAsStateWithLifecycle()
  val isRechargeAgent by viewModel.isRechargeAgent.collectAsStateWithLifecycle()
  val rechargeAgents by viewModel.rechargeAgents.collectAsStateWithLifecycle()
  val isUpdatingRechargeAgent by viewModel.isUpdatingRechargeAgent.collectAsStateWithLifecycle()
  val micAudioTuning by viewModel.micAudioTuning.collectAsStateWithLifecycle()
  val followedUserIds by viewModel.followedUserIds.collectAsStateWithLifecycle()
  val recentRoomIds by viewModel.recentRoomIds.collectAsStateWithLifecycle()
  var showShareSheetUploadDialog by remember { mutableStateOf(false) }

  var currentTab by remember { mutableStateOf(MainTab.ROOMS) }
  var showCreateRoomDialog by remember { mutableStateOf(false) }
  var pendingPinRoom by remember { mutableStateOf<com.example.data.model.VoiceRoom?>(null) }
  var dismissedCpRequestIds by remember { mutableStateOf(emptySet<String>()) }
  val snackbarHostState = remember { SnackbarHostState() }
  val miniBarAudioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { granted ->
      if (granted) viewModel.onAudioPermissionGranted()
      else scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.mic_permission_needed)) }
    },
  )

  LaunchedEffect(viewModel) {
    viewModel.events.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          viewModel.refreshAudioRouting()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val auditProfile = (ownAuditProfileState as? UiState.Success)?.data
  val signOutAction = {
    viewModel.leaveActiveRoom {
      signOut(credentialManagerDelegate.value, scope)
    }
  }

  if (isSyncingCanonicalAccount) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Brush.verticalGradient(listOf(SwarDeepNight, SwarStageIndigo))),
      contentAlignment = Alignment.Center,
    ) {
      androidx.compose.material3.CircularProgressIndicator(color = SwarCyan)
    }
    return
  }

  when (ownAuditProfileState) {
    is UiState.Loading -> {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Brush.verticalGradient(listOf(SwarDeepNight, SwarStageIndigo))),
        contentAlignment = Alignment.Center,
      ) {
        androidx.compose.material3.CircularProgressIndicator(color = SwarCyan)
      }
      return
    }
    is UiState.Success -> {
      if (auditProfile?.isBlockedByAdmin == true) {
        AccountBlockedScreen(
          userId = user.uid,
          userEmail = user.email.orEmpty(),
          onSignOut = signOutAction,
        )
        return
      }
      val hasCapturedLocation = auditProfile != null &&
        auditProfile.locationStatus == "captured" &&
        auditProfile.locationLabel.isNotBlank() &&
        !(kotlin.math.abs(auditProfile.locationLat) < 0.0001 && kotlin.math.abs(auditProfile.locationLng) < 0.0001)
      val needsOnboarding = auditProfile == null ||
        !auditProfile.onboardingCompleted ||
        !hasCapturedLocation ||
        auditProfile.ageYears < 18L ||
        !auditProfile.termsAccepted
      if (needsOnboarding) {
        Box(modifier = Modifier.fillMaxSize()) {
          val loadedUserProfile = (profileState as? UiState.Success)?.data
          FirstTimeOnboardingScreen(
            userId = user.uid,
            userEmail = user.email.orEmpty(),
            displayName = SwarUserIdentity.sanitizePublicDisplayName(
              loadedUserProfile?.displayName?.ifBlank { user.displayName.orEmpty() }
                ?: user.displayName.orEmpty(),
              fallback = "",
            ),
            avatarUrl = loadedUserProfile?.avatarUrl?.ifBlank { user.photoUrl?.toString().orEmpty() }
              ?: user.photoUrl?.toString().orEmpty(),
            isSubmitting = isSubmittingOnboarding,
            onSubmitOnboarding = { dobIso, locResult, termsAccepted ->
              viewModel.completeFirstTimeOnboarding(dobIso, locResult, termsAccepted)
            },
            onSignOut = signOutAction,
            initialDobIso = auditProfile?.dobIso.orEmpty(),
          )
          SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .safeDrawingPadding()
              .padding(16.dp),
          )
        }
        return
      }
    }
    is UiState.Error -> {
      val errMsg = (ownAuditProfileState as UiState.Error).message
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Brush.verticalGradient(listOf(SwarDeepNight, SwarStageIndigo)))
          .safeDrawingPadding()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = Color.White,
          modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = SwarCoral, modifier = Modifier.size(40.dp))
            Text(
              text = "खाता सत्यापन लोड नहीं हो सका",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF171A23),
            )
            Text(
              text = errMsg,
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF5D657A),
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = signOutAction,
              colors = ButtonDefaults.buttonColors(containerColor = SwarCoral, contentColor = Color.White),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("साइन आउट करें", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
      return
    }
  }

  val readyUserProfile = (profileState as? UiState.Success)?.data
  LaunchedEffect(
    pendingSharedReceipt,
    auditProfile?.userId,
    auditProfile?.onboardingCompleted,
    auditProfile?.isBlockedByAdmin,
    readyUserProfile?.userId,
    isUploadingRechargeScreenshot,
  ) {
    val pair = pendingSharedReceipt ?: return@LaunchedEffect
    val readyAudit = auditProfile ?: return@LaunchedEffect
    if (readyAudit.isBlockedByAdmin || !readyAudit.onboardingCompleted || readyUserProfile == null || isUploadingRechargeScreenshot) {
      return@LaunchedEffect
    }
    onConsumePendingSharedReceipt()
    showShareSheetUploadDialog = true
    viewModel.uploadRechargeScreenshot(
      imageUri = pair.first,
      note = "Android शेयर से भेजा गया पेमेंट स्क्रीनशॉट",
      deleteTempFileAfter = pair.second,
    )
  }

  val currentRoom = activeRoom
  val inVoiceRoom = currentRoom != null && !isRoomMinimized
  var appliedDarkSystemBars by remember { mutableStateOf(false) }
  LaunchedEffect(inVoiceRoom, context) {
    if (inVoiceRoom == appliedDarkSystemBars) return@LaunchedEffect
    val activity = context as? ComponentActivity ?: return@LaunchedEffect
    val window = activity.window ?: return@LaunchedEffect
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    val useLightBars = !inVoiceRoom
    controller.isAppearanceLightStatusBars = useLightBars
    controller.isAppearanceLightNavigationBars = useLightBars
    appliedDarkSystemBars = inVoiceRoom
  }
  DisposableEffect(context) {
    onDispose {
      if (appliedDarkSystemBars) {
        val activity = context as? ComponentActivity ?: return@onDispose
        val window = activity.window ?: return@onDispose
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
      }
    }
  }

  if (inVoiceRoom && currentRoom != null) {
    Box(modifier = Modifier.fillMaxSize()) {
      val userProfile = (profileState as? UiState.Success)?.data
      val coins = userProfile?.coins ?: 1500L
      val effectiveHp = SwarUserIdentity.effectiveHpForProfile(userProfile)
      key(currentRoom.id) {
      VoiceRoomScreen(
        room = currentRoom,
        seats = activeRoomSeats,
        messages = activeRoomMessages,
        currentUserId = user.uid,
        isAdminUser = viewModel.isAdminUser,
        isUploadingMedia = isUploadingMedia,
        userCoins = coins,
        emojiCatalog = emojiCatalog,
        giftCatalog = giftCatalog,
        latestMarqueeGift = latestMarqueeGift,
        activeFullScreenGift = activeFullScreenGift,
        isMicMuted = isMicMuted,
        isSpeakerOn = isSpeakerOn,
        isBluetoothAudioRoute = activeAudioRoute == VoiceAudioEngine.AudioOutputRoute.BLUETOOTH,
        isWiredHeadsetAudioRoute = activeAudioRoute == VoiceAudioEngine.AudioOutputRoute.WIRED_HEADSET,
        isMonitorLoopbackOn = isMonitorLoopbackOn,
        micAudioLevel = micAudioLevel,
        onLeaveRoom = { viewModel.leaveActiveRoom() },
        onSeatTapped = { seat, hasPerm, requestPerm ->
          viewModel.onSeatTapped(seat, hasPerm, requestPerm)
        },
        onLeaveSeat = { viewModel.leaveMySeat() },
        onToggleSeatLock = { viewModel.toggleSeatLock(it) },
        onToggleMic = { hasPerm, requestPerm -> viewModel.toggleMic(hasPerm, requestPerm) },
        onAudioPermissionGranted = { viewModel.onAudioPermissionGranted() },
        onToggleSpeaker = { viewModel.toggleSpeaker() },
        onRefreshAudioRouting = { viewModel.refreshAudioRouting() },
        onToggleMonitorLoopback = { viewModel.toggleMonitorLoopback() },
        onSendMessage = { text, type -> viewModel.sendRoomText(text, type) },
        onSendEmoji = { item -> viewModel.sendEmojiReaction(item) },
        onAddCustomEmoji = { label, category, symbol, imageUri, emojiLinkUrl, onDone ->
          viewModel.addCustomEmoji(label, category, symbol, imageUri, emojiLinkUrl, onDone)
        },
        onUpdateCustomEmoji = { existing, label, category, symbol, newImageUri, newEmojiLinkUrl, removeExisting, onDone ->
          viewModel.updateCustomEmoji(
            existing = existing,
            label = label,
            category = category,
            symbol = symbol,
            newImageUri = newImageUri,
            newEmojiLinkUrl = newEmojiLinkUrl,
            removeExistingImage = removeExisting,
            onSuccess = onDone,
          )
        },
        onDeleteCustomEmoji = { item, onDone ->
          viewModel.deleteCustomEmoji(item, onDone)
        },
        onSendGift = { gift, recipientUid, recipientName, quantity ->
          viewModel.sendGift(gift, recipientUid, recipientName, quantity)
        },
        onAddCustomGift = { name, category, emoji, coinCost, thumbUri, dpLinkUrl, videoLinkUrl, onDone ->
          viewModel.addCustomGift(name, category, emoji, coinCost, thumbUri, dpLinkUrl, videoLinkUrl, onDone)
        },
        onUpdateCustomGift = { existing, name, category, emoji, coinCost, newThumbUri, newDpLinkUrl, newVideoLinkUrl, removeThumb, removeVideo, onDone ->
          viewModel.updateCustomGift(
            existing = existing,
            name = name,
            category = category,
            emoji = emoji,
            coinCost = coinCost,
            newThumbnailUri = newThumbUri,
            newDpLinkUrl = newDpLinkUrl,
            newVideoLinkUrl = newVideoLinkUrl,
            removeExistingThumbnail = removeThumb,
            removeExistingVideo = removeVideo,
            onSuccess = onDone,
          )
        },
        onDeleteCustomGift = { gift, onDone ->
          viewModel.deleteCustomGift(gift, onDone)
        },
        onDismissFullScreenGift = { viewModel.dismissFullScreenGift() },
        onClearMarqueeGift = { viewModel.clearMarqueeGift(it) },
        onClaimBonusCoins = { viewModel.claimDailyBonusCoins() },
        onUpdateRoomSettings = { title, theme, notice ->
          viewModel.updateRoomSettings(title, theme, notice)
        },
        onStartDirectChat = { otherUid, otherName, otherAvatar ->
          viewModel.startDirectChatWith(otherUid, otherName, otherAvatar) {
            viewModel.leaveActiveRoom()
            currentTab = MainTab.MESSAGES
          }
        },
        onShowToast = { msg ->
          scope.launch { snackbarHostState.showSnackbar(msg) }
        },
        currentUserName = SwarUserIdentity.sanitizePublicDisplayName(
          userProfile?.displayName?.ifBlank { user.displayName.orEmpty() } ?: user.displayName.orEmpty(),
          fallback = "Swar User",
        ),
        currentUserAvatar = userProfile?.avatarUrl?.ifBlank { user.photoUrl?.toString().orEmpty() } ?: user.photoUrl?.toString().orEmpty(),
        currentUserEmail = user.email.orEmpty(),
        onToggleSeatMute = { seat, hasPerm, requestPerm ->
          viewModel.toggleSeatMute(seat, hasPerm, requestPerm)
        },
        onMinimizeRoom = { viewModel.minimizeActiveRoom() },
        userProfiles = memberProfiles,
        blockedUserIds = blockedUserIds,
        onRequestUserProfile = { uid -> viewModel.loadUserProfile(uid) },
        onBlockUser = { uid, name ->
          viewModel.blockUser(uid, name, memberProfiles[uid]?.avatarUrl.orEmpty())
        },
        onUnblockUser = { uid, name -> viewModel.unblockUser(uid, name) },
        onKickSeatOccupant = { seat -> viewModel.kickSeatOccupant(seat) },
        onSitOnAvailableSeat = { hasPerm, requestPerm ->
          viewModel.sitOnFirstAvailableSeat(hasPerm, requestPerm)
        },
        isAgoraConnected = isAgoraConnected,
        agoraStatusText = agoraStatusText,
        giftUploadError = giftUploadError,
        onClearGiftUploadError = { viewModel.clearGiftUploadError() },
        emojiUploadError = emojiUploadError,
        onClearEmojiUploadError = { viewModel.clearEmojiUploadError() },
        levelConfigs = levelConfigs,
        claimedLevelTiers = claimedLevelTiers,
        onSaveLevelTierConfig = { lvl, vidLink, vidUri, frLink, frUri, coinsReward, bdgLink, bdgUri, typLink, typUri, onDone ->
          viewModel.saveLevelTierConfig(lvl, vidLink, vidUri, frLink, frUri, coinsReward, bdgLink, bdgUri, typLink, typUri, onDone)
        },
        onClaimLevelTierReward = { lvl -> viewModel.claimLevelTierReward(lvl) },
        livePresenceMembers = activeRoomPresence,
        kickLogs = activeRoomKickLogs,
        roomMusicState = roomMusicState,
        scannedMusicTracks = scannedMusicTracks,
        isScanningMusic = isScanningMusic,
        onUpdateRoomIdentity = { title, notice, coverUri, coverLink ->
          viewModel.updateRoomIdentity(title, notice, coverUri, coverLink)
        },
        onUpdateRoomTheme = { theme, customUri, customLink ->
          viewModel.updateRoomTheme(theme, customUri, customLink)
        },
        onAddRoomManagerById = { id -> viewModel.addRoomManagerByNumericId(id) },
        onRemoveRoomManager = { uid -> viewModel.removeRoomManager(uid) },
        onUpdateRoomPinLock = { enabled, pin -> viewModel.updateRoomPinLock(enabled, pin) },
        onResizeRoomSeats = { count -> viewModel.resizeRoomSeats(count) },
        onPickRoomMusic = { uri -> viewModel.pickAndPlayRoomMusic(uri) },
        onToggleRoomMusicPlayPause = { viewModel.toggleRoomMusicPlayPause() },
        onStopRoomMusic = { viewModel.stopRoomMusic() },
        onRoomMusicVolumeChange = { pct -> viewModel.setRoomMusicVolume(pct) },
        onScanMemoryCardMusic = { viewModel.scanAllMemoryCardMusic() },
        onSelectMusicFolderTree = { uri -> viewModel.addAndScanMusicFolderTree(uri) },
        onPlayScannedMusicTrack = { track -> viewModel.playScannedMusicTrack(track) },
        onPlayNextMusic = { viewModel.playNextScannedTrack() },
        onPlayPreviousMusic = { viewModel.playPreviousScannedTrack() },
        onKickRoomMember = { uid, name, avatar -> viewModel.kickRoomMember(uid, name, avatar) },
        acceptedCpLinks = acceptedCpLinks,
        onSendCpRequestById = { recipientNumericId, bondTitle ->
          viewModel.sendCpRequestByNumericId(recipientNumericId, bondTitle)
        },
        userHp = effectiveHp,
        roomRocketState = activeRoomRocket,
        activeRocketLaunch = activeRocketLaunchEvent,
        onDismissRocketLaunch = { viewModel.dismissRocketLaunchOverlay() },
        ownEquippedFrameLevel = userProfile?.equippedFrameLevel ?: -1L,
        ownEquippedTypingLevel = userProfile?.equippedTypingLevel ?: -1L,
        ownEquippedEntryVideoLevel = userProfile?.equippedEntryVideoLevel ?: -1L,
        onEquipCosmetic = { frameLvl, typingLvl, entryLvl ->
          viewModel.equipCosmetic(frameLvl, typingLvl, entryLvl)
        },
        isEntryVideoMuted = isEntryVideoMuted,
        onToggleEntryVideoMuted = { viewModel.toggleEntryVideoMuted() },
        cpLevelConfigs = cpLevelConfigs,
        ownEquippedCpFrameLevel = userProfile?.equippedCpFrameLevel ?: -1L,
        ownEquippedCpTypingLevel = userProfile?.equippedCpTypingLevel ?: -1L,
        ownEquippedCpEntryVideoLevel = userProfile?.equippedCpEntryVideoLevel ?: -1L,
        ownEquippedCpCollisionLevel = userProfile?.equippedCpCollisionLevel ?: -1L,
        onSaveCpTierConfig = { cpLvl, vidLink, vidUri, frLink, frUri, typLink, typUri, bdgLink, bdgUri, colLink, colUri, colStyle, coinsReward, onDone ->
          viewModel.saveCpLevelTierConfig(
            cpLevel = cpLvl,
            entryVideoLink = vidLink,
            entryVideoUri = vidUri,
            frameLink = frLink,
            frameImageUri = frUri,
            typingBannerLink = typLink,
            typingBannerImageUri = typUri,
            badgeLink = bdgLink,
            badgeImageUri = bdgUri,
            seatCollisionLink = colLink,
            seatCollisionImageUri = colUri,
            collisionStyle = colStyle,
            rewardCoins = coinsReward,
            onDone = onDone,
          )
        },
        onEquipCpCosmetic = { frLvl, typLvl, entLvl, colLvl ->
          viewModel.equipCpCosmetic(frLvl, typLvl, entLvl, colLvl)
        },
        rocketTierConfigs = rocketTierConfigs,
        ownAwardedRocketFrames = userProfile?.awardedRocketFrames.orEmpty(),
        ownEquippedRocketFrameLevel = userProfile?.equippedRocketFrameLevel ?: 0L,
        onSaveRocketTierConfig = { lvl, frameLink, frameUri, onDone ->
          viewModel.saveRocketTierConfig(lvl, frameLink, frameUri, onDone)
        },
        onRemoveKickLog = { log -> viewModel.removeKickLog(log) },
        blockedUsersList = blockedUsers,
        ownSvipLevel = SvipSystem.statusForProfile(userProfile).activeLevel,
        onUserRoomActivity = { viewModel.recordRoomUserActivity() },
        isRechargingCoins = isRechargingCoins,
        onRechargePack = { pack -> viewModel.rechargeWalletPack(pack) },
        svipConfigs = svipConfigs,
        rocketClockNowMs = syncedClockNowMs,
        isUploadingRechargeScreenshot = isUploadingRechargeScreenshot,
        lastUploadedReceiptUrl = lastUploadedReceipt?.screenshotUrl.orEmpty(),
        onUploadPaymentScreenshot = { uri, pack ->
          viewModel.uploadRechargeScreenshot(imageUri = uri, pack = pack)
        },
        myReceivedGifts = myReceivedGifts,
        userReceivedGiftsMap = userReceivedGiftsMap,
        protectedAdminUids = protectedAdminUids,
        micAudioTuning = micAudioTuning,
        onUpdateMicAudioTuning = { tuning -> viewModel.updateMicAudioTuning(tuning) },
        onResetMicAudioTuning = { viewModel.resetMicAudioTuning() },
        followedUserIds = followedUserIds,
        onToggleFollowUser = { uid, name, avatar ->
          viewModel.toggleFollowUser(uid, name, avatar)
        },
        onApplyGameCoinDelta = { delta ->
          viewModel.applyLuckyGameCoinDelta(delta)
        },
      )
      }
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
          .align(androidx.compose.ui.Alignment.TopCenter)
          .padding(top = 64.dp),
      )
    }
  } else {

  val navItemColors = NavigationBarItemDefaults.colors(
    selectedIconColor = Color(0xFF008CE6),
    selectedTextColor = Color(0xFF008CE6),
    indicatorColor = Color(0xFFE1F3FF),
    unselectedIconColor = Color(0xFF647087),
    unselectedTextColor = Color(0xFF647087),
  )

  val myOwnedRoom = (roomsState as? UiState.Success)?.data?.firstOrNull { it.ownerId == user.uid }
  val openOrCreateRoom: () -> Unit = {
    if (myOwnedRoom != null) {
      viewModel.enterRoom(myOwnedRoom.id)
    } else {
      showCreateRoomDialog = true
    }
  }

  Scaffold(
    containerColor = Color.White,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = Color(0xFFE7EFF7), thickness = 1.dp)
        NavigationBar(
          containerColor = Color.White,
          tonalElevation = 0.dp,
        ) {
          NavigationBarItem(
            selected = currentTab == MainTab.ROOMS,
            onClick = { currentTab = MainTab.ROOMS },
            colors = navItemColors,
            icon = {
              Icon(
                imageVector = if (currentTab == MainTab.ROOMS) Icons.Filled.Home else Icons.Outlined.Home,
                contentDescription = null,
              )
            },
            label = { Text(stringResource(id = R.string.nav_rooms)) },
            modifier = Modifier.testTag("nav_tab_rooms"),
          )
          NavigationBarItem(
            selected = false,
            onClick = openOrCreateRoom,
            colors = navItemColors,
            icon = {
              Box(
                modifier = Modifier
                  .size(width = 40.dp, height = 30.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(
                    Brush.linearGradient(listOf(Color(0xFF00AEFF), SwarViolet)),
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.AddHome,
                  contentDescription = stringResource(id = R.string.create_room_title),
                  tint = Color.White,
                  modifier = Modifier.size(19.dp),
                )
              }
            },
            label = {
              Text(
                text = stringResource(id = R.string.nav_create_room),
                maxLines = 1,
                color = Color(0xFF1D4ED8),
                fontWeight = FontWeight.SemiBold,
              )
            },
            modifier = Modifier.testTag("create_room_button"),
          )
          NavigationBarItem(
            selected = currentTab == MainTab.MESSAGES,
            onClick = { currentTab = MainTab.MESSAGES },
            colors = navItemColors,
            icon = {
              Icon(
                imageVector = if (currentTab == MainTab.MESSAGES) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat,
                contentDescription = null,
              )
            },
            label = { Text(stringResource(id = R.string.nav_messages)) },
            modifier = Modifier.testTag("nav_tab_messages"),
          )
          NavigationBarItem(
            selected = currentTab == MainTab.PROFILE,
            onClick = { currentTab = MainTab.PROFILE },
            colors = navItemColors,
            icon = {
              Icon(
                imageVector = if (currentTab == MainTab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                contentDescription = null,
              )
            },
            label = { Text(stringResource(id = R.string.nav_profile)) },
            modifier = Modifier.testTag("nav_tab_profile"),
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      when (currentTab) {
        MainTab.ROOMS -> LobbyScreen(
          roomsState = roomsState,
          currentUserId = user.uid,
          onRoomClick = { room ->
            if (room.isPinLocked && room.roomPin.isNotBlank() && room.ownerId != user.uid) {
              pendingPinRoom = room
            } else {
              viewModel.enterRoom(room.id)
            }
          },
          onCreateRoomClick = openOrCreateRoom,
          protectedAdminUids = protectedAdminUids,
          isAdminUser = viewModel.isAdminUser,
          activeRoomId = currentRoom?.id,
          followedUserIds = followedUserIds,
          recentRoomIds = recentRoomIds,
          onOfficialSupportClick = { officialRoom ->
            when {
              officialRoom != null && officialRoom.ownerId != user.uid -> {
                val ownerName = officialRoom.ownerName.ifBlank { "SwarRoom सपोर्ट" }
                viewModel.startDirectChatWith(
                  officialRoom.ownerId,
                  ownerName,
                  officialRoom.ownerAvatarUrl,
                ) {
                  currentTab = MainTab.MESSAGES
                }
              }
              officialRoom != null -> viewModel.enterRoom(officialRoom.id)
              viewModel.isAdminUser -> openOrCreateRoom()
              else -> scope.launch {
                snackbarHostState.showSnackbar("रिचार्ज या सहायता के लिए जल्द ही आधिकारिक रूम उपलब्ध होगा।")
              }
            }
          },
        )
        MainTab.MESSAGES -> MessagesScreen(
          conversationsState = conversationsState,
          activeConversationId = activeConversationId,
          directMessages = activeDirectMessages,
          currentUserId = user.uid,
          onOpenConversation = { viewModel.openConversation(it) },
          onCloseConversation = { viewModel.closeConversation() },
          onSendDirectMessage = { convo, text -> viewModel.sendDirectMessage(convo, text) },
          isUploadingMedia = isUploadingMedia,
          onSendDirectImage = { convo, uri -> viewModel.sendDirectImageMessage(convo, uri) },
          blockedUserIds = blockedUserIds,
          blockedByUserIds = blockedByUserIds,
          blockedUsers = blockedUsers,
          onUnblockUser = { uid, name -> viewModel.unblockUser(uid, name) },
          ownProfile = (profileState as? UiState.Success)?.data,
          userProfiles = memberProfiles,
          acceptedCpLinks = acceptedCpLinks,
          levelConfigs = levelConfigs,
          cpLevelConfigs = cpLevelConfigs,
          onRequestUserProfile = { uid -> viewModel.loadUserProfile(uid) },
        )
        MainTab.PROFILE -> ProfileScreen(
          profileState = profileState,
          isUploadingMedia = isUploadingMedia,
          isSupabaseConfigured = viewModel.isSupabaseConfigured,
          onUploadAvatarDp = { uri -> viewModel.uploadAndSaveAvatarDp(uri) },
          onUpdateProfile = { name, handle, bio, gender, club ->
            viewModel.updateProfileDetails(name, handle, bio, gender, club)
          },
          onUpdateProfileWithAvatar = { name, handle, bio, gender, club, avatarUri ->
            viewModel.updateProfileDetails(name, handle, bio, gender, club, avatarUri)
          },
          onSignOut = {
            viewModel.leaveActiveRoom {
              signOut(credentialManagerDelegate.value, scope)
            }
          },
          onClaimBonusCoins = { viewModel.claimDailyBonusCoins() },
          giftCatalog = giftCatalog,
          levelConfigs = levelConfigs,
          claimedLevelTiers = claimedLevelTiers,
          isAdminUser = viewModel.isAdminUser,
          onSaveLevelTierConfig = { lvl, vidLink, vidUri, frLink, frUri, coinsReward, bdgLink, bdgUri, typLink, typUri, onDone ->
            viewModel.saveLevelTierConfig(lvl, vidLink, vidUri, frLink, frUri, coinsReward, bdgLink, bdgUri, typLink, typUri, onDone)
          },
          onClaimLevelTierReward = { lvl -> viewModel.claimLevelTierReward(lvl) },
          configuredGithubRepo = configuredGithubRepo,
          appUpdateInfo = appUpdateInfo,
          isCheckingUpdate = isCheckingUpdate,
          updateCheckError = updateCheckError,
          onCheckForAppUpdate = { viewModel.checkForAppUpdate(manual = true) },
          onSaveGithubRepoLink = { link -> viewModel.saveGithubRepoLink(link) },
          adminAuditProfiles = adminAuditProfiles,
          adminActivityLogs = adminActivityLogs,
          isPurgingExpiredLogs = isPurgingExpiredLogs,
          onPurgeExpiredAuditLogs = { viewModel.refreshAndPurgeExpiredAuditLogs() },
          onToggleUserBlockByAdmin = { uid, name, blocked ->
            viewModel.setUserBlockedByAdmin(uid, name, blocked)
          },
          isGrantingAdminCoins = isGrantingAdminCoins,
          lastAdminCoinGrant = lastAdminCoinGrant,
          onLookupAdminCoinTarget = { numericId ->
            viewModel.lookupAdminCoinTargetPreview(numericId)
          },
          onGrantAdminCoinsById = { numericId, amountText ->
            viewModel.grantCoinsByNumericId(numericId, amountText)
          },
          activeCpLink = activeCpLink,
          incomingCpRequests = incomingCpRequests,
          outgoingCpRequests = outgoingCpRequests,
          isSubmittingCpAction = isSubmittingCpAction,
          onGenerateSyncOwnCpId = { viewModel.refreshOwnNumericId() },
          onSendCpRequestById = { recipientNumericId, bondTitle ->
            viewModel.sendCpRequestByNumericId(recipientNumericId, bondTitle)
          },
          onAcceptCpRequest = { req -> viewModel.acceptCpRequest(req) },
          onDeclineOrBreakCp = { req -> viewModel.declineOrBreakCp(req) },
          isUpdatingAdminLevel = isUpdatingAdminLevel,
          lastAdminLevelUpdate = lastAdminLevelUpdate,
          onSetAdminUserLevelById = { numericId, targetLvl ->
            viewModel.setUserLevelByNumericId(numericId, targetLvl)
          },
          onEquipCosmetic = { frameLvl, typingLvl, entryLvl ->
            viewModel.equipCosmetic(frameLvl, typingLvl, entryLvl)
          },
          isEntryVideoMuted = isEntryVideoMuted,
          onToggleEntryVideoMuted = { viewModel.toggleEntryVideoMuted() },
          isServerSaverEnabled = isServerSaverEnabled,
          onToggleServerSaverEnabled = { enabled ->
            viewModel.toggleServerSaverEnabled(enabled)
          },
          localCacheStats = localCacheStats,
          isClearingCache = isClearingCache,
          onRefreshCacheStats = { viewModel.refreshLocalCacheStats() },
          onClearLocalCache = { viewModel.clearLocalMediaCache() },
          cpLevelConfigs = cpLevelConfigs,
          onSaveCpTierConfig = { cpLvl, vidLink, vidUri, frLink, frUri, typLink, typUri, bdgLink, bdgUri, colLink, colUri, colStyle, coinsReward, onDone ->
            viewModel.saveCpLevelTierConfig(
              cpLevel = cpLvl,
              entryVideoLink = vidLink,
              entryVideoUri = vidUri,
              frameLink = frLink,
              frameImageUri = frUri,
              typingBannerLink = typLink,
              typingBannerImageUri = typUri,
              badgeLink = bdgLink,
              badgeImageUri = bdgUri,
              seatCollisionLink = colLink,
              seatCollisionImageUri = colUri,
              collisionStyle = colStyle,
              rewardCoins = coinsReward,
              onDone = onDone,
            )
          },
          onEquipCpCosmetic = { frLvl, typLvl, entLvl, colLvl ->
            viewModel.equipCpCosmetic(frLvl, typLvl, entLvl, colLvl)
          },
          onEquipRocketFrame = { rocketLvl ->
            viewModel.equipRocketFrame(rocketLvl)
          },
          isResettingTestData = isResettingTestData,
          onResetAllTestData = {
            viewModel.resetAllTestUsersAndRoomsAsAdmin()
          },
          onDeleteSingleUser = { targetUid, targetName ->
            viewModel.deleteSingleTestUserAsAdmin(targetUid, targetName)
          },
          currentUserEmail = user.email.orEmpty(),
          blockedUsers = blockedUsers,
          onUnblockUser = { uid, name -> viewModel.unblockUser(uid, name) },
          svipRecharges = svipRecharges,
          isRecordingSvipRecharge = isRecordingSvipRecharge,
          isClaimingSvipReward = isClaimingSvipReward,
          onRecordSvipRechargeById = { targetNumericId, amountInrText, bonusCoinsText ->
            viewModel.recordSvipRechargeByNumericId(targetNumericId, amountInrText, bonusCoinsText)
          },
          onClaimSvipReward = { viewModel.claimSvipGoldReward() },
          isRechargingCoins = isRechargingCoins,
          onRechargePack = { pack -> viewModel.rechargeWalletPack(pack) },
          onAdminRechargeWalletPackById = { numericId, pack ->
            viewModel.adminRechargeWalletPackById(numericId, pack)
          },
          svipConfigs = svipConfigs,
          onSaveSvipTierConfig = { svipLvl, frameLink, frameUri, badgeLink, badgeUri, rewardCoins, onDone ->
            viewModel.saveSvipTierConfig(
              svipLevel = svipLvl,
              frameLink = frameLink,
              frameImageUri = frameUri,
              badgeLink = badgeLink,
              badgeImageUri = badgeUri,
              rewardCoins = rewardCoins,
              onDone = onDone,
            )
          },
          isExchangingDiamonds = isExchangingDiamonds,
          lastDiamondExchange = lastDiamondExchange,
          onExchangeDiamonds = { amount -> viewModel.exchangeDiamondsToCoins(amount) },
          onClearLastDiamondExchange = { viewModel.clearLastDiamondExchange() },
          isUploadingRechargeScreenshot = isUploadingRechargeScreenshot,
          lastUploadedReceiptUrl = lastUploadedReceipt?.screenshotUrl.orEmpty(),
          onUploadPaymentScreenshot = { uri, pack ->
            viewModel.uploadRechargeScreenshot(imageUri = uri, pack = pack)
          },
          adminRechargeReceipts = adminRechargeReceipts,
          onUpdateRechargeReceiptStatus = { receiptId, status ->
            viewModel.markRechargeReceiptStatusAsAdmin(receiptId, status)
          },
          onDeleteRechargeReceipt = { receipt ->
            viewModel.deleteRechargeReceiptAsAdmin(receipt)
          },
          receivedGifts = myReceivedGifts,
          isRechargeAgent = isRechargeAgent,
          rechargeAgents = rechargeAgents,
          isUpdatingRechargeAgent = isUpdatingRechargeAgent,
          onGrantRechargeAgentById = { id -> viewModel.grantRechargeAgentByNumericId(id) },
          onRevokeRechargeAgent = { uid -> viewModel.revokeRechargeAgent(uid) },
        )
      }

      if (currentRoom != null && isRoomMinimized) {
        MinimizedRoomFloatingBar(
          room = currentRoom,
          isMicMuted = isMicMuted,
          onExpand = { viewModel.expandActiveRoom() },
          onToggleMic = {
            val hasPerm = ContextCompat.checkSelfPermission(
              context,
              Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.toggleMic(hasPerm) {
              miniBarAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
          onExitRoom = { viewModel.leaveActiveRoom() },
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }
    }
  }

  val ownedRoom = (roomsState as? UiState.Success)?.data?.firstOrNull { it.ownerId == user.uid }
  if (showCreateRoomDialog && ownedRoom == null) {
    CreateRoomDialog(
      isUploading = isUploadingMedia,
      onDismiss = { showCreateRoomDialog = false },
      onCreate = { title, category, theme, clubTag, welcome, seatsCount, coverUri ->
        viewModel.createRoom(
          title = title,
          category = category,
          backgroundTheme = theme,
          clubTag = clubTag,
          welcomeNotice = welcome,
          seatCount = seatsCount,
          coverImageUri = coverUri,
          onRoomCreated = { showCreateRoomDialog = false },
        )
      },
    )
  }

  val lockedTarget = pendingPinRoom
  if (lockedTarget != null) {
    com.example.ui.components.RoomPinEntryDialog(
      roomTitle = lockedTarget.title,
      expectedPin = lockedTarget.roomPin,
      onSuccessPin = { enteredPin ->
        pendingPinRoom = null
        viewModel.enterRoom(lockedTarget.id, enteredPin = enteredPin)
      },
      onDismiss = { pendingPinRoom = null },
    )
  }

  val availableUpdate = appUpdateInfo
  if (showUpdatePrompt && availableUpdate != null && availableUpdate.hasUpdate) {
    AppUpdateAvailableDialog(
      updateInfo = availableUpdate,
      onDismiss = { viewModel.dismissUpdatePrompt() },
    )
  }
  }

  val pendingPopupCp = remember(incomingCpRequests, dismissedCpRequestIds) {
    incomingCpRequests.firstOrNull { it.id !in dismissedCpRequestIds }
  }
  if (pendingPopupCp != null) {
    IncomingCpNotificationDialog(
      request = pendingPopupCp,
      isSubmitting = isSubmittingCpAction,
      onAgree = {
        viewModel.acceptCpRequest(pendingPopupCp)
        dismissedCpRequestIds = dismissedCpRequestIds + pendingPopupCp.id
      },
      onDecline = {
        viewModel.declineOrBreakCp(pendingPopupCp)
        dismissedCpRequestIds = dismissedCpRequestIds + pendingPopupCp.id
      },
      onLater = {
        dismissedCpRequestIds = dismissedCpRequestIds + pendingPopupCp.id
      },
    )
  }

  if (showShareSheetUploadDialog && (isUploadingRechargeScreenshot || lastUploadedReceipt != null)) {
    val receipt = lastUploadedReceipt
    AlertDialog(
      onDismissRequest = {
        if (!isUploadingRechargeScreenshot) {
          showShareSheetUploadDialog = false
          viewModel.clearLastUploadedReceipt()
        }
      },
      containerColor = Color.White,
      modifier = Modifier.testTag("shared_receipt_status_dialog"),
      title = {
        Text(
          text = if (isUploadingRechargeScreenshot) "स्क्रीनशॉट अपलोड हो रहा है..." else "स्क्रीनशॉट एडमिन पैनल में अपलोड हो गया ✓",
          fontWeight = FontWeight.ExtraBold,
          color = Color(0xFF171A23),
        )
      },
      text = {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (isUploadingRechargeScreenshot) {
            CircularProgressIndicator(color = Color(0xFF0B72E7))
            Text(
              text = "आपका पेमेंट स्क्रीनशॉट और 10-अंकीय ID एडमिन पैनल में भेजा जा रहा है...",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF434A59),
              textAlign = TextAlign.Center,
            )
          } else if (receipt != null) {
            AsyncImage(
              model = receipt.screenshotUrl,
              contentDescription = "अपलोड किया गया स्क्रीनशॉट",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(width = 140.dp, height = 180.dp)
                .clip(RoundedCornerShape(12.dp)),
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color(0xFFEDF4FF),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "ID नंबर: ${receipt.numericId}",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFF0A4DA2),
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
            Text(
              text = "आपका स्क्रीनशॉट आपकी ID (${receipt.numericId}) सहित एडमिन पैनल में दिख गया है। एडमिन सत्यापन के बाद कॉइंस जोड़ देंगे।",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF145E2C),
              textAlign = TextAlign.Center,
            )
          }
        }
      },
      confirmButton = {
        if (!isUploadingRechargeScreenshot) {
          Button(
            onClick = {
              showShareSheetUploadDialog = false
              viewModel.clearLastUploadedReceipt()
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF0B72E7),
              contentColor = Color.White,
            ),
            modifier = Modifier.testTag("shared_receipt_status_ok_button"),
          ) {
            Text("ठीक है", fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {},
    )
  }
}
