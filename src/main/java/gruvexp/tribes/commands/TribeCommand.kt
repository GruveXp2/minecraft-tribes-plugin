package gruvexp.tribes.commands

import gruvexp.tribes.Main
import gruvexp.tribes.Tribe
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.NamedTextColor.*
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class TribeCommand : CommandExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        val message = runCommandAndMessage(sender, args)
        sender.sendMessage(message)
        return true
    }

    private fun runCommandAndMessage(sender: CommandSender, args: Array<String>): TextComponent {
        var p: Player? = null
        if (sender is Player) {
            p = sender
        }

        if (args.isEmpty()) return Component.empty()
            .append(Component.text("Welcome to the Tribes server!\n", GREEN, TextDecoration.BOLD))
            .append(Component.text("- Run "))
            .append(Component.text("/tribe create", AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe create")))
            .append(Component.text(" to create your tribe\n"))
            .append(Component.text("- Run "))
            .append(Component.text("/tribe stats", AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe stats")))
            .append(Component.text(" to see stats of all tribes\n"))
            .append(Component.text("- Run "))
            .append(Component.text("/chunk", AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/chunk")))
            .append(Component.text(" to see the chunks you have claimed, and to claim new chunks"))

        when (val oper = args[0]) {
            "stats" -> {
                val tribes = Tribes.getTribes()
                val totalCoins = tribes.sumOf { it.kromerBalance }
                val lines = 100 // # of '|' symbols
                return Component.text().apply {
                    it.append(Component.text("Kromer pool: "))
                    it.append(Component.text("${Tribes.kromerPool} kr\n", GREEN))
                    it.append(Component.text("Kromer distribution: "))
                    if (totalCoins > 0) tribes.forEach { tribe ->
                        it.append(Component.text("|".repeat(tribe.kromerBalance * lines / totalCoins), tribe.color))
                    }
                    it.appendNewline()

                    tribes.forEach { tribe ->
                        it.append(tribe.displayName)
                        if (tribe.name != tribe.playerName) it.append(Component.text("(${tribe.playerName})", GRAY))
                        it.append(Component.text(": "))
                        it.append(Component.text("${tribe.kromerBalance} kr", GREEN))
                        it.append(Component.text(", territory: "))
                        it.append(Component.text("${tribe.totalChunks} chunks\n", AQUA))
                    }
                }.build()
            }

            "create", "init" -> { // create <color> <displayName>
                if (args.size == 2) return Component.text("you need to specify an id for your tribe\n", RED)
                    .append(Component.text("Usage: ", WHITE))
                    .append(Component.text("/tribe create <tribe-id> <color?> <display-name?>", GREEN))

                if (p == null) return Component.text("tribes must be created ingame", YELLOW)

                val alreadyExistingTribe = Tribes.getTribe(p)
                if (alreadyExistingTribe != null) return Component.text("You already registered your tribe!\n", YELLOW)
                    .append(Component.text("(Your tribe is called ", WHITE)
                        .append(alreadyExistingTribe.displayName)
                        .append(Component.text(")")))

                val color = args.getOrNull(1)?.lowercase()?.let {
                    NamedTextColor.NAMES.value(it)
                } ?: WHITE
                val displayName = if (args.size > 2) args.drop(2).joinToString(" ") else p.name
                val tribe = Tribe(p, displayName, color)
                Tribes.addTribe(p, tribe)
                Bukkit.broadcast(Component.text("New tribe created: ", GREEN).append(tribe.displayName))

                p.displayName(Component.text(p.name, color))
                return Component.empty()
            }

            "toggle_friendly_fire" -> {
                Tribes.friendlyFire = !Tribes.friendlyFire
                val state =
                    if (Tribes.friendlyFire) Component.text("ENABLED", GREEN)
                    else Component.text("DISABLED", RED)
                Tribes.messagePlayers(Component.text("[${sender.name}]: Pvp between tribe allies set to: ").append(state))
                return Component.text("Success")
            }

            "version" -> return Component.text("Plugin was last updated " + Main.LAST_UPDATED)
            else -> return Component.text("'$oper' is not a valid operation!", RED)
        }
    }
}
