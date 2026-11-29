package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.model.RoutineTask
import com.example.model.TaskType
import com.example.model.WorkloadTier

// One UI Deep AMOLED Dark Palette
val OneUiBackground = Color(0xFF0B0E14)
val OneUiSurface = Color(0xFF131822)
val OneUiSurfaceElevated = Color(0xFF1C2230)
val OneUiSurfaceHigh = Color(0xFF252C3D)
val OneUiBorder = Color(0x1AFFFFFF) // 10% white border

// Accent Gradients
val SleepGradientStart = Color(0xFF1E1B4B)
val SleepGradientEnd = Color(0xFF312E81)
val SleepBrush = Brush.linearGradient(listOf(SleepGradientStart, SleepGradientEnd))

val AnchorGradientStart = Color(0xFF4F46E5)
val AnchorGradientEnd = Color(0xFF7C3AED)
val AnchorBrush = Brush.linearGradient(listOf(AnchorGradientStart, AnchorGradientEnd))

val ElasticGradientStart = Color(0xFFF59E0B)
val ElasticGradientEnd = Color(0xFFEF4444)
val ElasticBrush = Brush.linearGradient(listOf(ElasticGradientStart, ElasticGradientEnd))

val DynamicGradientStart = Color(0xFF06B6D4)
val DynamicGradientEnd = Color(0xFF10B981)
val DynamicBrush = Brush.linearGradient(listOf(DynamicGradientStart, DynamicGradientEnd))

val OverflowGradientStart = Color(0xFF334155)
val OverflowGradientEnd = Color(0xFF475569)
val OverflowBrush = Brush.linearGradient(listOf(OverflowGradientStart, OverflowGradientEnd))

fun gradientBrushWithAlpha(start: Color, end: Color, alpha: Float): Brush =
  Brush.linearGradient(listOf(start.copy(alpha = alpha), end.copy(alpha = alpha)))

val DynamicSubtleBrush = gradientBrushWithAlpha(DynamicGradientStart, DynamicGradientEnd, 0.20f)
val OverflowSubtleBrush = gradientBrushWithAlpha(OverflowGradientStart, OverflowGradientEnd, 0.35f)

// 5-Type Dynamic Card Gradients & Borders (Sky-Indigo, Violet-Cyan, Amber-Rose)
val ZeroReminderGradientStart = Color(0xFF0EA5E9)
val ZeroReminderGradientEnd = Color(0xFF6366F1)
val ZeroReminderSubtleBrush = gradientBrushWithAlpha(ZeroReminderGradientStart, ZeroReminderGradientEnd, 0.16f)
val ZeroReminderBorderColor = Color(0xFF38BDF8).copy(alpha = 0.34f)

val FluidTwinGradientStart = Color(0xFF8B5CF6)
val FluidTwinGradientEnd = Color(0xFF06B6D4)
val FluidTwinSubtleBrush = gradientBrushWithAlpha(FluidTwinGradientStart, FluidTwinGradientEnd, 0.16f)
val FluidTwinBorderColor = Color(0xFFA78BFA).copy(alpha = 0.36f)

val HighPriorityGradientStart = Color(0xFFF43F5E)
val HighPriorityGradientEnd = Color(0xFF10B981)
val HighPrioritySubtleBrush = Brush.linearGradient(
  0.0f to Color(0xFFF43F5E).copy(alpha = 0.14f),
  0.48f to Color(0xFF06B6D4).copy(alpha = 0.08f),
  1.0f to Color(0xFF10B981).copy(alpha = 0.18f)
)
val HighPriorityBorderColor = Color(0xFFFB7185).copy(alpha = 0.28f)
val HighPriorityBorderBrush = Brush.linearGradient(
  0.0f to Color(0xFFFB7185).copy(alpha = 0.34f),
  0.50f to Color(0xFF334155).copy(alpha = 0.24f),
  1.0f to Color(0xFF10B981).copy(alpha = 0.32f)
)

// Ultra-Soft AMOLED Global Background Gradients (fade cleanly into pure #0B0E14 by 0.28f)
private val NoWorkBackgroundBrush = Brush.verticalGradient(
  0.0f to Color(0xFF0D1017),
  0.28f to Color(0xFF0B0E14),
  1.0f to Color(0xFF0B0E14)
)
private val LowWorkloadBackgroundBrush = Brush.verticalGradient(
  0.0f to Color(0xFF0C1315),
  0.28f to Color(0xFF0B0E14),
  1.0f to Color(0xFF0B0E14)
)
private val ModerateWorkloadBackgroundBrush = Brush.verticalGradient(
  0.0f to Color(0xFF0E1019),
  0.28f to Color(0xFF0B0E14),
  1.0f to Color(0xFF0B0E14)
)
private val HeavyWorkloadBackgroundBrush = Brush.verticalGradient(
  0.0f to Color(0xFF140E12),
  0.28f to Color(0xFF0B0E14),
  1.0f to Color(0xFF0B0E14)
)

fun workloadBackgroundBrush(tier: WorkloadTier): Brush = when (tier) {
  WorkloadTier.NO_WORK -> NoWorkBackgroundBrush
  WorkloadTier.LOW -> LowWorkloadBackgroundBrush
  WorkloadTier.MODERATE -> ModerateWorkloadBackgroundBrush
  WorkloadTier.HEAVY -> HeavyWorkloadBackgroundBrush
}

fun workloadAccentColor(tier: WorkloadTier): Color = when (tier) {
  WorkloadTier.NO_WORK -> Color(0xFF64748B)
  WorkloadTier.LOW -> Color(0xFF34D399)
  WorkloadTier.MODERATE -> Color(0xFF818CF8)
  WorkloadTier.HEAVY -> Color(0xFFE8799A)
}

// Semantic Colors
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextTertiary = Color(0xFF64748B)

val SuccessGreen = Color(0xFF10B981)
val WarningAmber = Color(0xFFF59E0B)
val DangerRed = Color(0xFFEF4444)
val PurpleAccent = Color(0xFFA855F7)
val CyanAccent = Color(0xFF06B6D4)
val BlueAccent = Color(0xFF3B82F6)

@Immutable
data class DomainStyle(
  val id: String,
  val icon: String,
  val title: String,
  val analyticsName: String,
  val defaultTaskName: String,
  val accentColor: Color
) {
  fun containerColor(selected: Boolean = false): Color =
    lerp(Color(0xFF0B0E14), accentColor, if (selected) 0.38f else 0.24f)

  fun borderColor(selected: Boolean = false): Color =
    accentColor.copy(alpha = if (selected) 0.95f else 0.55f)

  fun textColor(selected: Boolean = false): Color =
    lerp(accentColor, Color.White, if (selected) 0.50f else 0.36f)
}

fun ratingScaleAccentColor(pct: Int): Color = when {
  pct <= 0 -> Color(0xFFF43F5E)
  pct <= 25 -> Color(0xFFF97316)
  pct <= 50 -> Color(0xFFF59E0B)
  pct <= 75 -> Color(0xFF0EA5E9)
  else -> Color(0xFF10B981)
}

fun ratingPillContainerColor(pct: Int, highlighted: Boolean): Color =
  lerp(Color(0xFF0B0E14), ratingScaleAccentColor(pct), if (highlighted) 0.38f else 0.22f)

fun ratingPillBrush(pct: Int, highlighted: Boolean): Brush {
  val accent = ratingScaleAccentColor(pct)
  return if (highlighted) {
    Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.10f)))
  } else {
    Brush.linearGradient(listOf(accent.copy(alpha = 0.12f), accent.copy(alpha = 0.04f)))
  }
}

fun ratingPillBorderColor(pct: Int, highlighted: Boolean): Color =
  ratingScaleAccentColor(pct).copy(alpha = if (highlighted) 0.72f else 0.28f)

fun ratingPillTextColor(pct: Int, highlighted: Boolean): Color =
  lerp(ratingScaleAccentColor(pct), Color.White, if (highlighted) 0.62f else 0.48f)

object RoutineDomainPalette {
  val domains: List<DomainStyle> = listOf(
    DomainStyle("general", "⚡", "General", "General", "Routine Task", Color(0xFF06B6D4)),
    DomainStyle("break", "☕", "Break", "Rest & Break", "Coffee Break", Color(0xFFF97316)),
    DomainStyle("commuting", "🚗", "Commuting", "Commute & Transit", "Commute & Travel", Color(0xFF64748B)),
    DomainStyle("eating", "🍴", "Eating", "Nutrition & Meals", "Meal & Nutrition", Color(0xFFF59E0B)),
    DomainStyle("family", "🏠", "Home & Family", "Home & Family", "Family & Home Care", Color(0xFFEC4899)),
    DomainStyle("internet", "🖥️", "Internet", "Web & Research", "Web & Research", Color(0xFF8B5CF6)),
    DomainStyle("goals", "🎯", "Personal Goals", "Personal Goals", "Personal Goal Sprint", Color(0xFFA855F7)),
    DomainStyle("reading", "📖", "Reading", "Deep Reading", "Deep Reading", Color(0xFF14B8A6)),
    DomainStyle("relationship", "❤️", "Relationship", "Relationships", "Quality Connection", Color(0xFFF43F5E)),
    DomainStyle("sleep", "☁️", "Sleep", "Sleep Recovery", "Power Nap", Color(0xFF6366F1)),
    DomainStyle("studying", "👓", "Studying", "Deep Study", "Focused Study", Color(0xFF0EA5E9)),
    DomainStyle("training", "🏃", "Training", "Fitness & Health", "Workout & Training", Color(0xFF10B981)),
    DomainStyle("tv", "📺", "TV", "Leisure & Media", "Screen & Entertainment", Color(0xFF6B7280)),
    DomainStyle("work", "💼", "Work", "Productive Work", "Productive Work Sprint", Color(0xFF3B82F6))
  )

  val anchorElastic = DomainStyle("anchor_elastic", "🛡️", "Elastic Buffer", "Elastic Buffer", "Break", Color(0xFF8B5CF6))
  val anchorStandard = DomainStyle("anchor_standard", "⚓", "Anchor Pillar", "Anchor Pillar", "Anchor", Color(0xFF3B82F6))

  private val byId: Map<String, DomainStyle> = (domains + anchorElastic + anchorStandard).associateBy { it.id }

  fun forId(rawId: String?): DomainStyle {
    val key = rawId?.trim()?.lowercase().orEmpty()
    return byId[key] ?: byId.getValue("general")
  }

  fun forTask(task: RoutineTask): DomainStyle {
    if (task.type == TaskType.ANCHOR_SLEEP || task.slotNumber == 1) {
      return forId("sleep")
    }
    if (task.type == TaskType.ANCHOR_ELASTIC || task.slotNumber == 5) {
      return anchorElastic
    }
    if (task.type == TaskType.ANCHOR_STANDARD) {
      return anchorStandard
    }
    return forId(task.category)
  }
}

