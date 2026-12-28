// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injections.world.level.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jetbrains.annotations.Nullable;
import xyz.bluspring.kilt.util.KiltHelper;
import xyz.bluspring.kilt.workarounds.AttachmentHolderWorkaround;

public interface BlockEntityInjection extends IAttachmentHolder, AttachmentHolderWorkaround {
    /** Where NeoForge keeps the data that mods add to any block entity. Porting Lib uses the same name. */
    String PERSISTENT_DATA_NBT_KEY = "NeoForgeData";

    /** The same as {@code getPersistentData()}, but null as long as there is none. */
    @Nullable
    default CompoundTag kilt$getPersistentDataIfPresent() {
        throw KiltHelper.createMixinException(BlockEntityInjection.class, "kilt$getPersistentDataIfPresent");
    }
}
