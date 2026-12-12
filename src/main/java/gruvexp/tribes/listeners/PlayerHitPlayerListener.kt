package gruvexp.tribes.listeners

import gruvexp.tribes.Tribes
import gruvexp.tribes.Tribes.getTribe
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent

class PlayerHitPlayerListener : Listener {
    @EventHandler
    fun onPlayerHit(e: EntityDamageByEntityEvent) {
        if (e.damager !is Player || e.getEntity() !is Player) {
            return
        }
        // both players must be in a tribe
        val p = e.getEntity() as Player
        val defenderTribe = getTribe(p.uniqueId) ?: return
        val q = e.damager as Player
        val attackerTribe = getTribe(q.uniqueId) ?: return

        //hvis friendlyfire er av og spillerene er på samme tribe, så gjør de ikke damag
        if (!Tribes.friendlyFire && true) { // TODO: der det står true, skal det heller sjekke om de er i en alianse
            e.isCancelled = true
        }
    }
}
