package com.termux.api.apis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;

import android.speech.SpeechRecognizer;

import org.junit.Test;

/**
 * Victorious Framework regression tests for the result handling of {@link DialogAPI}.
 */
public class DialogResultTest {

    private static DialogAPI.DialogActivity.InputResult newResult() {
        return new DialogAPI.DialogActivity.InputResult();
    }

    @Test
    public void selectedIndexBelongsToOneResultOnly() {
        // Regression: `index` was static, so the index chosen in a radio or spinner dialog showed up
        // in the result of every dialog opened afterwards in the same process.
        DialogAPI.DialogActivity.InputResult radio = newResult();
        radio.index = 3;

        assertEquals(-1, newResult().index);
        assertEquals(3, radio.index);
    }

    @Test
    public void copyIsNotAffectedByLaterChangesToTheOriginal() {
        // Regression: the writer thread read the live result while the dismiss listener changed its code.
        DialogAPI.DialogActivity.InputResult original = newResult();
        original.code = -1;
        original.text = "ok";
        original.error = "e";
        original.index = 2;
        DialogAPI.DialogActivity.Value value = new DialogAPI.DialogActivity.Value();
        value.index = 4;
        value.text = "four";
        original.values.add(value);

        DialogAPI.DialogActivity.InputResult snapshot = original.copy();

        original.code = -2;
        original.text = "changed";
        original.values.get(0).text = "mutated";
        original.values.clear();

        assertNotSame(original, snapshot);
        assertEquals(-1, snapshot.code);
        assertEquals("ok", snapshot.text);
        assertEquals("e", snapshot.error);
        assertEquals(2, snapshot.index);
        assertEquals(1, snapshot.values.size());
        assertEquals(4, snapshot.values.get(0).index);
        assertEquals("four", snapshot.values.get(0).text);
    }

    @Test
    public void speechErrorsHaveTheirOwnNames() {
        assertEquals("ERROR_AUDIO", DialogAPI.DialogActivity.SpeechInputMethod.describeError(SpeechRecognizer.ERROR_AUDIO));
        assertEquals("ERROR_NETWORK_TIMEOUT", DialogAPI.DialogActivity.SpeechInputMethod.describeError(SpeechRecognizer.ERROR_NETWORK_TIMEOUT));
        // These used to fall through to ERROR_UNKNOWN.
        assertEquals("ERROR_NO_MATCH", DialogAPI.DialogActivity.SpeechInputMethod.describeError(SpeechRecognizer.ERROR_NO_MATCH));
        assertEquals("ERROR_RECOGNIZER_BUSY", DialogAPI.DialogActivity.SpeechInputMethod.describeError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY));
        assertEquals("ERROR_SERVER", DialogAPI.DialogActivity.SpeechInputMethod.describeError(SpeechRecognizer.ERROR_SERVER));
        assertEquals("ERROR_UNKNOWN", DialogAPI.DialogActivity.SpeechInputMethod.describeError(9999));
    }

}
