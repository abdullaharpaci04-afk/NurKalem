package com.example.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.model.AppPreferences
import com.example.data.model.DisplayNote
import com.example.features.pdf.PdfExportManager
import com.example.ui.auth.signOutUser
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    notes: List<DisplayNote>,
    vaultUnlocked: Boolean,
    keyFingerprint: String,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetOfflineMode: (Boolean) -> Unit,
    onSetDefaultE2ee: (Boolean) -> Unit,
    onUnlockVault: (String, (Result<String>) -> Unit) -> Unit,
    onLockVault: () -> Unit,
    onUpdateStylusSettings: (Float, Boolean, Boolean, Float) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val exportManager = remember(context) { PdfExportManager(context) }

    val user = Firebase.auth.currentUser
    var passphraseInput by remember { mutableStateOf("") }
    var passphraseError by remember { mutableStateOf<String?>(null) }
    var unlockingVault by remember { mutableStateOf(false) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                exportManager.exportBackupJsonToUri(notes, uri)
                    .onSuccess { onShowMessage("Tüm notlar (${notes.size} adet) JSON yedeği olarak dışa aktarıldı.") }
                    .onFailure { onShowMessage(it.localizedMessage ?: "Yedek dışa aktarılamadı.") }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Ayarlar ve Güvenlik", style = MaterialTheme.typography.headlineSmall)

        // 1. Dark / Night / Sepia Mode
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Görünüm ve Gece Modu", style = MaterialTheme.typography.titleMedium)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.labelTr) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Offline Mode & Cloud Synchronization
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (preferences.offlineMode) Icons.Rounded.CloudOff else Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Çevrimdışı Çalışma Modu", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (preferences.offlineMode) {
                                    "İnternetsiz mod etkin: notlar yerel Room/Firestore önbelleğinde saklanır."
                                } else {
                                    "Bulut senkronizasyonu aktif: tüm cihazlarınız gerçek zamanlı eşzamanlanır."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = preferences.offlineMode,
                        onCheckedChange = onSetOfflineMode,
                        modifier = Modifier.testTag("offline_mode_switch")
                    )
                }
            }
        }

        // 3. End-to-End Encryption (AES-256-GCM) Vault
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.EnhancedEncryption, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Uçtan Uca Şifreleme (AES-256-GCM)", style = MaterialTheme.typography.titleMedium)
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (vaultUnlocked) "Çapraz Cihaz Kasası: AÇIK" else "Donanım Anahtar Deposu (AndroidKeyStore)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "Anahtar Parmak İzi: $keyFingerprint",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Yeni Notları Varsayılan Şifrele", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Metinler buluta gönderilmeden önce cihazınızda şifrelenir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.defaultE2ee,
                        onCheckedChange = onSetDefaultE2ee,
                        modifier = Modifier.testTag("default_e2ee_switch")
                    )
                }

                if (!vaultUnlocked) {
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = {
                            passphraseInput = it
                            passphraseError = null
                        },
                        label = { Text("Çapraz Cihaz Kasa Parolası (en az 6 karakter)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = passphraseError != null,
                        supportingText = passphraseError?.let { msg -> { Text(msg) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("e2ee_passphrase_input")
                    )
                    Button(
                        onClick = {
                            unlockingVault = true
                            passphraseError = null
                            onUnlockVault(passphraseInput) { result ->
                                unlockingVault = false
                                result
                                    .onSuccess { passphraseInput = "" }
                                    .onFailure { passphraseError = it.localizedMessage }
                            }
                        },
                        enabled = !unlockingVault,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unlock_vault_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (unlockingVault) "Kasa açılıyor…" else "Çapraz Cihaz Şifreleme Kasasını Aç")
                    }
                } else {
                    OutlinedButton(
                        onClick = onLockVault,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kasa Anahtarını Bellekten Kilitle")
                    }
                }
            }
        }

        // 4. Huawei MatePad 12X & 3rd Gen M-Pencil Calibration
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Draw, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("M-Pencil 3. Nesil ve Kalem Hassasiyeti", style = MaterialTheme.typography.titleMedium)
                }

                Text(
                    text = "Basınç Hassasiyeti: ${"%.2f".format(preferences.stylusPressureSensitivity)}x",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = preferences.stylusPressureSensitivity,
                    onValueChange = {
                        onUpdateStylusSettings(
                            it,
                            preferences.stylusPalmRejection,
                            preferences.stylusTiltShading,
                            preferences.stylusSmoothing
                        )
                    },
                    valueRange = 0.4f..2.2f
                )

                Text(
                    text = "Çizgi Yumuşatma: ${(preferences.stylusSmoothing * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = preferences.stylusSmoothing,
                    onValueChange = {
                        onUpdateStylusSettings(
                            preferences.stylusPressureSensitivity,
                            preferences.stylusPalmRejection,
                            preferences.stylusTiltShading,
                            it
                        )
                    },
                    valueRange = 0f..1f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Avuç İçi Reddetme (Palm Rejection)", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "M-Pencil algılandığında elinizin ekrana temasını yok sayar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.stylusPalmRejection,
                        onCheckedChange = {
                            onUpdateStylusSettings(
                                preferences.stylusPressureSensitivity,
                                it,
                                preferences.stylusTiltShading,
                                preferences.stylusSmoothing
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Eğim ve Hat Ucu Gölgelendirme", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = preferences.stylusTiltShading,
                        onCheckedChange = {
                            onUpdateStylusSettings(
                                preferences.stylusPressureSensitivity,
                                preferences.stylusPalmRejection,
                                it,
                                preferences.stylusSmoothing
                            )
                        }
                    )
                }
            }
        }

        // 5. Data Backup & Export
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Backup, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Veri Yedekleme ve Dışa Aktarma", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Tüm notlarınızı (şifreli veriler korunarak) JSON yedeği olarak cihazınıza veya bulut depolama klasörünüze kaydedin. Tekil notları düzenleyici içinden PDF olarak dışa aktarabilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { backupExportLauncher.launch("nurkalem_yedek.json") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_backup_json_button")
                ) {
                    Icon(Icons.Rounded.Backup, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tüm Çalışma Alanını Yedekle (JSON)")
                }
            }
        }

        // 6. Account & Sign Out
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Hesap ve Bulut Kimliği", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = user?.displayName?.ifBlank { user.email } ?: user?.email ?: "Google Hesabı",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!user?.email.isNullOrBlank()) {
                    Text(
                        text = user?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = {
                        signOutUser(credentialManager, scope)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Güvenli Çıkış Yap")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
