package com.airbnb.lottie.parser;

import android.graphics.PointF;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import androidx.annotation.Nullable;
import androidx.collection.SparseArrayCompat;
import androidx.constraintlayout.core.motion.utils.TypedValues;
import androidx.core.view.animation.PathInterpolatorCompat;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.parser.moshi.JsonReader;
import com.airbnb.lottie.utils.MiscUtils;
import com.airbnb.lottie.utils.Utils;
import com.airbnb.lottie.value.Keyframe;
import java.io.IOException;
import java.lang.ref.WeakReference;

/* loaded from: classes56.dex */
class KeyframeParser {
    private static final float MAX_CP_VALUE = 100.0f;
    private static SparseArrayCompat<WeakReference<Interpolator>> pathInterpolatorCache;
    private static final Interpolator LINEAR_INTERPOLATOR = new LinearInterpolator();
    static JsonReader.Options NAMES = JsonReader.Options.of("t", "s", "e", "o", "i", "h", TypedValues.Transition.S_TO, "ti");
    static JsonReader.Options INTERPOLATOR_NAMES = JsonReader.Options.of("x", "y");

    KeyframeParser() {
    }

    private static SparseArrayCompat<WeakReference<Interpolator>> pathInterpolatorCache() {
        if (pathInterpolatorCache == null) {
            pathInterpolatorCache = new SparseArrayCompat<>();
        }
        return pathInterpolatorCache;
    }

    @Nullable
    private static WeakReference<Interpolator> getInterpolator(int hash) {
        WeakReference<Interpolator> weakReference;
        synchronized (KeyframeParser.class) {
            weakReference = pathInterpolatorCache().get(hash);
        }
        return weakReference;
    }

    private static void putInterpolator(int hash, WeakReference<Interpolator> interpolator) {
        synchronized (KeyframeParser.class) {
            pathInterpolatorCache.put(hash, interpolator);
        }
    }

    static <T> Keyframe<T> parse(JsonReader reader, LottieComposition composition, float scale, ValueParser<T> valueParser, boolean animated, boolean multiDimensional) throws IOException {
        if (animated && multiDimensional) {
            return parseMultiDimensionalKeyframe(composition, reader, scale, valueParser);
        }
        if (animated) {
            return parseKeyframe(composition, reader, scale, valueParser);
        }
        return parseStaticValue(reader, scale, valueParser);
    }

    private static <T> Keyframe<T> parseKeyframe(LottieComposition composition, JsonReader reader, float scale, ValueParser<T> valueParser) throws IOException {
        Interpolator interpolator;
        T t;
        PointF cp1 = null;
        PointF cp2 = null;
        float startFrame = 0.0f;
        T endValue = null;
        boolean hold = false;
        PointF pathCp1 = null;
        PointF pathCp2 = null;
        reader.beginObject();
        T endValue2 = null;
        while (reader.hasNext()) {
            switch (reader.selectName(NAMES)) {
                case 0:
                    startFrame = (float) reader.nextDouble();
                    break;
                case 1:
                    T startValue = valueParser.parse(reader, scale);
                    endValue2 = startValue;
                    break;
                case 2:
                    endValue = valueParser.parse(reader, scale);
                    break;
                case 3:
                    cp1 = JsonUtils.jsonToPoint(reader, 1.0f);
                    break;
                case 4:
                    cp2 = JsonUtils.jsonToPoint(reader, 1.0f);
                    break;
                case 5:
                    if (reader.nextInt() != 1) {
                        hold = false;
                        break;
                    } else {
                        hold = true;
                        break;
                    }
                case 6:
                    pathCp1 = JsonUtils.jsonToPoint(reader, scale);
                    break;
                case 7:
                    pathCp2 = JsonUtils.jsonToPoint(reader, scale);
                    break;
                default:
                    reader.skipValue();
                    break;
            }
        }
        reader.endObject();
        if (hold) {
            interpolator = LINEAR_INTERPOLATOR;
            t = endValue2;
        } else if (cp1 != null && cp2 != null) {
            interpolator = interpolatorFor(cp1, cp2);
            t = endValue;
        } else {
            interpolator = LINEAR_INTERPOLATOR;
            t = endValue;
        }
        Keyframe<T> keyframe = new Keyframe<>(composition, endValue2, t, interpolator, startFrame, null);
        keyframe.pathCp1 = pathCp1;
        keyframe.pathCp2 = pathCp2;
        return keyframe;
    }

    private static <T> Keyframe<T> parseMultiDimensionalKeyframe(LottieComposition composition, JsonReader reader, float scale, ValueParser<T> valueParser) throws IOException {
        T t;
        Keyframe<T> keyframe;
        PointF cp1 = null;
        PointF cp2 = null;
        PointF xCp1 = null;
        PointF xCp2 = null;
        PointF yCp1 = null;
        PointF yCp2 = null;
        float startFrame = 0.0f;
        T endValue = null;
        boolean hold = false;
        Interpolator interpolator = null;
        Interpolator xInterpolator = null;
        Interpolator yInterpolator = null;
        PointF pathCp1 = null;
        PointF pathCp2 = null;
        reader.beginObject();
        T endValue2 = null;
        while (reader.hasNext()) {
            switch (reader.selectName(NAMES)) {
                case 0:
                    startFrame = (float) reader.nextDouble();
                    break;
                case 1:
                    T startValue = valueParser.parse(reader, scale);
                    endValue2 = startValue;
                    break;
                case 2:
                    endValue = valueParser.parse(reader, scale);
                    break;
                case 3:
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        reader.beginObject();
                        float xCp1x = 0.0f;
                        float xCp1y = 0.0f;
                        float yCp1x = 0.0f;
                        float yCp1y = 0.0f;
                        while (reader.hasNext()) {
                            switch (reader.selectName(INTERPOLATOR_NAMES)) {
                                case 0:
                                    if (reader.peek() == JsonReader.Token.NUMBER) {
                                        xCp1x = (float) reader.nextDouble();
                                        yCp1x = xCp1x;
                                        break;
                                    } else {
                                        reader.beginArray();
                                        xCp1x = (float) reader.nextDouble();
                                        if (reader.peek() == JsonReader.Token.NUMBER) {
                                            yCp1x = (float) reader.nextDouble();
                                        } else {
                                            yCp1x = xCp1x;
                                        }
                                        reader.endArray();
                                        break;
                                    }
                                case 1:
                                    if (reader.peek() == JsonReader.Token.NUMBER) {
                                        xCp1y = (float) reader.nextDouble();
                                        yCp1y = xCp1y;
                                        break;
                                    } else {
                                        reader.beginArray();
                                        xCp1y = (float) reader.nextDouble();
                                        if (reader.peek() == JsonReader.Token.NUMBER) {
                                            yCp1y = (float) reader.nextDouble();
                                        } else {
                                            yCp1y = xCp1y;
                                        }
                                        reader.endArray();
                                        break;
                                    }
                                default:
                                    reader.skipValue();
                                    break;
                            }
                        }
                        xCp1 = new PointF(xCp1x, xCp1y);
                        yCp1 = new PointF(yCp1x, yCp1y);
                        reader.endObject();
                        break;
                    } else {
                        cp1 = JsonUtils.jsonToPoint(reader, scale);
                        break;
                    }
                case 4:
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        reader.beginObject();
                        float xCp2x = 0.0f;
                        float xCp2y = 0.0f;
                        float yCp2x = 0.0f;
                        float yCp2y = 0.0f;
                        while (reader.hasNext()) {
                            switch (reader.selectName(INTERPOLATOR_NAMES)) {
                                case 0:
                                    if (reader.peek() == JsonReader.Token.NUMBER) {
                                        xCp2x = (float) reader.nextDouble();
                                        yCp2x = xCp2x;
                                        break;
                                    } else {
                                        reader.beginArray();
                                        xCp2x = (float) reader.nextDouble();
                                        if (reader.peek() == JsonReader.Token.NUMBER) {
                                            yCp2x = (float) reader.nextDouble();
                                        } else {
                                            yCp2x = xCp2x;
                                        }
                                        reader.endArray();
                                        break;
                                    }
                                case 1:
                                    if (reader.peek() == JsonReader.Token.NUMBER) {
                                        xCp2y = (float) reader.nextDouble();
                                        yCp2y = xCp2y;
                                        break;
                                    } else {
                                        reader.beginArray();
                                        xCp2y = (float) reader.nextDouble();
                                        if (reader.peek() == JsonReader.Token.NUMBER) {
                                            yCp2y = (float) reader.nextDouble();
                                        } else {
                                            yCp2y = xCp2y;
                                        }
                                        reader.endArray();
                                        break;
                                    }
                                default:
                                    reader.skipValue();
                                    break;
                            }
                        }
                        xCp2 = new PointF(xCp2x, xCp2y);
                        yCp2 = new PointF(yCp2x, yCp2y);
                        reader.endObject();
                        break;
                    } else {
                        cp2 = JsonUtils.jsonToPoint(reader, scale);
                        break;
                    }
                case 5:
                    if (reader.nextInt() != 1) {
                        hold = false;
                        break;
                    } else {
                        hold = true;
                        break;
                    }
                case 6:
                    pathCp1 = JsonUtils.jsonToPoint(reader, scale);
                    break;
                case 7:
                    pathCp2 = JsonUtils.jsonToPoint(reader, scale);
                    break;
                default:
                    reader.skipValue();
                    break;
            }
        }
        reader.endObject();
        if (hold) {
            interpolator = LINEAR_INTERPOLATOR;
            t = endValue2;
        } else if (cp1 != null && cp2 != null) {
            interpolator = interpolatorFor(cp1, cp2);
            t = endValue;
        } else if (xCp1 != null && yCp1 != null && xCp2 != null && yCp2 != null) {
            xInterpolator = interpolatorFor(xCp1, xCp2);
            yInterpolator = interpolatorFor(yCp1, yCp2);
            t = endValue;
        } else {
            interpolator = LINEAR_INTERPOLATOR;
            t = endValue;
        }
        if (xInterpolator != null && yInterpolator != null) {
            keyframe = new Keyframe<>(composition, endValue2, t, xInterpolator, yInterpolator, startFrame, null);
        } else {
            keyframe = new Keyframe<>(composition, endValue2, t, interpolator, startFrame, null);
        }
        keyframe.pathCp1 = pathCp1;
        keyframe.pathCp2 = pathCp2;
        return keyframe;
    }

    private static Interpolator interpolatorFor(PointF cp1, PointF cp2) {
        Interpolator interpolator = null;
        cp1.x = MiscUtils.clamp(cp1.x, -1.0f, 1.0f);
        cp1.y = MiscUtils.clamp(cp1.y, -100.0f, MAX_CP_VALUE);
        cp2.x = MiscUtils.clamp(cp2.x, -1.0f, 1.0f);
        cp2.y = MiscUtils.clamp(cp2.y, -100.0f, MAX_CP_VALUE);
        int hash = Utils.hashFor(cp1.x, cp1.y, cp2.x, cp2.y);
        WeakReference<Interpolator> interpolatorRef = getInterpolator(hash);
        if (interpolatorRef != null) {
            Interpolator interpolator2 = interpolatorRef.get();
            interpolator = interpolator2;
        }
        if (interpolatorRef == null || interpolator == null) {
            try {
                interpolator = PathInterpolatorCompat.create(cp1.x, cp1.y, cp2.x, cp2.y);
            } catch (IllegalArgumentException e) {
                if ("The Path cannot loop back on itself.".equals(e.getMessage())) {
                    interpolator = PathInterpolatorCompat.create(Math.min(cp1.x, 1.0f), cp1.y, Math.max(cp2.x, 0.0f), cp2.y);
                } else {
                    interpolator = new LinearInterpolator();
                }
            }
            try {
                putInterpolator(hash, new WeakReference(interpolator));
            } catch (ArrayIndexOutOfBoundsException e2) {
            }
        }
        return interpolator;
    }

    private static <T> Keyframe<T> parseStaticValue(JsonReader reader, float scale, ValueParser<T> valueParser) throws IOException {
        T value = valueParser.parse(reader, scale);
        return new Keyframe<>(value);
    }
}
