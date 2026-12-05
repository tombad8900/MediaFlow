package com.airbnb.lottie;

import androidx.annotation.Nullable;
import java.util.Arrays;

/* loaded from: classes56.dex */
public final class LottieResult<V> {

    @Nullable
    private final Throwable exception;

    @Nullable
    private final V value;

    public LottieResult(V value) {
        this.value = value;
        this.exception = null;
    }

    public LottieResult(Throwable exception) {
        this.exception = exception;
        this.value = null;
    }

    @Nullable
    public V getValue() {
        return this.value;
    }

    @Nullable
    public Throwable getException() {
        return this.exception;
    }

    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LottieResult)) {
            return false;
        }
        LottieResult<?> that = (LottieResult) o;
        if (getValue() != null && getValue().equals(that.getValue())) {
            return true;
        }
        if (getException() == null || that.getException() == null) {
            return false;
        }
        return getException().toString().equals(getException().toString());
    }

    public int hashCode() {
        return Arrays.hashCode(new Object[]{getValue(), getException()});
    }
}
