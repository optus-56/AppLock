package com.lockly.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

val Context.locklyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lockly_preferences",
)
