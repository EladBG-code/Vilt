// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.ai.behavior;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.ai.behavior.WorkAtComposter;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * Neo: a data map says what villagers compost. The game counts each kind of item at its place in a list of two, so the other kinds
 * that a villager carries get the places behind them.
 */
@Mixin(WorkAtComposter.class)
public abstract class WorkAtComposterInject {
    @WrapOperation(method = "compostItems", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"))
    private int kilt$makeRoomForOtherItems(List<Item> items, Operation<Integer> original, @Local(argsOnly = true) Villager villager) {
        return original.call(items) + villager.getInventory().getContainerSize();
    }

    @WrapOperation(method = "compostItems", at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"))
    private int kilt$askDataMap(List<Item> items, Object item, Operation<Integer> original, @Share("otherItems") LocalRef<List<Object>> otherItems) {
        int index = original.call(items, item);
        Compostable compostable = ((Item) item).builtInRegistryHolder().getData(NeoForgeDataMaps.COMPOSTABLES);
        boolean isComposted = compostable != null && compostable.canVillagerCompost();

        // A Fabric mod adds to the list itself.
        if (index != -1)
            return isComposted || item != Items.WHEAT_SEEDS && item != Items.BEETROOT_SEEDS ? index : -1;

        if (!isComposted)
            return -1;

        if (otherItems.get() == null)
            otherItems.set(new ArrayList<>());

        List<Object> others = otherItems.get();
        if (!others.contains(item))
            others.add(item);

        return items.size() + others.indexOf(item);
    }
}
