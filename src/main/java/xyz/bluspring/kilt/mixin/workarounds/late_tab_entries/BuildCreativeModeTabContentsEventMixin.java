// Written for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.workarounds.late_tab_entries;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.InsertableLinkedOpenCustomHashSet;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.workarounds.LateTabEntries;

@Mixin(BuildCreativeModeTabContentsEvent.class)
public abstract class BuildCreativeModeTabContentsEventMixin {
    @Shadow @Final private CreativeModeTab tab;
    @Shadow @Final private InsertableLinkedOpenCustomHashSet<ItemStack> parentEntries;
    @Shadow @Final private InsertableLinkedOpenCustomHashSet<ItemStack> searchEntries;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$forgetLateEntries(CallbackInfo ci) {
        LateTabEntries.clear(this.tab);
    }

    @WrapMethod(method = "insertAfter")
    private void kilt$waitToInsertAfter(ItemStack existingEntry, ItemStack newEntry, CreativeModeTab.TabVisibility visibility, Operation<Void> original) {
        this.kilt$insertOrWait(existingEntry, newEntry, visibility, true, original);
    }

    @WrapMethod(method = "insertBefore")
    private void kilt$waitToInsertBefore(ItemStack existingEntry, ItemStack newEntry, CreativeModeTab.TabVisibility visibility, Operation<Void> original) {
        this.kilt$insertOrWait(existingEntry, newEntry, visibility, false, original);
    }

    @Unique
    private void kilt$insertOrWait(ItemStack existingEntry, ItemStack newEntry, CreativeModeTab.TabVisibility visibility, boolean after, Operation<Void> original) {
        if (visibility == CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS && this.parentEntries.contains(existingEntry) != this.searchEntries.contains(existingEntry)) {
            this.kilt$insertOrWait(existingEntry, newEntry, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY, after, original);
            this.kilt$insertOrWait(existingEntry, newEntry, CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY, after, original);
            return;
        }

        var entries = visibility == CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY ? this.searchEntries : this.parentEntries;
        // NeoForge has something to say about a stack of several items, so it gets those as well.
        if (entries.contains(existingEntry) || newEntry.getCount() != 1)
            original.call(existingEntry, newEntry, visibility);
        else
            LateTabEntries.add(this.tab, existingEntry, newEntry, visibility, after);
    }
}
