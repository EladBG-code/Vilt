// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.block.entity;

import java.util.function.Supplier;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import fr.catcore.cursedmixinextensions.annotations.ShadowSuper;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.extensions.IBlockEntityExtension;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.Extends;
import xyz.bluspring.kilt.injections.world.level.block.entity.BlockEntityInjection;
import xyz.bluspring.kilt.loader.remap.KiltRemapper;
import xyz.bluspring.kilt.util.KiltHelper;
import xyz.bluspring.kilt.workarounds.AttachmentHolderWorkaround;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

@Extends(AttachmentHolder.class)
@Mixin(BlockEntity.class)
public abstract class BlockEntityInject implements BlockEntityInjection, IBlockEntityExtension, AttachmentHolderWorkaround, IAttachmentHolder {
    @Shadow public abstract BlockEntityType<?> getType();
    @Shadow public abstract void setChanged();

    @Nullable
    private CompoundTag customPersistentData;

    @ShadowSuper("setData")
    public abstract <T> T kilt$super$setData(AttachmentType<T> type, T data);

    @ShadowSuper("removeData")
    public abstract @Nullable <T> T kilt$super$removeData(AttachmentType<T> type);

    @Unique private static final String kilt$getTypeName = KiltRemapper.enhancedRemapper.mapMethodName("net/minecraft/world/level/block/entity/BlockEntity", "getType", "()Lnet/minecraft/world/level/block/entity/BlockEntityType;");

    @ModifyReceiver(method = "isValidBlockState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BlockEntityType;isValid(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private BlockEntityType<?> kilt$tryUseCustomGetType(BlockEntityType<?> instance, BlockState state) {
        if (KiltHelper.INSTANCE.hasMethodOverrideWithReturnType(this.getClass(), BlockEntity.class, kilt$getTypeName, BlockEntityType.class)) {
            return this.getType();
        }

        return instance;
    }

    // Some block entities of Fabric mods don't call the methods above them when they load and save,
    // so this data is also read here, and written again in saveMetadata (see the mixin for Porting Lib).
    @Inject(method = "loadWithComponents", at = @At("HEAD"))
    private void kilt$loadPersistentData(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (tag.contains(PERSISTENT_DATA_NBT_KEY, CompoundTag.TAG_COMPOUND)) {
            this.customPersistentData = tag.getCompound(PERSISTENT_DATA_NBT_KEY);
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void kilt$handleAdditionalLoad(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (tag.contains(PERSISTENT_DATA_NBT_KEY, CompoundTag.TAG_COMPOUND)) {
            this.customPersistentData = tag.getCompound(PERSISTENT_DATA_NBT_KEY);
        }

        if (tag.contains(AttachmentHolder.ATTACHMENTS_NBT_KEY, CompoundTag.TAG_COMPOUND)) {
            this.deserializeAttachments(registries, tag.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY));
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void kilt$handleAdditionalSave(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this.customPersistentData != null) {
            tag.put(PERSISTENT_DATA_NBT_KEY, this.customPersistentData.copy());
        }

        var attachments = this.serializeAttachments(registries);

        if (attachments != null) {
            tag.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        }
    }

    @Inject(method = "setRemoved", at = @At("TAIL"))
    private void kilt$invalidateData(CallbackInfo ci) {
        this.invalidateCapabilities();
        this.requestModelDataUpdate();
    }

    @Inject(method = "clearRemoved", at = @At("TAIL"))
    private void kilt$invalidateCapabilitiesOnClearRemove(CallbackInfo ci) {
        this.invalidateCapabilities();
    }

    @Override
    public CompoundTag getPersistentData() {
        if (this.customPersistentData == null)
            this.customPersistentData = new CompoundTag();

        return this.customPersistentData;
    }

    @Override
    public @Nullable CompoundTag kilt$getPersistentDataIfPresent() {
        return this.customPersistentData;
    }

    @Override
    public <T> T setData(AttachmentType<T> type, T data) {
        this.setChanged();
        return this.kilt$super$setData(type, data);
    }

    @Override
    public @Nullable <T> T removeData(AttachmentType<T> type) {
        this.setChanged();
        return this.kilt$super$removeData(type);
    }

    @Override
    public void syncData(AttachmentType<?> type) {
        AttachmentSync.syncBlockEntityUpdate((BlockEntity) (Object) this, type);
    }

    @Mixin(targets = "net.minecraft.world.level.block.entity.BlockEntity$DataComponentInput")
    public interface DataComponentInputInject {
        @Shadow
        @Nullable <T> T get(DataComponentType<T> component);

        @Shadow
        <T> T getOrDefault(DataComponentType<? extends T> component, T defaultValue);

        @Nullable
        default <T> T get(Supplier<? extends DataComponentType<T>> componentType) {
            return this.get(componentType.get());
        }

        default <T> T getOrDefault(Supplier<? extends DataComponentType<T>> componentType, T value) {
            return this.getOrDefault(componentType.get(), value);
        }
    }
}
