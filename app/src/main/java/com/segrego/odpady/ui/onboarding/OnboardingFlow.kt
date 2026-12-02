package com.segrego.odpady.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.ui.AppViewModel
import com.segrego.odpady.ui.components.PillButton
import com.segrego.odpady.ui.components.SegCard
import com.segrego.odpady.ui.components.WasteTile
import com.segrego.odpady.ui.places.PlaceEditor
import com.segrego.odpady.ui.theme.Seg

@Composable
fun OnboardingFlow(vm: AppViewModel) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(if (profiles.isEmpty()) 0 else 2) }

    BackHandler(enabled = step > 0) { step-- }

    AnimatedContent(
        targetState = step,
        transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith fadeOut() },
        label = "onboarding"
    ) { s ->
        when (s) {
            0 -> Welcome { step = 1 }
            1 -> PlaceEditor(
                vm = vm,
                initial = null,
                onboarding = true,
                onDone = { step = 2 },
                onCancel = { step = 0 }
            )
            else -> RemindersStep(vm)
        }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val float = rememberInfiniteTransition(label = "float")
    val dy by float.animateFloat(-6f, 6f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "dy")

    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        // kolaż kafelków
        BoxWithConstraints(Modifier.fillMaxWidth().height(230.dp)) {
            val usable = maxWidth - 84.dp
            val tiles = listOf(
                Triple(WasteType.PAPER, 0.04f to 0.10f, -8f),
                Triple(WasteType.GLASS, 0.78f to 0.02f, 9f),
                Triple(WasteType.PLASTIC_METAL, 0.40f to 0.28f, -4f),
                Triple(WasteType.BIO_KITCHEN, 0.00f to 0.85f, 6f),
                Triple(WasteType.MIXED, 0.86f to 0.70f, -10f),
                Triple(WasteType.CHRISTMAS_TREE, 0.46f to 0.95f, 4f)
            )
            tiles.forEachIndexed { i, (t, pos, rot) ->
                Box(
                    Modifier
                        .offset(x = usable * pos.first, y = (pos.second * 130).dp + (if (i % 2 == 0) dy else -dy).dp)
                        .rotate(rot)
                ) {
                    SegCard(padding = PaddingValues(8.dp)) {
                        WasteTile(t, 64.dp, 18.dp)
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        Text("Wywóz odpadów\npod kontrolą", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
        Spacer(Modifier.height(12.dp))
        Text(
            "Segrego pobiera harmonogram z ostroleka.pl, zaznacza terminy w kalendarzu i przypomina, " +
                "kiedy wystawić pojemnik.",
            style = MaterialTheme.typography.bodyLarge, color = Seg.x.inkSoft
        )
        Spacer(Modifier.height(24.dp))
        Feature("📅", "Kalendarz na cały rok", "Najbliższe i dalsze terminy wszystkich frakcji")
        Feature("🔔", "Przypomnienia na ekranie blokady", "Ty decydujesz, ile dni wcześniej")
        Feature("🏠", "Wiele adresów", "Dom, rodzice, firma – każdy ze swoim harmonogramem")
        Feature("🔄", "Zawsze aktualne", "Automatycznie wykrywa zmiany i nowy rok")
        Spacer(Modifier.height(28.dp))
        PillButton("Zaczynamy", onNext, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Feature(emoji: String, title: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Seg.x.card),
            contentAlignment = Alignment.Center
        ) { Text(emoji, fontSize = 22.sp) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
        }
    }
}

@Composable
private fun RemindersStep(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.finishOnboarding()
    }

    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(Seg.x.card),
            contentAlignment = Alignment.Center
        ) { Text("🔔", fontSize = 40.sp) }
        Spacer(Modifier.height(22.dp))
        Text("Kiedy przypominać?", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
        Spacer(Modifier.height(10.dp))
        Text(
            "Powiadomienie pojawi się na ekranie blokady. Zmienisz to później w Ustawieniach.",
            style = MaterialTheme.typography.bodyLarge, color = Seg.x.inkSoft
        )
        Spacer(Modifier.height(24.dp))

        SegCard(Modifier.fillMaxWidth()) {
            Text("Ile dni przed odbiorem", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
            Spacer(Modifier.height(12.dp))
            ChoiceRow(listOf(0 to "W dniu", 1 to "1 dzień", 2 to "2 dni", 3 to "3 dni"), s.daysBefore) { d ->
                vm.updateSettings {
                    val hour = when {
                        d == 0 -> 6
                        it.daysBefore == 0 -> 19
                        else -> it.hour
                    }
                    it.copy(daysBefore = d, hour = hour, minute = 0)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("O której godzinie", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
            Spacer(Modifier.height(12.dp))
            val hours = if (s.daysBefore == 0) listOf(5, 6, 7) else listOf(17, 18, 19, 20, 21)
            ChoiceRow(hours.map { it to "$it:00" }, s.hour) { h ->
                vm.updateSettings { it.copy(hour = h, minute = 0) }
            }
        }
        Spacer(Modifier.height(28.dp))
        PillButton(
            "Włącz przypomnienia", {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else vm.finishOnboarding()
            },
            Modifier.fillMaxWidth(), icon = Icons.Rounded.NotificationsActive
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Pomiń na razie",
            style = MaterialTheme.typography.labelLarge, color = Seg.x.inkSoft,
            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50))
                .clickable {
                    vm.updateSettings { it.copy(remindersEnabled = false) }
                    vm.finishOnboarding()
                }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ChoiceRow(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (sel) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.ink,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) Seg.x.ink else Seg.x.cardMuted)
                    .clickable { onSelect(value) }
                    .padding(vertical = 12.dp)
            )
        }
    }
}
