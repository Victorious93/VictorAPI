package com.termux.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the {@code am broadcast}-style command line that the {@code termux-api} client sends to
 * {@link SocketListener} into typed intent extras.
 *
 * This class deliberately has no Android dependencies so that it can be covered by plain JVM unit
 * tests (Victorious Framework test pass).
 *
 * Extras are consumed in a fixed order (strings first, so that option-looking text embedded in a
 * string value is never mistaken for an option) and anything left over is reported as an error.
 */
final class CommandLineParser {

    private static final Pattern EXTRA_STRING = Pattern.compile("(-e|--es|--esa) +([^ ]+) +\"(.*?)(?<!\\\\)\"", Pattern.DOTALL);
    private static final Pattern EXTRA_BOOLEAN = Pattern.compile("--ez +([^ ]+) +([^ ]+)");
    private static final Pattern EXTRA_INT = Pattern.compile("--ei +([^ ]+) +(-?[0-9]+)");
    // `--el` is what `am` uses for a single long, and ResultReturner reads api_server_starttime with getLongExtra().
    private static final Pattern EXTRA_LONG = Pattern.compile("--el +([^ ]+) +(-?[0-9]+)");
    // The value is parsed with Float.parseFloat(), exactly like `am --ef` does, so that "1", "-2",
    // ".5" and "1e3" are accepted and a bad value produces "Invalid float extra" instead of being
    // reported as an unsupported argument.
    private static final Pattern EXTRA_FLOAT = Pattern.compile("--ef +([^ ]+) +([^ ]+)");
    private static final Pattern EXTRA_INT_LIST = Pattern.compile("--eia +([^ ]+) +(-?[0-9]+(?:,-?[0-9]+)*)");
    private static final Pattern EXTRA_LONG_LIST = Pattern.compile("--ela +([^ ]+) +(-?[0-9]+(?:,-?[0-9]+)*)");
    private static final Pattern EXTRA_UNSUPPORTED = Pattern.compile("--e[^izs ] +[^ ]+ +[^ ]+");
    private static final Pattern ACTION = Pattern.compile("-a *([^ ]+)");

    private CommandLineParser() {}

    /** The result of {@link #parse(String)}. If {@link #errors} is not empty, nothing must be dispatched. */
    static final class ParsedCommand {
        final Map<String, String> strings = new LinkedHashMap<>();
        final Map<String, String[]> stringArrays = new LinkedHashMap<>();
        final Map<String, Boolean> booleans = new LinkedHashMap<>();
        final Map<String, Integer> ints = new LinkedHashMap<>();
        final Map<String, Long> longs = new LinkedHashMap<>();
        final Map<String, Float> floats = new LinkedHashMap<>();
        final Map<String, int[]> intArrays = new LinkedHashMap<>();
        final Map<String, long[]> longArrays = new LinkedHashMap<>();
        /** The last {@code -a} action, or {@code null}. */
        String action;
        /** Human readable problems, one entry per problem, without trailing newline. */
        final List<String> errors = new ArrayList<>();

        boolean hasErrors() {
            return !errors.isEmpty();
        }
    }

    static ParsedCommand parse(String cmdline) {
        ParsedCommand result = new ParsedCommand();

        // Extract and remove the string extras first, so another argument embedded in a string isn't counted as an argument.
        Matcher m = EXTRA_STRING.matcher(cmdline);
        while (m.find()) {
            String option = m.group(1);
            String key = m.group(2);
            String value = m.group(3);
            if ("-e".equals(option) || "--es".equals(option)) {
                // Unescape ".
                result.strings.put(key, value.replace("\\\"", "\""));
            } else {
                // Split the list on commas that are not escaped, then unescape every "\," in
                // every element (not just the first one).
                String[] list = value.split("(?<!\\\\),");
                for (int i = 0; i < list.length; i++) {
                    list[i] = list[i].replace("\\,", ",");
                }
                result.stringArrays.put(key, list);
            }
        }
        cmdline = m.replaceAll("");

        m = EXTRA_BOOLEAN.matcher(cmdline);
        while (m.find()) {
            Boolean arg = parseBoolean(m.group(2));
            if (arg == null) {
                result.errors.add("Invalid boolean extra: " + m.group(0));
                break;
            }
            result.booleans.put(m.group(1), arg);
        }
        cmdline = m.replaceAll("");

        m = EXTRA_INT.matcher(cmdline);
        while (m.find()) {
            try {
                result.ints.put(m.group(1), Integer.parseInt(m.group(2)));
            } catch (NumberFormatException e) {
                result.errors.add("Invalid integer extra: " + m.group(0));
                break;
            }
        }
        cmdline = m.replaceAll("");

        m = EXTRA_LONG.matcher(cmdline);
        while (m.find()) {
            try {
                result.longs.put(m.group(1), Long.parseLong(m.group(2)));
            } catch (NumberFormatException e) {
                result.errors.add("Invalid long extra: " + m.group(0));
                break;
            }
        }
        cmdline = m.replaceAll("");

        m = EXTRA_FLOAT.matcher(cmdline);
        while (m.find()) {
            try {
                result.floats.put(m.group(1), Float.parseFloat(m.group(2)));
            } catch (NumberFormatException e) {
                result.errors.add("Invalid float extra: " + m.group(0));
                break;
            }
        }
        cmdline = m.replaceAll("");

        m = EXTRA_INT_LIST.matcher(cmdline);
        while (m.find()) {
            try {
                String[] parts = m.group(2).split(",");
                int[] ints = new int[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    ints[i] = Integer.parseInt(parts[i]);
                }
                result.intArrays.put(m.group(1), ints);
            } catch (NumberFormatException e) {
                result.errors.add("Invalid int array extra: " + m.group(0));
                break;
            }
        }
        cmdline = m.replaceAll("");

        m = EXTRA_LONG_LIST.matcher(cmdline);
        while (m.find()) {
            try {
                String[] parts = m.group(2).split(",");
                long[] longs = new long[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    longs[i] = Long.parseLong(parts[i]);
                }
                result.longArrays.put(m.group(1), longs);
            } catch (NumberFormatException e) {
                result.errors.add("Invalid long array extra: " + m.group(0));
                break;
            }
        }
        cmdline = m.replaceAll("");

        m = ACTION.matcher(cmdline);
        while (m.find()) {
            result.action = m.group(1);
        }
        cmdline = m.replaceAll("");

        m = EXTRA_UNSUPPORTED.matcher(cmdline);
        if (m.find()) {
            result.errors.add("Unsupported argument type: " + m.group(0));
        }
        cmdline = m.replaceAll("");

        // Check if there are any non-whitespace characters left after parsing all the options.
        cmdline = cmdline.replaceAll("\\s", "");
        if (!cmdline.isEmpty()) {
            result.errors.add("Unsupported options: " + cmdline);
        }

        return result;
    }

    /** Accepts the same spellings as before: true/t, false/f, or anything {@link Integer#decode} understands (non-zero is true). */
    private static Boolean parseBoolean(String value) {
        if (value == null) return null;
        value = value.toLowerCase(Locale.ROOT);
        if ("true".equals(value) || "t".equals(value)) return true;
        if ("false".equals(value) || "f".equals(value)) return false;
        try {
            return Integer.decode(value) != 0;
        } catch (NumberFormatException e) {
            return null;
        }
    }

}
