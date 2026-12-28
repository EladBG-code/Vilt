// TRACKED HASH: 548c719285d4e2bcf4ee2fbb1ec72b4e0c47a89d
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.level.levelgen;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DebugLevelSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.injections.world.level.levelgen.DebugLevelSourceInjection;

@Mixin(DebugLevelSource.class)
public class DebugLevelSourceInject implements DebugLevelSourceInjection {
    @Shadow @Final @Mutable private static List<BlockState> ALL_BLOCKS;
    @Shadow @Final @Mutable private static int GRID_WIDTH;
    @Shadow @Final @Mutable private static int GRID_HEIGHT;

    @CreateStatic
    private static void initValidStates() {
        ALL_BLOCKS = StreamSupport.stream(BuiltInRegistries.BLOCK.spliterator(), false).flatMap(block -> block.getStateDefinition().getPossibleStates().stream()).collect(Collectors.toList());
        GRID_WIDTH = Mth.ceil(Mth.sqrt(ALL_BLOCKS.size()));
        GRID_HEIGHT = Mth.ceil((float) ALL_BLOCKS.size() / (float) GRID_WIDTH);
    }
}
