package com.segrego.odpady.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.ui.calendar.CalendarScreen
import com.segrego.odpady.ui.home.HomeScreen
import com.segrego.odpady.ui.onboarding.OnboardingFlow
import com.segrego.odpady.ui.places.PlaceEditor
import com.segrego.odpady.ui.places.PlacesScreen
import com.segrego.odpady.ui.settings.SettingsScreen
import com.segrego.odpady.ui.theme.Seg
import com.segrego.odpady.ui.theme.SegregoTheme

@Composable
fun AppRoot(vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    SegregoTheme(settings.themeMode) {
        Surface(color = Seg.x.canvas, modifier = Modifier.fillMaxSize()) {
            if (!settings.onboardingDone || profiles.isEmpty()) {
                OnboardingFlow(vm)
            } else {
                MainShell(vm)
            }
        }
    }
}

@Composable
private fun MainShell(vm: AppViewModel) {
    val snackbarHost = remember { SnackbarHostState() }
    val message = vm.snackbar
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHost.showSnackbar(message)
            vm.snackbar = null
        }
    }
    BackHandler(enabled = vm.editor != null || vm.tab != Tab.HOME) {
        if (vm.editor != null) vm.editor = null else vm.tab = Tab.HOME
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = vm.tab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "tabs"
        ) { tab ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm)
                Tab.CALENDAR -> CalendarScreen(vm)
                Tab.PLACES -> PlacesScreen(vm)
                Tab.SETTINGS -> SettingsScreen(vm)
            }
        }

        FloatingBar(
            current = vm.tab,
            onSelect = { vm.tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 14.dp)
        )

        SnackbarHost(
            snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 96.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = Seg.x.ink,
                contentColor = if (Seg.x.dark) Color(0xFF111113) else Color.White
            )
        }

        AnimatedVisibility(
            visible = vm.editor != null,
            enter = slideInVertically { it / 3 } + fadeIn(),
            exit = slideOutVertically { it / 3 } + fadeOut()
        ) {
            val req = vm.editor
            Box(
                Modifier.fillMaxSize().background(Seg.x.canvas)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            ) {
                if (req != null) {
                    PlaceEditor(
                        vm = vm,
                        initial = req.profile,
                        onboarding = false,
                        onDone = { vm.editor = null },
                        onCancel = { vm.editor = null }
                    )
                }
            }
        }
    }
}

private data class BarItem(val tab: Tab, val label: String, val icon: ImageVector)

private val barItems = listOf(
    BarItem(Tab.HOME, "Start", Icons.Rounded.Home),
    BarItem(Tab.CALENDAR, "Kalendarz", Icons.Rounded.CalendarMonth),
    BarItem(Tab.PLACES, "Adresy", Icons.Rounded.Place),
    BarItem(Tab.SETTINGS, "Ustawienia", Icons.Rounded.Tune)
)

@Composable
private fun FloatingBar(current: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val x = Seg.x
    val barBg = if (x.dark) Color(0xFF232327) else Color(0xFF111113)
    Row(
        modifier
            .shadow(18.dp, RoundedCornerShape(50), spotColor = Color(0x66000000))
            .clip(RoundedCornerShape(50))
            .background(barBg)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (item in barItems) {
            val selected = item.tab == current
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Color.White else Color.Transparent)
                    .clickable { onSelect(item.tab) }
                    .padding(horizontal = if (selected) 16.dp else 14.dp, vertical = 12.dp)
                    .animateContentSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    item.icon, item.label,
                    tint = if (selected) Color(0xFF111113) else Color(0xFFB9B9C2),
                    modifier = Modifier.size(22.dp)
                )
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Text(item.label, color = Color(0xFF111113), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
