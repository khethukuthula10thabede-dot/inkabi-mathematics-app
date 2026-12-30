package com.example.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.inkabiDeviceDataStore by preferencesDataStore(name = "inkabi_device_prefs")

class DeviceIdentityManager(private val context: Context) {
    private val deviceIdKey = stringPreferencesKey("registered_installation_id")

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.inkabiDeviceDataStore.data.first()
        val existing = prefs[deviceIdKey]
        if (!existing.isNullOrBlank() && existing.length >= 8) {
            return existing
        }
        val generated = "dev-${UUID.randomUUID()}"
        context.inkabiDeviceDataStore.edit { mutablePrefs ->
            mutablePrefs[deviceIdKey] = generated
        }
        return generated
    }

    fun getDeviceDisplayName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return "$manufacturer $model".trim().ifBlank { "Android Device" }.take(100)
    }
}
