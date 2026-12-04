package com.termux.api;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Locale;

/**
 * Victorious Framework regression tests for {@link CommandLineParser}.
 */
public class CommandLineParserTest {

    private static CommandLineParser.ParsedCommand ok(String cmdline) {
        CommandLineParser.ParsedCommand parsed = CommandLineParser.parse(cmdline);
        assertEquals("unexpected errors: " + parsed.errors, 0, parsed.errors.size());
        return parsed;
    }

    private static void assertSingleError(String cmdline, String expectedPrefix) {
        CommandLineParser.ParsedCommand parsed = CommandLineParser.parse(cmdline);
        assertEquals("errors: " + parsed.errors, 1, parsed.errors.size());
        assertTrue(parsed.errors.get(0), parsed.errors.get(0).startsWith(expectedPrefix));
    }

    // ---- strings ----

    @Test
    public void stringExtras_shortAndLongForm() {
        CommandLineParser.ParsedCommand p = ok("-e a \"one\" --es b \"two words\"");
        assertEquals("one", p.strings.get("a"));
        assertEquals("two words", p.strings.get("b"));
    }

    @Test
    public void stringExtra_unescapesQuotes() {
        CommandLineParser.ParsedCommand p = ok("--es text \"say \\\"hi\\\"\"");
        assertEquals("say \"hi\"", p.strings.get("text"));
    }

    @Test
    public void stringExtra_embeddedOptionsAreNotParsed() {
        CommandLineParser.ParsedCommand p = ok("--es msg \"has --ez x true and --ei y 5 inside\" --ez real true");
        assertEquals("has --ez x true and --ei y 5 inside", p.strings.get("msg"));
        assertEquals(1, p.booleans.size());
        assertTrue(p.booleans.get("real"));
        assertTrue(p.ints.isEmpty());
    }

    @Test
    public void stringExtra_multiline() {
        CommandLineParser.ParsedCommand p = ok("--es text \"line1\nline2\"");
        assertEquals("line1\nline2", p.strings.get("text"));
    }

    // ---- string arrays ----

    @Test
    public void stringArray_splitsOnUnescapedCommas() {
        CommandLineParser.ParsedCommand p = ok("--esa recipients \"111,222,333\"");
        assertArrayEquals(new String[]{"111", "222", "333"}, p.stringArrays.get("recipients"));
    }

    @Test
    public void stringArray_unescapesEveryEscapedComma() {
        // Regression: only the FIRST "\," of each element used to be unescaped ("a\,b\,c" -> "a,b\,c").
        CommandLineParser.ParsedCommand p = ok("--esa paths \"a\\,b\\,c,d\"");
        assertArrayEquals(new String[]{"a,b,c", "d"}, p.stringArrays.get("paths"));
    }

    // ---- booleans ----

    @Test
    public void booleans_acceptedSpellings() {
        CommandLineParser.ParsedCommand p = ok("--ez a true --ez b T --ez c false --ez d f --ez e 1 --ez f 0 --ez g 0x1 --ez h TRUE");
        assertTrue(p.booleans.get("a"));
        assertTrue(p.booleans.get("b"));
        assertFalse(p.booleans.get("c"));
        assertFalse(p.booleans.get("d"));
        assertTrue(p.booleans.get("e"));
        assertFalse(p.booleans.get("f"));
        assertTrue(p.booleans.get("g"));
        assertTrue(p.booleans.get("h"));
    }

    @Test
    public void booleans_invalidValueIsAnError() {
        assertSingleError("--ez a maybe", "Invalid boolean extra: --ez a maybe");
    }

    @Test
    public void booleans_parsingIsLocaleIndependent() {
        // Turkish lower-cases "I" to a dotless i; "TRUE"/"T" contain no I, but make sure the result
        // does not depend on the default locale at all.
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertTrue(ok("--ez a TRUE").booleans.get("a"));
            assertFalse(ok("--ez a FALSE").booleans.get("a"));
        } finally {
            Locale.setDefault(previous);
        }
    }

    // ---- ints / longs ----

    @Test
    public void ints_parsedIncludingNegative() {
        CommandLineParser.ParsedCommand p = ok("--ei a 42 --ei b -7");
        assertEquals(Integer.valueOf(42), p.ints.get("a"));
        assertEquals(Integer.valueOf(-7), p.ints.get("b"));
    }

    @Test
    public void ints_overflowIsAnError() {
        assertSingleError("--ei a 99999999999", "Invalid integer extra: --ei a 99999999999");
    }

    @Test
    public void longs_acceptedBeyondIntRange() {
        // api_server_starttime is read with getLongExtra() and can exceed Integer.MAX_VALUE.
        CommandLineParser.ParsedCommand p = ok("--el api_server_starttime 3000000000");
        assertEquals(Long.valueOf(3000000000L), p.longs.get("api_server_starttime"));
    }

    @Test
    public void longs_overflowIsAnError() {
        assertSingleError("--el a 99999999999999999999", "Invalid long extra: --el a 99999999999999999999");
    }

    // ---- floats ----

    @Test
    public void floats_decimalValue() {
        assertEquals(1.5f, ok("--ef pitch 1.5").floats.get("pitch"), 0f);
    }

    @Test
    public void floats_wholeNumbersAreAccepted() {
        // Regression: the pattern required a decimal point, so `termux-tts-speak -r 1` style values
        // (--ef rate 1) were rejected with "Unsupported argument type".
        assertEquals(1f, ok("--ef rate 1").floats.get("rate"), 0f);
        assertEquals(-2f, ok("--ef rate -2").floats.get("rate"), 0f);
        assertEquals(0f, ok("--ef rate 0").floats.get("rate"), 0f);
    }

    @Test
    public void floats_otherJavaFloatSyntaxMatchesAm() {
        assertEquals(0.5f, ok("--ef x .5").floats.get("x"), 0f);
        assertEquals(1f, ok("--ef x 1.").floats.get("x"), 0f);
        assertEquals(1000f, ok("--ef x 1e3").floats.get("x"), 0f);
        assertEquals(2f, ok("--ef x +2").floats.get("x"), 0f);
    }

    @Test
    public void floats_garbageIsReportedAsInvalidFloat() {
        assertSingleError("--ef rate abc", "Invalid float extra: --ef rate abc");
    }

    // ---- int / long arrays ----

    @Test
    public void intArray() {
        assertArrayEquals(new int[]{1, -2, 3}, ok("--eia carrier 1,-2,3").intArrays.get("carrier"));
    }

    @Test
    public void intArray_overflowIsAnError() {
        assertSingleError("--eia a 1,99999999999", "Invalid int array extra: --eia a 1,99999999999");
    }

    @Test
    public void longArray() {
        assertArrayEquals(new long[]{1L, 3000000000L}, ok("--ela a 1,3000000000").longArrays.get("a"));
    }

    // ---- action / unsupported ----

    @Test
    public void action_isParsedAndLastOneWins() {
        assertEquals("set-volume", ok("-a set-volume").action);
        assertEquals("second", ok("-a first -a second").action);
        assertNull(ok("--ez a true").action);
    }

    @Test
    public void unsupportedArgumentType() {
        assertSingleError("--ed a 1.0", "Unsupported argument type: --ed a 1.0");
    }

    @Test
    public void leftoverTextIsReported() {
        assertSingleError("--ez a true garbage", "Unsupported options: garbage");
    }

    @Test
    public void emptyCommandLineIsValid() {
        CommandLineParser.ParsedCommand p = ok("");
        assertTrue(p.strings.isEmpty());
        assertNull(p.action);
    }

    // ---- realistic invocation ----

    @Test
    public void realisticTextToSpeechInvocation() {
        CommandLineParser.ParsedCommand p = ok(
                "--es api_method \"TextToSpeech\" "
                        + "--es socket_input \"/data/data/com.termux/files/usr/tmp/in\" "
                        + "--es socket_output \"/data/data/com.termux/files/usr/tmp/out\" "
                        + "--ei api_server_pid 1234 --ei api_server_uid 10150 --el api_server_starttime 4000000000 "
                        + "--es language \"en\" --ef pitch 1 --ef rate 1.25");
        assertEquals("TextToSpeech", p.strings.get("api_method"));
        assertEquals(Integer.valueOf(1234), p.ints.get("api_server_pid"));
        assertEquals(Long.valueOf(4000000000L), p.longs.get("api_server_starttime"));
        assertEquals(1f, p.floats.get("pitch"), 0f);
        assertEquals(1.25f, p.floats.get("rate"), 0f);
    }

}
