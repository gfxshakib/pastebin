package com.example.data.model

enum class PastePrivacy(val apiValue: String, val intValue: Int, val label: String) {
    PUBLIC("0", 0, "Public"),
    UNLISTED("1", 1, "Unlisted"),
    PRIVATE("2", 2, "Private");

    companion object {
        fun fromInt(value: Int): PastePrivacy = entries.firstOrNull { it.intValue == value } ?: PUBLIC
    }
}

enum class PasteExpiration(val apiValue: String, val label: String) {
    NEVER("N", "Never"),
    TEN_MINUTES("10M", "10 Minutes"),
    ONE_HOUR("1H", "1 Hour"),
    ONE_DAY("1D", "1 Day"),
    ONE_WEEK("1W", "1 Week"),
    TWO_WEEKS("2W", "2 Weeks"),
    ONE_MONTH("1M", "1 Month"),
    SIX_MONTHS("6M", "6 Months"),
    ONE_YEAR("1Y", "1 Year");

    companion object {
        fun fromApiValue(value: String): PasteExpiration =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: NEVER
    }
}

data class PasteFormatOption(
    val apiValue: String,
    val displayName: String
)

object PasteFormats {
    val popular: List<PasteFormatOption> = listOf(
        PasteFormatOption("text", "Plain Text"),
        PasteFormatOption("kotlin", "Kotlin"),
        PasteFormatOption("java", "Java"),
        PasteFormatOption("python", "Python"),
        PasteFormatOption("javascript", "JavaScript"),
        PasteFormatOption("typescript", "TypeScript"),
        PasteFormatOption("json", "JSON"),
        PasteFormatOption("xml", "XML"),
        PasteFormatOption("html5", "HTML"),
        PasteFormatOption("css", "CSS"),
        PasteFormatOption("sql", "SQL"),
        PasteFormatOption("bash", "Bash / Shell"),
        PasteFormatOption("cpp", "C++"),
        PasteFormatOption("c", "C"),
        PasteFormatOption("csharp", "C#"),
        PasteFormatOption("go", "Go"),
        PasteFormatOption("rust", "Rust"),
        PasteFormatOption("php", "PHP"),
        PasteFormatOption("ruby", "Ruby"),
        PasteFormatOption("swift", "Swift"),
        PasteFormatOption("dart", "Dart"),
        PasteFormatOption("yaml", "YAML"),
        PasteFormatOption("markdown", "Markdown"),
        PasteFormatOption("ini", "INI / Config"),
        PasteFormatOption("diff", "Diff / Patch")
    )

    fun displayNameFor(apiValue: String): String =
        popular.firstOrNull { it.apiValue.equals(apiValue, ignoreCase = true) }?.displayName
            ?: apiValue.replaceFirstChar { it.uppercase() }
}

data class PastebinUserDetails(
    val username: String,
    val defaultFormat: String,
    val defaultExpiration: String,
    val defaultPrivacy: Int,
    val accountType: String,
    val avatarUrl: String
)

sealed class PastebinException(override val message: String) : Exception(message) {
    class MissingApiKey : PastebinException(
        "Pastebin API key is not configured. Add PASTEBIN_API_KEY in the AI Studio Secrets panel."
    )
    class InvalidPasteKey : PastebinException(
        "Please enter a valid Pastebin key (e.g. DLiSspYT) or pastebin.com URL."
    )
    class AuthenticationRequired : PastebinException(
        "Sign in to your Pastebin account to access this feature."
    )
    class ApiError(detail: String) : PastebinException(detail)
    class NetworkError(detail: String) : PastebinException(detail)
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromString(value: String): AppThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}
