// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.helpers;

import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

/** Whether mobs may change the world. Minecraft goes by the game rule alone, NeoForge lets mods answer for every mob. */
public final class MobGriefing {
    private MobGriefing() {}

    /**
     * NeoForge's event starts out with the game rule. An answer that differs from the rule is therefore the word of a mod, and it
     * counts whichever way it goes. Any other answer says nothing new, and then what the game (or a Fabric mod) decided stays.
     */
    public static boolean decide(boolean byTheGame, boolean asked, Level level) {
        return asked == level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) ? byTheGame : asked;
    }
}
