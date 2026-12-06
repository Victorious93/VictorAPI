package com.termux.api.apis;

import android.app.Service;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.IBinder;

import com.termux.api.util.ResultReturner;
import com.termux.shared.logger.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class WallpaperAPI {

    private static final String LOG_TAG = "WallpaperAPI";

    public static void onReceive(final Context context, final Intent intent) {
        Logger.logDebug(LOG_TAG, "onReceive");

        Intent wallpaperService = new Intent(context, WallpaperService.class);
        wallpaperService.putExtras(intent.getExtras());
        context.startService(wallpaperService);
    }


    /**
     * Wallpaper setting functionality via file or downloading exists in
     * this background service
     */
    public static class WallpaperService extends Service {
        protected static final int DOWNLOAD_TIMEOUT = 30;

        private static final String LOG_TAG = "WallpaperService";

        public int onStartCommand(Intent intent, int flags, int startId) {
            Logger.logDebug(LOG_TAG, "onStartCommand");

            if (intent.hasExtra("file")) {
                getWallpaperFromFile(intent);
            } else if (intent.hasExtra("url")) {
                getWallpaperFromUrl(intent);
            } else {
                WallpaperResult result = new WallpaperResult();
                result.error = "No args supplied for WallpaperAPI!";
                postWallpaperResult(getApplicationContext(), intent, result);
            }

            return Service.START_NOT_STICKY;
        }

        protected void getWallpaperFromFile(final Intent intent) {
            WallpaperResult wallpaperResult = new WallpaperResult();
            String file = intent.getStringExtra("file");
            wallpaperResult.wallpaper = BitmapFactory.decodeFile(file);
            if (wallpaperResult.wallpaper == null) {
                wallpaperResult.error = "Error: Invalid image file!";
            }
            onWallpaperResult(intent, wallpaperResult);
        }

        protected void getWallpaperFromUrl(final Intent intent) {
            final String url = intent.getStringExtra("url");
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<WallpaperResult> wallpaperDownload = getWallpaperDownloader(executor, url);

            WallpaperResult result = new WallpaperResult();

            try {
                result = wallpaperDownload.get(DOWNLOAD_TIMEOUT, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Logger.logInfo(LOG_TAG, "Wallpaper download interrupted");
                result.error = "Download interrupted!";
            } catch (ExecutionException e) {
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                result.error = cause instanceof UnknownHostException ? "Unknown host!" :
                        "Download failed: " + cause;
            } catch (TimeoutException e) {
                result.error = "Connection timed out!";
            } finally {
                // The executor thread is not a daemon and would otherwise live until the process dies.
                wallpaperDownload.cancel(true);
                executor.shutdownNow();
                onWallpaperResult(intent, result);
            }
        }

        protected Future<WallpaperResult> getWallpaperDownloader(final ExecutorService executor, final String url) {
            return executor.submit(() -> {
                WallpaperResult wallpaperResult = new WallpaperResult();
                String contentUrl = url;

                // The app targets API 28, where cleartext HTTP is blocked by default, so a URL given
                // without a scheme can only work over HTTPS.
                if (!contentUrl.startsWith("http://") && !contentUrl.startsWith("https://")) {
                    contentUrl = "https://" + url;
                }
                HttpURLConnection connection = (HttpURLConnection) new URL(contentUrl).openConnection();
                // Without these a stalled server keeps this thread blocked long after the caller gave up.
                connection.setConnectTimeout(DOWNLOAD_TIMEOUT * 1000);
                connection.setReadTimeout(DOWNLOAD_TIMEOUT * 1000);
                try {
                    connection.connect();

                    String contentType = "" + connection.getHeaderField("Content-Type");

                    // prevent downloading invalid resource
                    if (!contentType.startsWith("image/")) {
                        wallpaperResult.error = "Invalid mime type! Must be an image resource!";
                    } else {
                        try (InputStream inputStream = connection.getInputStream()) {
                            wallpaperResult.wallpaper = BitmapFactory.decodeStream(inputStream);
                        }
                    }
                } finally {
                    connection.disconnect();
                }
                return wallpaperResult;
            });
        }

        protected void onWallpaperResult(final Intent intent, WallpaperResult result) {
            Context context = getApplicationContext();
            WallpaperManager wallpaperManager = WallpaperManager.getInstance(context);

            // A download that decoded to nothing (for example an SVG served as image/*) used to print a
            // blank line as if it had worked.
            if (result.wallpaper == null && result.error == null) {
                result.error = "Error: Invalid image file!";
            }

            if (result.wallpaper != null) {
                try {
                    int flag = intent.hasExtra("lockscreen") ? WallpaperManager.FLAG_LOCK : WallpaperManager.FLAG_SYSTEM;
                    wallpaperManager.setBitmap(result.wallpaper, null, true, flag);
                    result.message = "Wallpaper set successfully!";
                } catch (IOException e) {
                    result.error = "Error setting wallpaper: " + e.getMessage();
                }
            }
            postWallpaperResult(context, intent, result);
        }

        protected void postWallpaperResult(final Context context, final Intent intent, final WallpaperResult result) {
            ResultReturner.returnData(context, intent, out -> {
                out.append(result.message).append("\n");
                if (result.error != null) {
                    out.append(result.error).append("\n");
                }
                out.flush();
                out.close();
            });
        }

        @Override
        public IBinder onBind(Intent intent) {
            return null;
        }
    }

    /**
     * POJO to store wallpaper result info
     */
    static class WallpaperResult {
        public String message = "";
        public String error;
        public Bitmap wallpaper;
    }
}

