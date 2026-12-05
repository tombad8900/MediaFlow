package com.airbnb.lottie.parser;

import android.graphics.PointF;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.model.animatable.AnimatableFloatValue;
import com.airbnb.lottie.model.animatable.AnimatableIntegerValue;
import com.airbnb.lottie.model.animatable.AnimatablePathValue;
import com.airbnb.lottie.model.animatable.AnimatableScaleValue;
import com.airbnb.lottie.model.animatable.AnimatableSplitDimensionPathValue;
import com.airbnb.lottie.model.animatable.AnimatableTransform;
import com.airbnb.lottie.model.animatable.AnimatableValue;
import com.airbnb.lottie.parser.moshi.JsonReader;
import com.airbnb.lottie.value.Keyframe;
import com.airbnb.lottie.value.ScaleXY;
import java.io.IOException;

/* loaded from: classes56.dex */
public class AnimatableTransformParser {
    private static final JsonReader.Options NAMES = JsonReader.Options.of("a", "p", "s", "rz", "r", "o", "so", "eo", "sk", "sa");
    private static final JsonReader.Options ANIMATABLE_NAMES = JsonReader.Options.of("k");

    private AnimatableTransformParser() {
    }

    public static AnimatableTransform parse(JsonReader reader, LottieComposition composition) throws IOException {
        AnimatableFloatValue rotation = null;
        AnimatableIntegerValue opacity = null;
        AnimatableFloatValue startOpacity = null;
        AnimatableFloatValue endOpacity = null;
        AnimatableFloatValue skew = null;
        AnimatableFloatValue skewAngle = null;
        boolean isObject = reader.peek() == JsonReader.Token.BEGIN_OBJECT;
        if (isObject) {
            reader.beginObject();
        }
        AnimatableScaleValue scale = null;
        AnimatableValue<PointF, PointF> position = null;
        AnimatablePathValue anchorPoint = null;
        while (reader.hasNext()) {
            switch (reader.selectName(NAMES)) {
                case 0:
                    reader.beginObject();
                    AnimatablePathValue anchorPoint2 = anchorPoint;
                    while (reader.hasNext()) {
                        switch (reader.selectName(ANIMATABLE_NAMES)) {
                            case 0:
                                anchorPoint2 = AnimatablePathValueParser.parse(reader, composition);
                                break;
                            default:
                                reader.skipName();
                                reader.skipValue();
                                break;
                        }
                    }
                    reader.endObject();
                    anchorPoint = anchorPoint2;
                    continue;
                case 1:
                    AnimatableValue<PointF, PointF> position2 = AnimatablePathValueParser.parseSplitPath(reader, composition);
                    position = position2;
                    continue;
                case 2:
                    AnimatableScaleValue scale2 = AnimatableValueParser.parseScale(reader, composition);
                    scale = scale2;
                    continue;
                case 3:
                    composition.addWarning("Lottie doesn't support 3D layers.");
                    break;
                case 4:
                    break;
                case 5:
                    opacity = AnimatableValueParser.parseInteger(reader, composition);
                    continue;
                case 6:
                    startOpacity = AnimatableValueParser.parseFloat(reader, composition, false);
                    continue;
                case 7:
                    endOpacity = AnimatableValueParser.parseFloat(reader, composition, false);
                    continue;
                case 8:
                    skew = AnimatableValueParser.parseFloat(reader, composition, false);
                    continue;
                case 9:
                    skewAngle = AnimatableValueParser.parseFloat(reader, composition, false);
                    continue;
                default:
                    reader.skipName();
                    reader.skipValue();
                    continue;
            }
            AnimatableFloatValue rotation2 = AnimatableValueParser.parseFloat(reader, composition, false);
            if (rotation2.getKeyframes().isEmpty()) {
                rotation2.getKeyframes().add(new Keyframe(composition, Float.valueOf(0.0f), Float.valueOf(0.0f), null, 0.0f, Float.valueOf(composition.getEndFrame())));
                rotation = rotation2;
            } else if (((Keyframe) rotation2.getKeyframes().get(0)).startValue == 0) {
                rotation2.getKeyframes().set(0, new Keyframe(composition, Float.valueOf(0.0f), Float.valueOf(0.0f), null, 0.0f, Float.valueOf(composition.getEndFrame())));
                rotation = rotation2;
            } else {
                rotation = rotation2;
            }
        }
        if (isObject) {
            reader.endObject();
        }
        AnimatablePathValue anchorPoint3 = isAnchorPointIdentity(anchorPoint) ? null : anchorPoint;
        AnimatableValue<PointF, PointF> position3 = isPositionIdentity(position) ? null : position;
        if (isRotationIdentity(rotation)) {
            rotation = null;
        }
        AnimatableScaleValue scale3 = isScaleIdentity(scale) ? null : scale;
        if (isSkewIdentity(skew)) {
            skew = null;
        }
        if (isSkewAngleIdentity(skewAngle)) {
            skewAngle = null;
        }
        return new AnimatableTransform(anchorPoint3, position3, scale3, rotation, opacity, startOpacity, endOpacity, skew, skewAngle);
    }

    private static boolean isAnchorPointIdentity(AnimatablePathValue anchorPoint) {
        return anchorPoint == null || (anchorPoint.isStatic() && anchorPoint.getKeyframes().get(0).startValue.equals(0.0f, 0.0f));
    }

    private static boolean isPositionIdentity(AnimatableValue<PointF, PointF> position) {
        return position == null || (!(position instanceof AnimatableSplitDimensionPathValue) && position.isStatic() && position.getKeyframes().get(0).startValue.equals(0.0f, 0.0f));
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static boolean isRotationIdentity(AnimatableFloatValue rotation) {
        return rotation == null || (rotation.isStatic() && ((Float) ((Keyframe) rotation.getKeyframes().get(0)).startValue).floatValue() == 0.0f);
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static boolean isScaleIdentity(AnimatableScaleValue scale) {
        return scale == null || (scale.isStatic() && ((ScaleXY) ((Keyframe) scale.getKeyframes().get(0)).startValue).equals(1.0f, 1.0f));
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static boolean isSkewIdentity(AnimatableFloatValue skew) {
        return skew == null || (skew.isStatic() && ((Float) ((Keyframe) skew.getKeyframes().get(0)).startValue).floatValue() == 0.0f);
    }

    /* JADX WARN: Multi-variable type inference failed */
    private static boolean isSkewAngleIdentity(AnimatableFloatValue skewAngle) {
        return skewAngle == null || (skewAngle.isStatic() && ((Float) ((Keyframe) skewAngle.getKeyframes().get(0)).startValue).floatValue() == 0.0f);
    }
}
