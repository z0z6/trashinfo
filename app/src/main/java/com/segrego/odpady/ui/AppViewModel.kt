package com.segrego.odpady.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.segrego.odpady.core.Pickup
import com.segrego.odpady.data.AppSettings
import com.segrego.odpady.data.Profile
import com.segrego.odpady.data.Repo
import com.segrego.odpady.notify.Notifier
import com.segrego.odpady.notify.ReminderScheduler
import com.segrego.odpady.source.AddressResult
import com.segrego.odpady.source.AddressSearch
import com.segrego.odpady.work.ScheduleSync
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Tab { HOME, CALENDAR, PLACES, SETTINGS }

/** Żądanie otwarcia edytora adresu; [profile] == null oznacza nowy adres. */
data class EditorRequest(val profile: Profile?)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    init { Repo.init(app) }

    val profiles = Repo.profiles
    val settings = Repo.settings
    val sync = Repo.sync
    val schedules = Repo.schedules

    val active: StateFlow<Profile?> = combine(Repo.profiles, Repo.activeId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Repo.activeProfile())

    val pickups: StateFlow<List<Pickup>> = combine(active, Repo.schedules) { p, s ->
        if (p == null) emptyList() else Repo.pickupsFor(p, s)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Repo.activeProfile()?.let { Repo.pickupsFor(it) } ?: emptyList())

    // ---------------------------------------------------------------- nawigacja

    var tab by mutableStateOf(Tab.HOME)
    var calendarFocus by mutableStateOf<LocalDate?>(null)
    var editor by mutableStateOf<EditorRequest?>(null)
    var snackbar by mutableStateOf<String?>(null)

    fun openDay(date: LocalDate) {
        calendarFocus = date
        tab = Tab.CALENDAR
    }

    // ---------------------------------------------------------------- wyszukiwanie adresu

    var searchResults by mutableStateOf<List<AddressResult>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set

    fun search(query: String) {
        if (query.isBlank() || searching) return
        viewModelScope.launch {
            searching = true
            searchError = null
            try {
                val r = AddressSearch.search(query)
                searchResults = r
                if (r.isEmpty()) searchError = "Nie znaleziono takiego adresu. Sprawdź pisownię lub wpisz ulicę ręcznie."
            } catch (e: Exception) {
                searchResults = emptyList()
                searchError = "Brak połączenia z wyszukiwarką adresów. Możesz wpisać adres ręcznie."
            } finally {
                searching = false
            }
        }
    }

    fun clearSearch() {
        searchResults = emptyList()
        searchError = null
    }

    // ---------------------------------------------------------------- akcje

    fun syncNow(silent: Boolean = false) {
        viewModelScope.launch {
            val r = ScheduleSync.run(getApplication(), notifyAboutChanges = false)
            if (!silent || r.updated == 0) {
                snackbar = when {
                    r.updated > 0 && r.errors.isEmpty() -> "Harmonogram jest aktualny ✓"
                    r.updated > 0 -> "Pobrano częściowo: ${r.errors.first()}"
                    else -> "Nie udało się pobrać danych – korzystam z zapisanego harmonogramu. ${r.errors.firstOrNull().orEmpty()}"
                }
            }
        }
    }

    fun saveProfile(profile: Profile, makeActive: Boolean = true) {
        Repo.upsertProfile(profile)
        if (makeActive) Repo.setActive(profile.id)
        ReminderScheduler.reschedule(getApplication())
    }

    fun deleteProfile(id: String) {
        Repo.deleteProfile(id)
        ReminderScheduler.reschedule(getApplication())
    }

    fun setActive(id: String) = Repo.setActive(id)

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        Repo.updateSettings(transform)
        ReminderScheduler.reschedule(getApplication())
    }

    fun finishOnboarding() {
        updateSettings { it.copy(onboardingDone = true) }
        syncNow(silent = true)
    }

    fun sendTestNotification() {
        val app = getApplication<Application>()
        val profile = active.value ?: return
        val next = pickups.value.filter { !it.date.isBefore(LocalDate.now()) }.groupBy { it.date }.entries.firstOrNull()
        if (!Notifier.canPost(app)) {
            snackbar = "Powiadomienia są wyłączone – zezwól na nie w ustawieniach."
            return
        }
        if (next == null) {
            Notifier.showInfo(app, 3001, "Powiadomienia działają ✓", "Brak nadchodzących terminów dla adresu ${profile.name}.")
        } else {
            Notifier.showPickupReminder(app, profile, next.key, next.value)
        }
    }
}
