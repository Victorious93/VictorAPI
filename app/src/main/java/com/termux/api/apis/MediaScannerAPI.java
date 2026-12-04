package com.termux.api.apis;

import android.content.Context;
import android.content.Intent;
import android.media.MediaScannerConnection;

import com.termux.api.TermuxApiReceiver;
import com.termux.api.util.ResultReturner;
import com.termux.shared.logger.Logger;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public class MediaScannerAPI {

    private static final String LOG_TAG = "MediaScannerAPI";

    public static void onReceive(TermuxApiReceiver apiReceiver, final Context context, Intent intent) {
        Logger.logDebug(LOG_TAG, "onReceive");

        final String[] filePaths = intent.getStringArrayExtra("paths");
        if (filePaths == null) {
            ResultReturner.returnData(apiReceiver, intent, out -> out.println("ERROR: No paths given"));
            return;
        }
        final boolean recursive = intent.getBooleanExtra("recursive", false);
        final Integer[] totalScanned = {0};
        final boolean verbose = intent.getBooleanExtra("verbose", false);
        for (int i = 0; i < filePaths.length; i++) {
            filePaths[i] = filePaths[i].replace("\\,", ",");
        }

        ResultReturner.returnData(apiReceiver, intent, out -> {
            scanFiles(out, context, filePaths, totalScanned, verbose);
            if (recursive) scanFilesRecursively(out, context, filePaths, totalScanned, verbose);
            out.println(String.format(Locale.ENGLISH, "Finished scanning %d file(s)", totalScanned[0]));
        });
    }

    private static void scanFiles(PrintWriter out, Context context, String[] filePaths, Integer[] totalScanned, final Boolean verbose) {
        MediaScannerConnection.scanFile(
                context.getApplicationContext(),
                filePaths,
                null,
                (path, uri) -> Logger.logInfo(LOG_TAG, "'" + path + "'" + (uri != null ? " -> '" + uri + "'" : "")));

        if (verbose) for (String path : filePaths) {
                out.println(path);
        }

        totalScanned[0] += filePaths.length;
    }

    private static void scanFilesRecursively(PrintWriter out, Context context, String[] filePaths, Integer[] totalScanned, Boolean verbose) {
        walkDirectories(filePaths, entries -> scanFiles(out, context, entries, totalScanned, verbose));
    }

    /**
     * Visits every readable directory below the given roots exactly once and hands the entries of
     * each directory (files and sub directories) to {@code entriesSink}.
     *
     * - A directory that cannot be read is skipped, the walk carries on with the others. It used to
     *   end the whole walk, silently dropping every directory still pending.
     * - Directories are tracked by canonical path, so a symlink cycle (e.g. {@code ln -s .. loop})
     *   or a directory reachable through several paths is not walked again and again forever.
     */
    static void walkDirectories(String[] roots, Consumer<String[]> entriesSink) {
        Set<String> visited = new HashSet<>();

        for (String root : roots) {
            Deque<File> pending = new ArrayDeque<>();
            pending.push(new File(root));

            while (!pending.isEmpty()) {
                File dir = pending.pop();
                if (!dir.isDirectory() || !dir.canRead()) continue;
                if (!visited.add(getCanonicalPathOrAbsolute(dir))) continue;

                File[] fileList = null;
                try {
                    fileList = dir.listFiles();
                } catch (SecurityException e) {
                    Logger.logStackTraceWithMessage(LOG_TAG, String.format("Failed to open '%s'", dir.toString()), e);
                }

                if (fileList != null && fileList.length > 0) {
                    // listFiles() order is filesystem dependent, sort so that scans and `-v` output are reproducible.
                    Arrays.sort(fileList);
                    String[] entries = new String[fileList.length];
                    for (int i = 0; i < fileList.length; i++) {
                        entries[i] = fileList[i].toString();
                        if (fileList[i].isDirectory()) pending.push(fileList[i]);
                    }
                    entriesSink.accept(entries);
                }
            }
        }
    }

    private static String getCanonicalPathOrAbsolute(File file) {
        try {
            return file.getCanonicalPath();
        } catch (IOException e) {
            return file.getAbsolutePath();
        }
    }
}
