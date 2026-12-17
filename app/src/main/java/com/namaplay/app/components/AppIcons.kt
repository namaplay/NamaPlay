package com.namaplay.app.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namaplay.app.data.model.FavoritesSort

/**
 * Round 69 — one shared icon language for menus, section headings
 * and tabs, extending the round-68 filter icons ([FilterLeading] /
 * [genreIconForTitle] in GenreFilterComponents) instead of inventing
 * a second style: same Material filled icons, same 16–20dp sizes,
 * same tints (primary for headings/selected, onSurfaceVariant for
 * menu rows, error for destructive actions). Display only — no
 * behaviour, order or selection semantics change anywhere these are
 * used, and every icon is decorative next to its existing label
 * (contentDescription = null; the label carries the meaning).
 */

/** Icon for a details-page genre/collection chip: the exact
 * round-68 filter mapping, generic Movie for an unknown title. */
internal fun genreChipIcon(title: String): ImageVector =
    genreIconForTitle(title) ?: Icons.Default.Movie

/** Favourites sort icons (phone ⋮ sort menu + TV sort menu), in the
 * round-68 sort language: manual order, newest/oldest by date,
 * rating low/high by grade. */
internal fun favoritesSortIcon(sort: FavoritesSort): ImageVector = when (sort) {
    FavoritesSort.CUSTOM -> Icons.Default.Sort
    FavoritesSort.NEWEST -> Icons.Default.FiberNew
    FavoritesSort.OLDEST -> Icons.Default.History
    FavoritesSort.RATING_LOW -> Icons.Outlined.StarBorder
    FavoritesSort.RATING_HIGH -> Icons.Default.Star
}

/** «انتقال به قبل» — logical back direction (auto-mirrored in RTL,
 * so it always points towards the earlier slot). */
internal val MoveEarlierIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack

/** «انتقال به بعد» — logical forward direction (auto-mirrored). */
internal val MoveLaterIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowForward

/** Leading icon for one dropdown/context-menu action row. */
@Composable
fun MenuActionIcon(
    icon: ImageVector,
    destructive: Boolean = false,
    selected: Boolean = false
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = when {
            destructive -> MaterialTheme.colorScheme.error
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(20.dp)
    )
}

/**
 * A section heading with its icon: the existing heading style
 * (titleMedium, bold, primary) unchanged, with a 20dp primary icon
 * and an 8dp gap in front — the same treatment the round-68
 * All-Filters sheet sections already use. [modifier] carries the
 * call site's own padding/weight exactly as the bare Text did.
 */
@Composable
fun SectionHeading(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Empty-state line («نتیجه‌ای یافت نشد»): search icon + label,
 * same muted tone the bare text used. */
@Composable
fun NoResultsMessage(
    text: String,
    color: androidx.compose.ui.graphics.Color =
        MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, color = color)
    }
}

/** Alert-dialog title with its action icon (delete/rename/create…),
 * keeping the dialog's default title text style. */
@Composable
fun DialogTitle(
    text: String,
    icon: ImageVector,
    destructive: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text = text)
    }
}
