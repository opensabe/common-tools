package io.github.opensabe.common.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AlarmUtilTest {

    @AfterEach
    void tearDown() {
        AlarmUtil.CLUSTER = "";
    }

    @Test
    public void extractGroup_presetGroups() {
        Set<String> groups = AlarmUtil.extractGroup("[rd,op] something went wrong");
        assertEquals(Set.of("rd", "op"), groups);
    }

    @Test
    public void extractGroup_rejectsAlphabeticFalsePositives() {
        assertTrue(AlarmUtil.extractGroup("[ImageUpload] boom").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[award] boom").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[upload] boom").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[failed] boom").isEmpty());
    }

    @Test
    public void extractGroup_rejectsDigitPlusEnglishSuffixTitles() {
        assertTrue(AlarmUtil.extractGroup("[Alarm-V3 Multiple Bets One Award] x").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[Alarm-HUB_88 Promo Round Award] x").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[Alarm-V3-Award] x").isEmpty());
        assertTrue(AlarmUtil.extractGroup("[hub88award] x").isEmpty());
    }

    @Test
    public void extractGroup_digitGatedFuzzy() {
        assertEquals(Set.of("project1pm"), AlarmUtil.extractGroup("[project1pm] x"));
        assertEquals(Set.of("pmproject3"), AlarmUtil.extractGroup("[pmproject3] x"));
        assertEquals(Set.of("rd-000001"), AlarmUtil.extractGroup("[rd-000001] x"));
    }

    @Test
    public void registerGroup_thenExtractable() {
        AlarmUtil.registerGroup("risk");
        Set<String> groups = AlarmUtil.extractGroup("[risk] custom alarm");
        assertEquals(Set.of("risk"), groups);
        assertTrue(AlarmUtil.getAllGroups().contains("risk"));
    }

    @Test
    public void registerGroups_batchAndNormalize() {
        AlarmUtil.registerGroups("  Biz ", "SEC");
        assertTrue(AlarmUtil.getAllGroups().contains("biz"));
        assertTrue(AlarmUtil.getAllGroups().contains("sec"));
        assertEquals(Set.of("biz", "sec"), AlarmUtil.extractGroup("[Biz,SEC] batch"));
    }

    @Test
    public void getAllGroups_unmodifiable() {
        Set<String> view = AlarmUtil.getAllGroups();
        assertTrue(view.contains("rd"));
        assertThrows(UnsupportedOperationException.class, () -> view.add("hack"));
        assertThrows(UnsupportedOperationException.class, () -> view.remove("rd"));
    }

    @Test
    public void registerGroup_rejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup(null));
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup(""));
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup("   "));
    }

    @Test
    public void registerGroup_rejectsDelimiterChars() {
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup("a,b"));
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup("a[b"));
        assertThrows(IllegalArgumentException.class, () -> AlarmUtil.registerGroup("a]b"));
    }

    @Test
    public void extractGroup_ignoresUnregistered() {
        Set<String> groups = AlarmUtil.extractGroup("[unknown_group_xyz] not registered");
        assertTrue(groups.isEmpty());
        assertFalse(AlarmUtil.getAllGroups().contains("unknown_group_xyz"));
    }

    @Test
    public void registerGroup_idempotent() {
        AlarmUtil.registerGroup("dup");
        AlarmUtil.registerGroup("DUP");
        assertEquals(1, AlarmUtil.getAllGroups().stream().filter("dup"::equals).count());
    }
}
