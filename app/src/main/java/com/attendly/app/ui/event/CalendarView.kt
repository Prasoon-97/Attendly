package com.attendly.app.ui.event

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.attendly.app.data.DayEntry
import com.attendly.app.ui.glass.GlassIconButton
import com.attendly.app.ui.theme.AppColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

val CellHeight = 48.dp

@Composable
fun MonthHeader(
    month: YearMonth,
    canPrev: Boolean,
    canNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onPick() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInVertically { h -> h * dir / 2 } + fadeIn()) togetherWith
                        (slideOutVertically { h -> -h * dir / 2 } + fadeOut()) using
                        SizeTransform(clip = false)
                },
                label = "monthHeader",
            ) { ym ->
                Column {
                    Text(
                        ym.year.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold),
                        color = AppColors.AccentLight,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            ym.month.getDisplayName(JTextStyle.FULL, Locale.getDefault()),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.ExpandMore, contentDescription = "Choose month", tint = AppColors.TextSecondary)
                    }
                }
            }
        }
        GlassIconButton(Icons.Rounded.ChevronLeft, "Previous month", onPrev, size = 40.dp, enabled = canPrev)
        Spacer(Modifier.width(8.dp))
        GlassIconButton(Icons.Rounded.ChevronRight, "Next month", onNext, size = 40.dp, enabled = canNext)
    }
}

/** Sunday-first week, as on most Indian wall calendars. */
private val weekOrder = listOf(
    DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
)

@Composable
fun WeekdayRow() {
    Row(Modifier.fillMaxWidth()) {
        weekOrder.forEach { d ->
            Text(
                d.getDisplayName(JTextStyle.SHORT, Locale.getDefault()).uppercase(),
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = if (d == DayOfWeek.SUNDAY) AppColors.DangerLight.copy(alpha = 0.7f) else AppColors.TextTertiary,
            )
        }
    }
}

@Composable
fun MonthGrid(
    month: YearMonth,
    days: Map<LocalDate, DayEntry>,
    today: LocalDate,
    onTap: (LocalDate) -> Unit,
    onDoubleTap: (LocalDate) -> Unit,
    onLongPress: (LocalDate) -> Unit,
    onCellPositioned: (LocalDate, LayoutCoordinates) -> Unit,
) {
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value % 7 // Sunday -> 0
    val length = month.lengthOfMonth()
    Column(Modifier.fillMaxSize()) {
        for (row in 0 until 6) {
            Row(Modifier.fillMaxWidth().height(CellHeight)) {
                for (col in 0 until 7) {
                    val dayNum = row * 7 + col - lead + 1
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..length) {
                            val date = month.atDay(dayNum)
                            DayCell(
                                date = date,
                                entry = days[date],
                                isToday = date == today,
                                onTap = onTap,
                                onDoubleTap = onDoubleTap,
                                onLongPress = onLongPress,
                                onPositioned = onCellPositioned,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    entry: DayEntry?,
    isToday: Boolean,
    onTap: (LocalDate) -> Unit,
    onDoubleTap: (LocalDate) -> Unit,
    onLongPress: (LocalDate) -> Unit,
    onPositioned: (LocalDate, LayoutCoordinates) -> Unit,
) {
    val marked = entry?.marked == true
    val hasNote = entry?.hasNote == true
    val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY

    val markProgress by animateFloatAsState(
        targetValue = if (marked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 520f),
        label = "mark",
    )
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 650f),
        label = "cellPress",
    )
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val longPress by rememberUpdatedState(onLongPress)
    val positioned by rememberUpdatedState(onPositioned)

    Box(
        modifier = Modifier
            .size(42.dp)
            .onGloballyPositioned { coords ->
                positioned(date, coords)
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .pointerInput(date) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { tap(date) },
                    onDoubleTap = { doubleTap(date) },
                    onLongPress = { longPress(date) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isToday && markProgress < 0.5f) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(2.dp)
                    .border(1.5.dp, AppColors.AccentLight.copy(alpha = 0.85f), CircleShape)
            )
        }
        if (markProgress > 0.01f) {
            // Liquid-glass blue drop
            Box(
                Modifier
                    .matchParentSize()
                    .padding(2.dp)
                    .graphicsLayer {
                        scaleX = markProgress
                        scaleY = markProgress
                        alpha = markProgress.coerceIn(0f, 1f)
                    }
                    .shadow(10.dp, CircleShape, ambientColor = AppColors.Accent, spotColor = AppColors.Accent)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF8CBBFF), Color(0xFF3577FF), Color(0xFF1D4ED8))))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.05f))), CircleShape)
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .fillMaxWidth(0.55f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)))
                )
            }
        }
        Text(
            date.dayOfMonth.toString(),
            color = when {
                marked -> Color.White
                isSunday -> AppColors.DangerLight.copy(alpha = 0.85f)
                else -> AppColors.Text
            },
            fontSize = 15.sp,
            fontWeight = if (marked || isToday) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (hasNote) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 2.dp)
                    .size(9.dp)
                    .shadow(4.dp, CircleShape, ambientColor = AppColors.Danger, spotColor = AppColors.Danger)
                    .clip(CircleShape)
                    .background(AppColors.Danger)
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
        }
    }
}

/**
 * Chat-style glass bubble that floats above the anchored date.
 * [anchor] is in the coordinate space of the overlay's parent box.
 */
@Composable
fun NoteBubbleOverlay(
    anchor: Rect,
    text: String,
    progress: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bubbleTop = Color(0xF22B4378)
    val bubbleBottom = Color(0xF2172440)
    val shape = RoundedCornerShape(18.dp)
    Layout(
        modifier = modifier,
        content = {
            Box(
                Modifier
                    .widthIn(max = 240.dp)
                    .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(Brush.verticalGradient(listOf(bubbleTop, bubbleBottom)))
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.06f))), shape)
                    .clickable { onClick() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    Text("NOTE", style = MaterialTheme.typography.labelSmall, color = AppColors.AccentLight)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Canvas(Modifier.size(width = 18.dp, height = 9.dp)) {
                val p = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                }
                drawPath(p, bubbleBottom)
            }
        },
    ) { measurables, constraints ->
        val margin = 6.dp.roundToPx()
        val maxW = max(0, constraints.maxWidth - margin * 2)
        val body = measurables[0].measure(Constraints(maxWidth = maxW))
        val tail = measurables[1].measure(Constraints())
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        layout(w, h) {
            val cx = anchor.center.x
            val x = (cx - body.width / 2f).roundToInt().coerceIn(margin, max(margin, w - body.width - margin))
            val tailY = (anchor.top - tail.height + 3.dp.toPx()).roundToInt()
            val bodyY = tailY - body.height + 1
            val p = progress()
            val pivotX = if (body.width > 0) ((cx - x) / body.width).coerceIn(0f, 1f) else 0.5f
            body.placeWithLayer(x, bodyY) {
                val s = 0.5f + 0.5f * p
                scaleX = s
                scaleY = s
                alpha = p.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(pivotX, 1f)
            }
            tail.placeWithLayer((cx - tail.width / 2f).roundToInt(), tailY) {
                alpha = p.coerceIn(0f, 1f)
                scaleY = p.coerceIn(0f, 1.2f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
        }
    }
}
