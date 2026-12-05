# JADX gaps and decompile coverage limits

**Published source snapshot:** `webhook-decompile-output`  
**Previous published decompile commit:** `7ea497670536857cc62f997c8d804ae5e7470b69`  
**Diagnostic workflow commit:** `0dcf3e44bfdc694c2213801f7cd13d47cd55d2ea`  
**Diagnostic run:** `47559743320`  
**Run URL:** https://github.com/tombad8900/MediaFlow/actions/runs/47559743320

## 1. Three JADX failures

### What the original published log proves

File: `webhook-decompile/jadx-full.log`

The log ends with:

```
ERROR - finished with errors, count: 3
```

File: `webhook-decompile/jadx-exit-code.txt`

```
1
```

The log contains no class names, source paths, exception types, or per-class failure messages. Therefore the three failed classes **cannot be named from the published original log**. No class names are guessed here.

### One authorized diagnostic rerun

A single diagnostic-only change was made on `webhook-decompile`:

- Commit: `0dcf3e44bfdc694c2213801f7cd13d47cd55d2ea`
- File: `.github/workflows/webhook-decompile.yml`
- Change: added `--log-level DEBUG` to the existing JADX invocation. APK, JADX version, output directory, and decompile logic were not otherwise changed.

Run `47559743320`:
- Checkout: success
- Java setup: success
- APK download and SHA-256 verification: success
- JADX download: success
- Decompile and diagnostics step: success as a workflow step (the script deliberately captures JADX's nonzero exit code instead of failing this step)
- Publish output step: **failure**

The publish failure is explicit in the job log: after copying the newly generated decompile tree into the checkout working directory, `git switch webhook-decompile-output` aborted because the untracked generated files would be overwritten by the checkout. The failure happened before the new diagnostic output could be committed. The runner's new DEBUG log and new exit-code file were therefore not retained in the output branch.

**Result:** the single permitted diagnostic rerun did not produce a retrievable DEBUG log. The three class names and individual reasons remain unknown. No second rerun was made.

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
- The old JADX exit code is `1`, with 3 reported errors. The diagnostic rerun's exit code was not retained because the publish step failed.
- No missing app-owned Java source file can be named from the summary log alone.
- No runtime behavior is inferred from static source presence.

## Bottom line

The 29-capability index maps only what was actually located in the published decompile. The exact identities of the three JADX failures, APK-level native-library inventory, and complete dynamic-code coverage remain unresolved. No guessed class names or APK-entry claims are made.
