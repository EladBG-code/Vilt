// TRACKED HASH: 53d4aac2577bd786b144c351ddc7feaa321cb795
// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.vehicle;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IMinecartCollisionHandler;
import net.neoforged.neoforge.common.extensions.IAbstractMinecartExtension;
import net.neoforged.neoforge.common.extensions.IBaseRailBlockExtension;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateStatic;
import xyz.bluspring.kilt.helpers.mixin.OpenHandler;
import xyz.bluspring.kilt.injections.world.entity.vehicle.AbstractMinecartInjection;
import xyz.bluspring.kilt.injections.world.level.block.PoweredRailBlockInjection;
import xyz.bluspring.kilt.util.KiltHelper;

@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartInject extends Entity implements AbstractMinecartInjection, IAbstractMinecartExtension {
    public AbstractMinecartInject(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow protected abstract double getMaxSpeed();
    @Shadow public abstract AbstractMinecart.Type getMinecartType();

    private static IMinecartCollisionHandler COLLISIONS = null;
    private boolean canBePushed = true;

    @ModifyReturnValue(method = "isPushable", at = @At("RETURN"))
    private boolean kilt$checkCanBePushed(boolean original) {
        return original && this.canBePushed;
    }

    public IMinecartCollisionHandler getCollisionHandler() {
        return COLLISIONS;
    }

    @CreateStatic
    private static void registerCollisionHandler(IMinecartCollisionHandler handler) {
        COLLISIONS = handler;
    }

    @Inject(method = "push", at = @At("HEAD"), cancellable = true)
    public void kilt$handleForgeCollision(Entity entity, CallbackInfo ci) {
        if (getCollisionHandler() != null) {
            getCollisionHandler().onEntityCollision((AbstractMinecart) (Object) this, entity);
            ci.cancel();
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;inflate(DDD)Lnet/minecraft/world/phys/AABB;"))
    private AABB kilt$useCollisionBoxOfMod(AABB instance, double x, double y, double z, Operation<AABB> original) {
        if (getCollisionHandler() != null)
            return getCollisionHandler().getMinecartCollisionBox((AbstractMinecart) (Object) this);

        return original.call(instance, x, y, z);
    }

    // Neo: a cart says itself whether it takes passengers and whether it has an engine. Minecraft compares its type,
    // so each of these gives the type that has the cart's own answer.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;getMinecartType()Lnet/minecraft/world/entity/vehicle/AbstractMinecart$Type;"))
    private AbstractMinecart.Type kilt$askIfRideable(AbstractMinecart cart, Operation<AbstractMinecart.Type> original) {
        AbstractMinecart.Type type = original.call(cart);
        if (cart.canBeRidden() == (this.getMinecartType() == AbstractMinecart.Type.RIDEABLE))
            return type;

        return cart.canBeRidden() ? AbstractMinecart.Type.RIDEABLE : AbstractMinecart.Type.CHEST;
    }

    @WrapOperation(method = "push", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;getMinecartType()Lnet/minecraft/world/entity/vehicle/AbstractMinecart$Type;"))
    private AbstractMinecart.Type kilt$askIfPowered(AbstractMinecart cart, Operation<AbstractMinecart.Type> original) {
        AbstractMinecart.Type type = original.call(cart);
        if (cart.isPoweredCart() == (cart.getMinecartType() == AbstractMinecart.Type.FURNACE))
            return type;

        return cart.isPoweredCart() ? AbstractMinecart.Type.FURNACE : AbstractMinecart.Type.RIDEABLE;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;onRails:Z", opcode = Opcodes.GETFIELD))
    private boolean kilt$checkCanUseRail(boolean onRails) {
        return canUseRail() && onRails;
    }

    // Neo: a cart asks a rail what it is, so that it obeys the rails of mods too
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean kilt$checkIfActivatorRail(BlockState instance, Block block, Operation<Boolean> original) {
        return original.call(instance, block) || (block == Blocks.ACTIVATOR_RAIL
            && instance.getBlock() instanceof PoweredRailBlockInjection rail && rail.kilt$saysWhich() && rail.isActivatorRail());
    }

    @WrapOperation(method = "moveAlongTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean kilt$checkIfPoweredRail(BlockState instance, Block block, Operation<Boolean> original) {
        return original.call(instance, block) || (block == Blocks.POWERED_RAIL
            && instance.getBlock() instanceof PoweredRailBlockInjection rail && rail.kilt$saysWhich() && !rail.isActivatorRail());
    }

    /** The way a rail goes, for a rail of a mod that tells each cart something else, such as a crossing. */
    @WrapOperation(method = "moveAlongTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;", ordinal = 1))
    private Comparable<?> kilt$askRailForDirection(BlockState state, Property<?> property, Operation<Comparable<?>> original, @Local(argsOnly = true) BlockPos pos) {
        if (kilt$hasOwnDirection(state))
            return ((BaseRailBlock) state.getBlock()).getRailDirection(state, this.level(), pos, (AbstractMinecart) (Object) this);

        return original.call(state, property);
    }

    @WrapOperation(method = {"getPos", "getPosOffs"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"))
    private Comparable<?> kilt$askRailForDirection(BlockState state, Property<?> property, Operation<Comparable<?>> original, @Local(ordinal = 0) int x, @Local(ordinal = 1) int y, @Local(ordinal = 2) int z) {
        if (kilt$hasOwnDirection(state))
            return ((BaseRailBlock) state.getBlock()).getRailDirection(state, this.level(), new BlockPos(x, y, z), (AbstractMinecart) (Object) this);

        return original.call(state, property);
    }

    @Unique
    private static boolean kilt$hasOwnDirection(BlockState state) {
        return KiltHelper.INSTANCE.hasMethodOverride(state.getBlock().getClass(), BaseRailBlock.class, "getRailDirection", BlockState.class, BlockGetter.class, BlockPos.class, AbstractMinecart.class);
    }

    @ModifyExpressionValue(method = "moveAlongTrack", at = @At(value = "CONSTANT", args = "doubleValue=0.0078125"))
    private double kilt$useSlopeAdjustment(double original) {
        return original - 0.0078125 + getSlopeAdjustment();
    }

    @Definition(id = "bl2", local = @Local(type = boolean.class, ordinal = 1))
    @Expression("bl2 != 0")
    @ModifyExpressionValue(method = "moveAlongTrack", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean kilt$checkIfRailBrakes(boolean original) {
        return original && shouldDoRailFunctions();
    }

    // Neo: this is where carts and rails of mods have a speed of their own. Minecraft's way stays for the others,
    // so that the changes of Fabric mods to it count.
    @WrapOperation(method = "moveAlongTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void kilt$moveOnRail(AbstractMinecart instance, MoverType type, Vec3 movement, Operation<Void> original, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) BlockState state) {
        if (OpenHandler.isOpen() || kilt$hasOwnSpeed(state))
            this.moveMinecartOnRail(pos);
        else
            original.call(instance, type, movement);
    }

    @Unique
    private boolean kilt$hasOwnSpeed(BlockState rail) {
        return currentSpeedCapOnRail < 1.2F // the most that a cart of Minecraft may do
            || kilt$hasSpeedOfRail(rail)
            || KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), AbstractMinecart.class, "getMaxSpeedWithRail")
            || KiltHelper.INSTANCE.hasMethodOverride(this.getClass(), AbstractMinecart.class, "moveMinecartOnRail", BlockPos.class);
    }

    @Unique
    private static boolean kilt$hasSpeedOfRail(BlockState rail) {
        return KiltHelper.INSTANCE.hasMethodOverride(rail.getBlock().getClass(), IBaseRailBlockExtension.class, "getRailMaxSpeed", BlockState.class, Level.class, BlockPos.class, AbstractMinecart.class);
    }

    @ModifyExpressionValue(method = "comeOffTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;getMaxSpeed()D"))
    private double kilt$useLateralAirSpeed(double original) {
        return this.onGround() ? original : getMaxSpeedAirLateral();
    }

    @WrapOperation(method = "comeOffTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void kilt$useVerticalAirSpeed(AbstractMinecart instance, MoverType type, Vec3 movement, Operation<Void> original) {
        if (getMaxSpeedAirVertical() > 0 && movement.y > getMaxSpeedAirVertical()) {
            boolean isSlow = Math.abs(movement.x) < 0.3F && Math.abs(movement.z) < 0.3F;
            movement = new Vec3(movement.x, isSlow ? 0.15F : getMaxSpeedAirVertical(), movement.z);
            this.setDeltaMovement(movement);
        }

        original.call(instance, type, movement);
    }

    @ModifyExpressionValue(method = "comeOffTrack", at = @At(value = "CONSTANT", args = "doubleValue=0.95"))
    private double kilt$useAirDrag(double original) {
        return getDragAir() == DEFAULT_AIR_DRAG ? original : getDragAir();
    }

    @Definition(id = "bl", local = @Local(type = boolean.class, ordinal = 0))
    @Expression("bl != 0")
    @Inject(method = "moveAlongTrack",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;setDeltaMovement(DDD)V", ordinal = 0),
            to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;", ordinal = 9)
        )
    )
    public void kilt$onMinecartPass(BlockPos blockPos, BlockState blockState, CallbackInfo ci) {
        if (shouldDoRailFunctions() && blockState.getBlock() instanceof IBaseRailBlockExtension handler) {
            handler.onMinecartPass(blockState, level(), blockPos, (AbstractMinecart) (Object) this);
        }
    }

    @Inject(method = "moveAlongTrack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/AbstractMinecart;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;", ordinal = 9), cancellable = true)
    public void kilt$checkIfShouldDoRailFunctions(BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!shouldDoRailFunctions())
            ci.cancel();
    }

    private boolean canUseRail = true;

    @Override
    public boolean canUseRail() {
        return canUseRail;
    }

    @Override
    public void setCanUseRail(boolean use) {
        canUseRail = use;
    }

    private float currentSpeedCapOnRail = getMaxCartSpeedOnRail();

    @Override
    public float getCurrentCartSpeedCapOnRail() {
        return currentSpeedCapOnRail;
    }

    @Override
    public void setCurrentCartSpeedCapOnRail(float value) {
        currentSpeedCapOnRail = Math.min(value, getMaxCartSpeedOnRail());
    }

    private Float maxSpeedAirLateral = null;

    @Override
    public float getMaxSpeedAirLateral() {
        return maxSpeedAirLateral == null ? (float) this.getMaxSpeed() : maxSpeedAirLateral;
    }

    @Override
    public void setMaxSpeedAirLateral(float value) {
        maxSpeedAirLateral = value;
    }

    private float maxSpeedAirVertical = DEFAULT_MAX_SPEED_AIR_VERTICAL;

    @Override
    public float getMaxSpeedAirVertical() {
        return maxSpeedAirVertical;
    }

    @Override
    public void setMaxSpeedAirVertical(float value) {
        maxSpeedAirVertical = value;
    }

    @Override
    public double getMaxSpeedWithRail() {
        if (!canUseRail())
            return getMaxSpeed();

        var pos = getCurrentRailPosition();
        var state = this.level().getBlockState(pos);

        if (!state.is(BlockTags.RAILS) || !(state.getBlock() instanceof IBaseRailBlockExtension rail))
            return getMaxSpeed();

        // A rail that says nothing has the speed that Minecraft gives the cart, which a Fabric mod may have changed
        double railMaxSpeed = kilt$hasSpeedOfRail(state)
            ? rail.getRailMaxSpeed(state, this.level(), pos, (AbstractMinecart) (Object) this)
            : getMaxSpeed();

        return Math.min(railMaxSpeed, getCurrentCartSpeedCapOnRail());
    }

    private double dragAir = DEFAULT_AIR_DRAG;

    @Override
    public double getDragAir() {
        return dragAir;
    }

    @Override
    public void setDragAir(double value) {
        dragAir = value;
    }
}
