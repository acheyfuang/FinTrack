package com.arnonnut.fintrack

import android.content.Context
import androidx.core.content.edit

/** Everything set in Settings. */
class Rules(context: Context) {
    private val appPrefs = context.getSharedPreferences("apps", Context.MODE_PRIVATE)
    private val wordPrefs = context.getSharedPreferences("words", Context.MODE_PRIVATE)
    private val keywordPrefs = context.getSharedPreferences("keywords", Context.MODE_PRIVATE)
    private val connectionPrefs = context.getSharedPreferences("connection", Context.MODE_PRIVATE)

    /** Package name to the name used in the sheet. */
    val apps: Map<String, String>
        get() = appPrefs.all.mapValues { it.value.toString() }

    fun saveApp(packageName: String, name: String) = appPrefs.edit { putString(packageName, name) }

    fun removeApp(packageName: String) = appPrefs.edit { remove(packageName) }

    var blockedWords: Set<String>
        get() = wordPrefs.getStringSet("blocked", null)?.toSet() ?: setOf("OTP", "รหัส")
        set(value) = wordPrefs.edit { putStringSet("blocked", value) }

    // saved as app, words, type separated by tabs, one per line
    var keywords: List<Keyword>
        get() = keywordPrefs.getString("list", null)?.lines()?.filter { it.isNotEmpty() }?.map {
            val (app, words, type) = it.split("\t")
            Keyword(app, words, type)
        } ?: DefaultKeywords
        set(value) = keywordPrefs.edit {
            putString("list", value.joinToString("\n") { "${oneLine(it.app)}\t${oneLine(it.words)}\t${it.type}" })
        }

    val scriptUrl: String get() = connectionPrefs.getString("url", null).orEmpty()
    val scriptKey: String get() = connectionPrefs.getString("key", null).orEmpty()
    val isConnected: Boolean get() = isScriptUrl(scriptUrl) && scriptKey.isNotBlank()

    fun saveConnection(url: String, key: String) = connectionPrefs.edit {
        putString("url", url)
        putString("key", key)
    }
}

fun isBlocked(text: String, blockedWords: Set<String>): Boolean =
    blockedWords.any { text.contains(it, ignoreCase = true) }

// so a typo can't send bank messages to some other site
fun isScriptUrl(url: String): Boolean =
    url.startsWith("https://script.google.com/") && url.endsWith("/exec")
