package com.termux.api.apis;

import static org.junit.Assert.assertEquals;

import org.junit.Assume;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Victorious Framework regression tests for {@link NotificationAPI#shellEscape}.
 *
 * <p>The notification reply text is spliced into a command line that is run with {@code sh -c}, so the
 * only meaningful check is to give the result to a real shell and compare what it prints.
 */
public class NotificationShellEscapeTest {

    private static final String SH = "/bin/sh";

    /** Let {@code sh} parse {@code "printf %s " + escape(input)} and return what it prints. */
    private static String roundTrip(String input) throws IOException, InterruptedException {
        String command = "printf %s " + NotificationAPI.shellEscape(input);
        Process process = new ProcessBuilder(SH, "-c", command)
                .redirectErrorStream(true)
                .start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = process.getInputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        }
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("sh did not finish for: " + command);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void assertSurvivesTheShell(String input) throws Exception {
        Assume.assumeTrue(SH + " is not available", new File(SH).canExecute());
        assertEquals(input, roundTrip(input));
    }

    @Test
    public void plainTextIsUnchanged() throws Exception {
        assertSurvivesTheShell("hello world");
    }

    @Test
    public void doubleQuotesSurvive() throws Exception {
        assertSurvivesTheShell("say \"hi\" twice");
    }

    @Test
    public void dollarIsNotExpanded() throws Exception {
        // `$5` and `$HOME` used to be expanded by the shell, silently changing the reply.
        assertSurvivesTheShell("costs $5 in $HOME");
    }

    @Test
    public void commandSubstitutionIsNotExecuted() throws Exception {
        assertSurvivesTheShell("$(echo pwned)");
        assertSurvivesTheShell("`echo pwned`");
    }

    @Test
    public void backslashesSurvive() throws Exception {
        assertSurvivesTheShell("C:\\temp\\new");
        assertSurvivesTheShell("ends with a backslash \\");
        assertSurvivesTheShell("\\\"");
        assertSurvivesTheShell("\\$HOME");
    }

    @Test
    public void otherShellCharactersSurvive() throws Exception {
        assertSurvivesTheShell("it's; a && b || c | d > e < f * ? ~ ! # {x} (y)");
        assertSurvivesTheShell("line one\nline two");
    }

    @Test
    public void emptyReplyIsAnEmptyWord() throws Exception {
        assertSurvivesTheShell("");
    }

}
