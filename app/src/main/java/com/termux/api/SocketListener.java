package com.termux.api;

import android.app.Application;
import android.content.Intent;
import android.net.LocalServerSocket;
import android.net.LocalSocket;

import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class SocketListener {

    public static final String LISTEN_ADDRESS = TermuxConstants.TERMUX_API_PACKAGE_NAME + "://listen";

    private static Thread listener = null;

    private static final String LOG_TAG = "SocketListener";

    public static void createSocketListener(Application app) {
        if (listener == null) {
            listener = new Thread(() -> {
                try (LocalServerSocket listen = new LocalServerSocket(LISTEN_ADDRESS)) {
                    while (true) {
                        try (LocalSocket con = listen.accept();
                             DataInputStream in = new DataInputStream(con.getInputStream());
                             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(con.getOutputStream()))) {
                            // only accept connections from Termux programs
                            if (con.getPeerCredentials().getUid() != app.getApplicationInfo().uid) {
                                continue;
                            }
                            try {
                                //System.out.println("connection");
                                int length = in.readUnsignedShort();
                                byte[] b = new byte[length];
                                in.readFully(b);
                                String cmdline = new String(b, StandardCharsets.UTF_8);

                                CommandLineParser.ParsedCommand parsed = CommandLineParser.parse(cmdline);
                                if (parsed.hasErrors()) {
                                    for (String error : parsed.errors) {
                                        Logger.logInfo(LOG_TAG, error + "\n");
                                        out.write(error + "\n");
                                    }
                                    out.flush();
                                    continue;
                                }

                                Intent intent = new Intent(app.getApplicationContext(), TermuxApiReceiver.class);
                                if (parsed.action != null) {
                                    intent.setAction(parsed.action);
                                }

                                // set the intent extras
                                for (Map.Entry<String, String> e : parsed.strings.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, String[]> e : parsed.stringArrays.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, Integer> e : parsed.ints.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, Long> e : parsed.longs.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, Boolean> e : parsed.booleans.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, Float> e : parsed.floats.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, int[]> e : parsed.intArrays.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                for (Map.Entry<String, long[]> e : parsed.longArrays.entrySet()) {
                                    intent.putExtra(e.getKey(), e.getValue());
                                }
                                app.getApplicationContext().sendOrderedBroadcast(intent, null);
                                // send a null byte as a sign that the arguments have been successfully received, parsed and the broadcast receiver is called
                                con.getOutputStream().write(0);
                                con.getOutputStream().flush();
                            }
                            catch (Exception e) {
                                Logger.logStackTraceWithMessage(LOG_TAG, "Error parsing arguments", e);
                                out.write("Exception in the plugin\n");
                                out.flush();
                            }
                        }
                        catch (java.io.IOException e) {
                            Logger.logStackTraceWithMessage(LOG_TAG, "Connection error", e);
                        }
                    }
                }
                catch (Exception e) {
                    Logger.logStackTraceWithMessage(LOG_TAG, "Error listening for connections", e);
                }
            });
            listener.start();
        }
    }

}
