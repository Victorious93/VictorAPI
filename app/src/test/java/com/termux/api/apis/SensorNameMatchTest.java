package com.termux.api.apis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Victorious Framework regression tests for the sensor selection helpers of {@link SensorAPI}.
 */
public class SensorNameMatchTest {

    private static final List<String> NAMES = Arrays.asList(
            "BMI160 Accelerometer", "BMI160 Gyroscope", "Light Sensor", "Linear Acceleration",
            "Proximity Sensor", "Accel Uncalibrated");

    private Locale previousDefault;

    @Before
    public void saveLocale() {
        previousDefault = Locale.getDefault();
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(previousDefault);
    }

    private static int find(String requested) {
        return SensorAPI.SensorReaderService.findShortestMatch(NAMES, requested);
    }

    @Test
    public void shortestMatchingNameWins() {
        // "Accel Uncalibrated" (18) is shorter than "BMI160 Accelerometer" (20).
        assertEquals(5, find("accel"));
        assertEquals(1, find("gyro"));
    }

    @Test
    public void matchingIgnoresCase() {
        assertEquals(2, find("LIGHT"));
        assertEquals(4, find("proximity sensor"));
    }

    @Test
    public void unknownNameMatchesNothing() {
        assertEquals(-1, find("barometer"));
    }

    @Test
    public void blankNameMatchesNothing() {
        // Regression: "" is contained in every name, so a blank element (as in `a,,b`) used to
        // register the shortest-named sensor.
        assertEquals(-1, find(""));
        assertEquals(-1, find("   "));
        assertEquals(-1, find(null));
    }

    @Test
    public void matchingDoesNotDependOnTheDefaultLocale() {
        // In a Turkish locale "i".toUpperCase() is a dotted capital I and "Light" would stop matching.
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        assertEquals(2, find("light"));
    }

    @Test
    public void nonFiniteValuesAreNotJsonNumbers() {
        assertTrue(SensorAPI.SensorReaderService.isJsonNumber(0f));
        assertTrue(SensorAPI.SensorReaderService.isJsonNumber(-9.81f));
        assertFalse(SensorAPI.SensorReaderService.isJsonNumber(Float.NaN));
        assertFalse(SensorAPI.SensorReaderService.isJsonNumber(Float.POSITIVE_INFINITY));
        assertFalse(SensorAPI.SensorReaderService.isJsonNumber(Float.NEGATIVE_INFINITY));
    }

}
