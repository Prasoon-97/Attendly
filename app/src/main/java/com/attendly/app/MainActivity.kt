package com.attendly.app

import android.app.Application
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.attendly.app.data.Repository
import com.attendly.app.ui.docs.DocsScreen
import com.attendly.app.ui.docs.ImageViewerScreen
import com.attendly.app.ui.event.EventScreen
import com.attendly.app.ui.glass.LiquidBackground
import com.attendly.app.ui.home.HomeScreen
import com.attendly.app.ui.theme.AppColors
import com.attendly.app.ui.theme.AttendlyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            AttendlyTheme {
                AttendlyApp()
            }
        }
    }
}

sealed interface Route {
    data object Home : Route
    data class EventPage(val eventId: String) : Route
    data class Docs(val eventId: String) : Route
    data class Viewer(val eventId: String, val docId: String) : Route
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo: Repository = Repository.get(app)
    val events = repo.events
    val stack = mutableStateListOf<Route>(Route.Home)

    fun push(route: Route) {
        stack.add(route)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}

@Composable
fun AttendlyApp(vm: AppViewModel = viewModel()) {
    val events by vm.events.collectAsState()
    val route = vm.stack.last()
    val depth = vm.stack.size

    BackHandler(enabled = depth > 1) { vm.pop() }

    val accentTarget = when (route) {
        is Route.EventPage -> events.firstOrNull { it.id == route.eventId }?.let { AppColors.eventColor(it.colorIndex) }
        is Route.Docs -> events.firstOrNull { it.id == route.eventId }?.let { AppColors.eventColor(it.colorIndex) }
        else -> null
    } ?: AppColors.Accent
    val accent by animateColorAsState(accentTarget, animationSpec = tween(700), label = "accent")

    Box(Modifier.fillMaxSize().background(AppColors.Bg)) {
        LiquidBackground(accent = accent)

        AnimatedContent(
            targetState = route to depth,
            contentKey = { it.first },
            transitionSpec = {
                val forward = targetState.second >= initialState.second
                if (forward) {
                    (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 380f, visibilityThreshold = IntOffset(1, 1))) { it / 4 } +
                        fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.97f))
                } else {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.97f)) togetherWith
                        (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
                }
            },
            label = "nav",
        ) { (r, _) ->
            when (r) {
                Route.Home -> HomeScreen(
                    events = events,
                    onOpen = { vm.push(Route.EventPage(it.id)) },
                    onCreate = { name, emoji, color -> vm.repo.createEvent(name, emoji, color) },
                    onUpdate = { id, name, emoji, color -> vm.repo.updateEvent(id, name, emoji, color) },
                    onDelete = { vm.repo.deleteEvent(it.id) },
                )

                is Route.EventPage -> {
                    val event = events.firstOrNull { it.id == r.eventId }
                    if (event == null) {
                        LaunchedEffect(Unit) { if (vm.stack.lastOrNull() == r) vm.pop() }
                    } else {
                        EventScreen(
                            event = event,
                            repo = vm.repo,
                            onBack = { vm.pop() },
                            onOpenDocs = { vm.push(Route.Docs(event.id)) },
                        )
                    }
                }

                is Route.Docs -> {
                    val event = events.firstOrNull { it.id == r.eventId }
                    if (event == null) {
                        LaunchedEffect(Unit) { if (vm.stack.lastOrNull() == r) vm.pop() }
                    } else {
                        DocsScreen(
                            event = event,
                            repo = vm.repo,
                            onBack = { vm.pop() },
                            onOpenImage = { doc -> vm.push(Route.Viewer(event.id, doc.id)) },
                        )
                    }
                }

                is Route.Viewer -> {
                    val event = events.firstOrNull { it.id == r.eventId }
                    val doc = event?.docs?.firstOrNull { it.id == r.docId }
                    if (event == null || doc == null) {
                        LaunchedEffect(Unit) { if (vm.stack.lastOrNull() == r) vm.pop() }
                    } else {
                        ImageViewerScreen(
                            event = event,
                            doc = doc,
                            repo = vm.repo,
                            onClose = { vm.pop() },
                        )
                    }
                }
            }
        }
    }
}
