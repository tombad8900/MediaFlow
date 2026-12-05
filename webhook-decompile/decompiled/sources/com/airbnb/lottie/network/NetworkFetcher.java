package com.airbnb.lottie.network;

import android.util.Pair;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieResult;
import com.airbnb.lottie.utils.Logger;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipInputStream;

/* loaded from: classes56.dex */
public class NetworkFetcher {

    @NonNull
    private final LottieNetworkFetcher fetcher;

    @NonNull
    private final NetworkCache networkCache;

    public NetworkFetcher(@NonNull NetworkCache networkCache, @NonNull LottieNetworkFetcher fetcher) {
        this.networkCache = networkCache;
        this.fetcher = fetcher;
    }

    @NonNull
    @WorkerThread
    public LottieResult<LottieComposition> fetchSync(@NonNull String url, @Nullable String cacheKey) {
        LottieComposition result = fetchFromCache(url, cacheKey);
        if (result != null) {
            return new LottieResult<>(result);
        }
        Logger.debug("Animation for " + url + " not found in cache. Fetching from network.");
        return fetchFromNetwork(url, cacheKey);
    }

    @Nullable
    @WorkerThread
    private LottieComposition fetchFromCache(@NonNull String url, @Nullable String cacheKey) {
        Pair<FileExtension, InputStream> cacheResult;
        LottieResult<LottieComposition> result;
        if (cacheKey == null || (cacheResult = this.networkCache.fetch(url)) == null) {
            return null;
        }
        FileExtension extension = (FileExtension) cacheResult.first;
        InputStream inputStream = (InputStream) cacheResult.second;
        if (extension == FileExtension.ZIP) {
            result = LottieCompositionFactory.fromZipStreamSync(new ZipInputStream(inputStream), url);
        } else {
            result = LottieCompositionFactory.fromJsonInputStreamSync(inputStream, url);
        }
        if (result.getValue() != null) {
            return result.getValue();
        }
        return null;
    }

    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:23:0x007c -> B:38:0x0051). Please report as a decompilation issue!!! */
    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:24:0x007e -> B:38:0x0051). Please report as a decompilation issue!!! */
    /* JADX WARN: Unsupported multi-entry loop pattern (BACK_EDGE: B:27:0x0083 -> B:38:0x0051). Please report as a decompilation issue!!! */
    @NonNull
    @WorkerThread
    private LottieResult<LottieComposition> fetchFromNetwork(@NonNull String url, @Nullable String cacheKey) {
        LottieResult<LottieComposition> result;
        Logger.debug("Fetching " + url);
        LottieFetchResult fetchResult = null;
        try {
            try {
                fetchResult = this.fetcher.fetchSync(url);
                if (fetchResult.isSuccessful()) {
                    InputStream inputStream = fetchResult.bodyByteStream();
                    String contentType = fetchResult.contentType();
                    result = fromInputStream(url, inputStream, contentType, cacheKey);
                    Logger.debug("Completed fetch from network. Success: " + (result.getValue() != null));
                    if (fetchResult != null) {
                        try {
                            fetchResult.close();
                        } catch (IOException e) {
                            Logger.warning("LottieFetchResult close failed ", e);
                        }
                    }
                } else {
                    result = new LottieResult<>(new IllegalArgumentException(fetchResult.error()));
                }
            } finally {
                if (fetchResult != null) {
                    try {
                        fetchResult.close();
                    } catch (IOException e2) {
                        Logger.warning("LottieFetchResult close failed ", e2);
                    }
                }
            }
        } catch (Exception e3) {
            result = new LottieResult<>(e3);
            if (fetchResult != null) {
                try {
                    fetchResult.close();
                } catch (IOException e4) {
                    Logger.warning("LottieFetchResult close failed ", e4);
                }
            }
        }
        return result;
    }

    @NonNull
    private LottieResult<LottieComposition> fromInputStream(@NonNull String url, @NonNull InputStream inputStream, @Nullable String contentType, @Nullable String cacheKey) throws IOException {
        FileExtension extension;
        LottieResult<LottieComposition> result;
        if (contentType == null) {
            contentType = "application/json";
        }
        if (contentType.contains("application/zip") || url.split("\\?")[0].endsWith(".lottie")) {
            Logger.debug("Handling zip response.");
            extension = FileExtension.ZIP;
            result = fromZipStream(url, inputStream, cacheKey);
        } else {
            Logger.debug("Received json response.");
            extension = FileExtension.JSON;
            result = fromJsonStream(url, inputStream, cacheKey);
        }
        if (cacheKey != null && result.getValue() != null) {
            this.networkCache.renameTempFile(url, extension);
        }
        return result;
    }

    @NonNull
    private LottieResult<LottieComposition> fromZipStream(@NonNull String url, @NonNull InputStream inputStream, @Nullable String cacheKey) throws IOException {
        if (cacheKey == null) {
            return LottieCompositionFactory.fromZipStreamSync(new ZipInputStream(inputStream), null);
        }
        File file = this.networkCache.writeTempCacheFile(url, inputStream, FileExtension.ZIP);
        return LottieCompositionFactory.fromZipStreamSync(new ZipInputStream(new FileInputStream(file)), url);
    }

    @NonNull
    private LottieResult<LottieComposition> fromJsonStream(@NonNull String url, @NonNull InputStream inputStream, @Nullable String cacheKey) throws IOException {
        if (cacheKey == null) {
            return LottieCompositionFactory.fromJsonInputStreamSync(inputStream, null);
        }
        File file = this.networkCache.writeTempCacheFile(url, inputStream, FileExtension.JSON);
        return LottieCompositionFactory.fromJsonInputStreamSync(new FileInputStream(new File(file.getAbsolutePath())), url);
    }
}
