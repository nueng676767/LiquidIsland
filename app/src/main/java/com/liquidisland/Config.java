package com.liquidisland;

final class Config {
    /** Processes that draw the island. Also add the same package to arrays.xml (scope). */
    static final String[] TARGETS = { "com.android.systemui" };

    /** A window whose title or root-view class name matches this gets the liquid glass look.
     *  Watch logcat (tag LiquidIsland) to see real titles and adjust. */
    static final String MATCH = "(?i)dynamic.?bar|island|halo|focus|notch|pill|capsule";

    /** Default accent (idle / no cover art), sampled from the video (red-coral of the camera icon / timer). */
    static final int ACCENT = 0xFFF8594E;
    static final int ACCENT_LIGHT = 0xFFFF9A8F;

    /** Tempo measured from the video's audio, used only when real audio capture is unavailable. */
    static final float FALLBACK_BPM = 199f;

    /** false = if real audio cannot be captured, bars only breathe gently (nothing fake). */
    static final boolean ALLOW_SYNTHETIC_BEAT = false;

    static final int BLUR_RADIUS_PX = 48;
}
