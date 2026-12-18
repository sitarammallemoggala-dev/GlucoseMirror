package com.sitaram.glucosemirror;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pulls the glucose number + trend arrow out of notification text. */
public final class GlucoseParser {
    private static final Pattern MMOL_UNIT = Pattern.compile("(\\d{1,2}\\.\\d)\\s*mmol", Pattern.CASE_INSENSITIVE);
    private static final Pattern MG_UNIT = Pattern.compile("(?<![\\d.])(\\d{2,3})\\s*mg", Pattern.CASE_INSENSITIVE);
    private static final Pattern DECIMAL = Pattern.compile("(?<![\\d.])(\\d{1,2}\\.\\d)(?![\\d.])");
    private static final Pattern INTEGER = Pattern.compile("(?<![\\d.])(\\d{2,3})(?![\\d.])");
    private static final Pattern LOHI = Pattern.compile("\\b(LO|LOW|HI|HIGH)\\b");

    private GlucoseParser() {}

    static String clean(String raw) {
        String s = raw.replaceAll("(\\d),(\\d)", "$1.$2");                                  // 6,5 -> 6.5
        s = s.replaceAll("\\d{1,2}:\\d{2}(\\s*[AaPp][Mm])?", " ");                         // times 16:05
        s = s.replaceAll("[+\\u00B1\\u2212]\\s?\\d+(\\.\\d+)?", " ");                     // deltas +5 / -0.3
        s = s.replaceAll("(?<![\\w\\s])-\\d+(\\.\\d+)?|(?<=\\s)-\\d+(\\.\\d+)?", " ");
        s = s.replaceAll("(?i)\\d+\\s*(minutes|minute|mins|min|m)\\b", " ");                // 5 min ago
        s = s.replaceAll("(?i)\\d+\\s*(hours|hour|hrs|hr|h)\\b", " ");
        s = s.replaceAll("\\d+\\s*%", " ");                                                  // battery 80%
        return s;
    }

    private static boolean mgOk(String v) {
        int n = Integer.parseInt(v);
        return n >= 39 && n <= 450;
    }

    /** Returns e.g. "123" (mg/dL), "6.8" (mmol/L), "LO", "HI" or null if nothing found. */
    public static String parse(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String s = clean(raw);
        Matcher m = MMOL_UNIT.matcher(s);
        if (m.find()) return m.group(1);
        m = MG_UNIT.matcher(s);
        while (m.find()) if (mgOk(m.group(1))) return m.group(1);
        m = DECIMAL.matcher(s);
        while (m.find()) {
            double d = Double.parseDouble(m.group(1));
            if (d >= 1.0 && d <= 33.3) return m.group(1);
        }
        m = INTEGER.matcher(s);
        while (m.find()) if (mgOk(m.group(1))) return m.group(1);
        m = LOHI.matcher(s.toUpperCase(Locale.ROOT));
        if (m.find()) return m.group(1).startsWith("L") ? "LO" : "HI";
        return null;
    }

    public static String trend(String raw) {
        if (raw == null) return "";
        String[] arrows = {"\u21C8", "\u21CA", "\u2191", "\u2197", "\u2192", "\u2198", "\u2193"};
        for (String a : arrows) if (raw.contains(a)) return a;
        String l = raw.toLowerCase(Locale.ROOT);
        if (l.contains("rising quickly") || l.contains("rapidly rising") || l.contains("rising fast")) return "\u21C8";
        if (l.contains("falling quickly") || l.contains("rapidly falling") || l.contains("falling fast")) return "\u21CA";
        if (l.contains("rising")) return "\u2191";
        if (l.contains("falling")) return "\u2193";
        if (l.contains("steady") || l.contains("stable")) return "\u2192";
        return "";
    }
}
