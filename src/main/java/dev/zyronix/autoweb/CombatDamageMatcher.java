package dev.zyronix.autoweb;

/**
 * Pure validation for Minecraft's ClientboundDamageEventPacket entity references.
 * Optional entity IDs are encoded as entityId + 1; zero means no entity.
 */
public final class CombatDamageMatcher {
    private CombatDamageMatcher() {}

    public static boolean matchesDirectMeleeDamage(
            int damagedEntityId,
            int sourceCauseId,
            int sourceDirectId,
            int expectedTargetEntityId,
            int localPlayerEntityId) {
        if (expectedTargetEntityId < 0 || localPlayerEntityId < 0) return false;
        int expectedSourceId = localPlayerEntityId + 1;
        return damagedEntityId == expectedTargetEntityId
                && sourceCauseId == expectedSourceId
                && sourceDirectId == expectedSourceId;
    }
}