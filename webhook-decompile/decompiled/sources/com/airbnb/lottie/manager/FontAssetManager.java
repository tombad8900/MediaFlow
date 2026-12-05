package com.airbnb.lottie.manager;

import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import androidx.annotation.Nullable;
import com.airbnb.lottie.FontAssetDelegate;
import com.airbnb.lottie.model.MutablePair;
import com.airbnb.lottie.utils.Logger;
import java.util.HashMap;
import java.util.Map;

/* loaded from: classes56.dex */
public class FontAssetManager {
    private final AssetManager assetManager;

    @Nullable
    private FontAssetDelegate delegate;
    private final MutablePair<String> tempPair = new MutablePair<>();
    private final Map<MutablePair<String>, Typeface> fontMap = new HashMap();
    private final Map<String, Typeface> fontFamilies = new HashMap();
    private String defaultFontFileExtension = ".ttf";

    public FontAssetManager(Drawable.Callback callback, @Nullable FontAssetDelegate delegate) {
        this.delegate = delegate;
        if (!(callback instanceof View)) {
            Logger.warning("LottieDrawable must be inside of a view for images to work.");
            this.assetManager = null;
        } else {
            this.assetManager = ((View) callback).getContext().getAssets();
        }
    }

    public void setDelegate(@Nullable FontAssetDelegate assetDelegate) {
        this.delegate = assetDelegate;
    }

    public void setDefaultFontFileExtension(String defaultFontFileExtension) {
        this.defaultFontFileExtension = defaultFontFileExtension;
    }

    public Typeface getTypeface(String fontFamily, String style) {
        this.tempPair.set(fontFamily, style);
        Typeface typeface = this.fontMap.get(this.tempPair);
        if (typeface != null) {
            return typeface;
        }
        Typeface typefaceWithDefaultStyle = getFontFamily(fontFamily);
        Typeface typeface2 = typefaceForStyle(typefaceWithDefaultStyle, style);
        this.fontMap.put(this.tempPair, typeface2);
        return typeface2;
    }

    private Typeface getFontFamily(String fontFamily) {
        String path;
        Typeface defaultTypeface = this.fontFamilies.get(fontFamily);
        if (defaultTypeface == null) {
            Typeface typeface = null;
            if (this.delegate != null) {
                typeface = this.delegate.fetchFont(fontFamily);
            }
            if (this.delegate != null && typeface == null && (path = this.delegate.getFontPath(fontFamily)) != null) {
                typeface = Typeface.createFromAsset(this.assetManager, path);
            }
            if (typeface == null) {
                String path2 = "fonts/" + fontFamily + this.defaultFontFileExtension;
                typeface = Typeface.createFromAsset(this.assetManager, path2);
            }
            this.fontFamilies.put(fontFamily, typeface);
            return typeface;
        }
        return defaultTypeface;
    }

    private Typeface typefaceForStyle(Typeface typeface, String style) {
        int styleInt = 0;
        boolean containsItalic = style.contains("Italic");
        boolean containsBold = style.contains("Bold");
        if (containsItalic && containsBold) {
            styleInt = 3;
        } else if (containsItalic) {
            styleInt = 2;
        } else if (containsBold) {
            styleInt = 1;
        }
        return typeface.getStyle() == styleInt ? typeface : Typeface.create(typeface, styleInt);
    }
}
