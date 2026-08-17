package com.glia.widgets.internal.chathead

/**
 * Where a bubble would appear right now — the rendering environment, not the bubble state.
 */
internal sealed interface BubbleContext {
    /** The app is in the foreground, showing [visibleScreen]. */
    data class InApp(val visibleScreen: VisibleScreen) : BubbleContext

    /** The app is in the background, so only a system overlay could be seen. */
    data object AppInBackground : BubbleContext
}

/**
 * Raw lifecycle events pushed by the bubble hosts; the controller derives [BubbleContext] from them.
 */
internal sealed interface BubbleContextEvent {
    /**
     * The topmost resumed screen is now [screen]. The watcher's resumed-activity stack decides which
     * screen is on top, which is what makes the translucent CallActivity case come out right. When the
     * last screen pauses, it is reported again and stays the screen until [AppBackgrounded].
     */
    data class ScreenChanged(val screen: VisibleScreen) : BubbleContextEvent

    /** The app went to the background (process `ON_STOP`). The only event that leaves [BubbleContext.InApp]. */
    data object AppBackgrounded : BubbleContextEvent
}
