package com.serenegiant.utils;

import android.os.Build;

/**
 * Simple utility class to check Android API level
 */
public class BuildCheck {
    
    private BuildCheck() {
        // Utility class
    }
    
    public static boolean isAndroid5() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP;
    }
    
    public static boolean isLollipop() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP;
    }
    
    public static boolean isMarshmallow() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M;
    }
}
