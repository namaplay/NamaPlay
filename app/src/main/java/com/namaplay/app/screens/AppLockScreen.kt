package com.namaplay.app.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.namaplay.app.R
import com.namaplay.app.utils.AppLock

/**
 * Wraps an activity's content with the app-lock overlay. When
 * [AppLock.isLocked] is true an opaque full-screen lock screen covers
 * everything (so no content is visible underneath), with Unlock and Exit
 * buttons. The system prompt itself is auto-shown from the activity's
 * onResume via [AppLock.promptIfLocked]; this overlay is what the user
 * lands on if they cancel it, so a cancelled prompt is never a dead screen.
 *
 * Round 112: the overlay used to be only an opaque background — it
 * consumed nothing, so taps, drags and scrolls fell straight through
 * to the covered content, TV D-pad focus stayed on the covered
 * controls (OK activated them), accessibility could still reach
 * them, and Back navigated behind the lock. Dialogs/menus/sheets
 * were worse: their own windows stack above this overlay (they now
 * dismiss themselves while locked — see
 * [com.namaplay.app.utils.dismissWindowWhenAppLocked]). While locked
 * the gate therefore:
 *  - puts a full-screen layer between content and lock screen that
 *    consumes every pointer change in the Initial pass, so no
 *    gesture of any kind reaches the content;
 *  - disables focus for the whole content subtree and clears its
 *    semantics, so neither a remote nor TalkBack can reach it;
 *  - swallows Back (composed after the content, so it wins over
 *    the content's own BackHandlers; Exit is the way out);
 *  - moves focus to the Unlock button, so a TV remote starts on
 *    the lock screen, not wherever it was before locking.
 * The content itself stays composed (navigation state, player
 * position survive an unlock); it is inert, not removed.
 */
@Composable
fun AppLockGate(activity: FragmentActivity, content: @Composable () -> Unit) {
    val locked = AppLock.isLocked
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Focus + accessibility barrier for the covered
                // subtree (round 112). canFocus=false on the
                // container makes it and its children unfocusable.
                .focusProperties { canFocus = !locked }
                .then(
                    if (locked) Modifier.clearAndSetSemantics { }
                    else Modifier
                )
        ) {
            content()
        }
        if (locked) {
            // Touch barrier (round 112): consume every pointer
            // change before the covered content can act on it.
            // A separate sibling UNDER the lock screen, so the
            // Unlock/Exit buttons still receive their taps.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                    .changes.forEach { it.consume() }
                            }
                        }
                    }
            )
            AppLockScreen(
                onUnlockRequest = { AppLock.authenticateForUnlock(activity) },
                onExit = { activity.finish() }
            )
            // Back barrier (round 112): no navigation, no exit
            // dialog, no player close behind the lock.
            BackHandler { /* Locked: Exit button is the way out. */ }
        }
    }
}

@Composable
fun AppLockScreen(
    onUnlockRequest: () -> Unit,
    onExit: () -> Unit
) {
    // Round 112: a TV remote must start on Unlock, not on
    // whatever covered control held focus before locking.
    val unlockFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try { unlockFocus.requestFocus() } catch (_: Exception) { /* Focus target not attached yet; ignore. */ }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Belt and braces with the gate's touch barrier:
            // the lock screen itself also eats taps that miss
            // its buttons instead of letting them fall through.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.app_lock_locked_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.app_lock_locked_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = onUnlockRequest,
                modifier = Modifier.focusRequester(unlockFocus)
            ) {
                Icon(Icons.Default.LockOpen, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.app_lock_unlock))
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onExit) {
                Icon(Icons.Default.Close, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.app_lock_exit))
            }
        }
    }
}
