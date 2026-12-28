package com.luxfilemanager.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.luxfilemanager.domain.model.SortDirection
import com.luxfilemanager.domain.model.SortOption
import com.luxfilemanager.domain.model.ThemeMode
import com.luxfilemanager.domain.model.UserPreferences
import com.luxfilemanager.domain.model.ViewMode
import com.luxfilemanager.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.luxDataStore: DataStore<Preferences> by preferencesDataStore(name = "lux_settings")

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val DEFAULT_SORT_DIR = stringPreferencesKey("default_sort_dir")
        val COMPACT_MODE = booleanPreferencesKey("compact_mode")
        val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val LARGE_FILE_THRESHOLD = longPreferencesKey("large_file_threshold")
        val SEEN_ONBOARDING = booleanPreferencesKey("seen_onboarding")
    }

    override val preferences: Flow<UserPreferences> = context.luxDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.LIGHT,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            defaultViewMode = prefs[Keys.DEFAULT_VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() }
                ?: ViewMode.LIST,
            defaultSortOption = prefs[Keys.DEFAULT_SORT]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                ?: SortOption.NAME,
            defaultSortDirection = prefs[Keys.DEFAULT_SORT_DIR]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                ?: SortDirection.ASC,
            compactMode = prefs[Keys.COMPACT_MODE] ?: false,
            reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTICS] ?: true,
            largeFileThresholdBytes = prefs[Keys.LARGE_FILE_THRESHOLD] ?: (50L * 1024L * 1024L),
            hasSeenOnboarding = prefs[Keys.SEEN_ONBOARDING] ?: false
        )
    }

    override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        context.luxDataStore.edit { prefs ->
            val current = UserPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.LIGHT,
                showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
                defaultViewMode = prefs[Keys.DEFAULT_VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() }
                    ?: ViewMode.LIST,
                defaultSortOption = prefs[Keys.DEFAULT_SORT]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                    ?: SortOption.NAME,
                defaultSortDirection = prefs[Keys.DEFAULT_SORT_DIR]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
                    ?: SortDirection.ASC,
                compactMode = prefs[Keys.COMPACT_MODE] ?: false,
                reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
                hapticFeedbackEnabled = prefs[Keys.HAPTICS] ?: true,
                largeFileThresholdBytes = prefs[Keys.LARGE_FILE_THRESHOLD] ?: (50L * 1024L * 1024L),
                hasSeenOnboarding = prefs[Keys.SEEN_ONBOARDING] ?: false
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.SHOW_HIDDEN] = updated.showHiddenFiles
            prefs[Keys.DEFAULT_VIEW_MODE] = updated.defaultViewMode.name
            prefs[Keys.DEFAULT_SORT] = updated.defaultSortOption.name
            prefs[Keys.DEFAULT_SORT_DIR] = updated.defaultSortDirection.name
            prefs[Keys.COMPACT_MODE] = updated.compactMode
            prefs[Keys.REDUCE_ANIMATIONS] = updated.reduceAnimations
            prefs[Keys.HAPTICS] = updated.hapticFeedbackEnabled
            prefs[Keys.LARGE_FILE_THRESHOLD] = updated.largeFileThresholdBytes
            prefs[Keys.SEEN_ONBOARDING] = updated.hasSeenOnboarding
        }
    }
}
