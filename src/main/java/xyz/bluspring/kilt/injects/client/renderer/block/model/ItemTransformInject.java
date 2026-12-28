// TRACKED HASH: 16d8228163cb34e67ad0a852b03a7ae5d7a2e843
// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.injects.client.renderer.block.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.neoforged.neoforge.common.util.TransformationHelper;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.bluspring.kilt.helpers.mixin.CreateInitializer;
import xyz.bluspring.kilt.helpers.mixin.Forwarder;
import xyz.bluspring.kilt.injections.client.renderer.block.model.ItemTransformInjection;
import xyz.bluspring.kilt.mixin.client.renderer.block.model.ItemTransformAccessor;

@Mixin(ItemTransform.class)
public abstract class ItemTransformInject implements ItemTransformInjection {
    // Porting Lib adds this field too, and reads right_rotation into it. It is one field for both.
    public Vector3f rightRotation = new Vector3f();

    public ItemTransformInject(Vector3f leftRotation, Vector3f translation, Vector3f scale) {}

    @CreateInitializer
    public ItemTransformInject(Vector3f leftRotation, Vector3f translation, Vector3f scale, Vector3f rightRotation) {
        this(leftRotation, translation, scale);
        this.rightRotation = new Vector3f(rightRotation);
    }

    @Unique
    private void kilt$this(Vector3f leftRotation, Vector3f translation, Vector3f scale, Vector3f rightRotation) {}

    @Forwarder
    private void kilt$forwardConstructor(Vector3f leftRotation, Vector3f translation, Vector3f scale) {
        this.kilt$this(leftRotation, translation, scale, new Vector3f());
    }

    @Inject(method = "apply", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
    private void kilt$applyRightRotation(boolean leftHand, PoseStack poseStack, CallbackInfo ci) {
        poseStack.mulPose(TransformationHelper.quatFromXYZ(rightRotation.x(), rightRotation.y() * (leftHand ? -1 : 1), rightRotation.z() * (leftHand ? -1 : 1), true));
    }

    @Mixin(ItemTransform.Deserializer.class)
    public static abstract class DeserializerInject {
        @Shadow protected abstract Vector3f getVector3f(JsonObject json, String key, Vector3f fallback);

        // Neo: the constructor gets the right rotation, and there mods look at it. Porting Lib sets it when that is over.
        @WrapOperation(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/renderer/block/model/ItemTransform;", at = @At(value = "NEW", target = "(Lorg/joml/Vector3f;Lorg/joml/Vector3f;Lorg/joml/Vector3f;)Lnet/minecraft/client/renderer/block/model/ItemTransform;"))
        private ItemTransform kilt$createWithRightRotation(Vector3f rotation, Vector3f translation, Vector3f scale, Operation<ItemTransform> original, @Local(argsOnly = true) JsonElement json) {
            JsonObject object = json.getAsJsonObject();
            if (!object.has("right_rotation"))
                return original.call(rotation, translation, scale);

            return ItemTransformAccessor.createItemTransform(rotation, translation, scale, this.getVector3f(object, "right_rotation", new Vector3f()));
        }
    }
}
