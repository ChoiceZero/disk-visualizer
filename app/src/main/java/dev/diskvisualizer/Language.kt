package dev.diskvisualizer

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** The languages the app is translated into: BCP 47 tag and the language's own name. */
val LANGUAGES = listOf(
    "en" to "English",
    "es" to "Español",
    "fr" to "Français",
    "de" to "Deutsch",
    "it" to "Italiano",
    "pt" to "Português",
    "ru" to "Русский",
    "ja" to "日本語",
    "zh" to "中文",
)

/** A context whose resources use the language [tag], or this context's own (the device's) when it is empty. */
fun Context.withLanguage(tag: String): Context {
    if (tag.isEmpty()) return this
    val config = Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
    return createConfigurationContext(config)
}
