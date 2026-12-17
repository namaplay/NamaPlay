package com.namaplay.app.screens

import com.namaplay.app.data.model.FavoriteGroup
import org.junit.Assert.assertEquals
import org.junit.Test

/** Round 69, item 6 — Favourites header shows the selected
 * playlist («همه»/All when All is selected) instead of always
 * «علاقه‌مندی‌ها». */
class FavoritesHeaderRound69Test {

    private val all = FavoriteGroup(id = "default", name = "Favorites", isDefault = true)
    private val movies = FavoriteGroup(id = "g1", name = "فیلم", isDefault = false)
    private val series = FavoriteGroup(id = "g2", name = "سریال", isDefault = false)

    private fun title(showHistory: Boolean, group: FavoriteGroup?) =
        favoritesHeaderTitle(showHistory, group, "آخرین تماشاها", "همه")

    @Test fun `All selected shows All`() {
        assertEquals("همه", title(showHistory = false, group = all))
    }

    @Test fun `playlist selected shows its name`() {
        assertEquals("فیلم", title(showHistory = false, group = movies))
        assertEquals("سریال", title(showHistory = false, group = series))
    }

    @Test fun `history tab keeps its own title`() {
        assertEquals("آخرین تماشاها", title(showHistory = true, group = all))
        assertEquals("آخرین تماشاها", title(showHistory = true, group = movies))
    }

    @Test fun `no selection yet reads as All`() {
        assertEquals("همه", title(showHistory = false, group = null))
    }

    @Test fun `english labels pass through`() {
        assertEquals(
            "All",
            favoritesHeaderTitle(false, all, "Last Watched", "All")
        )
        assertEquals(
            "Weekend",
            favoritesHeaderTitle(
                false,
                FavoriteGroup(id = "g3", name = "Weekend", isDefault = false),
                "Last Watched", "All"
            )
        )
    }
}
