package com.example.ui.notifications

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppNotification
import com.example.data.model.DisplayNote
import com.example.data.model.NotificationCategory
import com.example.features.notifications.ReminderNotificationManager
import com.example.ui.workspace.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    notes: List<DisplayNote>,
    onCreateReminder: (String, String, NotificationCategory, String, Long) -> Unit,
    onMarkRead: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (!granted) {
            onShowMessage("Sistem bildirimleri için izin verilmedi; hatırlatıcılar uygulama içinde listelenecek.")
        }
    }

    var filterCategory by remember { mutableStateOf<NotificationCategory?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val allItems = (notificationsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allItems, filterCategory) {
        if (filterCategory == null) allItems
        else allItems.filter { NotificationCategory.fromRaw(it.category) == filterCategory }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale("tr")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Bildirim Merkezi", style = MaterialTheme.typography.headlineSmall)
                val unreadCount = allItems.count { !it.read }
                Text(
                    text = "$unreadCount okunmamış bildirim",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("create_reminder_button")
            ) {
                Icon(Icons.Rounded.AddAlert, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Hatırlatıcı Ekle")
            }
        }

        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Zamanlanmış Risale ve çalışma hatırlatıcıları için bildirim izni verin.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    ) {
                        Text("İzin Ver")
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filterCategory == null,
                onClick = { filterCategory = null },
                label = { Text("Tümü") }
            )
            NotificationCategory.entries.forEach { cat ->
                FilterChip(
                    selected = filterCategory == cat,
                    onClick = { filterCategory = cat },
                    label = { Text(cat.labelTr) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text("Henüz bildirim yok", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Günlük Risale okuma hedefleri, mütalaa saatleri veya ortak not güncellemeleri burada toplanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { notif ->
                    val cat = NotificationCategory.fromRaw(notif.category)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.read) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when (cat) {
                                            NotificationCategory.REMINDER -> Icons.Rounded.NotificationsActive
                                            NotificationCategory.COLLABORATION -> Icons.Rounded.Group
                                            NotificationCategory.SYNC -> Icons.Rounded.CloudSync
                                            NotificationCategory.RISALE -> Icons.Rounded.AutoStories
                                        },
                                        contentDescription = cat.labelTr,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (notif.read) FontWeight.Medium else FontWeight.Bold
                                    )
                                }
                                Row {
                                    if (!notif.read) {
                                        IconButton(onClick = { onMarkRead(notif.id, true) }) {
                                            Icon(Icons.Rounded.Done, "Okundu İşaretle", Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = { onDelete(notif.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Sil", Modifier.size(18.dp))
                                    }
                                }
                            }
                            Text(notif.message, style = MaterialTheme.typography.bodyMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cat.labelTr} • ${dateFmt.format(Date(notif.scheduledAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis()))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (notif.noteId.isNotBlank()) {
                                    TextButton(onClick = { onOpenNote(notif.noteId) }) {
                                        Text("Nota Git")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("Akşam Risale Mütalaası") }
        var message by remember { mutableStateOf("Sözler notlarını gözden geçir ve özetle.") }
        var category by remember { mutableStateOf(NotificationCategory.RISALE) }
        var delayMinutes by remember { mutableIntStateOf(15) }
        var linkedNoteId by remember { mutableStateOf(notes.firstOrNull()?.doc?.id ?: "") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Yeni Hatırlatıcı Planla") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Başlık") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Mesaj") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Kategori", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NotificationCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.labelTr) }
                            )
                        }
                    }
                    Text("Zamanlama", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Şimdi Test", 15 to "15 dk", 60 to "1 saat", 1440 to "Yarın").forEach { (mins, lbl) ->
                            FilterChip(
                                selected = delayMinutes == mins,
                                onClick = { delayMinutes = mins },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
                        onCreateReminder(title, message, category, linkedNoteId, triggerAt)
                        if (delayMinutes == 0) {
                            ReminderNotificationManager.showImmediateNotification(context, title, message, linkedNoteId)
                        } else {
                            ReminderNotificationManager.scheduleReminder(context, triggerAt, title, message, linkedNoteId)
                        }
                        showCreateDialog = false
                    }
                ) { Text("Planla") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("İptal") }
            }
        )
    }
}
