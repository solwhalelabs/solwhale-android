package com.solwhalelabs.app.i18n

import android.content.Context
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false,
) {
    EN("en", "English", "English"),
    ES("es", "Español", "Spanish"),
    FR("fr", "Français", "French"),
    DE("de", "Deutsch", "German"),
    PT("pt", "Português", "Portuguese"),
    IT("it", "Italiano", "Italian"),
    EL("el", "Ελληνικά", "Greek"),
    RU("ru", "Русский", "Russian"),
    UK("uk", "Українська", "Ukrainian"),
    TR("tr", "Türkçe", "Turkish"),
    AR("ar", "العربية", "Arabic", isRtl = true),
    JA("ja", "日本語", "Japanese"),
    KO("ko", "한국어", "Korean"),
    ZH("zh", "简体中文", "Simplified Chinese"),
    ;

    companion object {
        fun fromCode(raw: String?): AppLanguage {
            if (raw.isNullOrBlank()) return EN
            val norm = raw.trim().lowercase(Locale.ROOT).substringBefore("-").substringBefore("_")
            return entries.firstOrNull { it.code == norm } ?: EN
        }

        fun detectDeviceDefault(locale: Locale = Locale.getDefault()): AppLanguage {
            return fromCode(locale.language)
        }
    }
}

interface LanguageKvStore {
    fun getCode(): String?
    fun putCode(code: String)
    fun clear()
}

private class PrefsLanguageKvStore(context: Context) : LanguageKvStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun getCode(): String? = prefs.getString(KEY_LANG, null)
    override fun putCode(code: String) {
        prefs.edit().putString(KEY_LANG, code).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_language_pref"
        private const val KEY_LANG = "app_lang_code"
    }
}

/** 100% on-device language persistence (never synced to any server). */
class LanguageStore(private val kv: LanguageKvStore) {
    constructor(context: Context) : this(PrefsLanguageKvStore(context))

    fun load(deviceLocale: Locale = Locale.getDefault()): AppLanguage {
        val saved = kv.getCode()
        return if (!saved.isNullOrBlank()) AppLanguage.fromCode(saved) else AppLanguage.detectDeviceDefault(deviceLocale)
    }

    fun save(language: AppLanguage) {
        kv.putCode(language.code)
    }

    fun clear() {
        kv.clear()
    }
}
