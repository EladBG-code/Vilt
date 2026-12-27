// Written for Vilt, 25 December 2026.
package xyz.bluspring.kilt.compat.fabric.mixin.jade_forge;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.util.CommonProxy;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;

/**
 * NeoForge mods with a Jade plugin call this method, and only the NeoForge build of Jade has it.
 */
@Pseudo
@Mixin(value = CommonProxy.class, remap = false)
public abstract class CommonProxyMixin {
    @Unique
    @CreateStatic
    private static @Nullable IItemHandler findItemHandler(Accessor<?> accessor) {
        if (accessor instanceof EntityAccessor entity)
            return entity.getEntity().getCapability(Capabilities.ItemHandler.ENTITY);

        if (!(accessor instanceof BlockAccessor block))
            return null;

        // Jade has the state and the block entity at hand already, so the level doesn't have to look them up again
        var level = block.getLevel();
        return level.getCapability(Capabilities.ItemHandler.BLOCK, block.getPosition(), block.getBlockState(), block.getBlockEntity(), null);
    }
}
