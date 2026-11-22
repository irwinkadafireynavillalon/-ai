package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MetallicBadge
import com.example.ui.components.MetallicButton
import com.example.ui.components.MetallicCard
import com.example.ui.components.MetallicOutlinedButton
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDark
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SilverBorder
import com.example.ui.theme.SilverBright
import com.example.ui.theme.SilverPrimary
import com.example.ui.theme.SilverText

@Composable
fun SettingsScreen(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    isBiometricLockEnabled: Boolean,
    onToggleBiometricLock: (Boolean) -> Unit,
    isFloatingAiEnabled: Boolean,
    onToggleFloatingAi: (Boolean) -> Unit,
    userEmail: String?,
    userDisplayName: String?,
    onSwitchGoogleAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            MetallicCard(isGold = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AJUSTES DE HYPER A&O",
                        color = GoldBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }

        // Google Account & Firebase AI Logic Status Card
        item {
            MetallicCard(isGold = false) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cuenta Google y Géminis IA",
                                color = GoldBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        MetallicBadge(text = "ACTIVO", isGold = true)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Usuario Google Verificado",
                        color = SilverBright,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            color = SilverPrimary,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Motor Firebase AI Logic (gemini-3.8-flash) conectado con App Check sin necesidad de clave API manual.",
                            color = SilverText,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    MetallicButton(
                        onClick = onSwitchGoogleAccount,
                        text = "Agregar o Cambiar Cuenta Google",
                        icon = Icons.Default.PersonAdd,
                        isGold = true,
                        testTag = "switch_google_account_btn",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MetallicOutlinedButton(
                        onClick = {
                            Toast.makeText(context, "Cerrando sesión...", Toast.LENGTH_SHORT).show()
                            onSignOut()
                        },
                        text = "Cerrar Sesión",
                        icon = Icons.AutoMirrored.Filled.Logout,
                        isGold = false,
                        testTag = "sign_out_btn",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Appearance: Dark / Light Mode
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, SilverBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Modo de Visualización",
                                color = SilverBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = if (isDarkMode) "Tema Oscuro Obsidiana & Oro" else "Tema Claro Platino & Oro",
                                color = SilverPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = onToggleDarkMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GoldBright,
                            checkedTrackColor = GoldDark,
                            uncheckedThumbColor = SilverPrimary,
                            uncheckedTrackColor = ObsidianCard
                        ),
                        modifier = Modifier.testTag("dark_mode_switch")
                    )
                }
            }
        }

        // Security: Screen Lock (Fingerprint / Pattern / PIN)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, SilverBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Bloqueo Biométrico / PIN",
                                color = SilverBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Exigir huella, detector facial o PIN para acceder a Hyper A&O y desinstalar",
                                color = SilverPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = isBiometricLockEnabled,
                        onCheckedChange = onToggleBiometricLock,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GoldBright,
                            checkedTrackColor = GoldDark,
                            uncheckedThumbColor = SilverPrimary,
                            uncheckedTrackColor = ObsidianCard
                        ),
                        modifier = Modifier.testTag("biometric_switch")
                    )
                }
            }
        }

        // Floating AI Overlay toggle
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, SilverBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureInPicture,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Botón Flotante de IA",
                                color = SilverBright,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Acceso rápido persistente para invocar a Géminis IA desde cualquier pantalla",
                                color = SilverPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Switch(
                        checked = isFloatingAiEnabled,
                        onCheckedChange = onToggleFloatingAi,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GoldBright,
                            checkedTrackColor = GoldDark,
                            uncheckedThumbColor = SilverPrimary,
                            uncheckedTrackColor = ObsidianCard
                        ),
                        modifier = Modifier.testTag("floating_ai_switch")
                    )
                }
            }
        }

        // App Information & Version
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, SilverBorder.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Hyper A&O Suite v1.0",
                        color = GoldBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Firma Criptográfica: Alfa & Omega • Firebase AI Logic & Cloud Sync",
                        color = SilverPrimary,
                        fontSize = 10.sp
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
