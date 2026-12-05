# JADX gaps and decompile coverage limits

**Published source snapshot:** `webhook-decompile-output`  
**Previous published decompile commit:** `7ea497670536857cc62f997c8d804ae5e7470b69`  
**Successful diagnostic output:** Run `47560442710`; workflow repair commit `3f6d5a5a93b5c2ba685cee50358b856e7487b9a7`.  
**Diagnostic workflow commit:** `0dcf3e44bfdc694c2213801f7cd13d47cd55d2ea`  
**Diagnostic run:** `47559743320`  
**Run URL:** https://github.com/tombad8900/MediaFlow/actions/runs/47559743320

## 1. JADX failures — DEBUG log from the successful single rerun

The repaired workflow completed successfully:

- Workflow run: `47560442710`
- Result: **success**
- Workflow repair commit on `webhook-decompile`: `3f6d5a5a93b5c2ba685cee50358b856e7487b9a7`
- The publish step completed successfully using a separate Git worktree for `webhook-decompile-output`; it no longer switches the original checkout while generated files are untracked.
- The published DEBUG log is `webhook-decompile/jadx-full.log`; the filtered diagnostic extract is `webhook-decompile/jadx-failures.txt`.
- JADX exit code remains `1`; the decompile output contains `3098` files.

### Exact failed class/method identities and causes

The DEBUG log reports **three failure occurrences, but only two distinct class names**. One method in OkHttp is reported twice. The log does not identify a third distinct class, so none is invented.

1. **`androidx.localbroadcastmanager.content.LocalBroadcastManager`**  
   Method: `executePendingBroadcasts(): void`  
   DEX: `classes47.dex`  
   JADX failure: `JadxRuntimeException` in `RegionMakerVisitor`:  
   `Can't find top splitter block for handler:B:26:0x0049`  
   Meaning: JADX could not reconstruct the exception-handler/control-flow region for this method.

2. **`okhttp3.internal.connection.RealConnection`**  
   Method: `createTunnel(int, int, okhttp3.Request, okhttp3.HttpUrl): okhttp3.Request`  
   DEX: `classes54.dex`  
   JADX failure: `JadxRuntimeException` in `RegionMakerVisitor`:  
   `Failed to find switch 'out' block (already processed)`  
   Meaning: JADX's region reconstruction could not resolve the switch's outgoing control-flow block.

3. **Repeated occurrence of `okhttp3.internal.connection.RealConnection`**  
   The same `createTunnel(...)` method and same switch-out-block exception are logged a second time later in the DEBUG output. This is the third failure occurrence counted by JADX, **not a third distinct class**.

### Rerun result

The single authorized rerun succeeded as a GitHub Actions workflow, including APK SHA-256 verification, JADX execution, and publication. JADX itself still reported three failed nodes. No second rerun was made.

## 2. Native libraries (.so)

The published `webhook-decompile/decompiled-files.txt` inventory contains no path ending in `.so`.

This proves only that no native shared-library file appears in the published JADX `decompiled/` output tree. JADX's decompiled source/resource listing is not a complete APK ZIP-entry inventory. The workflow did not publish an APK-entry listing, so the presence or absence of `.so` files inside the original APK is **not established**.

## 3. Encrypted or dynamically loaded code

I inspected all 10 non-generated app-package Java files in `webhook-decompile/decompiled/sources/web/hook/` (excluding the generated `R.java`) for common dynamic-loading and decryption markers:

- `DexClassLoader`
- `PathClassLoader`
- `InMemoryDexClassLoader`
- `System.load` / `System.loadLibrary`
- `Class.forName` / `loadClass(`
- `Cipher.getInstance`
- `SecretKeySpec`
- `Base64.decode`
- `getResourceAsStream`

No matches were found in those 10 app-package Java files. `SketchLogger.java` does use `Runtime.getRuntime().exec` for `logcat`, which is device-log collection, not evidence of dynamic code loading.

This is a bounded string/API scan of the app-owned decompiled Java classes. It does **not** prove that no encrypted payload, native loader, reflection path, or dynamic code exists in bundled libraries or unexamined APK entries.

## 4. Resource mismatch found

File: `webhook-decompile/decompiled/sources/web/hook/HomeActivity.java`

The first-run dialog setup calls:

```java
Typeface.createFromAsset(getAssets(), "fonts/ggg.ttf")
```

Published assets inventory (file: `webhook-decompile/decompiled-files.txt`) contains only:

- `webhook-decompile/decompiled/resources/assets/7892-android-move.json`
- `webhook-decompile/decompiled/resources/assets/fonts/amar.ttf`
- `webhook-decompile/decompiled/resources/assets/fonts/bold.ttf`

There is no `fonts/ggg.ttf` in that published decompiled asset inventory. The code catches the exception around the font load, so the observed consequence is not established; the font resource is nevertheless missing from the extracted assets list. It may have been omitted by extraction or absent from the APK; this decompile alone cannot distinguish those cases.

## 5. Other limits

- Published decompile file count: `3098` (from `webhook-decompile/file-count.txt`).
- The decompiled source tree contains 11 Java files in package `web.hook`; many other source files are bundled dependencies.
- The diagnostic rerun's JADX exit code is `1`, with three reported failure occurrences but only two distinct class names; the OkHttp method is repeated. The workflow run and output publication succeeded.
- No missing app-owned Java source file can be named from the summary log alone.
- No runtime behavior is inferred from static source presence.

## Bottom line

The 29-capability index maps only what was actually located in the published decompile. The DEBUG log identifies two distinct failing classes across three failure occurrences; the third distinct class is not present in the log. Both named classes belong to external libraries (`androidx.localbroadcastmanager` and `okhttp3`), not the app-owned `web.hook` package. Accordingly, the DEBUG run reports no failed app-owned class, and the app-owned code present in the decompile was reconstructed without a recorded JADX class failure. This conclusion is limited to JADX's reported failures and the published source output; it is not a claim that every APK byte or resource was independently verified. APK-level native-library inventory and complete dynamic-code coverage remain unresolved. No guessed class names or APK-entry claims are made.
