package ua.chyzhevskyi.ohmlette.tools

import android.content.Context

/** Private catalog metadata, independent of component cards and calculator input. */
class CatalogPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("tool_catalog", Context.MODE_PRIVATE)
    private val knownIds get() = allWorkbenchTools.map { it.id }.toSet()

    fun favorites(): Set<String> = preferences.getStringSet("favorites", emptySet())
        .orEmpty().toSet().intersect(knownIds)

    fun recent(): List<String> = preferences.getString("recent", "").orEmpty()
        .split("|").filter { it in knownIds }.distinct().take(RECENT_LIMIT)

    fun toggleFavorite(id: String): Set<String> {
        val updated = favorites().toMutableSet()
        if(id in knownIds && !updated.remove(id)) updated.add(id)
        preferences.edit().putStringSet("favorites", updated).apply()
        return updated.toSet()
    }

    fun recordOpened(id: String): List<String> {
        val updated = (listOf(id) + recent()).filter { it in knownIds }.distinct().take(RECENT_LIMIT)
        preferences.edit().putString("recent", updated.joinToString("|")).apply()
        return updated
    }

    private companion object { const val RECENT_LIMIT = 4 }
}
