package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RoutineTask
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.ElasticGradientStart
import com.example.ui.theme.SleepGradientStart
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

/**
 * Editorial Newspaper Architectural Guide Sheet:
 * Broad-sheet journalistic aesthetic featuring traditional masthead, double-hairline rules,
 * authoritative editorial dispatches, real-time anchor slot tables, and typewriter codex.
 * Reflects the precise, 100% factual mathematical and telemetry architecture of Chronos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChronosArchitectureGuideSheet(
  anchors: List<RoutineTask> = emptyList(),
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true
  )

  // Consume all nested scroll dispatch so vertical scrolling inside the guide never collapses or dismisses the sheet
  val consumeNestedScrollConnection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset.Zero
      override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
      override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero
      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    sheetGesturesEnabled = false, // CRITICAL: Disables accidental swipe-to-dismiss during vertical text reading
    dragHandle = null,             // Eliminates the gesture-consuming default drag handle
    containerColor = Color(0xFF080A0F), // True AMOLED Obsidian Black
    contentColor = TextPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    @OptIn(ExperimentalFoundationApi::class)
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
      Column(
        modifier = modifier
          .fillMaxWidth()
          .nestedScroll(consumeNestedScrollConnection)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 6.dp)
          .padding(bottom = 44.dp)
          .testTag("chronos_architecture_guide_sheet")
      ) {
        // Plain, static, non-draggable visual indicator pill
        Box(
          modifier = Modifier
            .padding(vertical = 12.dp)
            .size(width = 44.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.25f))
            .align(Alignment.CenterHorizontally)
        )

        // ==============================================================
        // 1. THE EDITORIAL MASTHEAD (Newspaper Banner Header)
        // ==============================================================
        HorizontalDivider(thickness = 2.dp, color = Color(0xFF3B82F6)) // Cobalt Blue Rule
        Spacer(modifier = Modifier.height(3.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637)) // Hairline Inner Rule
        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(38.dp).testTag("dismiss_guide_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextPrimary
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Chronos User Guide",
              fontSize = 22.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Serif,
              letterSpacing = 0.5.sp,
              color = Color(0xFFF8FAFC)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "v2.7 • Quick Start",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              letterSpacing = 0.5.sp,
              color = Color(0xFF94A3B8)
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637))
        Spacer(modifier = Modifier.height(3.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637))

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 2. FRONT PAGE HEADLINE & LEAD SUMMARY
        // ==============================================================
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
            .border(BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.4f)), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "QUICK START GUIDE",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF60A5FA)
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "Your Daily Routine, Simply Organized",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Serif,
          lineHeight = 26.sp,
          color = Color(0xFFF1F5F9)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "Set fixed daily anchors, fit flexible tasks and split sessions around them, customize voice alerts, and review your focus history—all privately offline.",
          fontSize = 12.sp,
          fontStyle = FontStyle.Italic,
          color = Color(0xFF94A3B8),
          lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 3. SECTION 1: THE 7 DAILY ANCHORS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 01",
          title = "The 7 Daily Anchors",
          lead = "Fixed checkpoints that frame your day",
          icon = Icons.Default.Lock,
          accentColor = AnchorGradientStart
        ) {
          Text(
            text = "• Seven Anchors stay pinned in place under the Anchor category and never get pushed aside by regular tasks.\n" +
              "• Sleep (Slot 1) calculates bedtime backwards from your Slot 2 wake-up time, and marks your logical day boundary—overnight tasks stay smoothly attached to the same day until Sleep begins.\n" +
              "• Midday Anchor (Slot 3) includes an independent Friday Jumu'ah schedule without changing Saturday–Thursday.\n" +
              "• Break (Slot 5) automatically stretches across the gap between Slot 4 and Slot 6 (at least 15m).",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )

          Spacer(modifier = Modifier.height(12.dp))

          val anchor1 = anchors.find { it.slotNumber == 1 }
          val anchor2 = anchors.find { it.slotNumber == 2 }
          val anchor3 = anchors.find { it.slotNumber == 3 }
          val anchor4 = anchors.find { it.slotNumber == 4 }
          val anchor5 = anchors.find { it.slotNumber == 5 }
          val anchor6 = anchors.find { it.slotNumber == 6 }
          val anchor7 = anchors.find { it.slotNumber == 7 }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NewspaperAnchorRow(
              slot = 1,
              task = anchor1,
              defaultTitle = "Sleep",
              role = "Sleep window & logical day end • Bedtime adjusts backwards from Slot 2's wake-up time.",
              accent = SleepGradientStart
            )
            NewspaperAnchorRow(
              slot = 2,
              task = anchor2,
              defaultTitle = "Fajr",
              role = "Morning anchor • Sets the wake-up baseline for your Sleep window.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 3,
              task = anchor3,
              defaultTitle = "Dhuhr",
              role = "Midday anchor • Includes an independent Friday Jumu'ah schedule.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 4,
              task = anchor4,
              defaultTitle = "Asr",
              role = "Afternoon anchor • Marks the start boundary for your Break (Slot 5).",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 5,
              task = anchor5,
              defaultTitle = "Break",
              role = "Auto-scheduled break • Spans the space between Slot 4 and Slot 6.",
              accent = ElasticGradientStart
            )
            NewspaperAnchorRow(
              slot = 6,
              task = anchor6,
              defaultTitle = "Maghrib",
              role = "Evening anchor • Marks the end boundary for your Break (Slot 5).",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 7,
              task = anchor7,
              defaultTitle = "Isha",
              role = "Night anchor • Prepares your evening wind-down before Sleep.",
              accent = AnchorGradientStart
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 4. SECTION 2: TASKS, 0M REMINDERS & FLUID SPLITS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 02",
          title = "Tasks, 0m Reminders & Fluid Splits",
          lead = "Flexible scheduling with cooperative overflow rescue",
          icon = Icons.AutoMirrored.Filled.CallSplit,
          accentColor = Color(0xFF8B5CF6)
        ) {
          Text(
            text = "• Normal & Priority Tasks: Normal tasks glide cleanly into open gaps. Priority tasks hold their chosen time window; if a window gets tight, cooperative overflow rescue helps trim or shift neighbor gaps before moving tasks to Overflow.\n" +
              "• Flexibility & Rest Gap: Give tasks 0–30m flexibility so they can shorten slightly when needed, plus an optional 0–30m rest gap afterward.\n" +
              "• 0m Reminders: Zero-duration tasks fire at an exact minute without taking timeline space and can optionally auto-delete after 1–365 days.\n" +
              "• Fluid Split Twins & Confirmation: Link two sessions in a shared time pool so lengthening one trims the other down to its safety floor. Confirm new changes in a 3-button bar (Save, Discard, or Smart Auto-Place).",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 5. SECTION 3: TIMELINE GESTURES & ROUTINE CONTROLS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 03",
          title = "Timeline Gestures & Routine Controls",
          lead = "Adjust, reorder, park, or pause any session",
          icon = Icons.Default.SwapVert,
          accentColor = Color(0xFF38BDF8)
        ) {
          Text(
            text = "• Sideways Time Scrub: Drag a task left or right to slide its start time minute-by-minute while live gap pills show open space.\n" +
              "• Drag to Move or Swap: Drag vertically to reposition a task, or hold over the center of another timed card to swap both slots.\n" +
              "• Hold Tray: Drop any task into the top Hold tray to set it aside temporarily, then auto-place or restore it anytime.\n" +
              "• 3-Mode Pause & Trash: Pause tasks for Today, N Days, or Indefinitely in Engine without deleting them, or recover deleted tasks from Trash.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 6. SECTION 4: DYNAMIC VOICE STUDIO, AUTO DND & ANALYTICS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 04",
          title = "Dynamic Voice Studio, Auto DND & Focus Analytics",
          lead = "Clear spoken alerts, quiet focus, and full history",
          icon = Icons.Default.Star,
          accentColor = Color(0xFFF59E0B)
        ) {
          Text(
            text = "• Dynamic Voice Studio: Pick from 12 studio personas or any offline voice installed on your device (auto-switching across Bangla, English, and more). Tap play anytime to preview, and press Power or Volume keys to mute immediately.\n" +
              "• Auto Do Not Disturb: Timed tasks and anchors can enable Priority DND at start (or after a 0–25m delay) and restore normal sound when finished.\n" +
              "• Unlimited Focus Analytics: Rate completed sessions from 0% to 100% (editable for 24h, catch-up for 7 days). All focus ratings and completed sessions are kept permanently—tap any category to see per-task totals and date-by-date history.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 7. SECTION 5: BULK TERMINAL & STORAGE BACKUP
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 05",
          title = "Bulk Terminal & Storage Backup",
          lead = "Fast pipe-line editing and portable folder backups",
          icon = Icons.Default.Code,
          accentColor = Color(0xFF06B6D4)
        ) {
          Text(
            text = "• Pipe-Syntax Terminal: Add or edit routines in bulk using clean positional lines matching the manual form, with 4 quick-insert templates for 0m reminders, timed tasks, split twins, and anchors.\n" +
              "• Live Export & Smart Compact: Tap Backup in the Bulk Terminal to export your live routine as editable lines, or tap Compact on the Timeline to optimize tight gaps.\n" +
              "• Storage Folder Vault: Choose a Documents or Chronos folder in Automation Center to back up and restore your anchors, tasks, voice choice, and complete focus history across devices.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==============================================================
        // 8. EDITORIAL COLOPHON (Footer)
        // ==============================================================
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "CHRONOS ROUTINE SYSTEM v2.7 • 100% OFFLINE & PRIVATE",
          fontSize = 9.sp,
          fontFamily = FontFamily.Monospace,
          color = Color(0xFF64748B),
          textAlign = TextAlign.Center,
          lineHeight = 13.sp,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}

@Composable
private fun EditorialArticleCard(
  dispatchNumber: String,
  title: String,
  lead: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accentColor: Color,
  content: @Composable () -> Unit
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(16.dp)),
    color = Color(0xFF121620)
  ) {
    Column(
      modifier = Modifier
        .animateContentSize()
        .padding(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = dispatchNumber,
          fontSize = 10.sp,
          fontWeight = FontWeight.Black,
          fontFamily = FontFamily.Monospace,
          letterSpacing = 1.sp,
          color = accentColor
        )

        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = title,
        color = Color(0xFFF1F5F9),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif
      )

      Text(
        text = lead,
        color = Color(0xFF94A3B8),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
      )

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
      Spacer(modifier = Modifier.height(10.dp))

      content()
    }
  }
}

@Composable
private fun NewspaperAnchorRow(
  slot: Int,
  task: RoutineTask?,
  defaultTitle: String,
  role: String,
  accent: Color
) {
  val title = task?.title ?: defaultTitle
  val timeInfo = task?.let { "${it.formattedStartTime} → ${it.formattedEndTime} (${it.formattedDuration})" } ?: ""

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp)),
    color = Color(0xFF0F141E)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(26.dp)
          .clip(CircleShape)
          .background(accent),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = if (slot == 1) "🌙" else if (slot == 5) "🛡️" else "$slot",
          color = Color.White,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Slot $slot: $title",
            color = Color(0xFFF8FAFC),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
          )
          if (timeInfo.isNotBlank()) {
            Text(
              text = timeInfo,
              color = Color(0xFFA5B4FC),
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = role,
          color = Color(0xFF94A3B8),
          fontSize = 10.sp,
          lineHeight = 14.sp
        )
      }
    }
  }
}
