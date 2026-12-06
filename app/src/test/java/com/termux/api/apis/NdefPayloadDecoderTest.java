package com.termux.api.apis;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Victorious Framework regression tests for {@link NdefPayloadDecoder}.
 */
public class NdefPayloadDecoderTest {

    private static final short TNF_WELL_KNOWN = 0x01;
    private static final short TNF_MIME_MEDIA = 0x02;
    private static final byte[] TYPE_TEXT = {'T'};
    private static final byte[] TYPE_URI = {'U'};

    private static byte[] textPayload(int status, String language, byte[] text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(status);
        byte[] lang = language.getBytes(StandardCharsets.US_ASCII);
        out.write(lang, 0, lang.length);
        out.write(text, 0, text.length);
        return out.toByteArray();
    }

    @Test
    public void utf8TextRecordSkipsStatusByteAndLanguageCode() {
        byte[] payload = textPayload(0x02, "en", "hello".getBytes(StandardCharsets.UTF_8));
        assertEquals("hello", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, payload));
    }

    @Test
    public void longerLanguageCodeIsSkippedByItsLength() {
        byte[] payload = textPayload(0x05, "en-GB", "colour".getBytes(StandardCharsets.UTF_8));
        assertEquals("colour", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, payload));
    }

    @Test
    public void utf16TextRecordIsDecoded() {
        // Status 0x82 = UTF-16 flag + language length 2. The old code used the whole byte as the
        // offset (-126 + 1), which threw on a negative array index.
        byte[] payload = textPayload(0x82, "en", "héllo".getBytes(StandardCharsets.UTF_16BE));
        assertEquals("héllo", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, payload));
    }

    @Test
    public void nonTextWellKnownRecordIsNotTruncatedByItsFirstByte() {
        // A URI record starts with a prefix code (0x04 = "https://"), not a length. The old code
        // dropped payload[0] + 1 = 5 bytes of it.
        byte[] payload = {0x04, 'e', 'x', 'a', 'm', 'p', 'l', 'e'};
        assertEquals("\u0004example", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_URI, payload));
    }

    @Test
    public void mimeRecordIsReturnedWhole() {
        byte[] payload = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);
        assertEquals("{\"a\":1}", NdefPayloadDecoder.decode(TNF_MIME_MEDIA, "application/json".getBytes(StandardCharsets.US_ASCII), payload));
    }

    @Test
    public void emptyAndMissingPayloadsAreEmptyStrings() {
        assertEquals("", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, new byte[0]));
        assertEquals("", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, null));
    }

    @Test
    public void languageCodeRunningPastTheEndIsMalformedNotACrash() {
        assertEquals("", NdefPayloadDecoder.decode(TNF_WELL_KNOWN, TYPE_TEXT, new byte[]{0x3F, 'e'}));
    }

}
