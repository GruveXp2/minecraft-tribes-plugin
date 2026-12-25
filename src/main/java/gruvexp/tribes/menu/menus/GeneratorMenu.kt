package gruvexp.tribes.menu.menus

import gruvexp.tribes.Coin
import gruvexp.tribes.ItemManager
import gruvexp.tribes.menu.Menu
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent

class GeneratorMenu(menuName: Component) : Menu(menuName, 1) {

    var progressPx = 0

    init {
        inventory.setItem(0, makeItem("generator_gui", Component.empty()))
        for (i in 2..4)
            inventory.setItem(i, makeItem("arrow_line_0", Component.empty()))
        inventory.setItem(5, makeItem("arrow_head_0", Component.empty()))
        //TODO fire icon like in furnace, showing how fast its gonna go
    }

    override fun handleMenu(e: InventoryClickEvent) {
        if (e.clickedInventory != inventory && e.action == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            if (e.currentItem?.type !in ALLOWED_INPUT) e.isCancelled = true
            return
        }
        when (e.slot) {
            INPUT_SLOT -> { // taking/placing copper from input
                when (e.action) {
                    InventoryAction.PLACE_ALL, InventoryAction.PLACE_SOME,  InventoryAction.PLACE_ONE, InventoryAction.PLACE_FROM_BUNDLE ->
                        if (e.cursor.type in ALLOWED_INPUT) e.isCancelled = false
                    InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_SOME, InventoryAction.PICKUP_HALF, InventoryAction.PICKUP_ONE, InventoryAction.MOVE_TO_OTHER_INVENTORY,
                         InventoryAction.PICKUP_ALL_INTO_BUNDLE, InventoryAction.PICKUP_SOME_INTO_BUNDLE, InventoryAction.COLLECT_TO_CURSOR -> e.isCancelled = false
                    else -> {}
                }
            }
            OUTPUT_SLOT -> when (e.action) {
                InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_SOME, InventoryAction.PICKUP_HALF, InventoryAction.PICKUP_ONE, InventoryAction.MOVE_TO_OTHER_INVENTORY
                    -> e.isCancelled = false
                else -> {}
            }
        }
    }

    fun setProgress(progress: Double) {
        val newPx = (progress * 72).toInt()
        if (newPx == progressPx) return
        progressPx = newPx

        for (i in 0..3) {
            val slotPx = (newPx - 18 * i).coerceIn(0, 18)
            val arrowType = if ( i == 3) "arrow_head_" else "arrow_line_"
            val item = makeItem("$arrowType$slotPx", Component.empty())
            inventory.setItem(2 + i, item)
        }
    }

    fun pullCopper(): Int {
        val inputItem = inventory.getItem(INPUT_SLOT) ?: return 0
        val type = inputItem.type
        inputItem.amount -= 1
        return when (type) {
            Material.COPPER_NUGGET -> 1
            Material.COPPER_INGOT -> 9
            Material.COPPER_BLOCK -> 81
            else -> error("illegal item in input: $type")
        }
    }

    fun addOutputKromers(amount: Int) {
        inventory.getItem(OUTPUT_SLOT)?.apply { this.amount += amount }
            ?: run { inventory.setItem(OUTPUT_SLOT, ItemManager.getPoolCoins(Coin.COPPER, amount)) }
    }

    companion object {
        val ALLOWED_INPUT = listOf(Material.COPPER_NUGGET, Material.COPPER_INGOT, Material.COPPER_BLOCK)
        const val INPUT_SLOT = 1
        const val OUTPUT_SLOT = 7
    }
}