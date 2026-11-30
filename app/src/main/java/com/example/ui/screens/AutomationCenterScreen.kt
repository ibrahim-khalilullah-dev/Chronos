package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BackupSyncState
import com.example.data.BackupVaultStatus
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.service.ActiveAutomationState
import com.example.service.AutomationManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DynamicGradientEnd
import com.example.ui.theme.DynamicGradientStart
import com.example.ui.theme.OneUiBackground
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.OneUiSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber

@Composable
fun AutomationCenterScreen(
  isDndGranted: Boolean,
  isBatteryOptimizationIgnored: Boolean = true,
  activeAutomation: ActiveAutomationState = ActiveAutomationState(),
  hasBackupStoragePermission: Boolean = false,
  backupVaultStatus: BackupVaultStatus? = null,
  backupSyncState: BackupSyncState = BackupSyncState.LOCAL_DATA_NO_BACKUP,
  onRefreshDndPermission: () -> Unit = {},
  onRequestBatteryOptimization: () -> Unit = {},
  onRequestBackupStoragePermission: () -> Unit = {},
  onTriggerBackupNow: ((String) -> Unit) -> Unit = {},
  onRestoreBackupNow: () -> Unit = {},
  onTestVoice: (RoutineTask) -> Unit = {},
  onStopAutomation: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var showUpdateStorageConfirm by remember { mutableStateOf(false) }
  var showRestoreReplaceConfirm by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(Color.Transparent)
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Header
    Column {
      Text(
        text = "Device Automation Engine",
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
      )
      Text(
        text = "Hardware DND automation, background execution, and Exact Alarm Engine",
        fontSize = 12.sp,
        color = TextSecondary
      )
    }

    // 1. Minimal 4-State One UI 8.5 Backup Vault Card
    val vaultBorderColor = when {
      !hasBackupStoragePermission -> WarningAmber.copy(alpha = 0.4f)
      backupSyncState == BackupSyncState.IDENTICAL -> Color(0xFF10B981).copy(alpha = 0.4f)
      backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS -> Color(0xFF38BDF8).copy(alpha = 0.45f)
      else -> WarningAmber.copy(alpha = 0.45f)
    }
    val formattedBackupTime = remember(backupVaultStatus?.lastBackupTimestamp) {
      val ts = backupVaultStatus?.lastBackupTimestamp
      if (ts != null && ts > 0L) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
      } else {
        null
      }
    }
    val vaultStatusText = when {
      !hasBackupStoragePermission -> "Select Documents or Chronos folder for Play-safe backup"
      backupSyncState == BackupSyncState.IDENTICAL ->
        if (formattedBackupTime != null) "Synced • $formattedBackupTime" else "Synced • Up to date"
      backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS ->
        if (formattedBackupTime != null) "Backup found • $formattedBackupTime" else "Public backup available to restore"
      backupSyncState == BackupSyncState.LOCAL_DATA_NO_BACKUP ->
        "Not yet backed up to Documents"
      else ->
        "Changes pending • Backup or restore"
    }
    val vaultStatusColor = when {
      !hasBackupStoragePermission -> WarningAmber
      backupSyncState == BackupSyncState.IDENTICAL -> Color(0xFF10B981)
      backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS -> Color(0xFF38BDF8)
      else -> WarningAmber
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(BorderStroke(1.dp, vaultBorderColor), RoundedCornerShape(22.dp))
        .testTag("backup_vault_card"),
      color = OneUiSurfaceElevated
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.CloudDone,
              contentDescription = null,
              tint = vaultStatusColor,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Backup Vault",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
              )
              Text(
                text = vaultStatusText,
                fontSize = 11.sp,
                color = vaultStatusColor,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Icon(
            imageVector = if (hasBackupStoragePermission && backupSyncState == BackupSyncState.IDENTICAL) {
              Icons.Default.CheckCircle
            } else {
              Icons.Default.Warning
            },
            contentDescription = null,
            tint = vaultStatusColor,
            modifier = Modifier.size(22.dp)
          )
        }

        if (!hasBackupStoragePermission) {
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onRequestBackupStoragePermission,
            colors = ButtonDefaults.buttonColors(
              containerColor = WarningAmber,
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("grant_backup_storage_button")
          ) {
            Text("Select Backup Folder", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        } else if (backupSyncState == BackupSyncState.NO_LOCAL_DATA_BACKUP_EXISTS) {
          val diff = backupVaultStatus?.diffSummary
          if (diff != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = Color(0xFF0A1424),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_vault_diff_summary")
            ) {
              Text(
                text = "Storage: ${diff.publicDynamicCount} tasks • ${diff.publicRatingCount} ratings",
                color = Color(0xFF7DD3FC),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onRestoreBackupNow,
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF06B6D4),
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("restore_backup_vault_button")
          ) {
            Text("Restore from Storage", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        } else if (backupSyncState == BackupSyncState.LOCAL_DATA_NO_BACKUP) {
          Spacer(modifier = Modifier.height(12.dp))
          OutlinedButton(
            onClick = { onTriggerBackupNow { } },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("backup_vault_now_button")
          ) {
            Text(
              text = "Backup to Storage",
              color = Color(0xFF67E8F9),
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
        } else if (backupSyncState == BackupSyncState.DIFF_DETECTED) {
          val diff = backupVaultStatus?.diffSummary
          if (diff != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
              color = Color(0xFF0B111D),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_vault_diff_summary")
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = "App: ${diff.localDynamicCount} tasks • ${diff.localRatingCount} ratings",
                  color = Color(0xFF67E8F9),
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold
                )
                Text(
                  text = "Storage: ${diff.publicDynamicCount} tasks • ${diff.publicRatingCount} ratings",
                  color = WarningAmber,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            OutlinedButton(
              onClick = { showUpdateStorageConfirm = true },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
              modifier = Modifier
                .weight(1f)
                .testTag("backup_vault_now_button")
            ) {
              Text(
                text = "Update Storage",
                color = Color(0xFF67E8F9),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
            OutlinedButton(
              onClick = { showRestoreReplaceConfirm = true },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
              modifier = Modifier
                .weight(1f)
                .testTag("restore_backup_vault_button")
            ) {
              Text(
                text = "Restore & Replace",
                color = WarningAmber,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
          }
        }
      }
    }

    // 2. Streamlined DND Automation Card
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(
          BorderStroke(
            1.dp,
            if (isDndGranted) Color(0xFF10B981).copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.4f)
          ),
          RoundedCornerShape(22.dp)
        )
        .testTag("dnd_policy_card"),
      color = OneUiSurfaceElevated
    ) {
      if (isDndGranted) {
        // Compact single-row status card matching Alarm and Battery Whitelist cards
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.DoNotDisturbOn,
              contentDescription = null,
              tint = Color(0xFFA5B4FC),
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Do Not Disturb (DND) Policy",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
              )
              Text(
                text = "Granted • Automation Active",
                fontSize = 11.sp,
                color = Color(0xFF10B981),
                fontWeight = FontWeight.Medium
              )
            }
          }

          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Granted",
            tint = Color(0xFF10B981),
            modifier = Modifier.size(22.dp)
          )
        }
      } else {
        // Permission not granted: show explanation and button to grant
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.DoNotDisturbOn,
                contentDescription = null,
                tint = WarningAmber,
                modifier = Modifier.size(24.dp)
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Do Not Disturb (DND) Policy",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextPrimary
                )
                Text(
                  text = "Permission Required",
                  fontSize = 11.sp,
                  color = WarningAmber,
                  fontWeight = FontWeight.Medium
                )
              }
            }

            Icon(
              imageVector = Icons.Default.Warning,
              contentDescription = null,
              tint = WarningAmber,
              modifier = Modifier.size(22.dp)
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = "Chronos engages PRIORITY DND mode automatically when an enabled task starts, and restores normal interruption settings immediately when it concludes.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )

          Spacer(modifier = Modifier.height(14.dp))

          Button(
            onClick = {
              AutomationManager.openDndSettings(context)
              onRefreshDndPermission()
            },
            modifier = Modifier.fillMaxWidth().testTag("open_dnd_settings_button"),
            colors = ButtonDefaults.buttonColors(
              containerColor = WarningAmber,
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(14.dp)
          ) {
            Icon(imageVector = Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Grant Permission",
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
        }
      }
    }

    // 3. Samsung One UI Background Optimization & Battery Whitelist Card
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(
          BorderStroke(
            1.dp,
            if (isBatteryOptimizationIgnored) Color(0xFF10B981).copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.4f)
          ),
          RoundedCornerShape(22.dp)
        )
        .testTag("battery_whitelist_card"),
      color = OneUiSurfaceElevated
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(
              imageVector = Icons.Default.BatteryChargingFull,
              contentDescription = null,
              tint = if (isBatteryOptimizationIgnored) Color(0xFF10B981) else WarningAmber,
              modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Samsung One UI Deep Sleep Whitelist",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
              )
              Text(
                text = if (isBatteryOptimizationIgnored) {
                  "Unrestricted • Immune to Deep Sleep suspension"
                } else {
                  "Optimized • May be throttled in background"
                },
                fontSize = 11.sp,
                color = if (isBatteryOptimizationIgnored) Color(0xFF10B981) else WarningAmber
              )
            }
          }

          Icon(
            imageVector = if (isBatteryOptimizationIgnored) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (isBatteryOptimizationIgnored) Color(0xFF10B981) else WarningAmber,
            modifier = Modifier.size(22.dp)
          )
        }

        if (!isBatteryOptimizationIgnored) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Samsung One UI and Android 14+ aggressively put routine apps to sleep. Whitelist Chronos to ensure lock-screen alarms and TTS reminders never get suppressed.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp
          )
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onRequestBatteryOptimization,
            colors = ButtonDefaults.buttonColors(
              containerColor = WarningAmber,
              contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("whitelist_battery_button")
          ) {
            Text("Whitelist for One UI", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }
    }

    // 4. Exact Alarm Capabilities Card
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(BorderStroke(1.dp, OneUiBorder), RoundedCornerShape(22.dp))
        .testTag("exact_alarm_card"),
      color = OneUiSurfaceElevated
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Alarm,
            contentDescription = null,
            tint = WarningAmber,
            modifier = Modifier.size(24.dp)
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = "Exact Alarm Scheduling",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextPrimary
            )
            Text(
              text = "SCHEDULE_EXACT_ALARM • RTC_WAKEUP",
              fontSize = 11.sp,
              color = TextSecondary
            )
          }
        }

        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = "Active",
          tint = Color(0xFF10B981),
          modifier = Modifier.size(22.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(30.dp))
  }

  if (showUpdateStorageConfirm) {
    val diff = backupVaultStatus?.diffSummary
    AlertDialog(
      onDismissRequest = { showUpdateStorageConfirm = false },
      modifier = Modifier.testTag("confirm_update_storage_dialog"),
      containerColor = Color(0xFF121620),
      titleContentColor = TextPrimary,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Update Storage Backup?",
          fontWeight = FontWeight.Bold,
          fontSize = 16.sp
        )
      },
      text = {
        val comparison = if (diff != null) {
          "App (${diff.localDynamicCount} tasks, ${diff.localRatingCount} ratings) will replace Storage (${diff.publicDynamicCount} tasks, ${diff.publicRatingCount} ratings).\n\n"
        } else ""
        Text(
          text = "${comparison}This updates chronos_backup.json in your selected Storage folder with your current app routine and 90-day focus history.",
          fontSize = 13.sp,
          lineHeight = 18.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showUpdateStorageConfirm = false
            onTriggerBackupNow { }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF06B6D4),
            contentColor = Color.Black
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("confirm_update_storage_button")
        ) {
          Text("Update Storage", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showUpdateStorageConfirm = false }) {
          Text("Cancel", color = TextSecondary, fontSize = 12.sp)
        }
      }
    )
  }

  if (showRestoreReplaceConfirm) {
    val diff = backupVaultStatus?.diffSummary
    AlertDialog(
      onDismissRequest = { showRestoreReplaceConfirm = false },
      modifier = Modifier.testTag("confirm_restore_replace_dialog"),
      containerColor = Color(0xFF121620),
      titleContentColor = TextPrimary,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Restore & Replace App Data?",
          fontWeight = FontWeight.Bold,
          fontSize = 16.sp
        )
      },
      text = {
        val comparison = if (diff != null) {
          "Storage (${diff.publicDynamicCount} tasks, ${diff.publicRatingCount} ratings) will replace App (${diff.localDynamicCount} tasks, ${diff.localRatingCount} ratings).\n\n"
        } else ""
        Text(
          text = "${comparison}Your current local routine and focus ratings will be overwritten by the backup stored in your selected folder.",
          fontSize = 13.sp,
          lineHeight = 18.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showRestoreReplaceConfirm = false
            onRestoreBackupNow()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = WarningAmber,
            contentColor = Color.Black
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("confirm_restore_replace_button")
        ) {
          Text("Restore & Replace", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showRestoreReplaceConfirm = false }) {
          Text("Cancel", color = TextSecondary, fontSize = 12.sp)
        }
      }
    )
  }
}
