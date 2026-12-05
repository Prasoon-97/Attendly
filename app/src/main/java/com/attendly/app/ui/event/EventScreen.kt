package com.attendly.app.ui.event

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendly.app.data.CalendarRange
import com.attendly.app.data.Event
import com.attendly.app.data.Repository
import com.attendly.app.report.PdfReport
import com.attendly.app.ui.common.rememberFileSaver
import com.attendly.app.ui.glass.ButtonKind
import com.attendly.app.ui.glass.EventOrb
import com.attendly.app.ui.glass.GlassActionSheet
import com.attendly.app.ui.glass.GlassButton
import com.attendly.app.ui.glass.GlassCard
import com.attendly.app.ui.glass.GlassChip
import com.attendly.app.ui.glass.GlassDialog
import com.attendly.app.ui.glass.GlassIconButton
import com.attendly.app.ui.glass.GlassTextField
import com.attendly.app.ui.glass.MonthYearWheels
import com.attendly.app.ui.glass.SheetAction
import com.attendly.app.ui.glass.glass
import com.attendly.app.ui.theme.AppColors
import com.attendly.app.util.FileUtils
import com.attendly.app.util.Thumbs
import com.attendly.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun EventScreen(
    event: Event,
    repo: Repository,
    onBack: () -> Unit,
    onOpenDocs: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val accent = AppColors.eventColor(event.colorIndex)

    val pagerState = rememberPagerState(
        initialPage = CalendarRange.pageOf(CalendarRange.clamp(YearMonth.from(today))),
    ) { CalendarRange.MONTH_COUNT }
    val month = CalendarRange.monthAt(pagerState.currentPage)

    // ----- note bubble state -----
    var bubbleDate by remember { mutableStateOf<LocalDate?>(null) }
    val bubbleAnim = remember { Animatable(0f) }
    // Layout coordinates of the calendar box and of every composed day cell
    // (plain holders, not state: reading them never needs a recomposition).
    val cellCoords = remember { HashMap<LocalDate, LayoutCoordinates>() }
    val containerCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    fun openBubble(date: LocalDate) {
        bubbleDate = date
        scope.launch {
            bubbleAnim.snapTo(0f)
            bubbleAnim.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }

    fun closeBubble() {
        scope.launch {
            bubbleAnim.animateTo(0f, tween(150))
            bubbleDate = null
        }
    }

    // Close the bubble when the month changes.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { if (bubbleDate != null) closeBubble() }
    }

    // ----- dialogs -----
    var noteEditorFor by remember { mutableStateOf<LocalDate?>(null) }
    var actionsFor by remember { mutableStateOf<LocalDate?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var reportFile by remember { mutableStateOf<File?>(null) }
    var generating by remember { mutableStateOf(false) }

    val attended = event.attendedIn(month)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // ---------- top bar ----------
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Spacer(Modifier.width(12.dp))
                EventOrb(event.emoji, accent, 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(event.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${event.totalAttended} ${if (event.totalAttended == 1) "session" else "sessions"} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextSecondary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                GlassButton(
                    text = if (event.docs.isEmpty()) "Docs" else "Docs · ${event.docs.size}",
                    onClick = onOpenDocs,
                    icon = Icons.Rounded.Folder,
                    height = 42.dp,
                )
            }

            Spacer(Modifier.height(18.dp))

            // ---------- calendar ----------
            Box(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { containerCoords[0] = it }
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                ) {
                    MonthHeader(
                        month = month,
                        canPrev = pagerState.currentPage > 0,
                        canNext = pagerState.currentPage < CalendarRange.MONTH_COUNT - 1,
                        onPrev = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
                        onNext = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(CalendarRange.MONTH_COUNT - 1)) } },
                        onPick = { showMonthPicker = true },
                    )
                    Spacer(Modifier.height(14.dp))
                    WeekdayRow()
                    Spacer(Modifier.height(6.dp))
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth().height(CellHeight * 6),
                    ) { page ->
                        MonthGrid(
                            month = CalendarRange.monthAt(page),
                            days = event.days,
                            today = today,
                            onTap = { date ->
                                if (bubbleDate != null && bubbleDate != date) closeBubble()
                                if (event.days[date]?.marked != true) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repo.mark(event.id, date)
                                }
                            },
                            onDoubleTap = { date ->
                                val entry = event.days[date]
                                when {
                                    entry?.hasNote != true -> noteEditorFor = date
                                    bubbleDate == date -> closeBubble()
                                    else -> openBubble(date)
                                }
                            },
                            onLongPress = { date ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (bubbleDate != null) closeBubble()
                                actionsFor = date
                            },
                            onCellPositioned = { date, c -> cellCoords[date] = c },
                        )
                    }
                }

                val bDate = bubbleDate
                val note = bDate?.let { event.days[it]?.note }
                val anchor = bDate?.let { d ->
                    val box = containerCoords[0]
                    val cell = cellCoords[d]
                    if (box != null && cell != null && box.isAttached && cell.isAttached) {
                        box.localBoundingBoxOf(cell, clipBounds = false)
                    } else {
                        null
                    }
                }
                if (bDate != null && note != null && anchor != null) {
                    NoteBubbleOverlay(
                        anchor = anchor,
                        text = note,
                        progress = { bubbleAnim.value },
                        onClick = { noteEditorFor = bDate },
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "Tap to mark  ·  Double-tap for a note  ·  Hold for options",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextTertiary,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            // ---------- attended this month ----------
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "ATTENDED · " + month.month.getDisplayName(JTextStyle.FULL, Locale.getDefault()).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.TextTertiary,
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedContent(
                                targetState = attended.size,
                                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith fadeOut() },
                                label = "count",
                            ) { n ->
                                Text("$n", fontSize = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp)
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (attended.size == 1) "day" else "days",
                                style = MaterialTheme.typography.bodyLarge,
                                color = AppColors.TextSecondary,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 10.dp)) {
                        Text("${month.year} total", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
                        Text("${event.attendedInYear(month.year)}", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (attended.isEmpty()) {
                    Text(
                        "No sessions marked this month yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.TextTertiary,
                    )
                } else {
                    val chipFmt = remember { DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()) }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attended.forEach { d ->
                            val hasNote = event.days[d]?.hasNote == true
                            GlassChip(
                                text = d.format(chipFmt),
                                onClick = if (hasNote) ({ openBubble(d) }) else null,
                                leading = {
                                    Box(
                                        Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (hasNote) AppColors.Danger else AppColors.Accent)
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            GlassButton(
                text = if (generating) "Creating report…" else "Create report",
                onClick = { showReport = true },
                icon = Icons.Rounded.PictureAsPdf,
                kind = ButtonKind.Primary,
                enabled = !generating,
                height = 56.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    // ============ dialogs ============

    noteEditorFor?.let { date ->
        val existing = event.days[date]?.note
        NoteEditorDialog(
            date = date,
            initial = existing.orEmpty(),
            isNew = existing.isNullOrBlank(),
            onDismiss = { noteEditorFor = null },
            onSave = { text ->
                val wasEmpty = existing.isNullOrBlank()
                repo.setNote(event.id, date, text)
                noteEditorFor = null
                if (text.isBlank()) {
                    if (bubbleDate == date) closeBubble()
                } else if (wasEmpty || bubbleDate != date) {
                    openBubble(date) // first open after creating a note
                }
            },
            onDelete = {
                repo.setNote(event.id, date, null)
                noteEditorFor = null
                if (bubbleDate == date) closeBubble()
            },
        )
    }

    actionsFor?.let { date ->
        val entry = event.days[date]
        val actions = buildList {
            if (entry?.marked == true) {
                add(SheetAction("Remove marking", Icons.Rounded.RemoveCircleOutline, destructive = true) { repo.unmark(event.id, date) })
            } else {
                add(SheetAction("Mark as attended", Icons.Rounded.CheckCircle) { repo.mark(event.id, date) })
            }
            if (entry?.hasNote == true) {
                add(SheetAction("Edit note", Icons.Rounded.EditNote) { noteEditorFor = date })
                add(SheetAction("Remove note", Icons.Rounded.DeleteOutline, destructive = true) {
                    repo.setNote(event.id, date, null)
                    if (bubbleDate == date) closeBubble()
                })
            } else {
                add(SheetAction("Add note", Icons.Rounded.EditNote) { noteEditorFor = date })
            }
        }
        GlassActionSheet(
            title = date.format(longDate),
            subtitle = when {
                entry?.marked == true && entry.hasNote -> "Attended · has a note"
                entry?.marked == true -> "Attended"
                entry?.hasNote == true -> "Has a note"
                else -> "Not marked"
            },
            actions = actions,
            onDismiss = { actionsFor = null },
        )
    }

    if (showMonthPicker) {
        MonthPickerDialog(
            initial = month,
            onDismiss = { showMonthPicker = false },
            onPick = { ym ->
                showMonthPicker = false
                scope.launch { pagerState.animateScrollToPage(CalendarRange.pageOf(ym)) }
            },
        )
    }

    if (showReport) {
        ReportRangeDialog(
            event = event,
            current = month,
            onDismiss = { showReport = false },
            onGenerate = { from, to ->
                showReport = false
                generating = true
                scope.launch {
                    val file = withContext(Dispatchers.IO) {
                        runCatching { PdfReport.generate(context, event, from, to) }.getOrNull()
                    }
                    generating = false
                    if (file != null) reportFile = file else context.toast("Couldn't create the report")
                }
            },
        )
    }

    reportFile?.let { file ->
        ReportReadyDialog(file = file, onDismiss = { reportFile = null })
    }
}

/* ---------------------------------------------------------------- */

@Composable
private fun NoteEditorDialog(
    date: LocalDate,
    initial: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        runCatching { focus.requestFocus() }
    }
    GlassDialog(onDismiss = onDismiss) {
        Text(if (isNew) "ADD NOTE" else "EDIT NOTE", style = MaterialTheme.typography.labelMedium, color = AppColors.AccentLight)
        Spacer(Modifier.height(4.dp))
        Text(date.format(longDate), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(14.dp))
        GlassTextField(
            value = text,
            onValueChange = { text = it.take(500) },
            placeholder = "e.g. 20 laps, coach said work on breathing",
            singleLine = false,
            minLines = 3,
            focusRequester = focus,
            imeAction = androidx.compose.ui.text.input.ImeAction.Default,
        )
        Spacer(Modifier.height(18.dp))
        Row {
            if (!isNew) {
                GlassIconButton(Icons.Rounded.DeleteOutline, "Delete note", onDelete, size = 52.dp, tint = AppColors.DangerLight)
                Spacer(Modifier.width(10.dp))
            }
            GlassButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            GlassButton(
                "Save",
                onClick = { onSave(text) },
                modifier = Modifier.weight(1f),
                kind = ButtonKind.Primary,
                enabled = text.isNotBlank() || !isNew,
            )
        }
    }
}

@Composable
private fun MonthPickerDialog(initial: YearMonth, onDismiss: () -> Unit, onPick: (YearMonth) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    GlassDialog(onDismiss = onDismiss) {
        Text("Jump to month", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text("2026 – 2036", style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary)
        Spacer(Modifier.height(14.dp))
        MonthYearWheels(value = value, onChange = { value = it })
        Spacer(Modifier.height(18.dp))
        Row {
            GlassButton(
                "Today",
                onClick = { onPick(CalendarRange.clamp(YearMonth.now())) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            GlassButton("Go", onClick = { onPick(value) }, modifier = Modifier.weight(1f), kind = ButtonKind.Primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportRangeDialog(
    event: Event,
    current: YearMonth,
    onDismiss: () -> Unit,
    onGenerate: (YearMonth, YearMonth) -> Unit,
) {
    var from by remember { mutableStateOf(current) }
    var to by remember { mutableStateOf(current) }
    val a = if (from <= to) from else to
    val b = if (from <= to) to else from
    val monthsCount = (b.year - a.year) * 12 + (b.monthValue - a.monthValue) + 1
    val daysInRange = event.days.count { (d, e) -> e.marked && YearMonth.from(d) >= a && YearMonth.from(d) <= b }

    GlassDialog(onDismiss = onDismiss) {
        Text("Attendance report", style = MaterialTheme.typography.headlineSmall)
        Text("Pick the months to include in the PDF", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
        Spacer(Modifier.height(14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("This month", onClick = { from = current; to = current })
            GlassChip("Last 3 months", onClick = { from = CalendarRange.clamp(current.minusMonths(2)); to = current })
            GlassChip("Last 6 months", onClick = { from = CalendarRange.clamp(current.minusMonths(5)); to = current })
            GlassChip("Whole ${current.year}", onClick = { from = YearMonth.of(current.year, 1); to = YearMonth.of(current.year, 12) })
        }
        Spacer(Modifier.height(16.dp))
        Text("FROM", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.height(6.dp))
        MonthYearWheels(value = from, onChange = { from = it }, visibleCount = 3)
        Spacer(Modifier.height(12.dp))
        Text("TO", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.height(6.dp))
        MonthYearWheels(value = to, onChange = { to = it }, visibleCount = 3)
        Spacer(Modifier.height(14.dp))
        Text(
            "$monthsCount ${if (monthsCount == 1) "month" else "months"} · $daysInRange ${if (daysInRange == 1) "day" else "days"} attended",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.AccentLight,
        )
        Spacer(Modifier.height(16.dp))
        Row {
            GlassButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            GlassButton(
                "Create PDF",
                onClick = { onGenerate(a, b) },
                modifier = Modifier.weight(1.3f),
                kind = ButtonKind.Primary,
                icon = Icons.Rounded.PictureAsPdf,
            )
        }
    }
}

@Composable
private fun ReportReadyDialog(file: File, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val save = rememberFileSaver()
    val px = with(LocalDensity.current) { 320.dp.roundToPx() }
    val preview: Bitmap? = produceState<Bitmap?>(initialValue = null, file) {
        value = Thumbs.load(file, "application/pdf", px)
    }.value

    GlassDialog(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppColors.AccentLight)
            Spacer(Modifier.width(8.dp))
            Text("Report ready", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(4.dp))
        Text(file.name, style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.25f)
                .glass(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Report preview",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White),
                )
            } else {
                CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = AppColors.AccentLight, strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassButton(
            "Download PDF",
            onClick = { save(file, file.name, "application/pdf") },
            modifier = Modifier.fillMaxWidth(),
            kind = ButtonKind.Primary,
            icon = Icons.Rounded.Download,
        )
        Spacer(Modifier.height(10.dp))
        Row {
            GlassButton(
                "Share",
                onClick = { FileUtils.share(context, file, "application/pdf", "Share report") },
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Share,
            )
            Spacer(Modifier.width(10.dp))
            GlassButton(
                "Open",
                onClick = { FileUtils.open(context, file, "application/pdf") },
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.OpenInNew,
            )
        }
    }
}
