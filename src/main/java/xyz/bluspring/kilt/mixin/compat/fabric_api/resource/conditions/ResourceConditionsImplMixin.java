// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.mixin.compat.fabric_api.resource.conditions;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.bluspring.kilt.Kilt;

import net.minecraft.resources.ResourceLocation;

import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.impl.resource.conditions.ResourceConditionsImpl;

@Mixin(ResourceConditionsImpl.class)
public abstract class ResourceConditionsImplMixin {
    @Definition(id = "obj", local = @Local(type = JsonObject.class, name = "obj", argsOnly = true))
    @Definition(id = "has", method = "Lcom/google/gson/JsonObject;has(Ljava/lang/String;)Z")
    @Expression("obj.has('fabric:load_conditions')")
    @WrapOperation(method = "applyResourceConditions", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static boolean kilt$fabric_api$checkHasNeoConditions(JsonObject instance, String memberName, Operation<Boolean> original) {
        return original.call(instance, memberName) || original.call(instance, ConditionalOps.DEFAULT_CONDITIONS_KEY);
    }

    @Definition(id = "obj", local = @Local(type = JsonObject.class, name = "obj", argsOnly = true))
    @Definition(id = "get", method = "Lcom/google/gson/JsonObject;get(Ljava/lang/String;)Lcom/google/gson/JsonElement;")
    @Expression("obj.get('fabric:load_conditions')")
    @WrapOperation(method = "applyResourceConditions", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static JsonElement kilt$fabric_api$tryUseNeoConditions(JsonObject instance, String memberName, Operation<JsonElement> original, @Local(argsOnly = true) ResourceLocation id) {
        if (!instance.has(ConditionalOps.DEFAULT_CONDITIONS_KEY))
            return original.call(instance, memberName);

        if (instance.has(memberName) && !Kilt.Companion.getLoader().hasMod(id.getNamespace())) {
            var conditions = original.call(instance, memberName);
            if (ResourceCondition.CONDITION_CODEC.parse(JsonOps.INSTANCE, conditions).isSuccess())
                return conditions;
        }

        // A mod that is made for both loaders often has the conditions of both in its files. NeoForge doesn't look at Fabric's, and a mod
        // that only ever ran there with this file may have written them wrong.
        return original.call(instance, ConditionalOps.DEFAULT_CONDITIONS_KEY);
    }
}
