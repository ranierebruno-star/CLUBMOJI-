package br.com.clubmoji.sdk;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ClubmojiEmojiCodeTest {
    @Test public void assignsStablePrivateUseCodePoints() {
        assertEquals(0xE000, ClubmojiEmojiCode.codePointFor("spfc"));
        assertEquals(0xE001, ClubmojiEmojiCode.codePointFor("flamengo"));
        assertEquals(0xE002, ClubmojiEmojiCode.codePointFor("palmeiras"));
        assertEquals(0xE003, ClubmojiEmojiCode.codePointFor("brasil"));
    }

    @Test public void mapsCodePointsBackToClubIds() {
        assertEquals("spfc", ClubmojiEmojiCode.clubIdFor(0xE000));
        assertEquals("flamengo", ClubmojiEmojiCode.clubIdFor(0xE001));
        assertEquals("palmeiras", ClubmojiEmojiCode.clubIdFor(0xE002));
        assertEquals("brasil", ClubmojiEmojiCode.clubIdFor(0xE003));
    }

    @Test public void createsSingleCodePointSymbols() {
        assertEquals(1, ClubmojiEmojiCode.symbolFor("spfc").codePointCount(0,
                ClubmojiEmojiCode.symbolFor("spfc").length()));
        assertEquals(0xE000, ClubmojiEmojiCode.symbolFor("spfc").codePointAt(0));
        assertEquals("", ClubmojiEmojiCode.symbolFor("unknown"));
    }

    @Test public void unknownIdsAndCodePointsAreRejected() {
        assertEquals(-1, ClubmojiEmojiCode.codePointFor("unknown"));
        assertNull(ClubmojiEmojiCode.clubIdFor(0xE100));
    }

    @Test public void assignmentsAreImmutableAndContainFourEntries() {
        Map<String, Integer> assignments = ClubmojiEmojiCode.assignments();
        assertEquals(4, assignments.size());
        assertTrue(assignments.containsKey("spfc"));
        assertFalse(assignments.isEmpty());
        try {
            assignments.put("corinthians", 0xE004);
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("Assignments must be immutable");
    }
}
