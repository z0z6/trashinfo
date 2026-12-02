package com.segrego.odpady.ui.places

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.segrego.odpady.core.BuildingType
import com.segrego.odpady.core.Frequency
import com.segrego.odpady.core.WasteType
import com.segrego.odpady.data.Profile
import com.segrego.odpady.source.AddressResult
import com.segrego.odpady.ui.AppViewModel
import com.segrego.odpady.ui.EditorRequest
import com.segrego.odpady.ui.components.Avatar
import com.segrego.odpady.ui.components.Badge
import com.segrego.odpady.ui.components.IconCircle
import com.segrego.odpady.ui.components.PillButton
import com.segrego.odpady.ui.components.SegCard
import com.segrego.odpady.ui.components.TypeChip
import com.segrego.odpady.ui.theme.Seg

@Composable
fun segSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = if (Seg.x.dark) Color(0xFF111113) else Color.White,
    checkedTrackColor = Seg.x.ink,
    uncheckedThumbColor = Seg.x.inkFaint,
    uncheckedTrackColor = Seg.x.cardMuted,
    uncheckedBorderColor = Seg.x.hairline
)

@Composable
fun PlacesScreen(vm: AppViewModel) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            Spacer(Modifier.height(16.dp))
            Text("Adresy", style = MaterialTheme.typography.displaySmall, color = Seg.x.ink)
            Text(
                "Dom, rodzice, firma – każdy adres ma własny kalendarz i przypomnienia.",
                style = MaterialTheme.typography.bodyLarge, color = Seg.x.inkSoft
            )
        }
        items(profiles, key = { it.id }) { p ->
            val isActive = p.id == active?.id
            SegCard(
                Modifier.fillMaxWidth().then(
                    if (isActive) Modifier.border(2.dp, Seg.x.ink, RoundedCornerShape(28.dp)) else Modifier
                ),
                onClick = { vm.setActive(p.id) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(p.name, p.colorIndex, 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge, color = Seg.x.ink)
                            if (isActive) {
                                Spacer(Modifier.width(8.dp))
                                Badge("Wybrany", bg = Seg.x.ink, fg = if (Seg.x.dark) Color(0xFF111113) else Color.White)
                            }
                        }
                        Text(
                            p.fullAddress, style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconCircle(Icons.Rounded.Edit, { vm.editor = EditorRequest(p) }, size = 40.dp)
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge(p.building.shortLabel)
                    if (p.building == BuildingType.NON_RESIDENTIAL) {
                        Spacer(Modifier.width(6.dp))
                        Badge(p.frequency.label)
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Powiadomienia", style = MaterialTheme.typography.labelLarge, color = Seg.x.inkSoft)
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = p.notify,
                        onCheckedChange = { vm.saveProfile(p.copy(notify = it), makeActive = false) },
                        colors = segSwitchColors()
                    )
                }
            }
        }
        item {
            PillButton(
                "Dodaj adres", { vm.editor = EditorRequest(null) },
                Modifier.fillMaxWidth(), icon = Icons.Rounded.Add
            )
        }
        item {
            SegCard(Modifier.fillMaxWidth(), color = Seg.x.cardMuted) {
                Text("Jak to działa w Ostrołęce?", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Miasto publikuje jeden harmonogram dla całej Ostrołęki, osobny dla zabudowy jednorodzinnej, " +
                        "wielorodzinnej i nieruchomości niezamieszkałych. Dlatego oprócz adresu wybierasz rodzaj zabudowy – " +
                        "to on decyduje o terminach.",
                    style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft
                )
            }
        }
    }
}

// =====================================================================================
// Edytor adresu (używany też w pierwszym uruchomieniu)
// =====================================================================================

private val nameSuggestions = listOf("Dom", "Mieszkanie", "Rodzice", "Działka", "Firma")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceEditor(
    vm: AppViewModel,
    initial: Profile?,
    onboarding: Boolean,
    onDone: (Profile) -> Unit,
    onCancel: () -> Unit
) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    var name by rememberSaveable { mutableStateOf(initial?.name ?: if (profiles.isEmpty()) "Dom" else "") }
    var query by rememberSaveable { mutableStateOf("") }
    var street by rememberSaveable { mutableStateOf(initial?.street ?: "") }
    var number by rememberSaveable { mutableStateOf(initial?.houseNumber ?: "") }
    var postcode by rememberSaveable { mutableStateOf(initial?.postcode ?: "") }
    var lat by remember { mutableStateOf(initial?.lat) }
    var lon by remember { mutableStateOf(initial?.lon) }
    var building by remember { mutableStateOf(initial?.building) }
    var suggested by remember { mutableStateOf<BuildingType?>(null) }
    var frequency by remember { mutableStateOf(initial?.frequency ?: Frequency.FOUR_TIMES_A_MONTH) }
    var tracked by remember { mutableStateOf(initial?.trackedTypes ?: Profile.defaultTracked()) }
    var notify by remember { mutableStateOf(initial?.notify ?: true) }
    var cityWarning by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.clearSearch() }

    fun choose(r: AddressResult) {
        if (!r.supported) {
            cityWarning = "„${r.city.ifBlank { r.displayName }}” – aplikacja obsługuje obecnie harmonogramy Ostrołęki."
            return
        }
        cityWarning = null
        street = r.street
        number = r.houseNumber
        postcode = r.postcode
        lat = r.lat
        lon = r.lon
        suggested = r.suggestedBuilding
        if (building == null && r.suggestedBuilding != null) building = r.suggestedBuilding
        vm.clearSearch()
        query = ""
        focus.clearFocus()
    }

    val canSave = name.isNotBlank() && street.isNotBlank() && building != null

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!onboarding || initial != null) {
                    IconCircle(Icons.Rounded.Close, onCancel)
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    when {
                        onboarding -> "Twój adres"
                        initial == null -> "Nowy adres"
                        else -> "Edytuj adres"
                    },
                    style = MaterialTheme.typography.headlineMedium, color = Seg.x.ink,
                    modifier = Modifier.weight(1f)
                )
                if (initial != null && !onboarding) {
                    IconCircle(Icons.Rounded.DeleteOutline, { confirmDelete = true })
                }
            }
        }

        // ------------------------------------------------ nazwa
        item {
            Label("Nazwa")
            SegField(name, { name = it }, "np. Dom")
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                nameSuggestions.forEach { s ->
                    val sel = name == s
                    Text(
                        s,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sel) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.inkSoft,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) Seg.x.ink else Seg.x.card)
                            .clickable { name = s }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // ------------------------------------------------ adres
        item {
            Label("Wyszukaj adres")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SegField(
                        query, { query = it }, "np. Kopernika 5",
                        leading = { Icon(Icons.Rounded.Search, null, tint = Seg.x.inkSoft) },
                        imeAction = ImeAction.Search,
                        onIme = { focus.clearFocus(); vm.search(query) }
                    )
                }
                Spacer(Modifier.width(10.dp))
                PillButton("Szukaj", { focus.clearFocus(); vm.search(query) }, enabled = query.length >= 3)
            }
            if (vm.searching) {
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Seg.x.ink)
                    Spacer(Modifier.width(10.dp))
                    Text("Szukam w OpenStreetMap…", style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft)
                }
            }
            vm.searchError?.let { Hint(it) }
            cityWarning?.let { Hint(it, warning = true) }
        }
        items(vm.searchResults) { r ->
            SegCard(Modifier.fillMaxWidth(), onClick = { choose(r) }, padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (r.supported) "📍" else "🚫", fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            listOf(r.street, r.houseNumber).filter { it.isNotBlank() }.joinToString(" ").ifBlank { r.displayName },
                            style = MaterialTheme.typography.titleSmall, color = Seg.x.ink
                        )
                        Text(
                            r.displayName, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (r.supported && r.suggestedBuilding != null) {
                        Spacer(Modifier.width(8.dp))
                        Badge(r.suggestedBuilding.shortLabel)
                    }
                }
            }
        }
        item {
            Label("Adres")
            Row {
                Box(Modifier.weight(1f)) { SegField(street, { street = it }, "Ulica", capitalize = true) }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.width(96.dp)) { SegField(number, { number = it }, "Nr") }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${postcode.ifBlank { "07-410" }} Ostrołęka",
                style = MaterialTheme.typography.bodyMedium, color = Seg.x.inkSoft,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        // ------------------------------------------------ zabudowa
        item {
            Label("Rodzaj zabudowy")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BuildingType.entries.forEach { b ->
                    BuildingOption(b, building == b, suggested == b) { building = b }
                }
            }
        }
        if (building == BuildingType.NON_RESIDENTIAL) {
            item {
                Label("Deklarowana częstotliwość (zmieszane i bio)")
                Row(Modifier.clip(RoundedCornerShape(50)).background(Seg.x.card).padding(4.dp)) {
                    Frequency.entries.forEach { f ->
                        val sel = f == frequency
                        Text(
                            f.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sel) (if (Seg.x.dark) Color(0xFF111113) else Color.White) else Seg.x.inkSoft,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(50))
                                .background(if (sel) Seg.x.ink else Color.Transparent)
                                .clickable { frequency = f }
                                .padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }

        // ------------------------------------------------ frakcje
        item {
            Label("Śledzone frakcje")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WasteType.entries.forEach { t ->
                    TypeChip(t, t in tracked, onClick = { tracked = if (t in tracked) tracked - t else tracked + t })
                }
            }
            if (WasteType.ASH !in tracked) {
                Hint("Popiół jest odbierany tylko po zgłoszeniu w Urzędzie Miasta – włącz go, jeśli masz zgłoszony odbiór.")
            }
        }

        // ------------------------------------------------ powiadomienia
        item {
            SegCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Przypomnienia dla tego adresu", style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                        Text(
                            "Godzinę i liczbę dni ustawisz w Ustawieniach",
                            style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft
                        )
                    }
                    Switch(checked = notify, onCheckedChange = { notify = it }, colors = segSwitchColors())
                }
            }
        }

        item {
            PillButton(
                if (onboarding) "Dalej" else "Zapisz adres",
                {
                    val b = building ?: return@PillButton
                    val profile = Profile(
                        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                        name = name.trim(),
                        street = street.trim(),
                        houseNumber = number.trim(),
                        postcode = postcode.trim(),
                        lat = lat, lon = lon,
                        building = b,
                        frequency = frequency,
                        trackedTypes = tracked,
                        notify = notify,
                        colorIndex = initial?.colorIndex ?: profiles.size
                    )
                    vm.saveProfile(profile)
                    onDone(profile)
                },
                Modifier.fillMaxWidth(),
                enabled = canSave
            )
            if (!canSave) {
                Text(
                    "Uzupełnij nazwę, ulicę i rodzaj zabudowy.",
                    style = MaterialTheme.typography.bodySmall, color = Seg.x.inkFaint,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Usunąć „${initial.name}”?") },
            text = { Text("Adres i jego przypomnienia zostaną usunięte z aplikacji.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.deleteProfile(initial.id); onCancel() }) { Text("Usuń") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } }
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text.uppercase(com.segrego.odpady.ui.components.PL),
        style = MaterialTheme.typography.labelSmall, color = Seg.x.inkSoft,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp, top = 6.dp)
    )
}

@Composable
private fun Hint(text: String, warning: Boolean = false) {
    Row(Modifier.padding(top = 10.dp, start = 4.dp), verticalAlignment = Alignment.Top) {
        if (warning) {
            Icon(Icons.Rounded.Warning, null, tint = Seg.x.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
    }
}

@Composable
fun SegField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    leading: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Next,
    onIme: (() -> Unit)? = null,
    capitalize: Boolean = false
) {
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder, color = Seg.x.inkFaint) },
        leadingIcon = leading,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            imeAction = imeAction,
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences
        ),
        keyboardActions = KeyboardActions(onAny = { onIme?.invoke() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Seg.x.card,
            unfocusedContainerColor = Seg.x.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Seg.x.ink,
            focusedTextColor = Seg.x.ink,
            unfocusedTextColor = Seg.x.ink
        )
    )
}

@Composable
private fun BuildingOption(type: BuildingType, selected: Boolean, suggested: Boolean, onClick: () -> Unit) {
    val emoji = when (type) {
        BuildingType.SINGLE_FAMILY -> "🏡"
        BuildingType.MULTI_FAMILY -> "🏢"
        BuildingType.NON_RESIDENTIAL -> "🏬"
    }
    SegCard(
        Modifier.fillMaxWidth().then(
            if (selected) Modifier.border(2.dp, Seg.x.ink, RoundedCornerShape(28.dp)) else Modifier
        ),
        onClick = onClick,
        padding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Seg.x.cardMuted),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 24.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(type.label, style = MaterialTheme.typography.titleMedium, color = Seg.x.ink)
                    if (suggested) {
                        Spacer(Modifier.width(8.dp))
                        Badge("z mapy", bg = Seg.x.accent.copy(alpha = 0.18f), fg = Seg.x.ink)
                    }
                }
                Text(type.description, style = MaterialTheme.typography.bodySmall, color = Seg.x.inkSoft)
            }
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(50))
                    .background(if (selected) Seg.x.ink else Color.Transparent)
                    .border(2.dp, if (selected) Seg.x.ink else Seg.x.hairline, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Box(
                    Modifier.size(8.dp).clip(RoundedCornerShape(50))
                        .background(if (Seg.x.dark) Color(0xFF111113) else Color.White)
                )
            }
        }
    }
}
