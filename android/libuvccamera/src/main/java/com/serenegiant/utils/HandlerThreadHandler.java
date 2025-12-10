package com.serenegiant.utils;

import android.os.Handler;
import android.os.HandlerThread;

/**
 * Simple utility to create a Handler on a background thread
 */
public class HandlerThreadHandler {
    
    private HandlerThreadHandler() {
        // Utility class
    }
    
    public static Handler createHandler(String name) {
        HandlerThread thread = new HandlerThread(name);
        thread.start();
        return new Handler(thread.getLooper());
    }
}
