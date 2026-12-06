package dev.taskbleep.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TaskbleepCore {
    public static final String MOD_ID = "taskbleep";
    public static final String MOD_NAME = "Taskbleep";
    public static final String VERSION = "1.1.0";
    public static final int MAX_MISSED = 50;
    public static final int LOW_FOOD_LEVEL = 6;

    private String mentionKey = "";
    private Pattern mentionPattern;

    public Pattern mentionPattern(String name) {
        String kw = AlertConfig.keywords;
        String key = name + "\u0000" + kw;
        if (!key.equals(mentionKey) || mentionPattern == null) {
            List<String> terms = new ArrayList<String>();
            terms.add(name);
            for (String k : kw.split(",")) {
                k = k.trim();
                if (!k.isEmpty()) terms.add(k);
            }
            StringBuilder sb = new StringBuilder("(?<![\\p{L}\\p{N}_])(?:");
            for (int i = 0; i < terms.size(); i++) {
                if (i > 0) sb.append('|');
                sb.append(Pattern.quote(terms.get(i)));
            }
            sb.append(")(?![\\p{L}\\p{N}_])");
            mentionPattern = Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            mentionKey = key;
        }
        return mentionPattern;
    }

    /** Detects "<Name> hi", "[VIP] Name: hi", "Name » hi" - i.e. our own message echoed back. */
    public static boolean looksLikeOwn(String text, String name) {
        Matcher m = Pattern.compile(
                "^\\s*(?:\\[[^\\]]{0,24}\\]\\s*)*[<\\[]?" + Pattern.quote(name) + "[>\\]]?\\s*[:\u00bb>]",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text);
        return m.find();
    }

    public static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
