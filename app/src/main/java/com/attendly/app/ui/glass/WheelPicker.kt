package com.attendly.app.ui.glass

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendly.app.data.CalendarRange
import com.attendly.app.ui.theme.AppColors
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.abs

/** iOS-style scroll wheel with a glass selection lens. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleCount: Int = 5,
    itemHeight: Dp = 40.dp,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }
    val latestOnSelected by rememberUpdatedState(onSelected)

    val centerIndex by remember {
        derivedStateOf {
            val extra = if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
            (state.firstVisibleItemIndex + extra).coerceIn(0, (options.size - 1).coerceAtLeast(0))
        }
    }

    // Report the value once the wheel settles.
    LaunchedEffect(state.isScrollInProgress) {
        if (!state.isScrollInProgress && centerIndex != selectedIndex) latestOnSelected(centerIndex)
    }
    // Follow external changes (presets, "Today" button...).
    LaunchedEffect(selectedIndex) {
        if (!state.isScrollInProgress && selectedIndex != centerIndex && selectedIndex in options.indices) {
            state.animateScrollToItem(selectedIndex)
        }
    }

    Box(modifier.height(itemHeight * visibleCount), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .glass(RoundedCornerShape(14.dp))
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight * (visibleCount / 2)),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(count = options.size) { i ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .graphicsLayer {
                            val d = abs(i - centerIndex)
                            alpha = when (d) {
                                0 -> 1f
                                1 -> 0.5f
                                else -> 0.22f
                            }
                            val s = if (d == 0) 1f else 0.9f
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        options[i],
                        color = AppColors.Text,
                        fontSize = 18.sp,
                        fontWeight = if (i == centerIndex) FontWeight.SemiBold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

private val monthNames: List<String> =
    Month.values().map { it.getDisplayName(JTextStyle.FULL, Locale.getDefault()) }

private val yearNames: List<String> = CalendarRange.years.map { it.toString() }

/** Month + year wheels limited to 2026 – 2036. */
@Composable
fun MonthYearWheels(
    value: YearMonth,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    visibleCount: Int = 5,
) {
    val latest by rememberUpdatedState(value)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        WheelPicker(
            options = monthNames,
            selectedIndex = value.monthValue - 1,
            onSelected = { i -> onChange(YearMonth.of(latest.year, i + 1)) },
            modifier = Modifier.weight(1.4f),
            visibleCount = visibleCount,
        )
        Spacer(Modifier.width(10.dp))
        WheelPicker(
            options = yearNames,
            selectedIndex = value.year - CalendarRange.MIN_YEAR,
            onSelected = { i -> onChange(YearMonth.of(CalendarRange.MIN_YEAR + i, latest.monthValue)) },
            modifier = Modifier.weight(1f),
            visibleCount = visibleCount,
        )
    }
}
