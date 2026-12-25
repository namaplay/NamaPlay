package com.namaplay.app.utils

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.namaplay.app.R

/**
 * App lock (device lock) + Hide in recents.
 *
 * App lock uses the phone's own lock — fingerprint / face (BIOMETRIC_STRONG)
 * or the device PIN / pattern / password (DEVICE_CREDENTIAL) — through
 * androidx BiometricPrompt. There is no app PIN and nothing to forget: if the
 * phone has no usable lock, the app lock simply cannot turn on, and if the
 * device lock is removed afterwards the app opens anyway instead of trapping
 * the user (fail-open, see [lockIfAvailable]).
 *
 * When to prompt: on cold start, and when the whole app returns from the
 * background. [ProcessLifecycleOwner] is what makes that distinction:
 * it fires ON_STOP only when *every* activity is stopped, so switching
 * between MainActivity and VideoPlayerActivity (in-app navigation) and
 * rotation (MainActivity handles configChanges) never re-prompt. On top of
 * that a short [BACKGROUND_GRACE_MS] grace means an accidental sub-5-second
 * trip to the home screen does not re-prompt either.
 *
 * The lock screen itself is [com.namaplay.app.screens.AppLockGate] /
 * [com.namaplay.app.screens.AppLockScreen]: an opaque overlay over both
 * activities, with Unlock (re-shows the system prompt) and Exit buttons,
 * so a cancelled/failed prompt is never a dead screen.
 *
 * Hide in recents is FLAG_SECURE on the activity windows. It is the main
 * mechanism and the only one used: excludeFromRecents is deliberately NOT
 * used — it would remove the app from the recents list entirely instead of
 * showing a blank thumbnail, which is not what was asked.
 */
object AppLock {
    private const val TAG = "AppLock"

    /** Trips to the background shorter than this do not re-prompt. */
    private const val BACKGROUND_GRACE_MS = 5_000L

    /** True while the lock screen overlay must cover the app. Compose state. */
    var isLocked by mutableStateOf(false)
        private set

    private var observerRegistered = false
    private var hasEverBeenForeground = false
    private var wentToBackground = false
    private var backgroundedAtMs = 0L

    // The system prompt is auto-shown once per lock engagement (from the
    // activities' onResume). A second flag stops it re-appearing immediately
    // after the user cancels it: the lock screen's Unlock button is the way
    // back in after a cancel, and onResume after the system credential
    // activity finishes must not re-show the prompt unprompted.
    private var promptShowing = false
    private var autoPromptShownForThisLock = false

    /** Usable phone lock for the prompt: strong biometric and/or device credential. */
    fun canAuthenticate(context: Context): Boolean = try {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    } catch (e: Exception) {
        Log.e(TAG, "canAuthenticate failed", e)
        false
    }

    /**
     * Registers the app-foreground observer once (call from MainActivity's
     * onCreate; harmless to call again from VideoPlayerActivity). On a true
     * cold start with the lock on, the app is locked before the first frame
     * is drawn, so content never flashes before the lock screen.
     */
    fun registerAppForegroundObserver(context: Context) {
        if (observerRegistered) return
        observerRegistered = true
        val appContext = context.applicationContext
        if (!hasEverBeenForeground && StorageUtils.isAppLockEnabled(appContext)) {
            lockIfAvailable(appContext)
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val wasBackgrounded = wentToBackground
                    val backgroundedFor =
                        if (wasBackgrounded) SystemClock.elapsedRealtime() - backgroundedAtMs else 0L
                    wentToBackground = false
                    hasEverBeenForeground = true
                    if (wasBackgrounded && backgroundedFor > BACKGROUND_GRACE_MS) {
                        lockIfAvailable(appContext)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    wentToBackground = true
                    backgroundedAtMs = SystemClock.elapsedRealtime()
                }
                else -> { /* Only start/stop matter for the lock. */ }
            }
        })
    }

    /** Locks if the phone can still authenticate; otherwise fails open. */
    private fun lockIfAvailable(context: Context) {
        if (!StorageUtils.isAppLockEnabled(context)) return
        if (canAuthenticate(context)) {
            autoPromptShownForThisLock = false
            isLocked = true
        } else {
            // The device lock was removed after App lock was turned on.
            // Never trap the user: open the app and switch App lock off
            // (one toast explains it) instead of showing an unpassable lock.
            isLocked = false
            StorageUtils.setAppLockEnabled(context, false)
            try {
                // context here is the applicationContext (never
                // locale-wrapped), so resolve the string through the
                // app language — same fix as the poster-download toast.
                Toast.makeText(
                    context,
                    LanguageUtils.wrapContext(context)
                        .getString(R.string.app_lock_disabled_no_device_lock),
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Exception) {
                // A toast must never break the fail-open path.
            }
            Log.w(TAG, "App lock disabled: no device lock is set any more")
        }
    }

    fun unlock() {
        isLocked = false
        promptShowing = false
        autoPromptShownForThisLock = false
    }

    /**
     * Authentication became impossible (e.g. the device lock was removed):
     * fail open, never trap the user — unlock, switch App lock off so it
     * does not keep trying, and explain once with a toast.
     */
    private fun failOpenDisable(activity: FragmentActivity) {
        promptShowing = false
        unlock()
        StorageUtils.setAppLockEnabled(activity, false)
        try {
            Toast.makeText(
                activity,
                activity.getString(R.string.app_lock_disabled_no_device_lock),
                Toast.LENGTH_LONG
            ).show()
        } catch (_: Exception) {
            // A toast must never break the fail-open path.
        }
    }

    /**
     * Shows the system prompt if the app is locked. Called from each
     * activity's onResume (the safe point for BiometricPrompt's fragment
     * transaction). Only auto-shows once per lock engagement; after a
     * cancel the lock screen's Unlock button re-shows it on demand.
     */
    fun promptIfLocked(activity: FragmentActivity) {
        if (!isLocked || promptShowing || autoPromptShownForThisLock) return
        autoPromptShownForThisLock = true
        promptShowing = true
        authenticate(
            activity,
            onSuccess = { unlock() },
            onUnavailable = { failOpenDisable(activity) },
            onCancelled = { promptShowing = false }
        )
    }

    /** Manual unlock attempt from the lock screen's Unlock button. */
    fun authenticateForUnlock(activity: FragmentActivity) {
        if (!isLocked || promptShowing) return
        promptShowing = true
        authenticate(
            activity,
            onSuccess = { unlock() },
            onUnavailable = { failOpenDisable(activity) },
            onCancelled = { promptShowing = false }
        )
    }

    /**
     * Shows the system biometric / device-credential prompt.
     *
     * Must be hosted by a FragmentActivity — androidx BiometricPrompt has no
     * plain-Activity constructor, which is why MainActivity and
     * VideoPlayerActivity both extend FragmentActivity now. No negative
     * button is set: one is forbidden when DEVICE_CREDENTIAL is allowed
     * (the system prompt provides its own cancel).
     *
     * onAuthenticationFailed (wrong finger/face) is intentionally a no-op:
     * the system prompt stays up and the user can simply try again.
     * onAuthenticationError (cancel, lockout, ...) never unlocks; the lock
     * screen stays up with Unlock / Exit.
     */
    fun authenticate(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onUnavailable: (() -> Unit)? = null,
        onCancelled: (() -> Unit)? = null
    ) {
        if (!canAuthenticate(activity)) {
            onUnavailable?.invoke()
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    Log.w(TAG, "Authentication error $errorCode: $errString")
                    when (errorCode) {
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE,
                        BiometricPrompt.ERROR_HW_NOT_PRESENT -> onUnavailable?.invoke()
                        // ERROR_USER_CANCELED, ERROR_NEGATIVE_BUTTON, ERROR_LOCKOUT,
                        // ERROR_LOCKOUT_PERMANENT, ERROR_TIMEOUT, ... : stay locked;
                        // the lock screen offers Retry (Unlock) and Exit.
                        else -> onCancelled?.invoke()
                    }
                }

                override fun onAuthenticationFailed() {
                    // Wrong biometric: the system prompt stays open for a retry.
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.app_lock_prompt_title))
            .setSubtitle(activity.getString(R.string.app_lock_prompt_subtitle))
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        try {
            prompt.authenticate(info)
        } catch (e: Exception) {
            // A throwing authenticate() (e.g. activity finishing, fragment
            // state already saved) is transient, not proof that auth is
            // impossible: routing it to onUnavailable permanently switched
            // App lock off. Stay locked; the user can retry from the lock
            // screen. Genuine unavailability still arrives via
            // canAuthenticate / onAuthenticationError above.
            Log.e(TAG, "BiometricPrompt.authenticate failed", e)
            onCancelled?.invoke()
        }
    }

    /**
     * Hide in recents: FLAG_SECURE on the window. Applied in both
     * activities' onCreate (from the persisted setting) and immediately
     * when the Settings toggle changes. While on, the recents card shows a
     * blank thumbnail and screenshots / screen recordings of the app are
     * blocked too (same flag). No excludeFromRecents is used anywhere.
     */
    fun applyHideInRecents(activity: Activity) {
        try {
            if (StorageUtils.isHideInRecentsEnabled(activity)) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error applying FLAG_SECURE", e)
        }
    }
}

/**
 * Round 112: what a hardware key may do while the app lock is
 * engaged. The lock overlay alone was not a barrier for keys:
 * touches fell through it (it only painted a background), TV
 * D-pad focus stayed on the covered content, and the player's
 * dispatchKeyEvent/onKeyDown kept acting on media/D-pad keys
 * behind it (play/pause, seek, settings dialog) — a full
 * bypass with a remote. Activities consult this policy first
 * while [AppLock.isLocked].
 */
enum class AppLockKeyAction {
    /** Let the key reach the lock screen (focus + activate its buttons). */
    LOCK_UI,

    /** Consume the key; nothing behind the lock may react to it. */
    SWALLOW,

    /** System keys (volume etc.) keep their normal behaviour. */
    PASS_THROUGH
}

/** Pure key policy for the locked state (round 112, unit-tested). */
fun appLockKeyAction(keyCode: Int): AppLockKeyAction = when (keyCode) {
    // Focus movement between Unlock / Exit and activating them.
    // Content focus is disabled by AppLockGate while locked, so
    // these can only land on the lock screen's own buttons.
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_BUTTON_A -> AppLockKeyAction.LOCK_UI
    // Back must not navigate/exit behind the lock (the Exit
    // button is the way out); media/menu keys must not resume
    // playback, seek or open player dialogs behind it.
    KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE,
    KeyEvent.KEYCODE_MENU,
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY,
    KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP,
    KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
    KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS,
    KeyEvent.KEYCODE_MEDIA_RECORD,
    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START,
    KeyEvent.KEYCODE_BUTTON_SELECT -> AppLockKeyAction.SWALLOW
    // Volume and everything else: the system's business, not
    // the covered content's (content focus is disabled and
    // the player checks this policy before its own handling).
    else -> AppLockKeyAction.PASS_THROUGH
}

/**
 * Round 112: dialogs, menus and sheets live in their own
 * windows, which Compose stacks ABOVE the lock overlay — a
 * dialog left open when the lock engaged (returning from the
 * background) stayed visible and tappable over the lock
 * screen, and a menu/sheet likewise. Every shared window
 * surface (GlassAlertDialog / GlassDropdownMenu,
 * AppAlertDialog / AppDialog / AppModalBottomSheet /
 * AppDropdownMenu, and PlayerAlertDialog through
 * GlassAlertDialog) calls this first: while locked it fires
 * the surface's own onDismissRequest — so the caller's state
 * really closes, not just hides until unlock — and returns
 * true so the wrapper composes no window at all.
 */
@Composable
fun dismissWindowWhenAppLocked(onDismissRequest: () -> Unit): Boolean {
    val locked = AppLock.isLocked
    val dismiss by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(locked) {
        if (locked) dismiss()
    }
    return locked
}
