// Changed for Vilt, 27 December 2026.
package xyz.bluspring.kilt.workarounds.resource

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.DataResult
import com.mojang.serialization.MapCodec
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Ingredient
import net.neoforged.neoforge.common.crafting.ICustomIngredient
import net.neoforged.neoforge.common.crafting.IngredientType
import java.util.concurrent.ConcurrentHashMap
import java.util.stream.Stream

@JvmRecord
data class FabricCustomIngredientWrapper(val original: CustomIngredient) : ICustomIngredient {
    override fun test(stack: ItemStack): Boolean = this.original.test(stack)
    override fun getItems(): Stream<ItemStack> = this.original.matchingStacks.stream()
    override fun isSimple(): Boolean = !this.original.requiresTesting()

    override fun getType(): IngredientType<*> = FabricIngredientTypes.of(this.original.serializer)

    // Fabric looks for the serializer of what is in an ingredient, so it gets its own ingredient back.
    override fun toVanilla(): Ingredient = this.original.toVanilla()
}

/**
 * NeoForge writes and reads an ingredient by the name its type has in NeoForge's registry. The ingredients of Fabric mods are not there,
 * so a NeoForge ingredient that held one, such as a list of ingredients, could not be sent to a player.
 */
object FabricIngredientTypes {
    private val types = ConcurrentHashMap<CustomIngredientSerializer<*>, IngredientType<*>>()
    private val serializers = ConcurrentHashMap<IngredientType<*>, CustomIngredientSerializer<*>>()

    private val SERIALIZER_CODEC: Codec<CustomIngredientSerializer<*>> = ResourceLocation.CODEC.comapFlatMap(
        { id -> CustomIngredientSerializer.get(id)?.let { DataResult.success(it) } ?: DataResult.error { "Unknown custom ingredient serializer: $id" } },
        { it.identifier }
    )

    @JvmStatic
    fun of(serializer: CustomIngredientSerializer<*>): IngredientType<*> = types.computeIfAbsent(serializer) {
        val codec = serializer.getCodec(false) as MapCodec<CustomIngredient>
        val streamCodec = serializer.packetCodec as StreamCodec<RegistryFriendlyByteBuf, CustomIngredient>
        val type = IngredientType(
            codec.xmap(::FabricCustomIngredientWrapper, FabricCustomIngredientWrapper::original),
            streamCodec.map(::FabricCustomIngredientWrapper, FabricCustomIngredientWrapper::original)
        )

        serializers[type] = serializer
        type
    }

    @JvmStatic
    fun addTo(neoForge: Codec<IngredientType<*>>): Codec<IngredientType<*>> = Codec.either(neoForge, SERIALIZER_CODEC).xmap(
        { either -> either.map({ it }, ::of) },
        { type -> serializers[type]?.let { Either.right(it) } ?: Either.left(type) }
    )
}
