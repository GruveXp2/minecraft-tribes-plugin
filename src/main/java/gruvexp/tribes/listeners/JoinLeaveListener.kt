package gruvexp.tribes.listeners

import gruvexp.tribes.Claims
import gruvexp.tribes.Main
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

class JoinLeaveListener : Listener {
    @EventHandler
    fun onPlayerJoin(e: PlayerJoinEvent) {
        val p = e.player
        if (p.name == "GruveXp") Main.gruveXp = p // debug

        p.isOp = Main.WORLD.name == Main.TESTWORLD_NAME // if your in the testing world then you get free admin to test features
        p.gameMode = GameMode.SURVIVAL

        val tribe = Tribes.getTribe(p.uniqueId) ?: run {
            p.sendMessage(
                Component.text("Welcome to the Tribes server!", NamedTextColor.GREEN, TextDecoration.BOLD)
                    .append(Component.text("To get started, run ", NamedTextColor.WHITE)
                        .append(Component.text("/tribe create", NamedTextColor.BLUE, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe create")))
                        .append(Component.text(" to create your tribe")))
            )
            return
        }
        tribe.handleJoin(p)
        Claims.enableChunkVisualization(p)

        p.isInvulnerable = true // prevent spawnkilling
        Bukkit.getScheduler().runTaskLater(Main.plugin, Runnable {p.isInvulnerable = false}, 5 * 20)
    }

    @EventHandler
    fun onPlayerLeave(e: PlayerQuitEvent) {
        val p = e.player
        val tribe = Tribes.getTribe(p.uniqueId) ?: return // will be used soon

        Claims.disableChunkVisualization(p)
    }
}
