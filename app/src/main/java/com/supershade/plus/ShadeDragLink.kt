package com.supershade.plus

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * How far the shade panel has been pulled up towards closing, 0 (resting) to 1 (off the top).
 * ShadeRoot publishes it; the window manager eases the blur behind the shade out with it, so the
 * blur is gone when the panel is, instead of lingering for a moment after it has left.
 */
object ShadeDragLink {
    val fraction = MutableStateFlow(0f)

    /**
     * Whether the notification list can scroll at all. When it can't (a few short cards), a swipe
     * up anywhere on the page closes the shade, handled by the shade itself instead of the list.
     */
    val feedScrollable = MutableStateFlow(true)
}
