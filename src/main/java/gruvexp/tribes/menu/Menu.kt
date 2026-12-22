package gruvexp.tribes.menu

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

abstract class Menu(menuName: Component, rows: Int) : InventoryHolder {
    @JvmField
    protected var inventory: Inventory = Bukkit.createInventory(this, rows * 9, menuName)

    abstract fun handleMenu(e: InventoryClickEvent)

    open fun open(p: Player) {
        p.openInventory(inventory)
    }

    override fun getInventory(): Inventory {
        return inventory
    }

    companion object {
        val ACTION_KEY: NamespacedKey = NamespacedKey("tribes", "menu_action")

        fun makeItem(customModelData: String, displayName: TextComponent, vararg lore: Component): ItemStack {
            return makeItem(
                Material.FIREWORK_STAR,
                customModelData,
                displayName.decoration(TextDecoration.ITALIC, false),
                null,
                null,
                *lore
            )
        }

        fun makeItem(
            material: Material,
            customModelData: String,
            displayName: TextComponent,
            actionKey: NamespacedKey?,
            actionId: String?,
            vararg lore: Component
        ): ItemStack {
            return ItemStack(material).apply {
                editMeta {
                    it.displayName(displayName.decoration(TextDecoration.ITALIC, false))
                    it.lore(listOf(*lore))

                    val customModelDataComponent = it.customModelDataComponent
                    customModelDataComponent.strings = listOf(customModelData)
                    it.setCustomModelDataComponent(customModelDataComponent)

                    if (actionId != null) {
                        it.persistentDataContainer.set(
                            actionKey ?: ACTION_KEY,
                            PersistentDataType.STRING,
                            actionId
                        )
                    }
                }
            }
        }
    }
}

