package com.hushtone.app.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hushtone.app.model.EqualizerMode
import com.hushtone.app.model.EqualizerSettings
import com.hushtone.app.model.GRAPHIC_EQ_FREQUENCIES_HZ
import com.hushtone.app.model.HighCutConfig
import com.hushtone.app.model.LowCutConfig
import com.hushtone.app.model.NoiseType
import com.hushtone.app.model.ParametricBandConfig
import com.hushtone.app.model.PersistedAppSettings
import com.hushtone.app.model.ThemePreference
import com.hushtone.app.model.defaultParametricBands
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val LEGACY_DATASTORE_FILE_NAME = "lumina_noise_preferences.preferences_pb"

private val Context.hushToneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hushtone_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() }
    ),
    produceMigrations = { appContext ->
        listOf(LegacyLuminaDataStoreMigration(appContext))
    }
)

private class LegacyLuminaDataStoreMigration(
    private val appContext: Context
) : DataMigration<Preferences> {

    private val legacyFile: File
        get() = File(appContext.filesDir, "datastore/$LEGACY_DATASTORE_FILE_NAME")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean {
        return withContext(Dispatchers.IO) {
            legacyFile.exists() && legacyFile.isFile && legacyFile.length() > 0L
        }
    }

    override suspend fun migrate(currentData: Preferences): Preferences {
        val tempScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val legacyPrefs = try {
            val legacyStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = tempScope,
                produceFile = { legacyFile }
            )
            legacyStore.data.first()
        } catch (_: Exception) {
            null
        } finally {
            tempScope.cancel()
        } ?: return currentData

        val mutable = currentData.toMutablePreferences()
        mutable.copyIfMissing(SettingsKeys.NOISE_TYPE, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.MASTER_VOLUME, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.THEME_PREFERENCE, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.NOTIFICATIONS_ENABLED, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.AMBIENT_ENABLED, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.EQ_ENABLED, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.EQ_MODE, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.GRAPHIC_BANDS, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.LOW_CUT_ENABLED, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.LOW_CUT_FREQ, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.LOW_CUT_Q, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.HIGH_CUT_ENABLED, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.HIGH_CUT_FREQ, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.HIGH_CUT_Q, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.PARAMETRIC_BANDS, legacyPrefs)
        mutable.copyIfMissing(SettingsKeys.SELECTED_PARAM_BAND, legacyPrefs)
        return mutable.toPreferences()
    }

    override suspend fun cleanUp() {
        withContext(Dispatchers.IO) {
            runCatching {
                if (legacyFile.exists()) {
                    legacyFile.delete()
                }
            }
        }
    }

    private fun <T> MutablePreferences.copyIfMissing(
        key: Preferences.Key<T>,
        source: Preferences
    ) {
        if (!contains(key)) {
            val legacyValue = source[key]
            if (legacyValue != null) {
                this[key] = legacyValue
            }
        }
    }
}

private object SettingsKeys {
    val NOISE_TYPE = stringPreferencesKey("noise_type")
    val MASTER_VOLUME = floatPreferencesKey("master_volume")
    val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val AMBIENT_ENABLED = booleanPreferencesKey("ambient_enabled")
    val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
    val EQ_MODE = stringPreferencesKey("eq_mode")
    val GRAPHIC_BANDS = stringPreferencesKey("graphic_bands_db")
    val LOW_CUT_ENABLED = booleanPreferencesKey("low_cut_enabled")
    val LOW_CUT_FREQ = floatPreferencesKey("low_cut_freq")
    val LOW_CUT_Q = floatPreferencesKey("low_cut_q")
    val HIGH_CUT_ENABLED = booleanPreferencesKey("high_cut_enabled")
    val HIGH_CUT_FREQ = floatPreferencesKey("high_cut_freq")
    val HIGH_CUT_Q = floatPreferencesKey("high_cut_q")
    val PARAMETRIC_BANDS = stringPreferencesKey("parametric_bands")
    val SELECTED_PARAM_BAND = intPreferencesKey("selected_param_band")
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val NOISE_TYPE = SettingsKeys.NOISE_TYPE
        val MASTER_VOLUME = SettingsKeys.MASTER_VOLUME
        val THEME_PREFERENCE = SettingsKeys.THEME_PREFERENCE
        val NOTIFICATIONS_ENABLED = SettingsKeys.NOTIFICATIONS_ENABLED
        val AMBIENT_ENABLED = SettingsKeys.AMBIENT_ENABLED
        val EQ_ENABLED = SettingsKeys.EQ_ENABLED
        val EQ_MODE = SettingsKeys.EQ_MODE
        val GRAPHIC_BANDS = SettingsKeys.GRAPHIC_BANDS
        val LOW_CUT_ENABLED = SettingsKeys.LOW_CUT_ENABLED
        val LOW_CUT_FREQ = SettingsKeys.LOW_CUT_FREQ
        val LOW_CUT_Q = SettingsKeys.LOW_CUT_Q
        val HIGH_CUT_ENABLED = SettingsKeys.HIGH_CUT_ENABLED
        val HIGH_CUT_FREQ = SettingsKeys.HIGH_CUT_FREQ
        val HIGH_CUT_Q = SettingsKeys.HIGH_CUT_Q
        val PARAMETRIC_BANDS = SettingsKeys.PARAMETRIC_BANDS
        val SELECTED_PARAM_BAND = SettingsKeys.SELECTED_PARAM_BAND
    }

    val settingsFlow: Flow<PersistedAppSettings> = context.hushToneDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
        val noiseType = prefs[Keys.NOISE_TYPE]?.let { name ->
            NoiseType.entries.firstOrNull { it.name == name }
        } ?: NoiseType.PINK

        val masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.75f).coerceIn(0f, 1f)

        val themePref = prefs[Keys.THEME_PREFERENCE]?.let { name ->
            ThemePreference.entries.firstOrNull { it.name == name }
        } ?: ThemePreference.SYSTEM

        val notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        val ambientEnabled = prefs[Keys.AMBIENT_ENABLED] ?: true

        val eqEnabled = prefs[Keys.EQ_ENABLED] ?: false

        val eqMode = prefs[Keys.EQ_MODE]?.let { name ->
            EqualizerMode.entries.firstOrNull { it.name == name }
        } ?: EqualizerMode.GRAPHIC_11_BAND

        val graphicBands = decodeGraphicBands(prefs[Keys.GRAPHIC_BANDS])

        val lowCut = LowCutConfig(
            enabled = prefs[Keys.LOW_CUT_ENABLED] ?: false,
            frequencyHz = (prefs[Keys.LOW_CUT_FREQ] ?: 20f).coerceIn(20f, 500f),
            qFactor = (prefs[Keys.LOW_CUT_Q] ?: 0.707f).coerceIn(0.5f, 4.0f)
        )

        val highCut = HighCutConfig(
            enabled = prefs[Keys.HIGH_CUT_ENABLED] ?: false,
            frequencyHz = (prefs[Keys.HIGH_CUT_FREQ] ?: 20000f).coerceIn(1000f, 20000f),
            qFactor = (prefs[Keys.HIGH_CUT_Q] ?: 0.707f).coerceIn(0.5f, 4.0f)
        )

        val paramBands = decodeParametricBands(prefs[Keys.PARAMETRIC_BANDS])
        val selectedBand = (prefs[Keys.SELECTED_PARAM_BAND] ?: 0).coerceIn(0, 3)

        PersistedAppSettings(
            noiseType = noiseType,
            masterVolume = masterVolume,
            themePreference = themePref,
            notificationsEnabled = notificationsEnabled,
            ambientEnabled = ambientEnabled,
            equalizer = EqualizerSettings(
                isEnabled = eqEnabled,
                mode = eqMode,
                graphicBandsDb = graphicBands,
                lowCut = lowCut,
                highCut = highCut,
                parametricBands = paramBands,
                selectedParametricBand = selectedBand
            )
        )
    }

    suspend fun saveNoiseType(noiseType: NoiseType) {
        context.hushToneDataStore.edit { it[Keys.NOISE_TYPE] = noiseType.name }
    }

    suspend fun saveMasterVolume(volume: Float) {
        context.hushToneDataStore.edit { it[Keys.MASTER_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun saveThemePreference(theme: ThemePreference) {
        context.hushToneDataStore.edit { it[Keys.THEME_PREFERENCE] = theme.name }
    }

    suspend fun saveNotificationsEnabled(enabled: Boolean) {
        context.hushToneDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun saveAmbientEnabled(enabled: Boolean) {
        context.hushToneDataStore.edit { it[Keys.AMBIENT_ENABLED] = enabled }
    }

    suspend fun saveEqualizerSettings(eq: EqualizerSettings) {
        context.hushToneDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = eq.isEnabled
            prefs[Keys.EQ_MODE] = eq.mode.name
            prefs[Keys.GRAPHIC_BANDS] = eq.graphicBandsDb.joinToString(",")
            prefs[Keys.LOW_CUT_ENABLED] = eq.lowCut.enabled
            prefs[Keys.LOW_CUT_FREQ] = eq.lowCut.frequencyHz
            prefs[Keys.LOW_CUT_Q] = eq.lowCut.qFactor
            prefs[Keys.HIGH_CUT_ENABLED] = eq.highCut.enabled
            prefs[Keys.HIGH_CUT_FREQ] = eq.highCut.frequencyHz
            prefs[Keys.HIGH_CUT_Q] = eq.highCut.qFactor
            prefs[Keys.PARAMETRIC_BANDS] = encodeParametricBands(eq.parametricBands)
            prefs[Keys.SELECTED_PARAM_BAND] = eq.selectedParametricBand
        }
    }

    private fun decodeGraphicBands(raw: String?): List<Float> {
        val defaultList = List(GRAPHIC_EQ_FREQUENCIES_HZ.size) { 0f }
        if (raw.isNullOrBlank()) return defaultList
        val parsed = raw.split(",").mapNotNull { it.toFloatOrNull()?.coerceIn(-12f, 12f) }
        return if (parsed.size == GRAPHIC_EQ_FREQUENCIES_HZ.size) parsed else defaultList
    }

    private fun encodeParametricBands(bands: List<ParametricBandConfig>): String {
        return bands.joinToString(";") { band ->
            "${band.index}|${band.enabled}|${band.frequencyHz}|${band.gainDb}|${band.qFactor}"
        }
    }

    private fun decodeParametricBands(raw: String?): List<ParametricBandConfig> {
        val defaults = defaultParametricBands()
        if (raw.isNullOrBlank()) return defaults
        val entries = raw.split(";")
        if (entries.size != 4) return defaults
        return try {
            entries.mapIndexed { idx, entry ->
                val parts = entry.split("|")
                ParametricBandConfig(
                    index = idx,
                    enabled = parts[1].toBooleanStrict(),
                    frequencyHz = parts[2].toFloat().coerceIn(20f, 20000f),
                    gainDb = parts[3].toFloat().coerceIn(-12f, 12f),
                    qFactor = parts[4].toFloat().coerceIn(0.3f, 10f)
                )
            }
        } catch (_: Exception) {
            defaults
        }
    }
}
