package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.ActionType
import com.example.data.AppAuditItem
import com.example.data.ChatHistoryRepository
import com.example.data.ChatMessage
import com.example.data.DeepSecurityScanReport
import com.example.data.ElevatedAccessManager
import com.example.data.FirestoreRepository
import com.example.data.GeminiService
import com.example.data.GeminiStreamChunk
import com.example.data.MessageSender
import com.example.data.QuickAction
import com.example.data.SecurityPreferences
import com.example.data.SystemAuditManager
import com.example.data.attemptAutoSignIn
import com.example.data.configureAppCheck
import com.example.data.signOut
import com.example.data.switchGoogleAccount
import com.example.services.HyperFloatingService
import com.example.services.HyperProtectionService
import com.example.services.HyperVpnService
import com.example.ui.components.HyperLogoHeader
import com.example.ui.components.MetallicBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DeepSecurityScanDialog
import com.example.ui.screens.HardwarePrivacyScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.LocalhostCleanerScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NetworkPrivacyScreen
import com.example.ui.screens.PermissionsDialog
import com.example.ui.screens.SecretMenuScreen
import com.example.ui.screens.SecurityAuditScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemApkScreen
import com.example.ui.theme.GoldBorder
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.HyperAOTheme
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianDark
import com.example.ui.theme.SilverBright
import com.example.ui.theme.SilverPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private const val TAG = "MainActivity"

enum class HyperScreen(val title: String) {
    CHAT("Chatbot Géminis IA"),
    SECURITY_AUDIT("Auditor de Seguridad"),
    NETWORK_PRIVACY("Redes y VPN AdGuard"),
    HARDWARE_PRIVACY("Hardware, Billetera y Sensores"),
    LOCALHOST_CLEANER("Localhost y Limpieza"),
    SYSTEM_APK("Gestor APK y Sistema"),
    SECRET_MENU("Menú Secreto"),
    HELP("Ayuda e Instrucciones"),
    SETTINGS("Ajustes")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        // Start continuous background protection service
        try {
            val serviceIntent = Intent(this, HyperProtectionService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } catch (_: Exception) {}

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val preferences = remember { SecurityPreferences(context) }
            val credentialManager = remember { CredentialManager.create(context) }
            var isDarkMode by remember { mutableStateOf(preferences.isDarkMode) }
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            LaunchedEffect(Unit) {
                if (currentUser == null) {
                    attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onUnauthenticated = { /* Interactive AuthScreen handles sign-in */ },
                        scope = scope
                    )
                }
            }

            HyperAOTheme(darkTheme = isDarkMode) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        HyperAppContent(
                            uid = uid,
                            userEmail = user.email,
                            userDisplayName = user.displayName,
                            preferences = preferences,
                            credentialManager = credentialManager,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = { enabled ->
                                isDarkMode = enabled
                                preferences.isDarkMode = enabled
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HyperAppContent(
    uid: String,
    userEmail: String?,
    userDisplayName: String?,
    preferences: SecurityPreferences,
    credentialManager: CredentialManager,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val auditManager = remember { SystemAuditManager(context) }
    val elevatedManager = remember { ElevatedAccessManager(context) }
    val chatRepo = remember(uid) { ChatHistoryRepository(context) }
    val firestoreRepo = remember(uid) { FirestoreRepository(context) }
    val geminiService = remember { GeminiService() }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val screenStack = remember { mutableStateListOf(HyperScreen.CHAT) }
    val currentScreen = screenStack.lastOrNull() ?: HyperScreen.CHAT

    fun navigateTo(screen: HyperScreen) {
        if (currentScreen != screen) {
            screenStack.add(screen)
        }
    }

    fun navigateBack(): Boolean {
        return if (screenStack.size > 1) {
            screenStack.removeAt(screenStack.lastIndex)
            true
        } else {
            false
        }
    }

    BackHandler(enabled = screenStack.size > 1) {
        navigateBack()
    }

    var isAppLocked by remember { mutableStateOf(preferences.isBiometricLockEnabled) }
    var isVaultUnlocked by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(!preferences.isPermissionsGrantedViewed) }

    var appsList by remember { mutableStateOf<List<AppAuditItem>>(emptyList()) }
    var systemStats by remember { mutableStateOf(auditManager.getSystemStats()) }
    var isScanningApps by remember { mutableStateOf(false) }
    var isVpnActive by remember { mutableStateOf(HyperVpnService.isVpnActive) }
    var isFloatingActive by remember { mutableStateOf(preferences.isFloatingButtonEnabled) }

    // Deep Forced Security Scan state
    var showDeepScanDialog by remember { mutableStateOf(false) }
    var isDeepScanning by remember { mutableStateOf(false) }
    var deepScanReport by remember { mutableStateOf<DeepSecurityScanReport?>(null) }

    fun runDeepForcedSecurityScan() {
        showDeepScanDialog = true
        scope.launch {
            isDeepScanning = true
            val report = auditManager.runDeepSecurityAnalysis(
                isVpnActive = isVpnActive,
                isRootDetected = elevatedManager.isRootAvailable()
            )
            deepScanReport = report
            systemStats = report.updatedStats
            isDeepScanning = false
        }
    }

    LaunchedEffect(uid) {
        firestoreRepo.syncUserProfile(userEmail, userDisplayName, preferences)
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.canDrawOverlays(context)) {
                context.startService(Intent(context, HyperFloatingService::class.java))
                isFloatingActive = true
                preferences.isFloatingButtonEnabled = true
                scope.launch { firestoreRepo.updatePreferences(floatingButtonEnabled = true) }
            } else {
                Toast.makeText(context, "Permiso de superposición denegado", Toast.LENGTH_SHORT).show()
                isFloatingActive = false
                preferences.isFloatingButtonEnabled = false
                scope.launch { firestoreRepo.updatePreferences(floatingButtonEnabled = false) }
            }
        }
    }

    fun toggleFloatingService(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!Settings.canDrawOverlays(context)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    overlayPermissionLauncher.launch(intent)
                } else {
                    context.startService(Intent(context, HyperFloatingService::class.java))
                    isFloatingActive = true
                    preferences.isFloatingButtonEnabled = true
                    scope.launch { firestoreRepo.updatePreferences(floatingButtonEnabled = true) }
                }
            } else {
                context.startService(Intent(context, HyperFloatingService::class.java))
                isFloatingActive = true
                preferences.isFloatingButtonEnabled = true
                scope.launch { firestoreRepo.updatePreferences(floatingButtonEnabled = true) }
            }
        } else {
            context.stopService(Intent(context, HyperFloatingService::class.java))
            isFloatingActive = false
            preferences.isFloatingButtonEnabled = false
            scope.launch { firestoreRepo.updatePreferences(floatingButtonEnabled = false) }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intent = Intent(context, HyperVpnService::class.java).apply {
                action = HyperVpnService.ACTION_START_VPN
            }
            context.startService(intent)
            isVpnActive = true
            Toast.makeText(context, "VPN AdGuard activado con éxito", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleLocalVpn() {
        if (isVpnActive) {
            val intent = Intent(context, HyperVpnService::class.java).apply {
                action = HyperVpnService.ACTION_STOP_VPN
            }
            context.startService(intent)
            isVpnActive = false
            Toast.makeText(context, "VPN AdGuard detenido", Toast.LENGTH_SHORT).show()
        } else {
            val vpnIntent = VpnService.prepare(context)
            if (vpnIntent != null) {
                vpnPermissionLauncher.launch(vpnIntent)
            } else {
                val intent = Intent(context, HyperVpnService::class.java).apply {
                    action = HyperVpnService.ACTION_START_VPN
                }
                context.startService(intent)
                isVpnActive = true
                Toast.makeText(context, "VPN AdGuard iniciado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun refreshAppsScan() {
        scope.launch {
            isScanningApps = true
            appsList = auditManager.getInstalledApps(includeSystem = false)
            systemStats = auditManager.getSystemStats()
            isScanningApps = false
        }
    }

    LaunchedEffect(Unit) {
        refreshAppsScan()
    }

    fun dispatchAction(action: ActionType) {
        when (action) {
            ActionType.OPEN_SECURITY_AUDIT -> navigateTo(HyperScreen.SECURITY_AUDIT)
            ActionType.OPEN_ADGUARD_DNS -> navigateTo(HyperScreen.NETWORK_PRIVACY)
            ActionType.OPEN_APK_MANAGER -> navigateTo(HyperScreen.SYSTEM_APK)
            ActionType.OPEN_PRIVACY_SENSORS -> auditManager.openPrivacySensorSettings()
            ActionType.OPEN_NFC_WALLET -> auditManager.openNfcSettings()
            ActionType.OPEN_BLUETOOTH -> auditManager.openBluetoothSettings()
            ActionType.OPEN_APN_SETTINGS -> auditManager.openApnSettings()
            ActionType.OPEN_ACCOUNTS -> auditManager.openAccountSettings()
            ActionType.SCAN_LOCALHOST_PORTS -> navigateTo(HyperScreen.LOCALHOST_CLEANER)
            ActionType.SCAN_DUPLICATES -> navigateTo(HyperScreen.LOCALHOST_CLEANER)
            ActionType.OPEN_DEV_OPTIONS -> auditManager.openDeveloperOptions()
            ActionType.OPEN_SHIZUKU -> auditManager.launchShizuku()
            ActionType.OPEN_SECRET_VAULT -> navigateTo(HyperScreen.SECRET_MENU)
            ActionType.OPTIMIZE_MEMORY -> {
                val freed = auditManager.clearCacheFiles()
                systemStats = auditManager.getSystemStats()
                Toast.makeText(context, "Memoria optimizada (${freed / 1024} KB liberados)", Toast.LENGTH_SHORT).show()
            }
            ActionType.CHECK_CALL_DIVERT -> auditManager.dialCode("*#21#")
            ActionType.TOGGLE_DARK_MODE -> {
                onToggleDarkMode(true)
                scope.launch { firestoreRepo.updatePreferences(darkMode = true) }
            }
            ActionType.TOGGLE_LIGHT_MODE -> {
                onToggleDarkMode(false)
                scope.launch { firestoreRepo.updatePreferences(darkMode = false) }
            }
            ActionType.DEEP_FORCED_SECURITY_SCAN -> runDeepForcedSecurityScan()
            ActionType.MANAGE_APP_PERMISSIONS -> auditManager.openPermissionManager()
            ActionType.MANAGE_ALL_APPLICATIONS -> auditManager.openManageAllApplications()
        }
    }

    val welcomeMessage = remember {
        ChatMessage(
            sender = MessageSender.GEMINI,
            text = "🛡️ **Saludos, soy Géminis IA de Hyper A&O.**\n\n" +
                    "Conectado con Firebase AI Logic (`gemini-3.8-flash`) y tu cuenta de Google. Estoy listo para asistirte:\n" +
                    "• **Análisis Profundo y Forzoso:** Barrido de memoria, permisos, puertos Localhost y vulnerabilidades.\n" +
                    "• **Escudo de Permisos:** Auditoría de accesos a SMS, cámara, llamadas y micrófono.\n" +
                    "• **Red y VPN:** Enrutamiento DNS cifrado AdGuard (DoT) y mitigación WebRTC.\n" +
                    "• **Hardware y Billetera:** Control de antena NFC anti-skimming y sensores.\n" +
                    "• **Gestor de Paquetes:** Extracción y compartición de APKs y Shizuku / ADB.\n\n" +
                    "¿Qué instrucción o auditoría deseas ejecutar?",
            quickActions = listOf(
                QuickAction("Análisis Profundo", "Barrido forzoso", ActionType.DEEP_FORCED_SECURITY_SCAN),
                QuickAction("Auditoría", "Escanear permisos", ActionType.OPEN_SECURITY_AUDIT),
                QuickAction("VPN AdGuard", "Activar túnel", ActionType.OPEN_ADGUARD_DNS),
                QuickAction("Localhost", "Escanear puertos", ActionType.SCAN_LOCALHOST_PORTS)
            )
        )
    }

    // Load persisted chat history (local cache + real-time Firestore sync)
    val chatMessages = remember(uid) {
        val loaded = chatRepo.loadMessages()
        mutableStateListOf<ChatMessage>().apply {
            if (loaded.isNotEmpty()) {
                addAll(loaded)
            } else {
                add(welcomeMessage)
            }
        }
    }
    var isChatLoading by remember { mutableStateOf(false) }

    LaunchedEffect(uid) {
        firestoreRepo.observeMessages()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Firestore message sync warning: ${firestoreError?.message ?: error.message}")
            }
            .collect { remoteMessages ->
                if (remoteMessages.isNotEmpty() && !isChatLoading) {
                    chatMessages.clear()
                    chatMessages.addAll(remoteMessages)
                    chatRepo.saveMessages(remoteMessages)
                }
            }
    }

    fun sendChatMessage(
        text: String,
        imageBase64: String?,
        videoUri: String?,
        model: String,
        isHighThinking: Boolean
    ) {
        val historySnapshot = chatMessages.toList()
        val userMsg = ChatMessage(
            sender = MessageSender.USER,
            text = text,
            imageBase64 = imageBase64,
            videoUri = videoUri,
            modelUsed = model,
            isHighThinking = isHighThinking
        )
        chatMessages.add(userMsg)
        chatRepo.saveMessages(chatMessages.toList())
        scope.launch { firestoreRepo.saveMessage(userMsg) }

        scope.launch {
            isChatLoading = true
            val streamingMsgId = java.util.UUID.randomUUID().toString()
            var streamingAdded = false

            try {
                geminiService.sendMessageStream(
                    history = historySnapshot,
                    userPrompt = text,
                    imageBase64 = imageBase64,
                    videoUri = videoUri,
                    model = model,
                    isHighThinking = isHighThinking
                ).collect { chunk ->
                    when (chunk) {
                        is GeminiStreamChunk.Delta -> {
                            val updatedMsg = ChatMessage(
                                id = streamingMsgId,
                                sender = MessageSender.GEMINI,
                                text = chunk.accumulatedText,
                                modelUsed = model,
                                isHighThinking = isHighThinking
                            )
                            if (!streamingAdded) {
                                chatMessages.add(updatedMsg)
                                streamingAdded = true
                            } else {
                                val idx = chatMessages.indexOfFirst { it.id == streamingMsgId }
                                if (idx >= 0) {
                                    chatMessages[idx] = updatedMsg
                                }
                            }
                        }

                        is GeminiStreamChunk.Completed -> {
                            val finalMsg = ChatMessage(
                                id = streamingMsgId,
                                sender = MessageSender.GEMINI,
                                text = chunk.finalText,
                                modelUsed = model,
                                isHighThinking = isHighThinking,
                                autoExecutedAction = chunk.autoAction
                            )
                            if (!streamingAdded) {
                                chatMessages.add(finalMsg)
                                streamingAdded = true
                            } else {
                                val idx = chatMessages.indexOfFirst { it.id == streamingMsgId }
                                if (idx >= 0) {
                                    chatMessages[idx] = finalMsg
                                }
                            }
                            chatRepo.saveMessages(chatMessages.toList())
                            firestoreRepo.saveMessage(finalMsg)
                            chunk.autoAction?.let { action ->
                                dispatchAction(action)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI chat error", e)
                val errorMsg = ChatMessage(
                    id = streamingMsgId,
                    sender = MessageSender.GEMINI,
                    text = "⚠️ Error al conectar con Géminis IA: ${e.localizedMessage ?: "Verifica tu conexión y vuelve a intentarlo."}",
                    modelUsed = model,
                    isHighThinking = isHighThinking
                )
                if (streamingAdded) {
                    val idx = chatMessages.indexOfFirst { it.id == streamingMsgId }
                    if (idx >= 0) chatMessages[idx] = errorMsg else chatMessages.add(errorMsg)
                } else {
                    chatMessages.add(errorMsg)
                }
                chatRepo.saveMessages(chatMessages.toList())
            } finally {
                isChatLoading = false
            }
        }
    }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isAppLocked = false
            isVaultUnlocked = true
            Toast.makeText(context, "Autenticación correcta", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestDeviceCredentialAuth() {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isDeviceSecure == true) {
            val intent = keyguardManager.createConfirmDeviceCredentialIntent(
                "Hyper A&O",
                "Confirma tu identidad para acceder a la suite de seguridad"
            )
            if (intent != null) {
                deviceCredentialLauncher.launch(intent)
                return
            }
        }
        isAppLocked = false
        isVaultUnlocked = true
        Toast.makeText(context, "Acceso concedido.", Toast.LENGTH_SHORT).show()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        preferences.isPermissionsGrantedViewed = true
        showPermissionsDialog = false
        Toast.makeText(context, "Permisos configurados en Hyper A&O", Toast.LENGTH_SHORT).show()
    }

    var showMenuDropdown by remember { mutableStateOf(false) }

    if (isAppLocked) {
        LockScreen(
            onAuthenticateBiometrics = { requestDeviceCredentialAuth() },
            onVerifyMasterCode = { code ->
                code == preferences.masterSecretCode
            },
            onUnlocked = {
                isAppLocked = false
            }
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = ObsidianCard,
                drawerContentColor = SilverBright,
                modifier = Modifier.width(300.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    HyperLogoHeader(showSubtitle = true)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            color = GoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Row {
                        MetallicBadge(
                            text = if (elevatedManager.isRootAvailable()) "ROOT DETECTADO" else "MODO SEGURO",
                            isGold = elevatedManager.isRootAvailable()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        MetallicBadge(
                            text = if (isVpnActive) "VPN ON" else "VPN OFF",
                            isGold = isVpnActive
                        )
                    }
                }
                HorizontalDivider(color = GoldBorder.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(8.dp))

                NavigationDrawerItem(
                    label = { Text("💬 Chatbot Géminis IA", color = GoldBright, fontWeight = FontWeight.Bold) },
                    selected = currentScreen == HyperScreen.CHAT,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.CHAT)
                    },
                    colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = GoldPrimary.copy(alpha = 0.2f))
                )
                NavigationDrawerItem(
                    label = { Text("⚡ Análisis Profundo y Forzoso", color = GoldBright, fontWeight = FontWeight.SemiBold) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        runDeepForcedSecurityScan()
                    }
                )
                NavigationDrawerItem(
                    label = { Text("🛡️ Auditor de Seguridad", color = SilverBright) },
                    selected = currentScreen == HyperScreen.SECURITY_AUDIT,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.SECURITY_AUDIT)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("🌐 Redes y VPN AdGuard", color = SilverBright) },
                    selected = currentScreen == HyperScreen.NETWORK_PRIVACY,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.NETWORK_PRIVACY)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("💳 Hardware y Billetera", color = SilverBright) },
                    selected = currentScreen == HyperScreen.HARDWARE_PRIVACY,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.HARDWARE_PRIVACY)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("🔍 Localhost y Duplicados", color = SilverBright) },
                    selected = currentScreen == HyperScreen.LOCALHOST_CLEANER,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.LOCALHOST_CLEANER)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("📦 Gestor APK y Sistema", color = SilverBright) },
                    selected = currentScreen == HyperScreen.SYSTEM_APK,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.SYSTEM_APK)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("🗝️ Menú Secreto (*#007#*)", color = GoldBright) },
                    selected = currentScreen == HyperScreen.SECRET_MENU,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.SECRET_MENU)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("📖 Ayuda e Instrucciones", color = SilverBright) },
                    selected = currentScreen == HyperScreen.HELP,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.HELP)
                    }
                )
                NavigationDrawerItem(
                    label = { Text("⚙️ Ajustes y Cuenta Google", color = SilverBright) },
                    selected = currentScreen == HyperScreen.SETTINGS,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTo(HyperScreen.SETTINGS)
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        if (dragAmount > 50) {
                            navigateBack()
                        }
                    }
                },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    if (drawerState.isClosed) drawerState.open() else drawerState.close()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Menú lateral",
                                tint = GoldBright
                            )
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (currentScreen != HyperScreen.CHAT) {
                                IconButton(onClick = { navigateBack() }) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Regresar",
                                        tint = GoldBright
                                    )
                                }
                            }
                            HyperLogoHeader(showSubtitle = currentScreen == HyperScreen.CHAT)
                        }
                    },
                    actions = {
                        // Shortcut button: Deep Forced Security Scan, Memory Optimization, App Permissions & Vulnerabilities
                        IconButton(
                            onClick = { runDeepForcedSecurityScan() },
                            modifier = Modifier.testTag("deep_security_scan_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Análisis profundo de seguridad, memoria y permisos",
                                tint = GoldBright
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMenuDropdown = true },
                                modifier = Modifier.testTag("top_menu_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Menú desplegable",
                                    tint = SilverBright
                                )
                            }

                            DropdownMenu(
                                expanded = showMenuDropdown,
                                onDismissRequest = { showMenuDropdown = false },
                                modifier = Modifier
                                    .background(ObsidianCard)
                                    .border(BorderStroke(1.dp, GoldBorder))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("💬 Chatbot Géminis IA", color = GoldBright, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.CHAT)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("⚡ Análisis Profundo y Forzoso", color = GoldBright, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMenuDropdown = false
                                        runDeepForcedSecurityScan()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🛡️ Auditor de Seguridad", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.SECURITY_AUDIT)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🌐 Redes y VPN AdGuard", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.NETWORK_PRIVACY)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("💳 Hardware y Billetera", color = GoldBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.HARDWARE_PRIVACY)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🔍 Localhost y Duplicados", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.LOCALHOST_CLEANER)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("📦 Gestor APK y Sistema", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.SYSTEM_APK)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🗝️ Menú Secreto (*#007#*)", color = GoldBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.SECRET_MENU)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("📖 Ayuda e Instrucciones", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.HELP)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("⚙️ Ajustes y Cuenta Google", color = SilverBright) },
                                    onClick = {
                                        showMenuDropdown = false
                                        navigateTo(HyperScreen.SETTINGS)
                                    }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = GoldBright
                    )
                )
            },
            floatingActionButton = {
                if (currentScreen != HyperScreen.CHAT || preferences.isFloatingButtonEnabled) {
                    FloatingActionButton(
                        onClick = { navigateTo(HyperScreen.CHAT) },
                        containerColor = GoldPrimary,
                        contentColor = ObsidianDark,
                        elevation = FloatingActionButtonDefaults.elevation(6.dp),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(52.dp)
                            .border(BorderStroke(1.5.dp, GoldBright), CircleShape)
                            .testTag("floating_gemini_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = "Abrir Géminis IA",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hyper_ao_background),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(380.dp)
                        .align(Alignment.Center)
                        .alpha(if (isDarkMode) 0.12f else 0.08f)
                )

                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        (slideInHorizontally { width -> width } + fadeIn())
                            .togetherWith(slideOutHorizontally { width -> -width } + fadeOut())
                    },
                    label = "ScreenTransition"
                ) { screen ->
                    when (screen) {
                        HyperScreen.CHAT -> {
                            ChatScreen(
                                messages = chatMessages,
                                isLoading = isChatLoading,
                                onSendMessage = { text, img, vid, model, thinking ->
                                    sendChatMessage(text, img, vid, model, thinking)
                                },
                                onClearChat = {
                                    chatMessages.clear()
                                    chatRepo.clearMessages()
                                    scope.launch { firestoreRepo.clearAllMessages() }
                                    chatMessages.add(
                                        ChatMessage(
                                            sender = MessageSender.GEMINI,
                                            text = "Historial limpiado. ¿Qué consulta o acción de seguridad deseas ejecutar?"
                                        )
                                    )
                                },
                                onTriggerAction = { action ->
                                    dispatchAction(action)
                                }
                            )
                        }

                        HyperScreen.SECURITY_AUDIT -> {
                            SecurityAuditScreen(
                                apps = appsList,
                                isScanning = isScanningApps,
                                onRefreshScan = { refreshAppsScan() },
                                onOpenAppDetails = { pkg -> auditManager.openAppDetails(pkg) },
                                onRequestUninstall = { pkg -> auditManager.requestUninstallApp(pkg) },
                                onDialMmiCheck = { auditManager.dialCode("*#21#") },
                                onConsultGemini = { prompt ->
                                    navigateTo(HyperScreen.CHAT)
                                    sendChatMessage(prompt, null, null, "gemini-3.8-flash", true)
                                }
                            )
                        }

                        HyperScreen.NETWORK_PRIVACY -> {
                            NetworkPrivacyScreen(
                                stats = systemStats,
                                isLocalVpnRunning = isVpnActive,
                                onToggleLocalVpn = { toggleLocalVpn() },
                                onOpenPrivateDns = { auditManager.openPrivateDnsSettings() },
                                onOpenVpnSettings = { auditManager.openVpnSettings() }
                            )
                        }

                        HyperScreen.HARDWARE_PRIVACY -> {
                            HardwarePrivacyScreen(
                                onOpenNfcWallet = { auditManager.openNfcSettings() },
                                onOpenPrivacySensors = { auditManager.openPrivacySensorSettings() },
                                onOpenBluetooth = { auditManager.openBluetoothSettings() },
                                onOpenApnSettings = { auditManager.openApnSettings() },
                                onOpenNetworkOperator = { auditManager.openNetworkOperatorSettings() },
                                onOpenAccounts = { auditManager.openAccountSettings() },
                                onConsultGemini = { prompt ->
                                    navigateTo(HyperScreen.CHAT)
                                    sendChatMessage(prompt, null, null, "gemini-3.8-flash", true)
                                }
                            )
                        }

                        HyperScreen.LOCALHOST_CLEANER -> {
                            LocalhostCleanerScreen(
                                onScanPorts = { auditManager.scanLocalhostPorts() },
                                onScanCleanableFiles = { auditManager.scanCleanableFiles() },
                                onDeleteFile = { path -> auditManager.deleteSingleFile(path) },
                                onConsultGemini = { prompt ->
                                    navigateTo(HyperScreen.CHAT)
                                    sendChatMessage(prompt, null, null, "gemini-3.8-flash", true)
                                }
                            )
                        }

                        HyperScreen.SYSTEM_APK -> {
                            SystemApkScreen(
                                apps = appsList,
                                stats = systemStats,
                                isRootAvailable = elevatedManager.isRootAvailable(),
                                onShareApk = { app -> auditManager.shareAppApk(app) },
                                onFreezeApp = { pkg -> elevatedManager.freezeApp(pkg) },
                                onScanDuplicates = { elevatedManager.scanDuplicateMedia() },
                                onDeleteFile = { path -> elevatedManager.deleteFile(path) },
                                onOpenDeveloperOptions = { auditManager.openDeveloperOptions() },
                                onOpenWirelessDebugging = { auditManager.openWirelessDebugging() },
                                onLaunchShizuku = { auditManager.launchShizuku() },
                                onClearCache = {
                                    val freed = auditManager.clearCacheFiles()
                                    systemStats = auditManager.getSystemStats()
                                    Toast.makeText(context, "Caché de APKs liberada (${freed / (1024 * 1024)} MB)", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }

                        HyperScreen.SECRET_MENU -> {
                            SecretMenuScreen(
                                isUnlocked = isVaultUnlocked,
                                masterCode = preferences.masterSecretCode,
                                secretCodes = auditManager.getSecretCodes(),
                                onUnlockWithCode = { code ->
                                    if (code.trim() == preferences.masterSecretCode.trim()) {
                                        isVaultUnlocked = true
                                        true
                                    } else {
                                        false
                                    }
                                },
                                onRequestBiometricUnlock = { requestDeviceCredentialAuth() },
                                onDialSecretCode = { code -> auditManager.dialCode(code) },
                                onEmergencyKillSwitch = {
                                    chatMessages.clear()
                                    chatRepo.clearMessages()
                                    scope.launch { firestoreRepo.clearAllMessages() }
                                    auditManager.clearCacheFiles()
                                    chatMessages.add(
                                        ChatMessage(
                                            sender = MessageSender.GEMINI,
                                            text = "Purga de emergencia completada. Registros eliminados de forma segura."
                                        )
                                    )
                                    navigateTo(HyperScreen.CHAT)
                                },
                                onChangeMasterCode = { newCode ->
                                    preferences.masterSecretCode = newCode
                                    scope.launch { firestoreRepo.updatePreferences(masterSecretCode = newCode) }
                                }
                            )
                        }

                        HyperScreen.HELP -> {
                            HelpScreen()
                        }

                        HyperScreen.SETTINGS -> {
                            SettingsScreen(
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = { enabled ->
                                    onToggleDarkMode(enabled)
                                    scope.launch { firestoreRepo.updatePreferences(darkMode = enabled) }
                                },
                                isBiometricLockEnabled = preferences.isBiometricLockEnabled,
                                onToggleBiometricLock = { enabled ->
                                    preferences.isBiometricLockEnabled = enabled
                                    scope.launch { firestoreRepo.updatePreferences(biometricLockEnabled = enabled) }
                                },
                                isFloatingAiEnabled = isFloatingActive,
                                onToggleFloatingAi = { enabled ->
                                    toggleFloatingService(enabled)
                                },
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                onSwitchGoogleAccount = {
                                    switchGoogleAccount(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            Toast.makeText(context, "Cuenta Google actualizada", Toast.LENGTH_SHORT).show()
                                        },
                                        onAuthError = { msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                onSignOut = {
                                    signOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    DeepSecurityScanDialog(
        isOpen = showDeepScanDialog,
        isScanning = isDeepScanning,
        report = deepScanReport,
        onDismiss = { showDeepScanDialog = false },
        onRerunScan = { runDeepForcedSecurityScan() },
        onOpenSystemPermissions = { auditManager.openPermissionManager() },
        onOpenAllApplications = { auditManager.openManageAllApplications() },
        onToggleVpn = { toggleLocalVpn() },
        onDialSimDivertCheck = { auditManager.dialCode("*#21#") },
        onOpenDetailedAudit = {
            showDeepScanDialog = false
            navigateTo(HyperScreen.SECURITY_AUDIT)
        },
        onConsultGemini = { prompt ->
            navigateTo(HyperScreen.CHAT)
            sendChatMessage(prompt, null, null, "gemini-3.8-flash", true)
        }
    )

    if (showPermissionsDialog) {
        PermissionsDialog(
            onGrantPermissions = {
                val perms = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(android.Manifest.permission.POST_NOTIFICATIONS)
                }
                if (perms.isNotEmpty()) {
                    permissionLauncher.launch(perms.toTypedArray())
                } else {
                    preferences.isPermissionsGrantedViewed = true
                    showPermissionsDialog = false
                }
            }
        )
    }
}
