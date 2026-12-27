// TRACKED HASH: 5bd8da3c51f4d0280c72682973eb6e5b67353690
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.inventory;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.injections.world.inventory.SlotInjection;

@Mixin(Slot.class)
public abstract class SlotInject implements SlotInjection {
    @Shadow @Final public Container container;
    @Shadow @Final private int slot;

    private Pair<ResourceLocation, ResourceLocation> backgroundPair;

    @Override
    public boolean isSameInventory(Slot other) {
        return this.container == other.container;
    }

    @Override
    public int getSlotIndex() {
        return this.slot;
    }

    @Override
    public Slot setBackground(ResourceLocation atlas, ResourceLocation sprite) {
        this.backgroundPair = Pair.of(atlas, sprite);
        // Porting Lib has a background of its own, and shows that one first.
        return this.port_lib$setBackground(atlas, sprite);
    }

    @ModifyReturnValue(method = "getNoItemIcon", at = @At("RETURN"))
    private Pair<ResourceLocation, ResourceLocation> kilt$showBackground(Pair<ResourceLocation, ResourceLocation> original) {
        return original != null ? original : this.backgroundPair;
    }
}
