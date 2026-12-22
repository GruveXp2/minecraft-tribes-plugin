package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import org.bukkit.Material
import org.bukkit.inventory.ItemStack

enum class GeneratorType(val itemModel: String, textColor: TextColor) {
    BASIC("copper_generator", TextColor.color(216, 102, 67)),
    REFINED("gold_generator", NamedTextColor.GOLD),
    UPGRADED("diamond_generator", TextColor.color(95, 220, 205)),
    ADVANCED("netherite_generator", TextColor.color(195, 105, 90)),
    MAGICAL("netherstar_generator", NamedTextColor.LIGHT_PURPLE),
    LEGENDARY("legendary_generator", NamedTextColor.AQUA);

    val displayName: TextComponent = Component.text("${name.lowercase().let { it.replaceFirstChar{ c -> c.uppercase() } }} Generator", textColor)

    val item = ItemStack(Material.BLAST_FURNACE).apply { editMeta { meta ->
        val modelComponent = meta.customModelDataComponent
        modelComponent.strings = listOf(itemModel)
        meta.setCustomModelDataComponent(modelComponent)
        meta.displayName(displayName)
    } }
        get() = field.clone()

    companion object {
        fun toType(item: ItemStack): GeneratorType? {
            val itemModelData = item.itemMeta.customModelDataComponent.strings.getOrNull(0) ?: return null
            return GeneratorType.entries.firstOrNull { it.itemModel == itemModelData }
        }
    }
}