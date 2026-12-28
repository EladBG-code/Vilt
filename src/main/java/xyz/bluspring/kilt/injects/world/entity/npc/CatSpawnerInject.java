// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.npc;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.npc.CatSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CatSpawner.class)
public abstract class CatSpawnerInject {
    // The game does this only afterwards. Until then mods would be told of a cat in the corner of the world.
    @Inject(method = "spawnCat", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getCurrentDifficultyAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/DifficultyInstance;"))
    private void kilt$moveCatFirst(BlockPos pos, ServerLevel level, CallbackInfoReturnable<Integer> cir, @Local Cat cat) {
        cat.moveTo(pos, 0.0F, 0.0F);
    }
}
