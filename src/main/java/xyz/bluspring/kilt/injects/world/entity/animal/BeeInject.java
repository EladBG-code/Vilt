// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.animal;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;

@Mixin(Bee.class)
public abstract class BeeInject extends Animal {
    protected BeeInject(EntityType<? extends Animal> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    protected abstract void jumpInLiquid(TagKey<Fluid> fluidTag);

    private void jumpInLiquidInternal() {
        this.jumpInLiquid(FluidTags.WATER);
    }

    @Forwarder("jumpInLiquid")
    private void kilt$forwardJumpInLiquid(TagKey<Fluid> fluidTag) {
        this.jumpInLiquidInternal();
    }

    @Override
    public void jumpInFluid(FluidType type) {
        this.jumpInLiquidInternal();
    }

    @Definition(id = "blockEntity", local = @Local(type = BlockEntity.class))
    @Definition(id = "getType", method = "Lnet/minecraft/world/level/block/entity/BlockEntity;getType()Lnet/minecraft/world/level/block/entity/BlockEntityType;")
    @Expression("blockEntity.getType() == ?")
    @ModifyExpressionValue(method = "isHiveValid", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkIfBeehiveBlockEntity(boolean original, @Local BlockEntity blockEntity) {
        return original || blockEntity instanceof BeehiveBlockEntity;
    }
}
