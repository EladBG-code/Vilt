// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.injects.world.entity.boss.enderdragon;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.MobGriefing;

@Mixin(EnderDragon.class)
public abstract class EnderDragonInject extends Mob {
    @Shadow @Final private EnderDragonPart[] subEntities;

    @Nullable @Unique private Player unlimitedLastHurtByPlayer = null;

    protected EnderDragonInject(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
    }

    // The IDs of the parts follow the dragon's own, on the server and on the client. In vanilla the client has every
    // part one off (MC-158205), so a hit on one part counts for the next.
    @Inject(method = "<init>", at = @At("TAIL"))
    private void kilt$takeIdsForParts(EntityType<? extends EnderDragon> entityType, Level level, CallbackInfo ci) {
        this.setId(ENTITY_COUNTER.getAndAdd(this.subEntities.length + 1) + 1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);

        for (int i = 0; i < this.subEntities.length; i++) {
            this.subEntities[i].setId(id + i + 1);
        }
    }

    @Inject(method = "recreateFromPacket", at = @At("TAIL"))
    private void kilt$keepIdsOfParts(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        this.setId(packet.getId());
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return (PartEntity<?>[]) (Object) this.subEntities; // DragonPartEarlyRiser makes them part entities
    }

    @Inject(method = "aiStep", at=  @At("HEAD"))
    private void kilt$storeLastHurtByPlayer(CallbackInfo ci) {
        if (this.lastHurtByPlayer != null)
            this.unlimitedLastHurtByPlayer = this.lastHurtByPlayer;

        if (this.unlimitedLastHurtByPlayer != null && this.unlimitedLastHurtByPlayer.isRemoved())
            this.unlimitedLastHurtByPlayer = null;
    }

    @ModifyExpressionValue(method = "checkWalls", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean kilt$checkCanEntityDestroy(boolean original, @Local BlockPos pos) {
        return MobGriefing.decide(original, CommonHooks.canEntityDestroy(this.level(), pos, this), this.level());
    }

    @ModifyArg(method = "tickDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
    private int kilt$useForgeModifiedExperienceDrop(int experience) {
        return EventHooks.getExperienceDrop(this, this.unlimitedLastHurtByPlayer, experience);
    }
}
