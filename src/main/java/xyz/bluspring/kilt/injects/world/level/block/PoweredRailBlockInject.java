// TRACKED HASH: 8a81156928e5ec0380e740212b565fcc26b30d8b
// Changed for Vilt, 25 December 2026.
package xyz.bluspring.kilt.injects.world.level.block;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.injections.world.level.block.PoweredRailBlockInjection;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(PoweredRailBlock.class)
public abstract class PoweredRailBlockInject extends BaseRailBlock implements PoweredRailBlockInjection {
    @Shadow public abstract Property<RailShape> getShapeProperty();

    @Shadow @Final public static BooleanProperty POWERED;
    @Shadow @Final public static EnumProperty<RailShape> SHAPE;
    @Unique private Runnable kilt$defaultState;
    private boolean isActivator = true; // Neo: only its second constructor makes a powered rail
    @Unique private boolean kilt$saysWhich;

    protected PoweredRailBlockInject(boolean bl, Properties properties) {
        super(bl, properties);
    }

    @Override
    public void registerDefaultState() {
        if (this.kilt$defaultState != null)
            this.kilt$defaultState.run();

        this.kilt$defaultState = null;
    }

    @Override
    public boolean isActivatorRail() {
        return isActivator;
    }

    @Override
    public void kilt$setActivator(boolean value) {
        isActivator = !value;
        kilt$saysWhich = true;
    }

    @Override
    public boolean kilt$saysWhich() {
        return kilt$saysWhich;
    }

    public PoweredRailBlockInject(Properties properties) {
        super(false, properties);
    }

    @CreateInitializer
    public PoweredRailBlockInject(Properties properties, boolean isPoweredRail) {
        this(properties);

        this.kilt$setActivator(isPoweredRail);
        this.registerDefaultState(); // oh fuck i forgot about this
    }

    // Kilt: Neo sets these in registerDefaultState(), which a rail with a shape property of its own overrides.
    //       Vanilla sets them right in the constructor, and that crashes on a block without the property.
    @WrapOperation(method = "<init>(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;"))
    private Object kilt$skipMissingProperty(BlockState instance, Property property, Comparable value, Operation<Object> original) {
        return instance.hasProperty(property) ? original.call(instance, property, value) : instance;
    }

    @WrapOperation(method = "<init>(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/PoweredRailBlock;registerDefaultState(Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void kilt$storeDefaultState(PoweredRailBlock instance, BlockState blockState, Operation<Void> original) {
        this.kilt$defaultState = () -> original.call(instance, blockState);
        this.registerDefaultState();
    }

    @ModifyArg(method = "findPoweredRailSignal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;", ordinal = 0), require = 0)
    public Property<RailShape> kilt$useForgeShape(Property<RailShape> original) {
        if (original == SHAPE) {
            return this.getShapeProperty();
        }

        return original;
    }

    @WrapOperation(method = "isSameRailWithPower", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    public boolean kilt$checkIfBlockIsPoweredRail(BlockState instance, Block block, Operation<Boolean> original) {
        return original.call(instance, block) || instance.getBlock() instanceof PoweredRailBlock;
    }

    @WrapOperation(method = "isSameRailWithPower", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;", ordinal = 0))
    public Comparable kilt$getRailDirectionWithForge(BlockState instance, Property property, Operation<Comparable> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        if (KiltHelper.INSTANCE.hasMethodOverride(instance.getBlock().getClass(), PoweredRailBlock.class, "getRailDirection", BlockState.class, BlockGetter.class, BlockPos.class, AbstractMinecart.class)) {
            return ((PoweredRailBlock) instance.getBlock()).getRailDirection(instance, level, pos, (AbstractMinecart) null);
        }

        return original.call(instance, property);
    }

    @Redirect(method = "isSameRailWithPower", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;", ordinal = 1))
    public Comparable kilt$checkIfRailIsActivator(BlockState instance, Property property) {
        return isActivatorRail() == ((PoweredRailBlockInjection) instance.getBlock()).isActivatorRail();
    }

    @ModifyReceiver(method = "isSameRailWithPower", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/PoweredRailBlock;findPoweredRailSignal(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;ZI)Z"))
    public PoweredRailBlock kilt$useOtherRailForSignal(PoweredRailBlock instance, Level level, BlockPos pos, BlockState state, boolean searchForward, int recursionCount) {
        return ((PoweredRailBlock) state.getBlock());
    }

    @ModifyArg(method = "updateState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;", ordinal = 1), require = 0)
    public Property kilt$useForgeShapeForAscension(Property original) {
        if (original != SHAPE)
            return original;

        return getShapeProperty();
    }

    @ModifyArg(method = "createBlockStateDefinition", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/StateDefinition$Builder;add([Lnet/minecraft/world/level/block/state/properties/Property;)Lnet/minecraft/world/level/block/state/StateDefinition$Builder;"))
    private Property<?>[] kilt$useForgeShapeForDefinition(Property<?>[] properties) {
        if (properties.length > 0 && properties[0] == SHAPE) {
            properties[0] = getShapeProperty();
        }

        return properties;
    }
}