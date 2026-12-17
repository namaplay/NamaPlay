package com.namaplay.app.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.namaplay.app.R
import com.namaplay.app.ui.theme.pressScale

/**
 * Small circular logo shown at the centre of the main header.
 *
 * Round 5 fix: tapping it used to open a promo dialog showing the old
 * project website address (and a banner from the old repo).
 * That dialog and both URLs are deleted. Tapping the logo now simply
 * goes Home — it never shows a URL or an image box.
 */
@Composable
fun NetworkLogoButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    Box(
        modifier = modifier.size(48.dp)
            // Round 60, item 5: press feedback on the shared token
            // (indication stays null — no ripple disc over the logo).
            .pressScale(interaction, pressedScale = 0.92f)
            .settingsFocusBorder(focused, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = stringResource(R.string.home)
            ) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // Round 66, item 5: synchronous painterResource, not Coil
        // AsyncImage. Every section carries its own header, so a
        // section switch composes a fresh logo; the async request
        // could leave the centre of the pill empty for a frame
        // (then pop the logo in) while the rest of the header was
        // already up — part of the header sparkle Jason reported.
        // A bundled drawable needs no loader at all: it is drawn
        // on the header's first frame, every time.
        Image(
            painter = painterResource(R.drawable.splash_logo),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.size(36.dp).clip(CircleShape),
            contentScale = ContentScale.Crop
        )
    }
}
