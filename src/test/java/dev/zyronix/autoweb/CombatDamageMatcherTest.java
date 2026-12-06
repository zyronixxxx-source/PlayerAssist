package dev.zyronix.autoweb;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CombatDamageMatcherTest {
    private static final int TARGET_ID = 42;
    private static final int LOCAL_PLAYER_ID = 7;

    @Test
    void acceptsDirectMeleeDamageFromLocalPlayerToCapturedTarget() {
        assertTrue(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID, LOCAL_PLAYER_ID + 1, LOCAL_PLAYER_ID + 1,
                TARGET_ID, LOCAL_PLAYER_ID));
    }

    @Test
    void rejectsDamageToDifferentTarget() {
        assertFalse(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID + 1, LOCAL_PLAYER_ID + 1, LOCAL_PLAYER_ID + 1,
                TARGET_ID, LOCAL_PLAYER_ID));
    }

    @Test
    void rejectsDamageCausedByAnotherEntity() {
        assertFalse(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID, 13, 13, TARGET_ID, LOCAL_PLAYER_ID));
    }

    @Test
    void rejectsProjectileEvenWhenLocalPlayerIsTheCausingEntity() {
        assertFalse(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID, LOCAL_PLAYER_ID + 1, 99, TARGET_ID, LOCAL_PLAYER_ID));
    }

    @Test
    void rejectsMissingDamageSourceEntityIds() {
        assertFalse(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID, 0, 0, TARGET_ID, LOCAL_PLAYER_ID));
    }

    @Test
    void rejectsInvalidExpectedEntityIds() {
        assertFalse(CombatDamageMatcher.matchesDirectMeleeDamage(
                TARGET_ID, LOCAL_PLAYER_ID + 1, LOCAL_PLAYER_ID + 1,
                -1, LOCAL_PLAYER_ID));
    }
}