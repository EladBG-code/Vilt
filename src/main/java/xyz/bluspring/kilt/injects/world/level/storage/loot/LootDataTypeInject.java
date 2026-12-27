// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.storage.loot;

import java.util.Optional;
import java.util.function.BiConsumer;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.world.level.storage.loot.LootDataTypeInjection;

import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;

@Mixin(LootDataType.class)
public abstract class LootDataTypeInject<T> implements LootDataTypeInjection<T> {
    // Not final, because Java treats the final fields of a record as constants and these are set after the game has made its own types.
    @Nullable
    private T defaultValue;
    private Codec<Optional<T>> conditionalCodec;
    private BiConsumer<T, ResourceLocation> idSetter;

    public LootDataTypeInject(ResourceKey<Registry<T>> registryKey, Codec<T> codec, LootDataType.Validator<T> validator) {}

    @CreateInitializer
    public LootDataTypeInject(ResourceKey<Registry<T>> registryKey, Codec<T> codec, LootDataType.Validator<T> validator, @Nullable T defaultValue, BiConsumer<T, ResourceLocation> idSetter) {
        this(registryKey, codec, validator);
        this.defaultValue = defaultValue;
        this.idSetter = idSetter;
    }

    @CreateInitializer
    public LootDataTypeInject(ResourceKey<Registry<T>> registryKey, Codec<T> codec, LootDataType.Validator<T> validator, @Nullable T defaultValue, Codec<Optional<T>> conditionalCodec, BiConsumer<T, ResourceLocation> idSetter) {
        this(registryKey, codec, validator);
        this.defaultValue = defaultValue;
        this.conditionalCodec = conditionalCodec;
        this.idSetter = idSetter;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$setDefaults(ResourceKey<Registry<T>> registryKey, Codec<T> codec, LootDataType.Validator<T> validator, CallbackInfo ci) {
        this.conditionalCodec = ConditionalOps.createConditionalCodec(codec);
        this.idSetter = (it, id) -> {};
    }

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "NEW", target = "(Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/Codec;Lnet/minecraft/world/level/storage/loot/LootDataType$Validator;)Lnet/minecraft/world/level/storage/loot/LootDataType;", ordinal = 2))
    private static LootDataType<LootTable> kilt$attachExtendedLootTableData(LootDataType<LootTable> original) {
        ((LootDataTypeInjection<LootTable>) (Object) original).kilt$setLoading(LootTable.EMPTY, (table, id) -> {
            try {
                table.setLootTableId(id);
            } catch (Throwable ignored) {}
        });
        return original;
    }

    @Override
    public void kilt$setLoading(@Nullable T defaultValue, BiConsumer<T, ResourceLocation> idSetter) {
        this.defaultValue = defaultValue;
        this.idSetter = idSetter;
    }

    @Override
    public @Nullable T defaultValue() {
        return this.defaultValue;
    }

    @Override
    public Codec<Optional<T>> conditionalCodec() {
        return this.conditionalCodec;
    }

    @Override
    public BiConsumer<T, ResourceLocation> idSetter() {
        return this.idSetter;
    }

    @WrapOperation(method = "deserialize", at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;parse(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"))
    private <V> DataResult<T> kilt$tryUseConditionalCodec(Codec<T> instance, DynamicOps<V> dynamicOps, V o, Operation<DataResult<T>> original) {
        if (dynamicOps instanceof ConditionalOps<V> conditionalOps) {
            var decoded = this.conditionalCodec().parse(conditionalOps, o);
            if (decoded.isSuccess()) {
                var value = decoded.getOrThrow();
                if (value.isPresent()) {
                    return DataResult.success(value.orElseThrow());
                }

                if (this.defaultValue() != null) {
                    return DataResult.success(this.defaultValue());
                }
            }
        }

        return original.call(instance, dynamicOps, o);
    }

    @ModifyReturnValue(method = "deserialize", at = @At("RETURN"))
    private <V> Optional<T> kilt$tryHandleLoading(Optional<T> original, @Local(argsOnly = true) ResourceLocation id, @Local(argsOnly = true) DynamicOps<V> ops) {
        var value = original.orElse(this.defaultValue());
        if (value != null && value != this.defaultValue()) {
            this.idSetter().accept(value, id);
        }

        if (value instanceof LootTable lootTable && ops instanceof RegistryOps<V> registryOps) {
            var provider = CommonHooks.extractLookupProvider(registryOps);
            value = (T) EventHooks.loadLootTable(provider, id, lootTable);
        }

        return Optional.ofNullable(value);
    }

    // Kilt: it doesn't look like anything changed here???
}
