package com.namaplay.app.components

import androidx.compose.ui.unit.dp

/**
 * Round 81, items 1/2/7 — the shared Continue Watching /
 * آخرین تماشاها card decisions, in one place so the Home poster
 * card, the phone history card and the TV history card (same
 * composable) can never drift apart again.
 *
 * Item 1 — long-press targets: holding «ادامهٔ پخش» /
 * «پخش دوباره» must do NOTHING. It used to open the
 * details/delete menu, which Jason rejected: the button is a
 * play button, not a menu button. The press is still consumed
 * (an explicit empty long-click handler), so it cannot fall
 * through to the card body's own long-press menu either.
 * Long-press on the card body or the poster keeps opening the
 * menu exactly as before, and on TV the MENU key still opens it
 * from the focused history pill — only a held OK on that pill
 * (the TV spelling of a button long-press) is a no-op, with its
 * key-up swallowed so it never plays either. Tap/OK still plays
 * directly, poster tap still opens details, trash is untouched.
 */
enum class CwPressTarget { PLAY_BUTTON, CARD_BODY, POSTER }

/** True when a long-press (or TV held OK) on [target] opens the menu. */
fun cwLongPressOpensMenu(target: CwPressTarget): Boolean =
    target != CwPressTarget.PLAY_BUTTON

/**
 * Route a long-press through the item-1 decision. The play
 * button's handler calls this too, so the no-op is the shared
 * rule itself, not an empty lambda someone can "fix" back into
 * opening the menu on one surface only.
 */
inline fun onCwLongPress(target: CwPressTarget, openMenu: () -> Unit) {
    if (cwLongPressOpensMenu(target)) openMenu()
}

/**
 * Round 81, items 2/7 — compact history-card metrics. The card
 * Jason screenshotted was ~215dp tall for one episode: 12dp
 * padding, a 60×90 poster, a two-line title reserve even for a
 * one-line title, then progress and pill rows each with their
 * own generous spacers. These values, plus the title taking
 * only the lines it needs (a full-width list needs no uniform
 * reserve — that stays on the Home poster row) and the
 * finished-episodes count riding in the meta row instead of its
 * own line, bring the same card to ~165dp with every field and
 * action still on it. The empty-section state shrinks with it
 * so «تمام‌شده» empty no longer stretches behind the bottom bar.
 */
object CwCardMetrics {
    val historyCardPadding = 10.dp
    val historyPosterWidth = 54.dp
    val historyPosterHeight = 81.dp
    val historyPosterRadius = 9.dp
    val historyTrashDisc = 38.dp
    val historyPlayPillVerticalPadding = 7.dp
    val homePlayPillVerticalPadding = 5.dp
    val emptyDisc = 48.dp
    val emptyIcon = 24.dp
    val emptyVerticalPadding = 10.dp
}
