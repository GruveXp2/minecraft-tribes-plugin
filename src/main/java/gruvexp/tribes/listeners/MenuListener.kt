package gruvexp.tribes.listeners

import gruvexp.tribes.menu.Menu
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent

class MenuListener : Listener {
    @EventHandler
    fun onMenuClick(e: InventoryClickEvent) {
        val holder = e.inventory.holder
        if (holder is Menu) {
            if (e.clickedInventory != e.whoClicked.inventory) { // only cancel clicks in the menu
                e.isCancelled = true
            }
            holder.handleMenu(e)
        }
    }
}