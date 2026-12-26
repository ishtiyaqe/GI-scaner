package com.vgodsecurity.data.settings

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesKey
import androidx.datastore.preferences.context.createDataStore
import androidx.datastore.preferences.core.SharedPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import android.content.Context

object AppSettings {
    private const val FILE_NAME = "vgod_settings"

    private val LLM_MODEL_URL = preferencesKey<String>("llm_model_url")
    private val LLM_CONTEXT_LENGTH = preferencesKey<Int>("llm_context_length")
    private val LLM_TEMPERATURE = preferencesKey<Float>("llm_temperature")
    private val REQUIRE_AUTH = preferencesKey<Boolean>("require_authorization")
    private val LAST_AUTH_TIMESTAMP = preferencesKey<Long>("last_auth_timestamp")

    fun DataStore<Preferences>.llmModelUrl(): Flow<String?> =
        data.map { it[LLM_MODEL_URL] }

    fun DataStore<Preferences>.llmContextLength(): Flow<Int> =
        data.map { it[LLM_CONTEXT_LENGTH] ?: 2048 }

    fun DataStore<Preferences>.llmTemperature(): Flow<Float> =
        data.map { it[LLM_TEMPERATURE] ?: 0.7f }

    fun DataStore<Preferences>.requireAuth(): Flow<Boolean> =
        data.map { it[REQUIRE_AUTH] ?: true }

    fun DataStore<Preferences>.lastAuthTimestamp(): Flow<Long?> =
        data.map { it[LAST_AUTH_TIMESTAMP] }

    suspend fun DataStore<Preferences>.saveLlmModelUrl(url: String?) {
        updateData { it[LLM_MODEL_URL] = url }
    }

    suspend fun DataStore<Preferences>.saveLlmContextLength(length: Int) {
        updateData { it[LLM_CONTEXT_LENGTH] = length }
    }

    suspend fun DataStore<Preferences>.saveLlmTemperature(temp: Float) {
        updateData { it[LLM_TEMPERATURE] = temp }
    }

    suspend fun DataStore<Preferences>.saveRequireAuth(require: Boolean) {
        updateData { it[REQUIRE_AUTH] = require }
    }

    suspend fun DataStore<Preferences>.saveLastAuthTimestamp(ts: Long) {
        updateData { it[LAST_AUTH_TIMESTAMP] = ts }
    }

    fun Context.createAppSettingsStore(): androidx.datastore.preferences.core.DataStore<androidx.datastore.preferences.core.Preferences> =
        createDataStore(this, FILE_NAME)
}
