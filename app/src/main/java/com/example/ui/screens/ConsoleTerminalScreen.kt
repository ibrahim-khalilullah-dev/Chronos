package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.example.engine.ConsoleParseResult
import com.example.engine.ConsoleParser
import com.example.model.RoutineTask
import com.example.ui.theme.DangerRed
import com.example.ui.theme.OneUiBorder
import com.example.ui.theme.OneUiSurfaceElevated
import com.example.ui.theme.OneUiSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsoleTerminalScreen(
  anchors: List<RoutineTask>,
  dynamicTasks: List<RoutineTask> = emptyList(),
  sleepDurationMinutes: Int = 360,
  bufferMinutes: Int = 0,
  onApplyTasks: (tasks: List<RoutineTask>, replaceAll: Boolean, parsedAnchors: List<RoutineTask>, backupSleepMinutes: Int?, backupBufferMinutes: Int?) -> Unit,
  onBack: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val clipboardManager = LocalClipboardManager.current
  BackHandler { onBack() }

  // Starts clean and empty with no preloaded dummy tasks
  var consoleTextFieldValue by remember {
    mutableStateOf(TextFieldValue(ConsoleParser.DEFAULT_CONSOLE_TEMPLATE))
  }
  val consoleText = consoleTextFieldValue.text

  // 1-Click Copy feedback state
  var showCopiedFeedback by remember { mutableStateOf(false) }
  LaunchedEffect(showCopiedFeedback) {
    if (showCopiedFeedback) {
      delay(2000)
      showCopiedFeedback = false
    }
  }

  // Debounced parsing (250ms) offloaded to Dispatchers.Default to eliminate typing latency
  var parseResult by remember {
    mutableStateOf(ConsoleParser.parse(consoleText))
  }
  LaunchedEffect(consoleText) {
    delay(250)
    val parsed = withContext(Dispatchers.Default) {
      ConsoleParser.parse(consoleText)
    }
    parseResult = parsed
  }

  // Error accordion & grammar guide collapsed/expanded state
  var isErrorAccordionExpanded by remember { mutableStateOf(true) }
  var isGrammarExpanded by remember { mutableStateOf(false) }

  // Metrics derivation
  val totalTasksCount = parseResult.validTasks.size + parseResult.parsedAnchors.size
  val anchorsCount = parseResult.parsedAnchors.size
  val priorityCount = parseResult.validTasks.count { it.isHighPriority }
  val syntaxErrors = parseResult.errorCount
  val isSyntaxValid = syntaxErrors == 0 && totalTasksCount > 0

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(Color.Transparent)
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(20.dp)
  ) {
    // Header Bar with Back Button & Interactive Backup Button
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onBack()
          },
          modifier = Modifier.size(38.dp).testTag("terminal_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to Timeline",
            tint = TextPrimary
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
          Text(
            text = "Bulk Terminal Console",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
          )
          Text(
            text = "Power-user pipe editor & schedule engine",
            fontSize = 11.sp,
            color = TextSecondary
          )
        }
      }

      // Interactive Header "Backup" Button
      Surface(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          val template = ConsoleParser.generateRoutineScript(
            anchors = anchors,
            dynamicTasks = dynamicTasks,
            sleepMinutes = sleepDurationMinutes,
            bufferMinutes = bufferMinutes
          )
          consoleTextFieldValue = TextFieldValue(template, TextRange(template.length))
        },
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .testTag("terminal_header_backup_button")
          .testTag("quick_copy_template_button"),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF080A0F),
        border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.6f))
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.ContentPaste,
            contentDescription = "Load Backup",
            tint = Color(0xFF06B6D4),
            modifier = Modifier.size(13.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "Backup",
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF06B6D4),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // ==============================================================
    // 1. ACTIVE METRICS ROW: ONE UI DIAGNOSTICS CARD
    // ==============================================================
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .border(BorderStroke(1.dp, OneUiBorder), RoundedCornerShape(16.dp))
        .testTag("terminal_active_metrics_card"),
      color = OneUiSurfaceElevated
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Metric 1: Total Tasks
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          Text(
            text = "$totalTasksCount",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF38BDF8)
          )
          Text(
            text = "Total Tasks",
            fontSize = 10.sp,
            color = TextSecondary,
            fontWeight = FontWeight.Medium
          )
        }

        Box(modifier = Modifier.width(1.dp).height(24.dp).background(OneUiBorder))

        // Metric 2: Anchors
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          Text(
            text = "$anchorsCount",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFA78BFA)
          )
          Text(
            text = "Anchors",
            fontSize = 10.sp,
            color = TextSecondary,
            fontWeight = FontWeight.Medium
          )
        }

        Box(modifier = Modifier.width(1.dp).height(24.dp).background(OneUiBorder))

        // Metric 3: Priority
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          Text(
            text = "$priorityCount",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFF59E0B)
          )
          Text(
            text = "Priority",
            fontSize = 10.sp,
            color = TextSecondary,
            fontWeight = FontWeight.Medium
          )
        }

        Box(modifier = Modifier.width(1.dp).height(24.dp).background(OneUiBorder))

        // Metric 4: Syntax Status
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          Text(
            text = if (syntaxErrors > 0) "$syntaxErrors Err" else if (totalTasksCount > 0) "Valid" else "Empty",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (syntaxErrors > 0) DangerRed else if (totalTasksCount > 0) Color(0xFF10B981) else TextTertiary
          )
          Text(
            text = "Syntax",
            fontSize = 10.sp,
            color = TextSecondary,
            fontWeight = FontWeight.Medium
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // ==============================================================
    // 2. COLLAPSIBLE 1-2-3 CLI GRAMMAR GUIDE (Default Collapsed)
    // ==============================================================
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .border(BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.35f)), RoundedCornerShape(14.dp))
        .testTag("compact_syntax_format_banner"),
      color = OneUiSurfaceElevated
    ) {
      Column(
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              isGrammarExpanded = !isGrammarExpanded
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("toggle_cli_grammar_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Code,
              contentDescription = null,
              tint = Color(0xFF06B6D4),
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "CLI GRAMMAR GUIDE (v2.6)",
              color = Color(0xFF67E8F9),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace
            )
          }
          Icon(
            imageVector = if (isGrammarExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (isGrammarExpanded) "Collapse Grammar Guide" else "Expand Grammar Guide",
            tint = Color(0xFF67E8F9),
            modifier = Modifier.size(18.dp)
          )
        }

        AnimatedVisibility(visible = isGrammarExpanded) {
          Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = "1. 0m REMINDER: [Priority] | [Category] | Title | Start Time | [Start Voice] | [Notification (Y/N)] | [Auto Delete Days (Y/N or 1..365)] | [Days]",
              color = Color(0xFFCBD5E1),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              lineHeight = 14.sp
            )
            Text(
              text = "2. TIMED TASK: [Priority] | [Category] | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]",
              color = Color(0xFFCBD5E1),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              lineHeight = 14.sp
            )
            Text(
              text = "3. SPLIT: [Priority] | Split | [Category] | Total Duration | S1 Title | S1 Start Time | S1 Duration | [S1 Safety] | [S1 Start Voice] | [S1 End Voice] | S2 Title | S2 Start Time | [S2 Safety] | [S2 Start Voice] | [S2 End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]",
              color = Color(0xFFCBD5E1),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              lineHeight = 14.sp
            )
            Text(
              text = "4. ANCHOR: Anchor | 1 | Title | Target Sleep | ... • Anchor | Slot | Title | Start Time | Duration | ... • Anchor | 3 | Friday | Title | Start Time | Duration | ... • Anchor | 5 | Title | [Start Voice] | [End Voice] | [Notif (Y/N)] | [Auto DND] | [Days]",
              color = Color(0xFFCBD5E1),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              lineHeight = 14.sp
            )
            Text(
              text = "Prefixes: Anchor (a..anchor), Split (s..split), Friday (f/fri/friday) • Notif (Y/N) • 0m Notif defaults to N • Days (D, Sat,Sun, NONE on Slot 5) • Silent modifiers (Vol=, P1Vol=, P2Vol=, Pause=).",
              color = Color(0xFF67E8F9),
              fontFamily = FontFamily.Monospace,
              fontSize = 10.sp,
              lineHeight = 14.sp
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Action Bar: 1-Click Copy & Clear Buttons (Shown only when editor has text)
    if (consoleText.isNotBlank()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // 1-Click Copy Button
        OutlinedButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            clipboardManager.setText(AnnotatedString(consoleText))
            showCopiedFeedback = true
          },
          modifier = Modifier.testTag("copy_console_button"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.5f)),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF06B6D4).copy(alpha = 0.08f)
          )
        ) {
          Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = "Copy Script",
            modifier = Modifier.size(14.dp),
            tint = Color(0xFF06B6D4)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = if (showCopiedFeedback) "Copied! ✓" else "Copy",
            color = Color(0xFF06B6D4),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          )
        }

        // Clear Button
        OutlinedButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            consoleTextFieldValue = TextFieldValue("", TextRange.Zero)
          },
          modifier = Modifier.testTag("clear_console_button"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, OneUiBorder)
        ) {
          Icon(
            imageVector = Icons.Default.Clear,
            contentDescription = "Clear Console",
            modifier = Modifier.size(14.dp),
            tint = TextSecondary
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Clear", color = TextSecondary, fontSize = 11.sp)
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }

    // Quick-Insert Snippet & Tag Chips
    val insertTemplateLine: (String) -> Unit = { template ->
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      val cur = consoleTextFieldValue.text
      val cursor = consoleTextFieldValue.selection.start.coerceIn(0, cur.length)
      val prefixNeedsNewline = cursor > 0 && cur[cursor - 1] != '\n'
      val suffixNeedsNewline = cursor < cur.length && cur[cursor] != '\n'
      val snippet = buildString {
        if (prefixNeedsNewline) append('\n')
        append(template)
        if (suffixNeedsNewline) append('\n')
      }
      val newText = cur.substring(0, cursor) + snippet + cur.substring(cursor)
      val endPos = cursor + (if (prefixNeedsNewline) 1 else 0) + template.length
      consoleTextFieldValue = TextFieldValue(newText, TextRange(endPos))
    }

    val directQuickInsertChips = remember {
      listOf(
        Triple(
          "quick_insert_zero_duration",
          "0m Reminder",
          "[Priority] | [Category] | Title | Start Time | [Start Voice] | [Notification (Y/N)] | [Auto Delete Days (Y/N or 1..365)] | [Days]"
        ),
        Triple(
          "quick_insert_duration",
          "Timed Task",
          "[Priority] | [Category] | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]"
        ),
        Triple(
          "quick_insert_split",
          "Split",
          "[Priority] | Split | [Category] | Total Duration | S1 Title | S1 Start Time | S1 Duration | [S1 Safety] | [S1 Start Voice] | [S1 End Voice] | S2 Title | S2 Start Time | [S2 Safety] | [S2 Start Voice] | [S2 End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]"
        )
      )
    }

    data class AnchorTemplateOption(
      val testTag: String,
      val title: String,
      val subtitle: String,
      val accentColor: Color,
      val icon: androidx.compose.ui.graphics.vector.ImageVector,
      val payload: String
    )

    val anchorMenuTemplates = remember {
      listOf(
        AnchorTemplateOption(
          testTag = "quick_insert_anchor_regular",
          title = "Regular Anchor",
          subtitle = "Slots 2, 4, 6, 7 • Fixed timing",
          accentColor = Color(0xFF38BDF8),
          icon = Icons.Default.Anchor,
          payload = "Anchor | Slot (2, 4, 6, 7) | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND (Y/N or mins)]"
        ),
        AnchorTemplateOption(
          testTag = "quick_insert_anchor_slot3",
          title = "Slot 3 (Sat–Thu & Fri)",
          subtitle = "Includes Friday Jumu'ah schedule",
          accentColor = Color(0xFF10B981),
          icon = Icons.Default.Event,
          payload = "Anchor | 3 | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND (Y/N or mins)]\nAnchor | 3 | Friday | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND (Y/N or mins)]"
        ),
        AnchorTemplateOption(
          testTag = "quick_insert_anchor_break",
          title = "Break Auto-Span",
          subtitle = "Slot 5 • Fills Slot 4 → Slot 6",
          accentColor = Color(0xFFF59E0B),
          icon = Icons.Default.LocalCafe,
          payload = "Anchor | 5 | Title | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]"
        ),
        AnchorTemplateOption(
          testTag = "quick_insert_anchor_sleep",
          title = "Sleep Recovery",
          subtitle = "Slot 1 • Reverse from Slot 2",
          accentColor = Color(0xFFA78BFA),
          icon = Icons.Default.Bedtime,
          payload = "Anchor | 1 | Title | Target Sleep | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND (Y/N or mins)]"
        )
      )
    }
    var showAnchorTemplateMenu by remember { mutableStateOf(false) }

    LazyRow(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 8.dp)
        .testTag("terminal_quick_insert_row"),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      items(directQuickInsertChips, key = { it.first }) { (tagId, label, payload) ->
        Surface(
          onClick = { insertTemplateLine(payload) },
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF101827),
          border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.38f)),
          modifier = Modifier.testTag(tagId)
        ) {
          Text(
            text = label,
            color = Color(0xFF67E8F9),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
          )
        }
      }

      item(key = "quick_insert_anchor") {
        Box {
          Surface(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showAnchorTemplateMenu = true
            },
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF101827),
            border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.55f)),
            modifier = Modifier.testTag("quick_insert_anchor")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Anchor",
                color = Color(0xFF93C5FD),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
              )
              Spacer(modifier = Modifier.width(3.dp))
              Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = "Choose Anchor Template",
                tint = Color(0xFF93C5FD),
                modifier = Modifier.size(14.dp)
              )
            }
          }
          DropdownMenu(
            expanded = showAnchorTemplateMenu,
            onDismissRequest = { showAnchorTemplateMenu = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color(0xFF0E1422),
            border = BorderStroke(1.dp, Color(0xFF26334D))
          ) {
            anchorMenuTemplates.forEachIndexed { idx, option ->
              DropdownMenuItem(
                text = {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(option.accentColor.copy(alpha = 0.16f)),
                      contentAlignment = Alignment.Center
                    ) {
                      Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = option.accentColor,
                        modifier = Modifier.size(15.dp)
                      )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                      Text(
                        text = option.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                      )
                      Text(
                        text = option.subtitle,
                        color = TextSecondary,
                        fontSize = 11.sp
                      )
                    }
                  }
                },
                modifier = Modifier.testTag(option.testTag),
                onClick = {
                  showAnchorTemplateMenu = false
                  insertTemplateLine(option.payload)
                }
              )
              if (idx < anchorMenuTemplates.lastIndex) {
                HorizontalDivider(
                  color = Color(0xFF1E293B),
                  modifier = Modifier.padding(horizontal = 12.dp)
                )
              }
            }
          }
        }
      }
    }

    // ==============================================================
    // 3. ULTRA-SPACIOUS OBSIDIAN CODE STUDIO (Clean Monospace Text)
    // ==============================================================
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(18.dp)),
      color = Color(0xFF121620)
    ) {
      Column(modifier = Modifier.padding(10.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Obsidian Terminal Studio",
            color = Color(0xFF67E8F9),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
          )
          Text(
            text = "${consoleText.lines().count { it.isNotBlank() }} active line(s)",
            color = TextTertiary,
            fontSize = 11.sp
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Inline Ghost Syntax Prediction Bar
        val cursorPos = consoleTextFieldValue.selection.start.coerceIn(0, consoleText.length)
        val lineStart = if (cursorPos == 0) 0 else consoleText.lastIndexOf('\n', cursorPos - 1).let { if (it < 0) 0 else it + 1 }
        val lineEnd = consoleText.indexOf('\n', cursorPos).let { if (it < 0) consoleText.length else it }
        val currentLine = consoleText.substring(lineStart, lineEnd)
        val syntaxPrediction = remember(currentLine) { ConsoleParser.getSyntaxPrediction(currentLine) }

        AnimatedVisibility(visible = syntaxPrediction != null) {
          syntaxPrediction?.let { prediction ->
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val newText = consoleText.substring(0, lineEnd) + prediction + consoleText.substring(lineEnd)
                val newCursor = lineEnd + prediction.length
                consoleTextFieldValue = TextFieldValue(newText, TextRange(newCursor))
              },
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("ghost_syntax_prediction_bar"),
              shape = RoundedCornerShape(10.dp),
              color = Color(0xFF0A1424),
              border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.45f))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "TAB/TAP ↳",
                  color = Color(0xFF06B6D4),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = prediction,
                  color = Color(0xFF94A3B8),
                  fontFamily = FontFamily.Monospace,
                  fontSize = 11.sp,
                  maxLines = 1
                )
              }
            }
          }
        }

        val taskLineOffsets = remember(consoleText) {
          val entries = mutableListOf<Pair<Int, Int>>()
          var taskCounter = 0
          var offset = 0
          val rawLines = consoleText.split('\n')
          rawLines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("//")) {
              taskCounter++
              entries.add(taskCounter to offset)
            }
            offset += rawLine.length + 1
          }
          entries
        }
        var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121620))
            .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
          // Compact Task-Based Gutter (18dp wide, Y-aligned to visual start of each task line)
          Box(
            modifier = Modifier
              .width(18.dp)
              .padding(end = 4.dp),
            contentAlignment = Alignment.TopEnd
          ) {
            val layout = textLayoutResult
            if (layout != null && layout.layoutInput.text.text == consoleText) {
              taskLineOffsets.forEach { (taskNum, charOffset) ->
                if (charOffset <= layout.layoutInput.text.length) {
                  val visualLine = layout.getLineForOffset(charOffset)
                  val topPx = layout.getLineTop(visualLine)
                  Text(
                    text = "$taskNum",
                    color = Color(0xFF475569),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier
                      .offset { IntOffset(0, topPx.roundToInt()) }
                      .testTag("console_gutter_task_$taskNum")
                  )
                }
              }
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 540.dp)
          ) {
            if (consoleText.isEmpty()) {
              Text(
                text = "# Enter 0m reminders, timed tasks, Split twins, or Anchor slots...\n# Example: P | Studying | Deep Focus | 9:00 AM | 1:20 | Focus time | Done | 10 | 5 | Y | 5 | D\n# Example: Eating | Take Vitamins | 8:00 AM | 0 | Take vitamins | Y | 7 | D\n# Tap 'Backup' in header to export your live schedule.",
                color = TextTertiary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 20.sp
              )
            }
            BasicTextField(
              value = consoleTextFieldValue,
              onValueChange = { consoleTextFieldValue = it },
              onTextLayout = { textLayoutResult = it },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 540.dp)
                .testTag("console_text_input"),
              textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = Color(0xFFF8FAFC)
              ),
              cursorBrush = SolidColor(Color(0xFF06B6D4))
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // ==============================================================
    // 4. ERROR ACCORDION (Collapsible Diagnostic Panel)
    // ==============================================================
    if (syntaxErrors > 0) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .border(BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)), RoundedCornerShape(14.dp))
          .testTag("syntax_error_accordion"),
        color = Color(0xFF1C1318)
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { isErrorAccordionExpanded = !isErrorAccordionExpanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "$syntaxErrors Syntax Error(s) Detected",
                color = DangerRed,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
            }
            Icon(
              imageVector = if (isErrorAccordionExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = if (isErrorAccordionExpanded) "Collapse" else "Expand",
              tint = DangerRed,
              modifier = Modifier.size(20.dp)
            )
          }

          AnimatedVisibility(visible = isErrorAccordionExpanded) {
            Column(
              modifier = Modifier.padding(top = 10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              parseResult.diagnostics.filter { !it.isValid }.forEach { diag ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(8.dp),
                  color = Color.Black.copy(alpha = 0.3f),
                  border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.25f))
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                  ) {
                    Text(
                      text = "Line ${diag.lineNumber}: ",
                      color = DangerRed,
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp,
                      fontFamily = FontFamily.Monospace
                    )
                    Text(
                      text = diag.errorMessage ?: "Invalid syntax format",
                      color = Color(0xFFE2E8F0),
                      fontSize = 11.sp
                    )
                  }
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }

    // ==============================================================
    // 5. DUAL SCHEDULE ACTION BUTTONS (Append & Replace)
    // ==============================================================
    val isProcessEnabled = isSyntaxValid

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // 1. [ Append to Schedule ] (Cyan/Indigo theme)
      Surface(
        modifier = Modifier
          .weight(1f)
          .height(54.dp)
          .clip(RoundedCornerShape(16.dp))
          .then(
            if (isProcessEnabled) {
              Modifier.clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onApplyTasks(
                  parseResult.validTasks,
                  false,
                  parseResult.parsedAnchors,
                  parseResult.backupSleepMinutes,
                  parseResult.backupBufferMinutes
                )
              }
            } else Modifier
          )
          .testTag("append_to_schedule_button")
          .testTag("apply_console_tasks_button"),
        color = if (isProcessEnabled) Color.Transparent else OneUiSurfaceElevated,
        shape = RoundedCornerShape(16.dp)
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              if (isProcessEnabled) Brush.horizontalGradient(listOf(Color(0xFF06B6D4), Color(0xFF6366F1)))
              else Brush.linearGradient(listOf(OneUiSurfaceElevated, OneUiSurfaceElevated))
            ),
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Add,
              contentDescription = null,
              tint = if (isProcessEnabled) Color.White else TextTertiary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isProcessEnabled) "Append (${parseResult.successCount})" else "Append Tasks",
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = if (isProcessEnabled) Color.White else TextTertiary
            )
          }
        }
      }

      // 2. [ Replace Dynamic Tasks ] (Warning Amber/Destructive tone)
      Surface(
        modifier = Modifier
          .weight(1f)
          .height(54.dp)
          .clip(RoundedCornerShape(16.dp))
          .then(
            if (isProcessEnabled) {
              Modifier.clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onApplyTasks(
                  parseResult.validTasks,
                  true,
                  parseResult.parsedAnchors,
                  parseResult.backupSleepMinutes,
                  parseResult.backupBufferMinutes
                )
              }
            } else Modifier
          )
          .testTag("replace_dynamic_tasks_button"),
        color = if (isProcessEnabled) Color.Transparent else OneUiSurfaceElevated,
        shape = RoundedCornerShape(16.dp)
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              if (isProcessEnabled) Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFEF4444)))
              else Brush.linearGradient(listOf(OneUiSurfaceElevated, OneUiSurfaceElevated))
            ),
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = null,
              tint = if (isProcessEnabled) Color.White else TextTertiary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isProcessEnabled) "Replace (${parseResult.successCount})" else "Replace All",
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
              color = if (isProcessEnabled) Color.White else TextTertiary
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(32.dp))
  }
}
