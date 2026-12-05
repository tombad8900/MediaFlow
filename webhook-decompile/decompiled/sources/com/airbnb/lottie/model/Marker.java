package com.airbnb.lottie.model;

/* loaded from: classes56.dex */
public class Marker {
    private static String CARRIAGE_RETURN = "\r";
    public final float durationFrames;
    private final String name;
    public final float startFrame;

    public Marker(String name, float startFrame, float durationFrames) {
        this.name = name;
        this.durationFrames = durationFrames;
        this.startFrame = startFrame;
    }

    public boolean matchesName(String name) {
        if (this.name.equalsIgnoreCase(name)) {
            return true;
        }
        return this.name.endsWith(CARRIAGE_RETURN) && this.name.substring(0, this.name.length() + (-1)).equalsIgnoreCase(name);
    }
}
