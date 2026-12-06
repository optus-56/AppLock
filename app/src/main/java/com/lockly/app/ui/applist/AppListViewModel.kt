package com.lockly.app.ui.applist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lockly.app.LocklyApplication
import com.lockly.app.data.model.InstalledApp
import com.lockly.app.ui.locklyViewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppListUiState(
    val isLoading: Boolean = true,
    val apps: List<InstalledApp> = emptyList(),
    val filteredApps: List<InstalledApp> = emptyList(),
    val lockedPackages: Set<String> = emptySet(),
    val query: String = "",
    val protectionEnabled: Boolean = false,
) {
    val installedCount: Int get() = apps.size
    val protectedCount: Int get() = apps.count { it.packageName in lockedPackages }
}

class AppListViewModel(
    application: LocklyApplication,
) : ViewModel() {
    private val container = application.container
    private val apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val loading = MutableStateFlow(true)
    private val query = MutableStateFlow("")
    private var loadJob: Job? = null

    val uiState: StateFlow<AppListUiState> = combine(
        apps,
        loading,
        container.lockRepository.settings,
        query,
    ) { allApps, isLoading, settings, searchQuery ->
        val normalized = searchQuery.trim()
        val filtered = if (normalized.isEmpty()) {
            allApps
        } else {
            allApps.filter {
                it.label.contains(normalized, ignoreCase = true) ||
                    it.packageName.contains(normalized, ignoreCase = true)
            }
        }
        AppListUiState(
            isLoading = isLoading,
            apps = allApps,
            filteredApps = filtered,
            lockedPackages = settings.lockedPackages,
            query = searchQuery,
            protectionEnabled = settings.protectionEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppListUiState(),
    )

    init {
        loadApps(force = false)
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun toggleLocked(packageName: String) {
        viewModelScope.launch {
            container.lockRepository.toggleLocked(packageName)
        }
    }

    fun refresh() {
        loadApps(force = false)
    }

    private fun loadApps(force: Boolean) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            loading.value = true
            val loaded = runCatching {
                container.installedAppsRepository.loadApps(force = force)
            }.getOrElse { emptyList() }
            apps.value = loaded
            loading.value = false
        }
    }

    companion object {
        val Factory = locklyViewModelFactory { AppListViewModel(it) }
    }
}
