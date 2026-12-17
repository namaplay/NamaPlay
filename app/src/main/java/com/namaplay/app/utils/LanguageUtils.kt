package com.namaplay.app.utils

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LanguageUtils {
    private const val PREFS_NAME = "app_language_prefs"
    private const val KEY_LANGUAGE = "app_language"
    const val LANGUAGE_ENGLISH = "en"
    const val LANGUAGE_FARSI = "fa"

    /**
     * Round 65 (item 4): in-process cache. getSavedLanguage is
     * called during composition all over the app — twice per
     * poster card, per genre chip, per description field — and
     * every call went through getSharedPreferences + a
     * synchronised map read. The language only changes through
     * [saveLanguage] (same process), so cache it after the first
     * read and update the cache on save.
     */
    @Volatile
    private var cachedLanguage: String? = null

    /**
     * Returns the saved app language code ("en" or "fa"). Defaults to English.
     */
    fun getSavedLanguage(context: Context): String {
        cachedLanguage?.let { return it }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val language = prefs.getString(KEY_LANGUAGE, LANGUAGE_ENGLISH) ?: LANGUAGE_ENGLISH
        cachedLanguage = language
        return language
    }

    /**
     * Saves the selected app language code.
     */
    fun saveLanguage(context: Context, language: String) {
        cachedLanguage = language
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    /**
     * Toggles between English and Farsi, saves the new value and returns it.
     */
    fun toggleLanguage(context: Context): String {
        val newLanguage = if (getSavedLanguage(context) == LANGUAGE_ENGLISH) {
            LANGUAGE_FARSI
        } else {
            LANGUAGE_ENGLISH
        }
        saveLanguage(context, newLanguage)
        return newLanguage
    }

    /**
     * Wraps the given context with the saved app locale so that
     * string resources are resolved in the selected language.
     */
    fun wrapContext(context: Context): Context {
        val language = getSavedLanguage(context)
        val locale = Locale(language)
        Locale.setDefault(locale)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    /**
     * Resolves a string in the saved app language from any context.
     * Needed wherever the context is the applicationContext (view
     * models, WorkManager, broadcast receivers): it is never
     * locale-wrapped, so a plain getString follows the system
     * language instead of the app language (round 54/55).
     */
    fun getLocalizedString(context: Context, resId: Int): String =
        wrapContext(context).getString(resId)

    /**
     * Checks if the given text contains Farsi (Persian) characters.
     * Farsi characters have Unicode values in the range 0x0600 to 0x06FF and 0xFB50 to 0xFDFF.
     */
    fun isFarsiText(text: String): Boolean {
        // Check if the text contains any Farsi characters
        for (char in text) {
            val codePoint = char.toInt()
            // Check for Arabic/Persian script range
            if ((codePoint >= 0x0600 && codePoint <= 0x06FF) || 
                (codePoint >= 0xFB50 && codePoint <= 0xFDFF) ||
                (codePoint >= 0xFE70 && codePoint <= 0xFEFF)) {
                return true
            }
        }
        return false
    }
    
    /**
     * Checks if the given text is primarily in English (Latin characters).
     * This is a simple check that considers text as English if it contains
     * mostly Latin characters (A-Z, a-z) and common punctuation/spaces.
     */
    fun isEnglishText(text: String): Boolean {
        if (text.isEmpty()) return true
        
        var latinCharCount = 0
        var totalCharCount = 0
        
        for (char in text) {
            // Skip spaces, numbers, and common punctuation for this check
            if (char.isLetter()) {
                totalCharCount++
                // Check if it's a Latin character (English alphabet)
                if (char.toLowerCase() in 'a'..'z') {
                    latinCharCount++
                }
            }
        }
        
        // If we have no letters, consider it English
        if (totalCharCount == 0) return true
        
        // Consider it English if more than 50% of letters are Latin
        return (latinCharCount.toDouble() / totalCharCount) > 0.5
    }
    
    /**
     * Checks if the title should be displayed (is in English or other supported languages).
     * Returns true if the title is not in Farsi.
     */
    fun shouldDisplayTitle(title: String): Boolean {
        // If it's Farsi text, don't display
        return !isFarsiText(title)
    }
}