// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block.entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.bluspring.kilt.helpers.FurnaceFuels;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.world.level.block.entity.AbstractFurnaceBlockEntityInjection;

import java.util.Map;
import java.util.function.ObjIntConsumer;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityInject implements AbstractFurnaceBlockEntityInjection {
    @Shadow
    private static boolean canBurn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipeHolder, NonNullList<ItemStack> nonNullList, int i) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Shadow
    private static boolean burn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipeHolder, NonNullList<ItemStack> nonNullList, int i) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Shadow int litTime;
    @Shadow int cookingProgress;
    @Shadow int cookingTotalTime;

    @Inject(method = "add(Ljava/util/Map;Lnet/minecraft/world/level/ItemLike;I)V", at = @At("TAIL"))
    private static void kilt$appendItemToKiltMap(Map<Item, Integer> map, ItemLike item, int burnTime, CallbackInfo ci) {
        AbstractFurnaceBlockEntityInjection.kilt$itemCookTimes.put(item, burnTime);
    }

    @Inject(method = "add(Ljava/util/Map;Lnet/minecraft/tags/TagKey;I)V", at = @At("TAIL"))
    private static void kilt$appendTagToKiltMap(Map<Item, Integer> map, TagKey<Item> itemTag, int burnTime, CallbackInfo ci) {
        AbstractFurnaceBlockEntityInjection.kilt$tagCookTimes.put(itemTag, burnTime);
    }

    @Unique
    private RecipeType<? extends AbstractCookingRecipe> recipeType;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$storeRecipeType(BlockEntityType<?> type, BlockPos pos, BlockState blockState, RecipeType<? extends AbstractCookingRecipe> recipeType, CallbackInfo ci) {
        this.recipeType = recipeType;
    }

    @ModifyReturnValue(method = "getBurnDuration", at = @At("RETURN"))
    private int kilt$askItemHowLong(int original, @Local(argsOnly = true) ItemStack stack) {
        return stack.getBurnTime(this.recipeType);
    }

    @ModifyReturnValue(method = "isFuel", at = @At("RETURN"))
    private static boolean kilt$askItemWhetherFuel(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return stack.getBurnTime(null) > 0;
    }

    @ModifyExpressionValue(method = "canPlaceItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;isFuel(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean kilt$askItemWhetherFuelHere(boolean original, @Local(argsOnly = true) ItemStack stack) {
        return stack.getBurnTime(this.recipeType) > 0;
    }

    @Inject(method = "getFuel", at = @At("TAIL"))
    private static void kilt$rememberMinecraftsFuels(CallbackInfoReturnable<Map<Item, Integer>> cir) {
        FurnaceFuels.remember(cir.getReturnValue());
    }

    @CreateStatic
    private static void buildFuels(ObjIntConsumer<Either<Item, TagKey<Item>>> fuelConsumer) {
        AbstractFurnaceBlockEntityInjection.buildFuels(fuelConsumer);
    }

    @Unique
    private static final ThreadLocal<AbstractFurnaceBlockEntity> kilt$currentFurnace = ThreadLocal.withInitial(() -> null);

    private static void add(ObjIntConsumer<Either<Item, TagKey<Item>>> consumer, ItemLike item, int time) {
        consumer.accept(Either.left(item.asItem()), time);
    }

    private static void add(ObjIntConsumer<Either<Item, TagKey<Item>>> consumer, TagKey<Item> tag, int time) {
        consumer.accept(Either.right(tag), time);
    }

    // NeoForge's versions know the furnace, and the furnace works through them.
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;canBurn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;I)Z"))
    private static boolean kilt$askWithFurnace(RegistryAccess registryAccess, RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize, Operation<Boolean> original, @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        return canBurn(registryAccess, recipe, inventory, maxStackSize, furnace);
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;I)Z"))
    private static boolean kilt$burnWithFurnace(RegistryAccess registryAccess, RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize, Operation<Boolean> original, @Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
        return burn(registryAccess, recipe, inventory, maxStackSize, furnace);
    }

    @WrapOperation(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;canBurn(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/item/crafting/RecipeHolder;Lnet/minecraft/core/NonNullList;I)Z"))
    private static boolean kilt$askWithCurrentFurnace(RegistryAccess registryAccess, RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize, Operation<Boolean> original) {
        var furnace = kilt$currentFurnace.get();
        return furnace != null ? canBurn(registryAccess, recipe, inventory, maxStackSize, furnace) : original.call(registryAccess, recipe, inventory, maxStackSize);
    }

    @CreateStatic
    private static boolean canBurn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize, AbstractFurnaceBlockEntity furnace) {
        var previous = kilt$currentFurnace.get();
        kilt$currentFurnace.set(furnace);
        var result = canBurn(registryAccess, recipe, inventory, maxStackSize);
        kilt$currentFurnace.set(previous);
        return result;
    }

    @Forwarder(first = true)
    private static boolean kilt$forwardCanBurn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize) {
        return canBurn(registryAccess, recipe, inventory, maxStackSize, kilt$currentFurnace.get());
    }

    // Minecraft's recipes for furnaces give one item each. NeoForge's can give more.
    @ModifyExpressionValue(method = "canBurn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getCount()I"))
    private static int kilt$countWholeResult(int count, @Local(ordinal = 0) ItemStack result) {
        return count + result.getCount() - 1;
    }

    @ModifyArg(method = "burn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;grow(I)V"))
    private static int kilt$growByWholeResult(int amount, @Local(ordinal = 1) ItemStack result) {
        return amount + result.getCount() - 1;
    }

    // NeoForge keeps whole numbers. Fuels of mods can burn longer than what fits in Minecraft's, which was wrong after a reload.
    @Inject(method = "saveAdditional", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ContainerHelper;saveAllItems(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/NonNullList;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"))
    private void kilt$saveWholeTimes(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        tag.putInt("BurnTime", this.litTime);
        tag.putInt("CookTime", this.cookingProgress);
        tag.putInt("CookTimeTotal", this.cookingTotalTime);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void kilt$loadWholeTimes(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        this.litTime = tag.getInt("BurnTime");
        this.cookingProgress = tag.getInt("CookTime");
        this.cookingTotalTime = tag.getInt("CookTimeTotal");
    }

    @WrapOperation(
        method = {"canBurn", "burn"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/Recipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"
        )
    )
    private static ItemStack kilt$checkCanBurnWithFurnace(
        Recipe<?> recipe, HolderLookup.Provider provider, Operation<ItemStack> original, @Local(argsOnly = true) RecipeHolder<?> recipeHolder
    ) {
        if (kilt$currentFurnace.get() != null) {
            ItemStack stack = ((RecipeHolder<? extends AbstractCookingRecipe>) recipeHolder).value().assemble(new SingleRecipeInput(kilt$currentFurnace.get().getItem(0)), provider);
            if (stack != null && !stack.isEmpty())
                return stack;
        }

        return original.call(recipe, provider);
    }

    @CreateStatic
    private static boolean burn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize, AbstractFurnaceBlockEntity furnace) {
        kilt$currentFurnace.set(furnace);
        var result = burn(registryAccess, recipe, inventory, maxStackSize);
        kilt$currentFurnace.remove();
        return result;
    }

    @Forwarder(first = true)
    private static boolean kilt$forwardBurn(RegistryAccess registryAccess, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inventory, int maxStackSize) {
        return burn(registryAccess, recipe, inventory, maxStackSize, kilt$currentFurnace.get());
    }

    @Mixin(targets = "net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity$1")
    public abstract static class DataAccessInject {
        @Shadow @Final AbstractFurnaceBlockEntity field_17375;

        /** The screen gets these two numbers as shorts. */
        @ModifyReturnValue(method = "get", at = @At("RETURN"))
        private int kilt$keepWithinShort(int original, @Local(argsOnly = true) int index) {
            int duration = this.field_17375.litDuration;
            if (duration <= Short.MAX_VALUE)
                return original;

            return switch (index) {
                case 0 -> Mth.floor((double) this.field_17375.litTime / duration * Short.MAX_VALUE);
                case 1 -> Short.MAX_VALUE;
                default -> original;
            };
        }
    }
}
