// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.entity.ai.behavior;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.behavior.GiveGiftToHero;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.registries.datamaps.builtin.RaidHeroGift;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.VanillaMap;

import java.util.Map;

@Mixin(GiveGiftToHero.class)
public abstract class GiveGiftToHeroInject {
    @Shadow @Final private static Map<VillagerProfession, ResourceKey<LootTable>> GIFTS;

    @Unique private static VanillaMap<VillagerProfession, ResourceKey<LootTable>> kilt$gifts;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void kilt$rememberGiftsOfGame(CallbackInfo ci) {
        kilt$gifts = new VanillaMap<>(GIFTS);
    }

    @WrapOperation(method = "getItemToThrow", at = @At(value = "INVOKE", target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z"))
    private boolean kilt$askDataMapForGift(Map<VillagerProfession, ?> gifts, Object profession, Operation<Boolean> original) {
        return kilt$gifts.isChanged((VillagerProfession) profession) ? original.call(gifts, profession) : kilt$getGift(profession) != null;
    }

    @WrapOperation(method = "getItemToThrow", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object kilt$takeGiftOfDataMap(Map<VillagerProfession, ?> gifts, Object profession, Operation<Object> original) {
        RaidHeroGift gift = kilt$gifts.isChanged((VillagerProfession) profession) ? null : kilt$getGift(profession);
        return gift == null ? original.call(gifts, profession) : gift.lootTable();
    }

    @Unique
    @Nullable
    private static RaidHeroGift kilt$getGift(Object profession) {
        return BuiltInRegistries.VILLAGER_PROFESSION.wrapAsHolder((VillagerProfession) profession).getData(NeoForgeDataMaps.RAID_HERO_GIFTS);
    }
}
