package com.vitalpulse.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.vitalpulse.app.domain.model.HealthDailyActivity
import com.vitalpulse.app.ui.theme.ProteinEmerald
import com.vitalpulse.app.ui.theme.PulseOrange
import com.vitalpulse.app.ui.theme.WaterCyan
import java.time.LocalDate

@Composable
fun HealthConnectLocalCard(
    activity: HealthDailyActivity,
    requiredPermissions: Set<String>,
    onSyncNow: () -> Unit,
    onPermissionsResult: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val permLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        onPermissionsResult(granted)
    }

    VitalCard(modifier = modifier, borderColor = WaterCyan.copy(alpha = 0.4f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null, tint = WaterCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Health Connect (100% sur appareil)", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(6.dp))
        when {
            !activity.sdkAvailable -> {
                Text(
                    text = "Service Health Connect non installé sur ce téléphone. L'application fonctionne 100% normalement sans.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            !activity.permissionsGranted -> {
                Text(
                    text = "Autorisez la lecture locale des pas et calories actives depuis Health Connect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { permLauncher.launch(requiredPermissions) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Connecter Health Connect")
                }
            }
            else -> {
                Text(
                    text = "${activity.steps} pas · +${activity.activeKcal} kcal actives aujourd'hui",
                    style = MaterialTheme.typography.titleSmall,
                    color = ProteinEmerald
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onSyncNow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Synchroniser mes pas")
                }
            }
        }
    }
}

@Composable
fun LocalBackupSafCard(
    onPrepareExportJson: ((String) -> Unit) -> Unit,
    onImportBackup: (String, Boolean, (Boolean) -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onPrepareExportJson { jsonText ->
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    onNotify("Fichier sauvegarde .json enregistré sur l'appareil")
                }.onFailure {
                    onNotify("Erreur d'écriture du fichier")
                }
            }
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                pendingImportJson = content
            } else {
                onNotify("Impossible de lire ce fichier .json")
            }
        }
    }

    pendingImportJson?.let { raw ->
        AlertDialog(
            onDismissRequest = { pendingImportJson = null },
            title = { Text("Mode de restauration") },
            text = {
                Text(
                    "Choisissez comment importer ce fichier .json :\n" +
                        "• Fusionner : ajoute aux données actuelles.\n" +
                        "• Tout remplacer : remplace vos logs, tâches et objectifs."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportBackup(raw, false) { ok ->
                            if (ok) pendingImportJson = null
                        }
                    }
                ) {
                    Text("Fusionner")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingImportJson = null }) { Text("Annuler") }
                    OutlinedButton(
                        onClick = {
                            onImportBackup(raw, true) { ok ->
                                if (ok) pendingImportJson = null
                            }
                        }
                    ) {
                        Text("Tout remplacer", color = PulseOrange)
                    }
                }
            }
        )
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Coller un JSON de sauvegarde") },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("JSON VitalPulse") },
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = pasteText.isNotBlank(),
                    onClick = {
                        pendingImportJson = pasteText
                        showPasteDialog = false
                        pasteText = ""
                    }
                ) {
                    Text("Continuer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Annuler") }
            }
        )
    }

    VitalCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = PulseOrange)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Sauvegarde locale fichier (.json)", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Tout reste sur votre téléphone : exportez ou restaurez un fichier .vitalpulse.json sans aucun cloud.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { createDocLauncher.launch("vitalpulse-${LocalDate.now()}.json") },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Exporter fichier", maxLines = 1)
            }
            OutlinedButton(
                onClick = { openDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Importer fichier", maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    onPrepareExportJson { jsonText ->
                        clipboard.setText(AnnotatedString(jsonText))
                        onNotify("JSON copié dans le presse-papiers")
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Copier JSON", maxLines = 1)
            }
            TextButton(
                onClick = { showPasteDialog = true },
                modifier = Modifier.weight(1f)
            ) {
                Text("Coller JSON", maxLines = 1)
            }
        }
    }
}
