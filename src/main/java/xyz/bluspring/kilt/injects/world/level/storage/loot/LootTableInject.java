// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.world.level.storage.loot;

import com.google.common.collect.Lists;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Codec;
import io.github.fabricators_of_create.porting_lib.loot.extensions.LootTableExtensions;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.injections.world.level.storage.loot.LootPoolInjection;
import xyz.bluspring.kilt.injections.world.level.storage.loot.LootTableInjection;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Mixin(LootTable.class)
public abstract class LootTableInject implements LootTableInjection, LootTableExtensions {
    @Shadow @Final @Mutable
    private List<LootPool> pools;
    @Shadow @Final
    private Optional<ResourceLocation> randomSequence;

    @Shadow
    public static Consumer<ItemStack> createStackSplitter(ServerLevel level, Consumer<ItemStack> output) {
        throw new AssertionError();
    }

    @Shadow public abstract void getRandomItems(LootContext context, Consumer<ItemStack> output);

    @Unique private boolean isFrozen = false;

    // Gives a name to each pool that has none, so that a mod can find it: "main", or "pool0", "pool1" and so on.
    @ModifyExpressionValue(method = "method_53274", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;listOf()Lcom/mojang/serialization/Codec;", ordinal = 0, remap = false))
    private static Codec<List<LootPool>> kilt$namePools(Codec<List<LootPool>> original) {
        return CommonHooks.lootPoolsCodec(LootPool::setName);
    }

    @ModifyExpressionValue(method = "method_53274", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;listOf()Lcom/mojang/serialization/Codec;", ordinal = 1, remap = false))
    private static Codec<List<LootItemFunction>> kilt$checkFunctionConditions(Codec<List<LootItemFunction>> original) {
        return ConditionalOps.decodeListWithElementConditions(LootItemFunctions.ROOT_CODEC);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$createPoolsList(LootContextParamSet paramSet, Optional<ResourceLocation> randomSequence, List<LootPool> pools, List<LootItemFunction> functions, CallbackInfo ci) {
        this.pools = Lists.newArrayList(this.pools);
    }

    // Mods can change what a table gives on every way that doesn't call itself raw. Mobs hand each item to a consumer, and the ways that
    // make a list go through the one with the context here.
    @WrapOperation(method = {
        "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V",
        "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V"
    }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;Ljava/util/function/Consumer;)V"))
    private void kilt$modifyLoot(LootTable instance, LootContext context, Consumer<ItemStack> splitOutput, Operation<Void> original, @Local(argsOnly = true) Consumer<ItemStack> output) {
        var items = new ObjectArrayList<ItemStack>();
        original.call(instance, context, createStackSplitter(context.getLevel(), items::add));
        CommonHooks.modifyLoot(this.getLootTableId(), items, context).forEach(output);
    }

    // The raw one makes the context by itself, and the changes need it.
    @WrapOperation(method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V"))
    private void kilt$modifyLootOfParams(LootTable instance, LootParams params, Consumer<ItemStack> splitOutput, Operation<Void> original, @Local(argsOnly = true) Consumer<ItemStack> output) {
        this.getRandomItems(new LootContext.Builder(params).create(this.randomSequence), output);
    }

    @Override
    public void freeze() {
        this.isFrozen = true;
        this.pools.forEach(LootPoolInjection::freeze);
    }

    @Override
    public boolean isFrozen() {
        return isFrozen;
    }

    private void checkFrozen() {
        if (this.isFrozen())
            throw new RuntimeException("Attempted to modify LootTable after being finalized!");
    }

    @Override
    public LootPool getPool(String name) {
        return this.pools.stream().filter(e -> name.equals(e.getName())).findFirst().orElse(null);
    }

    @Override
    public LootPool removePool(String name) {
        checkFrozen();
        for (LootPool pool : this.pools) {
            if (name.equals(pool.getName())) {
                this.pools.remove(pool);
                return pool;
            }
        }
        return null;
    }

    @Override
    public void addPool(LootPool pool) {
        checkFrozen();
        if (this.pools.stream().anyMatch(e -> e == pool || e.getName() != null && e.getName().equals(pool.getName())))
            throw new RuntimeException("Attempted to add a duplicate pool to loot table: " + pool.getName());

        this.pools.add(pool);
    }
}
