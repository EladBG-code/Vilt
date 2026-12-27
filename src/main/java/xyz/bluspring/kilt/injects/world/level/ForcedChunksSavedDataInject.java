// TRACKED HASH: f83737c1722cf4974da22578c25c45ca640818c9
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ForcedChunksSavedData;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.level.ForcedChunksSavedDataInjection;

import java.util.UUID;

@Mixin(ForcedChunksSavedData.class)
public abstract class ForcedChunksSavedDataInject implements ForcedChunksSavedDataInjection {
    @ModifyReturnValue(method = "load", at = @At("RETURN"))
    private static ForcedChunksSavedData kilt$readModForcedChunks(ForcedChunksSavedData original, @Local(argsOnly = true) CompoundTag tag) {
        ForcedChunkManager.readModForcedChunks(tag, original.neo$getBlockForcedChunks(), original.neo$getEntityForcedChunks());
        return original;
    }

    // Porting Lib writes the chunks of Fabric mods under the same name. Whichever came last was all that was saved.
    @ModifyReturnValue(method = "save", at = @At("RETURN"), order = 1050)
    private CompoundTag kilt$writeModForcedChunks(CompoundTag original) {
        var ofFabricMods = original.getList("ModForced", Tag.TAG_COMPOUND);
        original.remove("ModForced");
        ForcedChunkManager.writeModForcedChunks(original, this.blockForcedChunks, this.entityForcedChunks);

        if (!ofFabricMods.isEmpty()) {
            var all = original.getList("ModForced", Tag.TAG_COMPOUND);
            all.addAll(ofFabricMods);
            original.put("ModForced", all);
        }

        return original;
    }

    @Unique private final ForcedChunkManager.TicketTracker<BlockPos> blockForcedChunks = new ForcedChunkManager.TicketTracker<>();
    @Unique private final ForcedChunkManager.TicketTracker<UUID> entityForcedChunks = new ForcedChunkManager.TicketTracker<>();

    @Override
    public ForcedChunkManager.TicketTracker<BlockPos> neo$getBlockForcedChunks() {
        return this.blockForcedChunks;
    }

    @Override
    public ForcedChunkManager.TicketTracker<UUID> neo$getEntityForcedChunks() {
        return this.entityForcedChunks;
    }
}