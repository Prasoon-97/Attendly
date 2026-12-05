package com.attendly.app.ui.glass

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.attendly.app.ui.theme.AppColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/* ------------------------------------------------------------------ */
/*  Liquid background: slow-moving light blobs behind the glass        */
/* ------------------------------------------------------------------ */

@Composable
fun LiquidBackground(modifier: Modifier = Modifier, accent: Color = AppColors.Accent) {
    val transition = rememberInfiniteTransition(label = "liquid")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 28000, easing = LinearEasing)),
        label = "phase",
    )
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(AppColors.BgTop, AppColors.Bg, AppColors.Bg)))
        val w = size.width
        val h = size.height
        val r = max(w, h)
        if (r <= 0f) return@Canvas

        fun blob(cx: Float, cy: Float, radius: Float, color: Color) {
            if (radius <= 0f) return
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, color.copy(alpha = 0f)),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }

        blob(w * (0.18f + 0.14f * sin(phase)), h * (0.10f + 0.05f * cos(phase)), r * 0.55f, accent.copy(alpha = 0.34f))
        blob(w * (0.92f + 0.08f * cos(phase + 1f)), h * (0.38f + 0.07f * sin(2 * phase)), r * 0.45f, Color(0xFF7C3AED).copy(alpha = 0.20f))
        blob(w * (0.28f + 0.16f * sin(phase + 2.4f)), h * (0.88f + 0.04f * cos(phase + 1.3f)), r * 0.50f, Color(0xFF06B6D4).copy(alpha = 0.16f))
    }
}

/* ------------------------------------------------------------------ */
/*  Glass surface                                                      */
/* ------------------------------------------------------------------ */

/**
 * Frosted "liquid glass" surface: translucent fill, specular sheen,
 * and a light-catching gradient rim.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color.White,
    base: Color = Color.Transparent,
    strength: Float = 1f,
): Modifier = this
    .clip(shape)
    .background(base)
    .background(
        Brush.linearGradient(
            colors = listOf(
                tint.copy(alpha = 0.14f * strength),
                tint.copy(alpha = 0.05f * strength),
                tint.copy(alpha = 0.08f * strength),
            ),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    )
    .drawBehind {
        if (size.minDimension > 0f) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f * strength), Color.Transparent),
                    center = Offset(size.width * 0.18f, 0f),
                    radius = size.maxDimension * 0.75f,
                )
            )
        }
    }
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f * strength),
                Color.White.copy(alpha = 0.06f * strength),
                Color.White.copy(alpha = 0.20f * strength),
            ),
            start = Offset.Zero,
            end = Offset.Infinite,
        ),
        shape = shape,
    )

/** Springy "liquid" squish while pressed. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.95f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
        label = "press",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickable = if (onClick != null) {
        Modifier
            .pressScale(interaction, 0.97f)
            .glass(shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    } else {
        Modifier.glass(shape)
    }
    Column(
        modifier = modifier
            .then(clickable)
            .padding(contentPadding),
        content = content,
    )
}

/* ------------------------------------------------------------------ */
/*  Buttons                                                            */
/* ------------------------------------------------------------------ */

enum class ButtonKind { Primary, Secondary, Danger, DangerFilled }

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: ButtonKind = ButtonKind.Secondary,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(percent = 50)
    val surface = when (kind) {
        ButtonKind.Primary -> Modifier
            .shadow(if (enabled) 16.dp else 0.dp, shape, ambientColor = AppColors.Accent, spotColor = AppColors.Accent)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF79A9FF), Color(0xFF3B7BFF), Color(0xFF1D4ED8))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.05f))), shape)

        ButtonKind.DangerFilled -> Modifier
            .shadow(if (enabled) 16.dp else 0.dp, shape, ambientColor = AppColors.Danger, spotColor = AppColors.Danger)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFF7B73), Color(0xFFE5342A))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f))), shape)

        ButtonKind.Danger -> Modifier.glass(shape, tint = AppColors.Danger, strength = 1.3f)
        ButtonKind.Secondary -> Modifier.glass(shape)
    }
    val contentColor = when (kind) {
        ButtonKind.Primary, ButtonKind.DangerFilled -> Color.White
        ButtonKind.Danger -> AppColors.DangerLight
        ButtonKind.Secondary -> AppColors.Text
    }
    Row(
        modifier = modifier
            .height(height)
            .pressScale(interaction)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .then(surface)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = AppColors.Text,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(interaction, 0.86f)
            .graphicsLayer { alpha = if (enabled) 1f else 0.3f }
            .glass(CircleShape)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** Small selectable glass pill (presets, date chips…). */
@Composable
fun GlassChip(
    text: String,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(percent = 50)
    val base = if (selected) {
        Modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF5B93FF), Color(0xFF2563EB))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f))), shape)
    } else {
        Modifier.glass(shape)
    }
    Row(
        modifier = modifier
            .pressScale(interaction, 0.92f)
            .then(base)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else AppColors.Text,
        )
    }
}

/* ------------------------------------------------------------------ */
/*  Text field                                                         */
/* ------------------------------------------------------------------ */

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    focusRequester: FocusRequester? = null,
    imeAction: ImeAction = ImeAction.Done,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    onImeAction: () -> Unit = {},
) {
    val focusMod = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .then(focusMod)
            .glass(RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AppColors.Text),
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        cursorBrush = SolidColor(AppColors.AccentLight),
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = imeAction),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = AppColors.TextTertiary)
                }
                inner()
            }
        },
    )
}

/* ------------------------------------------------------------------ */
/*  Dialogs & sheets                                                   */
/* ------------------------------------------------------------------ */

/** Real frosted blur of the app behind dialogs (Android 12+ devices that support it). */
@Composable
fun BlurBehindWindow(radius: Int = 60, dim: Float = 0.45f) {
    val view = LocalView.current
    LaunchedEffect(Unit) {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
        window.setDimAmount(dim)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            val attrs = window.attributes
            attrs.blurBehindRadius = radius
            window.attributes = attrs
        }
    }
}

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BlurBehindWindow()
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f)) }
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val s = 0.88f + 0.12f * appear.value
                    scaleX = s
                    scaleY = s
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .glass(RoundedCornerShape(32.dp), base = AppColors.DialogBase)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            content = content,
        )
    }
}

data class SheetAction(
    val label: String,
    val icon: ImageVector? = null,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** iOS-style glass action sheet that rises from the bottom. */
@Composable
fun GlassActionSheet(
    title: String?,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BlurBehindWindow(dim = 0.35f)
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 400f)) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = (1f - appear.value) * 260.dp.toPx()
                        alpha = appear.value.coerceIn(0f, 1f)
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp), base = AppColors.DialogBase)) {
                    if (title != null) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                title,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AppColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subtitle != null) {
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.TextTertiary, textAlign = TextAlign.Center)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    }
                    actions.forEachIndexed { i, action ->
                        if (i > 0) HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                        val color = if (action.destructive) AppColors.DangerLight else AppColors.Text
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable {
                                    onDismiss()
                                    action.onClick()
                                }
                                .padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (action.icon != null) {
                                Icon(action.icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(action.label, color = color, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .glass(RoundedCornerShape(22.dp), base = AppColors.DialogBase)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", style = MaterialTheme.typography.titleMedium, color = AppColors.AccentLight)
                }
            }
        }
    }
}

/** Circular glowing badge used for event icons. */
@Composable
fun EventOrb(emoji: String, color: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .shadow(size / 4, CircleShape, ambientColor = color, spotColor = color)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.45f), color.copy(alpha = 0.25f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.05f))), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = (size.value * 0.44f).sp)
    }
}
