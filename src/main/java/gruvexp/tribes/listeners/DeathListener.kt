package gruvexp.tribes.listeners

import gruvexp.tribes.ItemManager
import gruvexp.tribes.Main
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent

class DeathListener : Listener {
    @EventHandler
    fun onDeath(e: PlayerDeathEvent) {
        val p = e.getEntity()
        Tribes.getTribe(p.uniqueId) ?: return

        var deathLocation = e.entity.location
        if (deathLocation.world === Bukkit.getWorld("Tribes_the_end") && deathLocation.y < 0) {
            deathLocation = p.respawnLocation ?: Main.WORLD.spawnLocation
        }

        Main.WORLD.dropItemNaturally(
            deathLocation,
            ItemManager.getHead(p, e.deathMessage() ?: Component.text("${p.name} daua"))
        ).apply { isUnlimitedLifetime = true }
    }
}
