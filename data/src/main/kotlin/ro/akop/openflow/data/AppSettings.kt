package ro.akop.openflow.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ro.akop.openflow.data.local.SettingEntity
import ro.akop.openflow.data.local.SettingsDao

enum class EngineChoice {
    DEMO,
    ON_DEVICE,
}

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
 * The mirror matters: the app has to decide which engine to use the moment a ViewModel is created,
 * which is exactly the kind of read a suspend DAO cannot serve. Writes go to Room and flow back
 * through the observer, so the database stays the source of truth and the mirror is only a cache.
 */
class AppSettings(
    private val dao: SettingsDao,
    private val scope: CoroutineScope,
) {

    private val _engineChoice = MutableStateFlow(EngineChoice.DEMO)
    val engineChoice: StateFlow<EngineChoice> = _engineChoice.asStateFlow()

    private val _postProcessing = MutableStateFlow(true)
    val postProcessing: StateFlow<Boolean> = _postProcessing.asStateFlow()

    private val _neverUpload = MutableStateFlow(false)
    val neverUpload: StateFlow<Boolean> = _neverUpload.asStateFlow()

    private val _language = MutableStateFlow(DictationLanguage.AUTO)
    val language: StateFlow<DictationLanguage> = _language.asStateFlow()

    init {
        scope.launch {
            dao.observeAll().collect { rows ->
                val values = rows.associate { it.key to it.value }

                values[KEY_ENGINE]
                    ?.let { raw -> runCatching { EngineChoice.valueOf(raw) }.getOrNull() }
                    ?.let { _engineChoice.value = it }

                values[KEY_POST_PROCESSING]
                    ?.toBooleanStrictOrNull()
                    ?.let { _postProcessing.value = it }

                values[KEY_NEVER_UPLOAD]
                    ?.toBooleanStrictOrNull()
                    ?.let { _neverUpload.value = it }

                values[KEY_LANGUAGE]
                    ?.let { raw -> runCatching { DictationLanguage.valueOf(raw) }.getOrNull() }
                    ?.let { _language.value = it }
            }
        }
    }

    fun setEngineChoice(choice: EngineChoice) {
        _engineChoice.value = choice
        write(KEY_ENGINE, choice.name)
    }

    fun setPostProcessing(enabled: Boolean) {
        _postProcessing.value = enabled
        write(KEY_POST_PROCESSING, enabled.toString())
    }

    fun setNeverUpload(enabled: Boolean) {
        _neverUpload.value = enabled
        write(KEY_NEVER_UPLOAD, enabled.toString())
    }

    fun setLanguage(language: DictationLanguage) {
        _language.value = language
        write(KEY_LANGUAGE, language.name)
    }

    private fun write(key: String, value: String) {
        scope.launch { dao.upsert(SettingEntity(key = key, value = value)) }
    }

    private companion object {
        const val KEY_ENGINE = "engine"
        const val KEY_POST_PROCESSING = "post_processing"
        const val KEY_NEVER_UPLOAD = "never_upload"
        const val KEY_LANGUAGE = "language"
    }
}
