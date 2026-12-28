// Changed for Vilt, 28 December 2026.
package xyz.bluspring.kilt.workarounds

import com.mojang.datafixers.util.Either
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.inventory.tooltip.TooltipComponent
import xyz.bluspring.kilt.mixin.ClientTextTooltipAccessor
import java.util.*

/**
 * A part of a tooltip that a Fabric mod has put in ready to draw. NeoForge's event passes it on like the picture of an item.
 */
@JvmRecord
data class WrappedClientTooltipComponent(
    val wrapped: ClientTooltipComponent
) : TooltipComponent {
    companion object {
        /**
         * A tooltip that Minecraft and the Fabric mods have put together, as NeoForge's event wants it: the lines as they were written, since mods
         * look for the ones they know, and the picture of the item.
         */
        @JvmStatic
        fun toElements(components: List<ClientTooltipComponent>, lines: List<Component>, image: TooltipComponent?): MutableList<Either<FormattedText, TooltipComponent>> {
            // A line keeps the text that it was asked for, so the same one is in the tooltip.
            val written = IdentityHashMap<FormattedCharSequence, FormattedText>()
            for (line in lines) {
                written[line.visualOrderText] = line
            }

            val imageType = image?.let { ClientTooltipComponent.create(it).javaClass }
            var hasImage = false

            return components.mapTo(ArrayList(components.size)) { component ->
                if (component.javaClass == ClientTextTooltip::class.java) {
                    val text = (component as ClientTextTooltipAccessor).text
                    Either.left(written[text] ?: rebuildText(text))
                } else if (!hasImage && component.javaClass == imageType) {
                    hasImage = true
                    Either.right(image)
                } else {
                    Either.right(WrappedClientTooltipComponent(component))
                }
            }
        }

        /**
         * Whether a tooltip shows these lines and nothing else.
         */
        @JvmStatic
        fun isOnly(components: List<ClientTooltipComponent>, lines: List<Component>): Boolean {
            return components.size == lines.size && components.indices.all { i ->
                val component = components[i]
                component.javaClass == ClientTextTooltip::class.java && (component as ClientTextTooltipAccessor).text === lines[i].visualOrderText
            }
        }

        private fun rebuildText(text: FormattedCharSequence): FormattedText {
            val parts = mutableListOf<FormattedText>()
            val currentText = StringBuilder()
            var currentStyle = Style.EMPTY

            text.accept { _, style, codepoint ->
                if (currentStyle != style) {
                    parts.add(FormattedText.of(currentText.toString(), currentStyle))
                    currentStyle = style
                    currentText.clear()
                }

                currentText.appendCodePoint(codepoint)
                true
            }

            parts.add(FormattedText.of(currentText.toString(), currentStyle))
            return FormattedText.composite(parts)
        }
    }
}
