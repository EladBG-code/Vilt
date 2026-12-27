// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.inventory;

import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;

public interface BrewingStandMenuInjection {
    interface PotionSlotInjection {
        /** What brews at the stand that is being asked, for Minecraft's own method, which does not know it. */
        ThreadLocal<PotionBrewing> kilt$potionBrewing = ThreadLocal.withInitial(() -> PotionBrewing.EMPTY);

        void kilt$setPotionBrewing(PotionBrewing brewing);

        static boolean mayPlaceItem(PotionBrewing brewing, ItemStack stack) {
            kilt$potionBrewing.set(brewing);
            try {
                return BrewingStandMenu.PotionSlot.mayPlaceItem(stack);
            } finally {
                kilt$potionBrewing.remove();
            }
        }
    }
}
