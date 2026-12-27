// TRACKED HASH: 13883d3a815e6b78fb2ecf76ce46710d2684597f
// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import java.util.Optional;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.mixin.BlockBehaviourPropertiesAccessor;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;

@Mixin(FenceGateBlock.class)
public abstract class FenceGateBlockInject extends HorizontalDirectionalBlock {
    public FenceGateBlockInject(WoodType type, Properties properties) {
        super(properties);
    }

    @Unique public SoundEvent openSound, closeSound;
    @Unique private boolean kilt$isCustomSounds;

    @CreateInitializer
    public FenceGateBlockInject(BlockBehaviour.Properties properties, SoundEvent openSound, SoundEvent closeSound) {
        this(Optional.empty(), properties, Optional.of(openSound), Optional.of(closeSound));
    }

    @CreateInitializer
    public FenceGateBlockInject(Optional<WoodType> woodType, BlockBehaviour.Properties properties, Optional<SoundEvent> openSound, Optional<SoundEvent> closeSound) {
        this(kilt$getWoodType(woodType, properties), properties);
        this.openSound = openSound.orElse(this.openSound);
        this.closeSound = closeSound.orElse(this.closeSound);
        this.kilt$isCustomSounds = true;
    }

    // Kilt: Use oak as a default
    // Minecraft gives a gate the sound of its wood, though. One that is not made of wood keeps the sound that it came with.
    @Unique
    private static WoodType kilt$getWoodType(Optional<WoodType> woodType, BlockBehaviour.Properties properties) {
        if (woodType.isPresent())
            return woodType.get();

        var oak = WoodType.OAK;
        var sound = ((BlockBehaviourPropertiesAccessor) properties).getSoundType();
        return new WoodType(oak.name(), oak.setType(), sound, oak.hangingSignSoundType(), oak.fenceGateClose(), oak.fenceGateOpen());
    }

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/FenceGateBlock;registerDefaultState(Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void kilt$useCustomSounds(WoodType type, Properties properties, CallbackInfo ci) {
        if (type != null) {
            this.openSound = type.fenceGateOpen();
            this.closeSound = type.fenceGateClose();
        }
    }

    @WrapOperation(method = {"useWithoutItem", "onExplosionHit", "neighborChanged"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/properties/WoodType;fenceGateOpen()Lnet/minecraft/sounds/SoundEvent;"))
    private SoundEvent kilt$tryUseCustomOpenSound(WoodType instance, Operation<SoundEvent> original) {
        if (this.kilt$isCustomSounds) {
            return this.openSound;
        }

        return original.call(instance);
    }

    @WrapOperation(method = {"useWithoutItem", "onExplosionHit", "neighborChanged"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/properties/WoodType;fenceGateClose()Lnet/minecraft/sounds/SoundEvent;"))
    private SoundEvent kilt$tryUseCustomCloseSound(WoodType instance, Operation<SoundEvent> original) {
        if (this.kilt$isCustomSounds) {
            return this.closeSound;
        }

        return original.call(instance);
    }
}
