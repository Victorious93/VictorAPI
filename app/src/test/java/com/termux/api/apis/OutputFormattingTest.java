package com.termux.api.apis;

import static org.junit.Assert.assertEquals;

import android.net.wifi.ScanResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Locale;

/**
 * Victorious Framework tests for machine-readable output formatting.
 */
public class OutputFormattingTest {

    private Locale previousDefault;

    @Before
    public void saveLocale() {
        previousDefault = Locale.getDefault();
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(previousDefault);
    }

    @Test
    public void mediaPlayerTimeStringIsAsciiInEveryLocale() {
        // Regression: String.format("%02d") followed the default locale, so on e.g. Arabic or
        // Persian devices `termux-media-player info` and `termux-microphone-record` printed
        // non-ASCII digits that scripts cannot parse.
        for (String tag : new String[]{"en-US", "ar-EG", "fa-IR", "hi-IN", "th-TH"}) {
            Locale.setDefault(Locale.forLanguageTag(tag));
            assertEquals(tag, "01:05", MediaPlayerAPI.getTimeString(65));
            assertEquals(tag, "01:05:09", MediaPlayerAPI.getTimeString(3600 + 5 * 60 + 9));
            assertEquals(tag, "00:00", MediaPlayerAPI.getTimeString(0));
        }
    }

    @Test
    public void wifiStandardNames() {
        assertEquals("802.11a/b/g", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_LEGACY));
        assertEquals("802.11n", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_11N));
        assertEquals("802.11ac", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_11AC));
        assertEquals("802.11ax", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_11AX));
        assertEquals("802.11ad", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_11AD));
        assertEquals("802.11be", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_11BE));
        assertEquals("unknown", WifiAPI.wifiStandardToString(ScanResult.WIFI_STANDARD_UNKNOWN));
        assertEquals("unknown", WifiAPI.wifiStandardToString(1234));
    }

}
