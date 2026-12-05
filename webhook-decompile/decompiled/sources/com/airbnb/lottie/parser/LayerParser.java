package com.airbnb.lottie.parser;

import android.graphics.Color;
import android.graphics.Rect;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.model.animatable.AnimatableFloatValue;
import com.airbnb.lottie.model.animatable.AnimatableTextFrame;
import com.airbnb.lottie.model.animatable.AnimatableTextProperties;
import com.airbnb.lottie.model.animatable.AnimatableTransform;
import com.airbnb.lottie.model.content.ContentModel;
import com.airbnb.lottie.model.content.Mask;
import com.airbnb.lottie.model.layer.Layer;
import com.airbnb.lottie.parser.moshi.JsonReader;
import com.airbnb.lottie.utils.Utils;
import com.airbnb.lottie.value.Keyframe;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* loaded from: classes56.dex */
public class LayerParser {
    private static final JsonReader.Options NAMES = JsonReader.Options.of("nm", "ind", "refId", "ty", "parent", "sw", "sh", "sc", "ks", "tt", "masksProperties", "shapes", "t", "ef", "sr", "st", "w", "h", "ip", "op", "tm", "cl", "hd");
    private static final JsonReader.Options TEXT_NAMES = JsonReader.Options.of("d", "a");
    private static final JsonReader.Options EFFECTS_NAMES = JsonReader.Options.of("nm");

    private LayerParser() {
    }

    public static Layer parse(LottieComposition composition) {
        Rect bounds = composition.getBounds();
        return new Layer(Collections.emptyList(), composition, "__container", -1L, Layer.LayerType.PRE_COMP, -1L, null, Collections.emptyList(), new AnimatableTransform(), 0, 0, 0, 0.0f, 0.0f, bounds.width(), bounds.height(), null, null, Collections.emptyList(), Layer.MatteType.NONE, null, false);
    }

    public static Layer parse(JsonReader reader, LottieComposition composition) throws IOException {
        String layerName = "UNSET";
        Layer.LayerType layerType = null;
        String refId = null;
        long layerId = 0;
        int solidWidth = 0;
        int solidHeight = 0;
        int solidColor = 0;
        int preCompWidth = 0;
        int preCompHeight = 0;
        long parentId = -1;
        float timeStretch = 1.0f;
        float startFrame = 0.0f;
        float inFrame = 0.0f;
        float outFrame = 0.0f;
        String cl = null;
        boolean hidden = false;
        Layer.MatteType matteType = Layer.MatteType.NONE;
        AnimatableTransform transform = null;
        AnimatableTextFrame text = null;
        AnimatableTextProperties textProperties = null;
        AnimatableFloatValue timeRemapping = null;
        List<Mask> masks = new ArrayList<>();
        List<ContentModel> shapes = new ArrayList<>();
        reader.beginObject();
        while (reader.hasNext()) {
            switch (reader.selectName(NAMES)) {
                case 0:
                    layerName = reader.nextString();
                    break;
                case 1:
                    layerId = reader.nextInt();
                    break;
                case 2:
                    refId = reader.nextString();
                    break;
                case 3:
                    int layerTypeInt = reader.nextInt();
                    if (layerTypeInt < Layer.LayerType.UNKNOWN.ordinal()) {
                        layerType = Layer.LayerType.values()[layerTypeInt];
                        break;
                    } else {
                        layerType = Layer.LayerType.UNKNOWN;
                        break;
                    }
                case 4:
                    parentId = reader.nextInt();
                    break;
                case 5:
                    solidWidth = (int) (reader.nextInt() * Utils.dpScale());
                    break;
                case 6:
                    solidHeight = (int) (reader.nextInt() * Utils.dpScale());
                    break;
                case 7:
                    solidColor = Color.parseColor(reader.nextString());
                    break;
                case 8:
                    transform = AnimatableTransformParser.parse(reader, composition);
                    break;
                case 9:
                    int matteTypeIndex = reader.nextInt();
                    if (matteTypeIndex >= Layer.MatteType.values().length) {
                        composition.addWarning("Unsupported matte type: " + matteTypeIndex);
                        break;
                    } else {
                        matteType = Layer.MatteType.values()[matteTypeIndex];
                        switch (matteType) {
                            case LUMA:
                                composition.addWarning("Unsupported matte type: Luma");
                                break;
                            case LUMA_INVERTED:
                                composition.addWarning("Unsupported matte type: Luma Inverted");
                                break;
                        }
                        composition.incrementMatteOrMaskCount(1);
                        break;
                    }
                case 10:
                    reader.beginArray();
                    while (reader.hasNext()) {
                        masks.add(MaskParser.parse(reader, composition));
                    }
                    composition.incrementMatteOrMaskCount(masks.size());
                    reader.endArray();
                    break;
                case 11:
                    reader.beginArray();
                    while (reader.hasNext()) {
                        ContentModel shape = ContentModelParser.parse(reader, composition);
                        if (shape != null) {
                            shapes.add(shape);
                        }
                    }
                    reader.endArray();
                    break;
                case 12:
                    reader.beginObject();
                    while (reader.hasNext()) {
                        switch (reader.selectName(TEXT_NAMES)) {
                            case 0:
                                text = AnimatableValueParser.parseDocumentData(reader, composition);
                                break;
                            case 1:
                                reader.beginArray();
                                if (reader.hasNext()) {
                                    textProperties = AnimatableTextPropertiesParser.parse(reader, composition);
                                }
                                while (reader.hasNext()) {
                                    reader.skipValue();
                                }
                                reader.endArray();
                                break;
                            default:
                                reader.skipName();
                                reader.skipValue();
                                break;
                        }
                    }
                    reader.endObject();
                    break;
                case 13:
                    reader.beginArray();
                    List<String> effectNames = new ArrayList<>();
                    while (reader.hasNext()) {
                        reader.beginObject();
                        while (reader.hasNext()) {
                            switch (reader.selectName(EFFECTS_NAMES)) {
                                case 0:
                                    effectNames.add(reader.nextString());
                                    break;
                                default:
                                    reader.skipName();
                                    reader.skipValue();
                                    break;
                            }
                        }
                        reader.endObject();
                    }
                    reader.endArray();
                    composition.addWarning("Lottie doesn't support layer effects. If you are using them for  fills, strokes, trim paths etc. then try adding them directly as contents  in your shape. Found: " + effectNames);
                    break;
                case 14:
                    timeStretch = (float) reader.nextDouble();
                    break;
                case 15:
                    startFrame = (float) reader.nextDouble();
                    break;
                case 16:
                    preCompWidth = (int) (reader.nextInt() * Utils.dpScale());
                    break;
                case 17:
                    preCompHeight = (int) (reader.nextInt() * Utils.dpScale());
                    break;
                case 18:
                    inFrame = (float) reader.nextDouble();
                    break;
                case 19:
                    outFrame = (float) reader.nextDouble();
                    break;
                case 20:
                    timeRemapping = AnimatableValueParser.parseFloat(reader, composition, false);
                    break;
                case 21:
                    cl = reader.nextString();
                    break;
                case 22:
                    hidden = reader.nextBoolean();
                    break;
                default:
                    reader.skipName();
                    reader.skipValue();
                    break;
            }
        }
        reader.endObject();
        float inFrame2 = inFrame / timeStretch;
        float outFrame2 = outFrame / timeStretch;
        List<Keyframe<Float>> inOutKeyframes = new ArrayList<>();
        if (inFrame2 > 0.0f) {
            Keyframe<Float> preKeyframe = new Keyframe<>(composition, Float.valueOf(0.0f), Float.valueOf(0.0f), null, 0.0f, Float.valueOf(inFrame2));
            inOutKeyframes.add(preKeyframe);
        }
        if (outFrame2 <= 0.0f) {
            outFrame2 = composition.getEndFrame();
        }
        Keyframe<Float> visibleKeyframe = new Keyframe<>(composition, Float.valueOf(1.0f), Float.valueOf(1.0f), null, inFrame2, Float.valueOf(outFrame2));
        inOutKeyframes.add(visibleKeyframe);
        Keyframe<Float> outKeyframe = new Keyframe<>(composition, Float.valueOf(0.0f), Float.valueOf(0.0f), null, outFrame2, Float.valueOf(Float.MAX_VALUE));
        inOutKeyframes.add(outKeyframe);
        if (layerName.endsWith(".ai") || "ai".equals(cl)) {
            composition.addWarning("Convert your Illustrator layers to shape layers.");
        }
        return new Layer(shapes, composition, layerName, layerId, layerType, parentId, refId, masks, transform, solidWidth, solidHeight, solidColor, timeStretch, startFrame, preCompWidth, preCompHeight, text, textProperties, inOutKeyframes, matteType, timeRemapping, hidden);
    }
}
