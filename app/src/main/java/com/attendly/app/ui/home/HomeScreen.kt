package com.attendly.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendly.app.data.Event
import com.attendly.app.ui.glass.ButtonKind
import com.attendly.app.ui.glass.EventOrb
import com.attendly.app.ui.glass.GlassButton
import com.attendly.app.ui.glass.GlassCard
import com.attendly.app.ui.glass.GlassDialog
import com.attendly.app.ui.glass.GlassTextField
import com.attendly.app.ui.glass.glass
import com.attendly.app.ui.theme.AppColors
import com.attendly.app.ui.theme.EventEmojis
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    events: List<Event>,
    onOpen: (Event) -> Unit,
    onCreate: (name: String, emoji: String, colorIndex: Int) -> Unit,
    onUpdate: (id: String, name: String, emoji: String, colorIndex: Int) -> Unit,
    onDelete: (Event) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Event?>(null) }
    var confirmDelete by remember { mutableStateOf<Event?>(null) }

    val today = remember { LocalDate.now() }
    val thisMonth = remember { YearMonth.now() }
    val monthTotal = events.sumOf { it.attendedIn(thisMonth).size }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(
                    Modifier
                        .statusBarsPadding()
                        .padding(top = 24.dp, bottom = 14.dp, start = 4.dp)
                ) {
                    Text(
                        today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.TextTertiary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Attendly", style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (events.isEmpty()) "Track every session, beautifully."
                        else "${events.size} ${if (events.size == 1) "event" else "events"} · $monthTotal ${if (monthTotal == 1) "session" else "sessions"} this month",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.TextSecondary,
                    )
                }
            }

            if (events.isEmpty()) {
                item(key = "empty") { EmptyState() }
            }

            items(events, key = { it.id }) { event ->
                EventCard(
                    event = event,
                    today = today,
                    onClick = { onOpen(event) },
                    onEdit = { editing = event },
                    onDelete = { confirmDelete = event },
                )
            }
        }

        GlassButton(
            text = "Create event",
            icon = Icons.Rounded.Add,
            kind = ButtonKind.Primary,
            onClick = { showCreate = true },
            height = 58.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 22.dp),
        )
    }

    if (showCreate) {
        EventEditorDialog(
            initial = null,
            onDismiss = { showCreate = false },
            onSave = { n, e, c ->
                onCreate(n, e, c)
                showCreate = false
            },
        )
    }
    editing?.let { ev ->
        EventEditorDialog(
            initial = ev,
            onDismiss = { editing = null },
            onSave = { n, e, c ->
                onUpdate(ev.id, n, e, c)
                editing = null
            },
        )
    }
    confirmDelete?.let { ev ->
        DeleteConfirmDialog(
            event = ev,
            onCancel = { confirmDelete = null },
            onDelete = {
                confirmDelete = null
                onDelete(ev)
            },
        )
    }
}

@Composable
private fun EmptyState() {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(28.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🗓️", fontSize = 44.sp)
            Spacer(Modifier.height(12.dp))
            Text("No events yet", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Create one for swimming, gym, music class – anything you attend.",
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EventCard(
    event: Event,
    today: LocalDate,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val color = AppColors.eventColor(event.colorIndex)
    val thisMonth = event.attendedIn(YearMonth.from(today)).size
    var menuOpen by remember { mutableStateOf(false) }

    // Liquid entrance
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 40f
            },
        onClick = onClick,
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EventOrb(event.emoji, color, 54.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(event.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(
                    "$thisMonth this month · ${event.totalAttended} total",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                )
                event.lastAttended?.let { last ->
                    Text(
                        "Last: " + last.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.TextTertiary,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = AppColors.TextSecondary)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(Color(0xFF161D2E)),
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = AppColors.DangerLight) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = AppColors.DangerLight) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        // Last 14 days strip
        Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (i in 13 downTo 0) {
                val d = today.minusDays(i.toLong())
                val marked = event.days[d]?.marked == true
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (marked) color else Color.White.copy(alpha = 0.08f))
                )
            }
        }
    }
}

/* -------------------------- dialogs -------------------------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventEditorDialog(
    initial: Event?,
    onDismiss: () -> Unit,
    onSave: (name: String, emoji: String, colorIndex: Int) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.emoji ?: EventEmojis.first()) }
    var colorIndex by remember { mutableIntStateOf(initial?.colorIndex ?: 0) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(300)
        runCatching { focus.requestFocus() }
    }
    val canSave = name.isNotBlank()

    GlassDialog(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EventOrb(emoji, AppColors.eventColor(colorIndex), 50.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(if (initial == null) "New event" else "Edit event", style = MaterialTheme.typography.headlineSmall)
                Text("Swimming, gym, guitar class…", style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(18.dp))
        GlassTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            placeholder = "Event name",
            focusRequester = focus,
            capitalization = KeyboardCapitalization.Words,
            onImeAction = { if (canSave) onSave(name.trim(), emoji, colorIndex) },
        )
        Spacer(Modifier.height(18.dp))
        Text("ICON", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EventEmojis.forEach { e ->
                val selected = e == emoji
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .then(
                            if (selected) Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.Accent.copy(alpha = 0.35f))
                                .border(1.dp, AppColors.AccentLight, RoundedCornerShape(14.dp))
                            else Modifier.glass(RoundedCornerShape(14.dp))
                        )
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { emoji = e },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(e, fontSize = 20.sp)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("COLOUR", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppColors.EventPalette.forEachIndexed { i, c ->
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .then(if (i == colorIndex) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(c)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { colorIndex = i },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Row {
            GlassButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            GlassButton(
                if (initial == null) "Create" else "Save",
                onClick = { onSave(name.trim(), emoji, colorIndex) },
                modifier = Modifier.weight(1f),
                kind = ButtonKind.Primary,
                enabled = canSave,
            )
        }
    }
}

@Composable
private fun DeleteConfirmDialog(event: Event, onCancel: () -> Unit, onDelete: () -> Unit) {
    GlassDialog(onDismiss = onCancel) {
        Box(
            Modifier
                .size(52.dp)
                .glass(CircleShape, tint = AppColors.Danger, strength = 1.6f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AppColors.DangerLight)
        }
        Spacer(Modifier.height(14.dp))
        Text("Delete “${event.name}”?", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        val parts = buildList {
            add("${event.totalAttended} attended ${if (event.totalAttended == 1) "day" else "days"}")
            add("${event.notesCount} ${if (event.notesCount == 1) "note" else "notes"}")
            add("${event.docs.size} ${if (event.docs.size == 1) "doc" else "docs"}")
        }
        Text(
            "This permanently removes ${parts.joinToString(", ")}. This can't be undone.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.TextSecondary,
        )
        Spacer(Modifier.height(22.dp))
        Row {
            GlassButton("Cancel", onClick = onCancel, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            GlassButton(
                "Delete",
                onClick = onDelete,
                modifier = Modifier.weight(1f),
                kind = ButtonKind.DangerFilled,
                icon = Icons.Rounded.DeleteOutline,
            )
        }
    }
}
