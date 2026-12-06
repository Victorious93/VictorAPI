package com.termux.api.apis;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Victorious Framework: Android-free decoding of NDEF record payloads, so that it can be unit tested
 * on a plain JVM. {@link NfcAPI} uses it for everything except URI records, which keep using
 * {@code NdefRecord.toUri()} (the framework owns the URI prefix table).
 */
final class NdefPayloadDecoder {

    /** Same value as {@code NdefRecord.TNF_WELL_KNOWN}. */
    static final short TNF_WELL_KNOWN = 0x01;

    private NdefPayloadDecoder() {
    }

    /**
     * Decode a payload as text.
     *
     * <p>A well-known Text record starts with a status byte: bit 7 selects UTF-16 (otherwise UTF-8) and
     * bits 0-5 are the length of the language code that follows. The old code treated the whole byte
     * as that length, which breaks as soon as the UTF-16 bit is set, and skipped {@code payload[0] + 1}
     * bytes for every other well-known record too. Any other record is returned as UTF-8 unchanged.
     */
    static String decode(short tnf, byte[] type, byte[] payload) {
        if (payload == null || payload.length == 0) {
            return "";
        }

        if (tnf == TNF_WELL_KNOWN && type != null && type.length == 1 && type[0] == 'T') {
            int status = payload[0] & 0xFF;
            int languageLength = status & 0x3F;
            Charset charset = (status & 0x80) == 0 ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16;
            int offset = 1 + languageLength;
            if (offset > payload.length) {
                return ""; // Malformed record: the language code runs past the end.
            }
            return new String(payload, offset, payload.length - offset, charset);
        }

        return new String(payload, StandardCharsets.UTF_8);
    }

}
