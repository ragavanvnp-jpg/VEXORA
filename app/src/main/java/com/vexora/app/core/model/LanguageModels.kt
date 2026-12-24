package com.vexora.app.core.model

/** Global multi-language support (v1.5.0) - pure logic, unit-tested. */

data class AppLanguage(
    val code: String,          // "" = system default
    val nativeName: String,    // shown in its own script
    val englishName: String,
    val rtl: Boolean = false
)

object LanguageLogic {
    const val SYSTEM_DEFAULT = ""

    val languages: List<AppLanguage> = listOf(
        AppLanguage("en", "English", "English"),
        AppLanguage("ta", "தமிழ்", "Tamil"),
        AppLanguage("ar", "العربية", "Arabic", rtl = true),
        AppLanguage("hi", "हिन्दी", "Hindi"),
        AppLanguage("ml", "മലയാളം", "Malayalam"),
        AppLanguage("te", "తెలుగు", "Telugu"),
        AppLanguage("kn", "ಕನ್ನಡ", "Kannada"),
        AppLanguage("bn", "বাংলা", "Bengali"),
        AppLanguage("ur", "اردو", "Urdu", rtl = true),
        AppLanguage("es", "Español", "Spanish"),
        AppLanguage("fr", "Français", "French"),
        AppLanguage("pt", "Português", "Portuguese"),
        AppLanguage("id", "Bahasa Indonesia", "Indonesian"),
        AppLanguage("de", "Deutsch", "German"),
        AppLanguage("tr", "Türkçe", "Turkish"),
        AppLanguage("ru", "Русский", "Russian"),
        AppLanguage("zh", "中文", "Chinese (Simplified)"),
        AppLanguage("ja", "日本語", "Japanese"),
        AppLanguage("ko", "한국어", "Korean"),
        AppLanguage("th", "ไทย", "Thai"),
        AppLanguage("vi", "Tiếng Việt", "Vietnamese"),
        AppLanguage("fil", "Filipino", "Filipino"),
        AppLanguage("ne", "नेपाली", "Nepali"),
        AppLanguage("si", "සිංහල", "Sinhala"),
        AppLanguage("ps", "پښتو", "Pashto", rtl = true),
        AppLanguage("fa", "فارسی", "Persian", rtl = true),
        AppLanguage("sw", "Kiswahili", "Swahili")
    )

    fun byCode(code: String?): AppLanguage? =
        languages.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

    fun isSupported(code: String?): Boolean = code.isNullOrBlank() || byCode(code) != null

    fun isRtl(code: String?): Boolean = byCode(code)?.rtl == true

    /**
     * Suggested app language for a company country (English display name).
     * Suggestion only - the user can always change it. India stays English
     * (Tamil/Hindi/etc. are one tap away in the picker).
     */
    fun suggestedLanguageCode(countryName: String?): String {
        val c = countryName?.trim()?.lowercase() ?: return "en"
        return when (c) {
            "united arab emirates", "uae", "saudi arabia", "qatar", "kuwait",
            "oman", "bahrain", "egypt", "jordan", "lebanon", "iraq", "yemen",
            "syria", "libya", "algeria", "morocco", "tunisia", "sudan",
            "palestine", "state of palestine" -> "ar"
            "india" -> "en"
            "sri lanka" -> "si"
            "bangladesh" -> "bn"
            "pakistan" -> "ur"
            "nepal" -> "ne"
            "spain", "mexico", "argentina", "colombia", "peru", "chile",
            "venezuela", "ecuador", "bolivia", "paraguay", "uruguay",
            "guatemala", "cuba", "dominican republic", "honduras",
            "nicaragua", "el salvador", "costa rica", "panama" -> "es"
            "france", "belgium", "senegal", "ivory coast", "côte d'ivoire",
            "cameroon", "mali", "burkina faso", "niger", "chad", "guinea" -> "fr"
            "brazil", "portugal", "angola", "mozambique" -> "pt"
            "indonesia", "malaysia" -> "id"
            "germany", "austria", "switzerland" -> "de"
            "turkey", "türkiye", "turkiye" -> "tr"
            "russia", "russian federation", "belarus", "kazakhstan",
            "kyrgyzstan", "uzbekistan", "tajikistan" -> "ru"
            "china", "taiwan", "hong kong" -> "zh"
            "japan" -> "ja"
            "south korea", "korea", "korea, republic of", "north korea" -> "ko"
            "thailand" -> "th"
            "vietnam", "viet nam" -> "vi"
            "philippines" -> "fil"
            "afghanistan" -> "ps"
            "iran", "iran, islamic republic of" -> "fa"
            "kenya", "tanzania", "tanzania, united republic of", "uganda" -> "sw"
            else -> "en"
        }
    }
}
