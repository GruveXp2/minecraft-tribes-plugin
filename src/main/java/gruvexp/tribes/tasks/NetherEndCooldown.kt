package gruvexp.tribes.tasks

import gruvexp.tribes.Main
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.scheduler.BukkitRunnable

class NetherEndCooldown : BukkitRunnable() {
    override fun run() {
        if (Main.WORLD.time <= 25 * DAY) return

        if (Main.WORLD.time <= 26 * DAY) {
            Tribes.messagePlayers(Component.text("THE NETHER HAS OPENED!", NamedTextColor.GREEN, TextDecoration.BOLD))
            Tribes.messagePlayers(Component.text("(Server restart neccesary)", NamedTextColor.YELLOW))
        } else if (Main.WORLD.time >= 50 * DAY && Main.WORLD.time <= 51 * DAY) {
            Tribes.messagePlayers(Component.text("THE END HAS OPENED!", NamedTextColor.GREEN, TextDecoration.BOLD))
            Tribes.messagePlayers(Component.text("(Server restart neccesary)", NamedTextColor.YELLOW))
            cancel()
        }
    }

    companion object {
        const val DAY = 20 * 60 * 20
    }
}
