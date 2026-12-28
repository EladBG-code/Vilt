// TRACKED HASH: 19d1394a69170465ae734993f6a1f2fe9f841171
// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.player;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.extensions.IItemExtension;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.loader.KiltLoader;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(Inventory.class)
public abstract class InventoryInject {

    @Shadow @Final public Player player;
    @Shadow @Final public NonNullList<ItemStack> items;
    @Shadow @Final private List<NonNullList<ItemStack>> compartments;

    @Shadow public int selected;

    @WrapOperation(method = "getSuitableHotbarSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEnchanted()Z"))
    public boolean kilt$replaceWithForgePickCheck(ItemStack instance, Operation<Boolean> original, @Local(index = 2) int slot) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getItem().getClass(), IItemExtension.class, "isNotReplaceableByPickAction", ItemStack.class, Player.class, int.class))
            return instance.isNotReplaceableByPickAction(this.player, slot);

        return original.call(instance);
    }

    // Neo: the slots are counted on from the inventory to armor and off hand. The items of the game and of Fabric mods know
    // the game's own numbers, which begin with 0 for each of those.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;inventoryTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V"))
    private void kilt$countSlotsOn(ItemStack stack, Level level, Entity entity, int slot, boolean isSelected, Operation<Void> original, @Local NonNullList<ItemStack> compartment) {
        if (compartment != this.items && KiltLoader.Companion.getInstance().hasMod(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
            for (NonNullList<ItemStack> other : this.compartments) {
                if (other == compartment)
                    break;

                slot += other.size();
            }

            isSelected = this.selected == slot;
        }

        original.call(stack, level, entity, slot, isSelected);
    }
}
