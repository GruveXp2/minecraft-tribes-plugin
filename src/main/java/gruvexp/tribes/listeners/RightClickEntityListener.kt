package gruvexp.tribes.listeners

import gruvexp.tribes.Tribes.debugMessage
import org.bukkit.Material
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.EntityType
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerInteractEntityEvent

class RightClickEntityListener : Listener {
    @EventHandler
    fun onRightClick(e: PlayerInteractEntityEvent) {
        if (e.rightClicked.type != EntityType.ARMOR_STAND) return

        debugMessage("Clicked on armor stand")
        val handItem = e.player.inventory.itemInMainHand
        if (handItem.type == Material.STICK && handItem.amount >= 2) {
            debugMessage("Player holds atleast 2 sticcs in inventory")
            val armorStand = e.rightClicked as ArmorStand
            if (armorStand.hasArms()) return

            debugMessage("Adding arms to armor stand")
            armorStand.setArms(true)
            handItem.amount -= 2
        }
    }
}
