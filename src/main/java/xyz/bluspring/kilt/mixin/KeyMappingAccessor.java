// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor
    int getClickCount();

    @Accessor
    void setClickCount(int count);

    /** The game's own map. The one that is called MAP while the game runs is NeoForge's. */
    @Accessor("MAP")
    static Map<InputConstants.Key, KeyMapping> kilt$getMapByKey() {
        throw new UnsupportedOperationException();
    }

    @Mutable
    @Accessor("MAP")
    static void kilt$setMapByKey(Map<InputConstants.Key, KeyMapping> mappings) {
        throw new UnsupportedOperationException();
    }
}
