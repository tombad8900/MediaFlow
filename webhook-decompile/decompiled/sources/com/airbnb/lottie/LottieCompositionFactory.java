package com.airbnb.lottie;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import androidx.annotation.Nullable;
import androidx.annotation.RawRes;
import androidx.annotation.WorkerThread;
import com.airbnb.lottie.model.LottieCompositionCache;
import com.airbnb.lottie.parser.LottieCompositionMoshiParser;
import com.airbnb.lottie.parser.moshi.JsonReader;
import com.airbnb.lottie.utils.Logger;
import com.airbnb.lottie.utils.Utils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import okio.BufferedSource;
import okio.Okio;
import org.json.JSONObject;

/* loaded from: classes56.dex */
public class LottieCompositionFactory {
    private static final Map<String, LottieTask<LottieComposition>> taskCache = new HashMap();
    private static final byte[] MAGIC = {80, 75, 3, 4};

    private LottieCompositionFactory() {
    }

    public static void setMaxCacheSize(int size) {
        LottieCompositionCache.getInstance().resize(size);
    }

    public static void clearCache(Context context) {
        taskCache.clear();
        LottieCompositionCache.getInstance().clear();
        L.networkCache(context).clear();
    }

    public static LottieTask<LottieComposition> fromUrl(Context context, String url) {
        return fromUrl(context, url, "url_" + url);
    }

    public static LottieTask<LottieComposition> fromUrl(final Context context, final String url, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.1
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                LottieResult<LottieComposition> result = L.networkFetcher(context).fetchSync(url, cacheKey);
                if (cacheKey != null && result.getValue() != null) {
                    LottieCompositionCache.getInstance().put(cacheKey, result.getValue());
                }
                return result;
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromUrlSync(Context context, String url) {
        return fromUrlSync(context, url, url);
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromUrlSync(Context context, String url, @Nullable String cacheKey) {
        LottieResult<LottieComposition> result = L.networkFetcher(context).fetchSync(url, cacheKey);
        if (cacheKey != null && result.getValue() != null) {
            LottieCompositionCache.getInstance().put(cacheKey, result.getValue());
        }
        return result;
    }

    public static LottieTask<LottieComposition> fromAsset(Context context, String fileName) {
        String cacheKey = "asset_" + fileName;
        return fromAsset(context, fileName, cacheKey);
    }

    public static LottieTask<LottieComposition> fromAsset(Context context, final String fileName, @Nullable final String cacheKey) {
        final Context appContext = context.getApplicationContext();
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.2
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromAssetSync(appContext, fileName, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromAssetSync(Context context, String fileName) {
        String cacheKey = "asset_" + fileName;
        return fromAssetSync(context, fileName, cacheKey);
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromAssetSync(Context context, String fileName, @Nullable String cacheKey) {
        LottieResult<LottieComposition> lottieResultFromZipStreamSync;
        try {
            if (fileName.endsWith(".zip") || fileName.endsWith(".lottie")) {
                lottieResultFromZipStreamSync = fromZipStreamSync(new ZipInputStream(context.getAssets().open(fileName)), cacheKey);
            } else {
                lottieResultFromZipStreamSync = fromJsonInputStreamSync(context.getAssets().open(fileName), cacheKey);
            }
            return lottieResultFromZipStreamSync;
        } catch (IOException e) {
            return new LottieResult<>((Throwable) e);
        }
    }

    public static LottieTask<LottieComposition> fromRawRes(Context context, @RawRes int rawRes) {
        return fromRawRes(context, rawRes, rawResCacheKey(context, rawRes));
    }

    public static LottieTask<LottieComposition> fromRawRes(Context context, @RawRes final int rawRes, @Nullable final String cacheKey) {
        final WeakReference<Context> contextRef = new WeakReference<>(context);
        final Context appContext = context.getApplicationContext();
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.3
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                Context originalContext = (Context) contextRef.get();
                Context context2 = originalContext != null ? originalContext : appContext;
                return LottieCompositionFactory.fromRawResSync(context2, rawRes, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromRawResSync(Context context, @RawRes int rawRes) {
        return fromRawResSync(context, rawRes, rawResCacheKey(context, rawRes));
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromRawResSync(Context context, @RawRes int rawRes, @Nullable String cacheKey) {
        LottieResult<LottieComposition> lottieResultFromJsonInputStreamSync;
        try {
            BufferedSource source = Okio.buffer(Okio.source(context.getResources().openRawResource(rawRes)));
            if (isZipCompressed(source).booleanValue()) {
                lottieResultFromJsonInputStreamSync = fromZipStreamSync(new ZipInputStream(source.inputStream()), cacheKey);
            } else {
                lottieResultFromJsonInputStreamSync = fromJsonInputStreamSync(source.inputStream(), cacheKey);
            }
            return lottieResultFromJsonInputStreamSync;
        } catch (Resources.NotFoundException e) {
            return new LottieResult<>((Throwable) e);
        }
    }

    private static String rawResCacheKey(Context context, @RawRes int resId) {
        return "rawRes" + (isNightMode(context) ? "_night_" : "_day_") + resId;
    }

    private static boolean isNightMode(Context context) {
        int nightModeMasked = context.getResources().getConfiguration().uiMode & 48;
        return nightModeMasked == 32;
    }

    public static LottieTask<LottieComposition> fromJsonInputStream(final InputStream stream, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.4
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromJsonInputStreamSync(stream, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromJsonInputStreamSync(InputStream stream, @Nullable String cacheKey) {
        return fromJsonInputStreamSync(stream, cacheKey, true);
    }

    @WorkerThread
    private static LottieResult<LottieComposition> fromJsonInputStreamSync(InputStream stream, @Nullable String cacheKey, boolean close) throws IOException {
        try {
            return fromJsonReaderSync(JsonReader.of(Okio.buffer(Okio.source(stream))), cacheKey);
        } finally {
            if (close) {
                Utils.closeQuietly(stream);
            }
        }
    }

    @Deprecated
    public static LottieTask<LottieComposition> fromJson(final JSONObject json, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.5
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromJsonSync(json, cacheKey);
            }
        });
    }

    @WorkerThread
    @Deprecated
    public static LottieResult<LottieComposition> fromJsonSync(JSONObject json, @Nullable String cacheKey) {
        return fromJsonStringSync(json.toString(), cacheKey);
    }

    public static LottieTask<LottieComposition> fromJsonString(final String json, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.6
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromJsonStringSync(json, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromJsonStringSync(String json, @Nullable String cacheKey) {
        ByteArrayInputStream stream = new ByteArrayInputStream(json.getBytes());
        return fromJsonReaderSync(JsonReader.of(Okio.buffer(Okio.source(stream))), cacheKey);
    }

    public static LottieTask<LottieComposition> fromJsonReader(final JsonReader reader, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.7
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromJsonReaderSync(reader, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromJsonReaderSync(JsonReader reader, @Nullable String cacheKey) {
        return fromJsonReaderSyncInternal(reader, cacheKey, true);
    }

    private static LottieResult<LottieComposition> fromJsonReaderSyncInternal(JsonReader reader, @Nullable String cacheKey, boolean close) throws IOException {
        LottieResult<LottieComposition> lottieResult;
        try {
            try {
                LottieComposition composition = LottieCompositionMoshiParser.parse(reader);
                if (cacheKey != null) {
                    LottieCompositionCache.getInstance().put(cacheKey, composition);
                }
                lottieResult = new LottieResult<>(composition);
            } catch (Exception e) {
                lottieResult = new LottieResult<>(e);
                if (close) {
                    Utils.closeQuietly(reader);
                }
            }
            return lottieResult;
        } finally {
            if (close) {
                Utils.closeQuietly(reader);
            }
        }
    }

    public static LottieTask<LottieComposition> fromZipStream(final ZipInputStream inputStream, @Nullable final String cacheKey) {
        return cache(cacheKey, new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.8
            /* JADX WARN: Can't rename method to resolve collision */
            @Override // java.util.concurrent.Callable
            public LottieResult<LottieComposition> call() {
                return LottieCompositionFactory.fromZipStreamSync(inputStream, cacheKey);
            }
        });
    }

    @WorkerThread
    public static LottieResult<LottieComposition> fromZipStreamSync(ZipInputStream inputStream, @Nullable String cacheKey) {
        try {
            return fromZipStreamSyncInternal(inputStream, cacheKey);
        } finally {
            Utils.closeQuietly(inputStream);
        }
    }

    @WorkerThread
    private static LottieResult<LottieComposition> fromZipStreamSyncInternal(ZipInputStream inputStream, @Nullable String cacheKey) throws IOException {
        LottieComposition composition = null;
        Map<String, Bitmap> images = new HashMap<>();
        try {
            ZipEntry entry = inputStream.getNextEntry();
            while (entry != null) {
                String entryName = entry.getName();
                if (entryName.contains("__MACOSX")) {
                    inputStream.closeEntry();
                } else if (entry.getName().equalsIgnoreCase("manifest.json")) {
                    inputStream.closeEntry();
                } else if (entry.getName().contains(".json")) {
                    JsonReader reader = JsonReader.of(Okio.buffer(Okio.source(inputStream)));
                    composition = fromJsonReaderSyncInternal(reader, null, false).getValue();
                } else if (entryName.contains(".png") || entryName.contains(".webp") || entryName.contains(".jpg") || entryName.contains(".jpeg")) {
                    String[] splitName = entryName.split("/");
                    String name = splitName[splitName.length - 1];
                    images.put(name, BitmapFactory.decodeStream(inputStream));
                } else {
                    inputStream.closeEntry();
                }
                entry = inputStream.getNextEntry();
            }
            if (composition == null) {
                return new LottieResult<>((Throwable) new IllegalArgumentException("Unable to parse composition"));
            }
            for (Map.Entry<String, Bitmap> e : images.entrySet()) {
                LottieImageAsset imageAsset = findImageAssetForFileName(composition, e.getKey());
                if (imageAsset != null) {
                    imageAsset.setBitmap(Utils.resizeBitmapIfNeeded(e.getValue(), imageAsset.getWidth(), imageAsset.getHeight()));
                }
            }
            for (Map.Entry<String, LottieImageAsset> entry2 : composition.getImages().entrySet()) {
                if (entry2.getValue().getBitmap() == null) {
                    return new LottieResult<>((Throwable) new IllegalStateException("There is no image for " + entry2.getValue().getFileName()));
                }
            }
            if (cacheKey != null) {
                LottieCompositionCache.getInstance().put(cacheKey, composition);
            }
            return new LottieResult<>(composition);
        } catch (IOException e2) {
            return new LottieResult<>((Throwable) e2);
        }
    }

    private static Boolean isZipCompressed(BufferedSource inputSource) {
        try {
            BufferedSource peek = inputSource.peek();
            for (byte b : MAGIC) {
                if (peek.readByte() != b) {
                    return false;
                }
            }
            peek.close();
            return true;
        } catch (Exception e) {
            Logger.error("Failed to check zip file header", e);
            return false;
        }
    }

    @Nullable
    private static LottieImageAsset findImageAssetForFileName(LottieComposition composition, String fileName) {
        for (LottieImageAsset asset : composition.getImages().values()) {
            if (asset.getFileName().equals(fileName)) {
                return asset;
            }
        }
        return null;
    }

    private static LottieTask<LottieComposition> cache(@Nullable final String cacheKey, Callable<LottieResult<LottieComposition>> callable) {
        final LottieComposition cachedComposition = cacheKey == null ? null : LottieCompositionCache.getInstance().get(cacheKey);
        if (cachedComposition != null) {
            return new LottieTask<>(new Callable<LottieResult<LottieComposition>>() { // from class: com.airbnb.lottie.LottieCompositionFactory.9
                /* JADX WARN: Can't rename method to resolve collision */
                @Override // java.util.concurrent.Callable
                public LottieResult<LottieComposition> call() {
                    return new LottieResult<>(cachedComposition);
                }
            });
        }
        if (cacheKey != null && taskCache.containsKey(cacheKey)) {
            return taskCache.get(cacheKey);
        }
        LottieTask<LottieComposition> task = new LottieTask<>(callable);
        if (cacheKey != null) {
            task.addListener(new LottieListener<LottieComposition>() { // from class: com.airbnb.lottie.LottieCompositionFactory.10
                @Override // com.airbnb.lottie.LottieListener
                public void onResult(LottieComposition result) {
                    LottieCompositionFactory.taskCache.remove(cacheKey);
                }
            });
            task.addFailureListener(new LottieListener<Throwable>() { // from class: com.airbnb.lottie.LottieCompositionFactory.11
                @Override // com.airbnb.lottie.LottieListener
                public void onResult(Throwable result) {
                    LottieCompositionFactory.taskCache.remove(cacheKey);
                }
            });
            taskCache.put(cacheKey, task);
        }
        return task;
    }
}
