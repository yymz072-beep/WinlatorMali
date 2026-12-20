package com.winlator.cmod.xenvironment;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;

import com.winlator.cmod.MainActivity;
import com.winlator.cmod.R;
import com.winlator.cmod.SettingsFragment;
import com.winlator.cmod.container.Container;
import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.contents.AdrenotoolsManager;
import com.winlator.cmod.core.AppUtils;
import com.winlator.cmod.core.DownloadProgressDialog;
import com.winlator.cmod.core.FileUtils;
import com.winlator.cmod.core.PreloaderDialog;
import com.winlator.cmod.core.TarCompressorUtils;
import com.winlator.cmod.core.WineInfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public abstract class ImageFsInstaller {
    public static final byte LATEST_VERSION = 21;

    private static void resetContainerImgVersions(Context context) {
        ContainerManager manager = new ContainerManager(context);
        for (Container container : manager.getContainers()) {
            String imgVersion = container.getExtra("imgVersion");
            String wineVersion = container.getWineVersion();
            if (!imgVersion.isEmpty() && WineInfo.isMainWineVersion(wineVersion) && Short.parseShort(imgVersion) <= 5) {
                container.putExtra("wineprefixNeedsUpdate", "t");
            }

            container.putExtra("imgVersion", null);
            container.saveData();
        }
    }

    public static void installWineFromAssets(final MainActivity activity) {
        String[] versions = activity.getResources().getStringArray(R.array.wine_entries);
        File rootDir = ImageFs.find(activity).getRootDir();
        for (String version : versions) {
            File outFile = new File(rootDir, "/opt/" + version);
            outFile.mkdirs();
            TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, activity, version + ".tzst", outFile);
        }
    }

    public static void installDriversFromAssets(final MainActivity activity) {
        AdrenotoolsManager adrenotoolsManager = new AdrenotoolsManager(activity);
        String[] adrenotoolsAssetDrivers = activity.getResources().getStringArray(R.array.wrapper_graphics_driver_version_entries);

        for (String driver : adrenotoolsAssetDrivers)
            adrenotoolsManager.extractDriverFromResources(driver);
    }

    public static void installFromAssets(final MainActivity activity) {
        AppUtils.keepScreenOn(activity);
        ImageFs imageFs = ImageFs.find(activity);
        File rootDir = imageFs.getRootDir();

        SettingsFragment.resetEmulatorsVersion(activity);

        final DownloadProgressDialog dialog = new DownloadProgressDialog(activity);
        dialog.show(R.string.installing_system_files);
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
            clearRootDir(rootDir);
            // Store port: progress from compressed bytes actually read (the old estimate hit 100%
            // long before extraction finished, which is exactly the "stuck at 100%" screen).
            final long totalAsset = FileUtils.getSize(activity, "imagefs.tzst");
            boolean success;
            try (java.io.InputStream rawIn = activity.getAssets().open("imagefs.tzst");
                 java.io.FilterInputStream in = new java.io.FilterInputStream(rawIn) {
                     private long seen = 0;
                     private void bump(long n) {
                         seen += n;
                         int progress = totalAsset > 0 ? (int) ((seen * 100L) / totalAsset) : 0;
                         if (progress > 99) progress = 99;
                         final int fp = progress;
                         activity.runOnUiThread(() -> dialog.setProgress(fp));
                     }
                     @Override public int read() throws java.io.IOException {
                         int b = super.read(); if (b >= 0) bump(1); return b;
                     }
                     @Override public int read(byte[] b, int off, int len) throws java.io.IOException {
                         int n = super.read(b, off, len); if (n > 0) bump(n); return n;
                     }
                 }) {
                success = TarCompressorUtils.extract(TarCompressorUtils.Type.ZSTD, in, rootDir);
            } catch (Throwable t) {
                android.util.Log.e("ImageFsInstaller", "open/extract imagefs.tzst failed", t);
                success = false;
            }

            if (success) {
                // Store port: every post-extract step is independent — a missing asset (drivers,
                // a Wine build, SDL symlink) must never leave the progress dialog stuck at 100% or
                // skip the version file, which is what made the container page unusable.
                try { installWineFromAssets(activity); }
                catch (Throwable t) { android.util.Log.w("ImageFsInstaller", "wine from assets failed", t); }
                try { installDriversFromAssets(activity); }
                catch (Throwable t) { android.util.Log.w("ImageFsInstaller", "drivers from assets failed", t); }
                try { imageFs.createImgVersionFile(LATEST_VERSION); }
                catch (Throwable t) { android.util.Log.w("ImageFsInstaller", "version file failed", t); }
                try { FileUtils.symlink("libSDL2-2.0.so", new File(imageFs.getLibDir(), "libSDL2-2.0.so.0").getAbsolutePath()); }
                catch (Throwable t) { android.util.Log.w("ImageFsInstaller", "SDL symlink failed", t); }
                try { resetContainerImgVersions(activity); }
                catch (Throwable t) { android.util.Log.w("ImageFsInstaller", "reset container versions failed", t); }
            }
            else AppUtils.showToast(activity, R.string.unable_to_install_system_files);

            } catch (Throwable t) {
                android.util.Log.e("ImageFsInstaller", "system files install failed", t);
            } finally {
                try { activity.runOnUiThread(() -> dialog.setProgress(100)); } catch (Throwable ignored) {}
                try { dialog.closeOnUiThread(); } catch (Throwable ignored) {}
            }
        });
    }

    public static void installIfNeeded(final MainActivity activity) {
        ImageFs imageFs = ImageFs.find(activity);
        if (!imageFs.isValid() || imageFs.getVersion() < LATEST_VERSION) installFromAssets(activity);
    }

    private static void clearOptDir(File optDir) {
        File[] files = optDir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().equals("installed-wine")) continue;
                FileUtils.delete(file);
            }
        }
    }

    private static void clearRootDir(File rootDir) {
        if (rootDir.isDirectory()) {
            File[] files = rootDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        String name = file.getName();
                        // Store port: NEVER wipe user data on a system-files (re)install —
                        // containers, downloaded/imported Steam games and their source markers.
                        if (name.equals("home") || name.equals("containers") || name.equals("steam_games")
                                || name.equals("steamapps") || name.equals("steamlib") || name.equals("drives")) {
                            continue;
                        }
                    }
                    FileUtils.delete(file);
                }
            }
        }
        else rootDir.mkdirs();
    }
}