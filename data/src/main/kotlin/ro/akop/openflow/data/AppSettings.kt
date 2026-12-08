package ro.akop.openflow.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ro.akop.openflow.core.policy.Placement
import ro.akop.openflow.data.local.SettingEntity
import ro.akop.openflow.data.local.SettingsDao

enum class DictationLanguage {
    AUTO,
    ROMANIAN,
    ENGLISH,
    ;

    /** null means "let the engine detect it". */
    val apiCode: String?
        get() = when (this) {
            AUTO -> null
            ROMANIAN -> "ro"
            ENGLISH -> "en"
        }
}

/**
 * Room-backed preferences with a synchronous in-memory mirror.
 *
 * The mirror matters: the app has to decide where the work goes the moment a ViewModel is created,
 * which is exactly the kind of read a suspend DAO cannot serve. Writes go to Room and flow back
 * through the observer, so the database stays the source of truth and the mirror is only a cache.
 */
class AppSettings(
    private val dao: SettingsDao,
    private val scope: CoroutineScope,
) {

    private val _placement = MutableStateFlow(Placement.AUTOMATIC)
    val placement: StateFlow<Placement> = _placement.asStateFlow()

    private val _postProcessing = MutableStateFlow(true)
    val postProcessing: StateFlow<Boolean> = _postProcessing.asStateFlow()

    private val _language = MutableStateFlow(DictationLanguage.AUTO)
    val language: StateFlow<DictationLanguage> = _language.asStateFlow()

    init {
        scope.launch {
            dao.observeAll().collect { rows ->
                val values = rows.associate { it.key to it.value }

                values[KEY_PLACEMENT]
                    ?.let { raw -> runCatching { Placement.valueOf(raw) }.getOrNull() }
                    ?.let { _placement.value = it }

                values[KEY_POST_PROCESSING]
                    ?.toBooleanStrictOrNull()
                    ?.let { _postProcessing.value = it }

                values[KEY_LANGUAGE]
                    ?.let { raw -> runCatching { DictationLanguage.valueOf(raw) }.getOrNull() }
                    ?.let { _language.value = it }
            }
        }
    }

    fun setPlacement(placement: Placement) {
        _placement.value = placement
        write(KEY_PLACEMENT, placement.name)
    }

    fun setPostProcessing(enabled: Boolean) {
        _postProcessing.value = enabled
        write(KEY_POST_PROCESSING, enabled.toString())
    }

    fun setLanguage(language: DictationLanguage) {
        _language.value = language
        write(KEY_LANGUAGE, language.name)
    }

    private fun write(key: String, value: String) {
        scope.launch { dao.upsert(SettingEntity(key = key, value = value)) }
    }

    private companion object {
        const val KEY_PLACEMENT = "placement"
        const val KEY_POST_PROCESSING = "post_processing"
        const val KEY_LANGUAGE = "language"
    }
}
