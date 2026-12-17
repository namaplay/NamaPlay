package com.namaplay.app.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.navigation.tvFocusItem
import com.namaplay.app.utils.DeviceUtils

/** Pull-to-refresh has no remote equivalent; expose the same ViewModel action on TV. */
@Composable
fun TvRefreshButton(onClick: () -> Unit) {
    if (!DeviceUtils.isTv(LocalContext.current)) return
    IconButton(onClick = onClick,
        modifier = Modifier.tvFocusItem("screen-refresh").size(48.dp).tvFocusBorder(CircleShape)) {
        // Round 68, item 1: same toned header-glyph tint as the
        // language/theme buttons in glass styles (full primary in
        // DEFAULT) — it sits in the same header row, so a
        // full-strength accent here would stand out against the
        // toned pair. No disc/backing: plain alpha tint.
        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.tv_refresh_content),
            tint = headerGlyphTint())
    }
}
