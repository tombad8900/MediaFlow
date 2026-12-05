package com.airbnb.lottie.utils;

import android.util.Log;
import com.airbnb.lottie.L;
import com.airbnb.lottie.LottieLogger;
import java.util.HashSet;
import java.util.Set;

/* loaded from: classes56.dex */
public class LogcatLogger implements LottieLogger {
    private static final Set<String> loggedMessages = new HashSet();

    @Override // com.airbnb.lottie.LottieLogger
    public void debug(String message) {
        debug(message, null);
    }

    @Override // com.airbnb.lottie.LottieLogger
    public void debug(String message, Throwable exception) {
        if (L.DBG) {
            Log.d(L.TAG, message, exception);
        }
    }

    @Override // com.airbnb.lottie.LottieLogger
    public void warning(String message) {
        warning(message, null);
    }

    @Override // com.airbnb.lottie.LottieLogger
    public void warning(String message, Throwable exception) {
        if (!loggedMessages.contains(message)) {
            Log.w(L.TAG, message, exception);
            loggedMessages.add(message);
        }
    }

    @Override // com.airbnb.lottie.LottieLogger
    public void error(String message, Throwable exception) {
        if (L.DBG) {
            Log.d(L.TAG, message, exception);
        }
    }
}
