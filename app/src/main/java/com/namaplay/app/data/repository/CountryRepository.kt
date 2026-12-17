package com.namaplay.app.data.repository

import android.content.Context

import com.namaplay.app.data.model.Country
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class CountryRepository(context: Context) : BaseRepository(context) {
    private val BASE_URL = "${com.namaplay.app.data.model.ServerSettings.DEFAULT_SERVER_1}/api/country/all"

    /**
     * Round 12 — the country list is cached in memory for the session
     * (the 85-entry list is fetched by Movies, Series, Country and
     * Search screens; one download serves them all). [forceRefresh]
     * bypasses the cache. The returned list is cleaned: the dead
     * duplicate Iran (id 37, returns 0 items — the real Iran is id 35)
     * is skipped, and duplicate titles are de-duplicated (the first
     * entry wins).
     *
     * Round 68, item 2: Iran is moved to the head of the list
     * ([CountryNames.iranFirst] — stable, the rest keep server
     * order, آذربایجان no longer first). Doing it here, at the one
     * source, puts Iran first in every catalogue country list at
     * once: the Search flag rows (phone + TV), the Movies / Series /
     * Search filter country options, and any future consumer.
     */
    suspend fun getAllCountries(forceRefresh: Boolean = false): List<Country> {
        if (!forceRefresh) cachedCountries?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val url = "$BASE_URL/$API_KEY/"
                val jsonData = executeRequest(url) { Request.Builder().url(it).build() }
                CountryNames.iranFirst(
                    parseCountries(jsonData)
                        .filter { it.id != DEAD_DUPLICATE_IRAN_ID }
                        .distinctBy { it.title.trim() }
                ) { it.title }
                    .also { cachedCountries = it }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                throw Exception("Error fetching countries: ${e.message}")
            }
        }
    }

    companion object {
        /** Dead duplicate Iran entry: returns 0 items (real Iran is id 35). */
        const val DEAD_DUPLICATE_IRAN_ID = 37

        @Volatile
        private var cachedCountries: List<Country>? = null
    }
    
    private fun parseCountries(jsonData: String): List<Country> {
        val jsonArray = JSONArray(jsonData)
        val countries = mutableListOf<Country>()
        
        for (i in 0 until jsonArray.length()) {
            try {
                val countryObj = jsonArray.getJSONObject(i)
                countries.add(
                    Country(
                        id = countryObj.optInt("id", 0),
                        title = countryObj.optString("title", "Unknown"),
                        image = countryObj.optString("image", "")
                    )
                )
            } catch (e: Exception) {
                // Skip countries that fail to parse
                continue
            }
        }
        
        return countries
    }
}
