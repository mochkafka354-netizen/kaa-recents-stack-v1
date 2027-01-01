package com.kaa.recentsstack;

public final class Config {
    public static final String PREFS = "stack_prefs";

    // true: catat daftar child RecentsView ke logcat (tag KaaStack) untuk debug bayangan
    public static final boolean DEBUG = false;

    public static final String K_ENABLED = "enabled";
    public static final String K_CARDS   = "cards";
    public static final String K_RADIUS  = "radius";
    public static final String K_PEEK    = "peek";
    public static final String K_STEP    = "step";
    public static final String K_CURVE   = "curve";
    public static final String K_WIDTH   = "width";

    public static final boolean DEF_ENABLED = true;
    public static final int DEF_CARDS  = 4;
    public static final int DEF_RADIUS = 35;
    public static final int DEF_PEEK   = 22;
    public static final int DEF_STEP   = 5;
    public static final int DEF_CURVE  = 10;
    public static final int DEF_WIDTH  = 100;

    private Config() {}
}
