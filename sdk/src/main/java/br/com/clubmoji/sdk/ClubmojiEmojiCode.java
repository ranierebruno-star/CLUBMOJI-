package br.com.clubmoji.sdk;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stable CLUBMOJI private-use code assignments.
 *
 * These code points are transport identifiers for apps that integrate the
 * CLUBMOJI renderer. They are NOT Unicode emoji and are not guaranteed to
 * render in apps or devices that have not integrated CLUBMOJI.
 */
public final class ClubmojiEmojiCode {
    public static final int SPFC = 0xE000;
    public static final int FLAMENGO = 0xE001;
    public static final int PALMEIRAS = 0xE002;
    public static final int BRASIL = 0xE003;

    private static final Map<String, Integer> IDS;
    private static final Map<Integer, String> CODE_POINTS;

    static {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("spfc", SPFC);
        ids.put("flamengo", FLAMENGO);
        ids.put("palmeiras", PALMEIRAS);
        ids.put("brasil", BRASIL);
        IDS = Collections.unmodifiableMap(ids);

        Map<Integer, String> points = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : ids.entrySet()) {
            points.put(entry.getValue(), entry.getKey());
        }
        CODE_POINTS = Collections.unmodifiableMap(points);
    }

    private ClubmojiEmojiCode() { }

    /** Returns the assigned private-use code point, or -1 for an unknown ID. */
    public static int codePointFor(String clubId) {
        Integer value = IDS.get(clubId);
        return value == null ? -1 : value;
    }

    /** Returns the club ID for an assigned code point, or null if unknown. */
    public static String clubIdFor(int codePoint) {
        return CODE_POINTS.get(codePoint);
    }

    /** Returns the one-character transport string, or an empty string if unknown. */
    public static String symbolFor(String clubId) {
        int codePoint = codePointFor(clubId);
        return codePoint < 0 ? "" : new String(Character.toChars(codePoint));
    }

    /** Returns an immutable snapshot of all assigned club IDs and code points. */
    public static Map<String, Integer> assignments() {
        return IDS;
    }
}
