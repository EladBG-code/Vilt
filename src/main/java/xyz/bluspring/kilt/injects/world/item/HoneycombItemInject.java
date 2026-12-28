// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.DataMapHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

@Mixin(HoneycombItem.class)
public abstract class HoneycombItemInject extends Item {
    public HoneycombItemInject(Properties properties) {
        super(properties);
    }

    // The data map is asked first there, and the game's own map after it.
    @ModifyExpressionValue(method = "getWaxed", at = @At(value = "INVOKE", target = "Ljava/util/Optional;ofNullable(Ljava/lang/Object;)Ljava/util/Optional;"))
    private static <T> Optional<T> kilt$tryGetFromDataMap(Optional<T> original, @Local(argsOnly = true) BlockState state) {
        Block waxed = DataMapHooks.getBlockWaxed(state.getBlock());
        return waxed == null ? original : (Optional<T>) Optional.of(waxed);
    }
}
