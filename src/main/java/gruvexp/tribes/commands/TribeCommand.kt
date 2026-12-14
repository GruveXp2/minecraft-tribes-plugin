package gruvexp.tribes.commands

import gruvexp.tribes.Claims
import gruvexp.tribes.Main
import gruvexp.tribes.Tribe
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Chunk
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
            .append(Component.text("Welcome to the Tribes server!\n", NamedTextColor.GREEN, TextDecoration.BOLD))
            .append(Component.text("- Run "))
            .append(Component.text("/tribe create", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe create")))
            .append(Component.text(" to create your tribe\n"))
            .append(Component.text("- Run "))
            .append(Component.text("/tribe stats", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe stats")))
            .append(Component.text(" to see stats of all tribes\n"))
            .append(Component.text("- Run "))
            .append(Component.text("/tribe chunk", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe chunk")))
            .append(Component.text(" to see the chunks you have claimed, and to claim new chunks"))

        when (val oper = args[0]) {
            "stats" -> {
                val tribes = Tribes.getTribes()
                val totalCoins = tribes.sumOf { it.kromerBalance }
                val lines = 100 // # of '|' symbols
                return Component.text().apply {
                    it.append(Component.text("Kromer pool: "))
                    it.append(Component.text("${Tribes.kromerPool} kr", NamedTextColor.GREEN))
                    it.appendNewline()
                    it.append(Component.text("Kromer distribution: "))
                    if (totalCoins > 0) tribes.forEach { tribe ->
                        it.append(Component.text("|".repeat(tribe.kromerBalance * lines / totalCoins), tribe.color))
                    }
                    it.appendNewline()

                    tribes.forEach { tribe ->
                        it.append(tribe.displayName)
                        it.append(Component.text(" (${tribe.playerName}): "))
                        it.append(Component.text("${tribe.kromerBalance} kr", NamedTextColor.GREEN))
                        it.appendNewline()
                    }
                }.build()
            }

            "chunk" -> {
                p ?: return Component.text("Only players can run this command")
                val tribe = Tribes.getTribe(p) ?: return Component.text("Please register your tribe before running this command", NamedTextColor.YELLOW)

                if (args.size == 1) {
                    return Component.text("Your tribe has a size of x chunks.").appendNewline()
                        .append(Component.text("/tribe chunk claim", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk claim"))
                        ).append(Component.text(" to claim the chunk youre standing in")).appendNewline()
                        .append(Component.text("/tribe chunk view", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk view"))
                        ).append(Component.text(" to visually see the borders of your tribe")).appendNewline()
                        .append(Component.text("/tribe chunk buy", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk buy"))
                        ).append(Component.text(" to buy the chunk youre standing in from another player")).appendNewline()
                        .append(Component.text("/tribe chunk sell", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk sell"))
                        ).append(Component.text(" to sell the chunk youre standing in")).appendNewline()
                }
                when (val oper = args[1]) {
                    "claim" -> {
                        val tribe = Tribes.getTribe(p) ?: return Component.text("You need to create a tribe to be able to claim")
                        Claims.getChunk(p.location)?.let { //TODO: fiks i dette rotet, evt bruke sealed class som nede?
                            val owner = Tribes.getTribe(it.tribeId)
                            return if (owner == tribe) Component.text("You already own this chunk!", NamedTextColor.YELLOW)
                            else Component.text("This chunk is already claimed by ").append(owner?.displayName ?: Component.text("nobody"))
                        }
                        val distancePrice = Claims.calcDistancePrice(tribe, p.chunk.x, p.chunk.z)
                        val distance = Claims.calcDistance(tribe, p.chunk.x, p.chunk.z)
                        if (args.size == 2) {
                            val distanceStr = "%.1f".format(distance)
                            return Component.text("This chunk will cost a total of ")
                                .append(Component.text("x kr ($distancePrice kr (${distanceStr}m radius) + z kr (æ total chunks))", NamedTextColor.GREEN)).appendNewline()
                                .append(
                                    Component.text("Click here", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                                        .clickEvent(ClickEvent.runCommand("/tribe chunk claim confirm"))
                                )
                                .append(Component.text(" to confirm the buy"))
                        }
                        return when (val claimOper = args[2]) {
                            "confirm" -> {
                                val result = Claims.claimChunk(Chunk.getChunkKey(p.location), tribe)
                                when (result) {
                                    is Claims.ClaimResult.AlreadyClaimed -> Component.text("This chunk is already claimed by ").append(result.owner?.displayName ?: Component.text("nobody"))
                                    is Claims.ClaimResult.CantAfford -> Component.text("Cant claim this chunk, not enough kromer. You need ${result.missing} kr more")
                                    is Claims.ClaimResult.Success -> Component.text("Chunk was claimed sucessfuly, cost ")
                                        .append(Component.text("${result.cost} kr", NamedTextColor.GREEN))
                                }
                            }
                            else -> Component.text("invalid command argument '$claimOper'", NamedTextColor.RED)
                                .append(Component.text(" Must be [confirm] (will prob add more subcommands like claim price, that shows the prices)", NamedTextColor.YELLOW))
                        }
                    }
                    "view" -> {
                        Claims.toggleChunkVisualization(p)
                        return Component.text("Successfully toggled chunk visualization")
                    }
                    "buy" -> return Component.text("This subcommand hasnt been added yet", NamedTextColor.YELLOW)
                    "sell" -> return Component.text("This subcommand hasnt been added yet", NamedTextColor.YELLOW)
                    else -> return Component.text("invalid command argument '$oper'", NamedTextColor.RED)
                        .append(Component.text(" Must be [claim|view|buy|sell]", NamedTextColor.YELLOW))
                }
            }

            "create", "init" -> { // create <color> <displayName>
                if (args.size == 2) return Component.text("you need to specify an id for your tribe\n", NamedTextColor.RED)
                    .append(Component.text("Usage: ", NamedTextColor.WHITE))
                    .append(Component.text("/tribe create <tribe-id> <color?> <display-name>", NamedTextColor.GREEN))

                if (p == null) return Component.text("tribes must be created ingame", NamedTextColor.YELLOW)

                val alreadyExistingTribe = Tribes.getTribe(p)
                if (alreadyExistingTribe != null) return Component.text("You already registered your tribe!\n", NamedTextColor.YELLOW)
                    .append(Component.text("(Your tribe is called ", NamedTextColor.WHITE)
                        .append(alreadyExistingTribe.displayName)
                        .append(Component.text(")")))

                val color = args.getOrNull(1)?.lowercase()?.let {
                    NamedTextColor.NAMES.value(it)
                } ?: NamedTextColor.WHITE
                if (args.size > 2) {
                    val displayName = args.drop(2).joinToString(" ")
                    Tribes.addTribe(p, Tribe(p, displayName, color))
                    Bukkit.broadcast(Component.text("New tribe created: $displayName", NamedTextColor.GREEN))
                } else {
                    val displayName = "${p.name}'s tribe"
                    Tribes.addTribe(p, Tribe(p, displayName, color))
                    Bukkit.broadcast(Component.text("New tribe created: $displayName", NamedTextColor.GREEN))
                }
                p.displayName(Component.text(p.name, color))
                return Component.empty()
            }

            "toggle_friendly_fire" -> {
                Tribes.friendlyFire = !Tribes.friendlyFire
                val state =
                    if (Tribes.friendlyFire) Component.text("ENABLED", NamedTextColor.GREEN)
                    else Component.text("DISABLED", NamedTextColor.RED)
                Tribes.messagePlayers(Component.text("[${sender.name}]: Pvp between tribe allies set to: ").append(state))
                return Component.text("Success")
            }

            "version" -> return Component.text("Plugin was last updated " + Main.VERSION)
            else -> return Component.text("'$oper' is not a valid operation!", NamedTextColor.RED)
        }
    }

    private fun checkAdmin(p: Player) {
        require(p.isOp) { NamedTextColor.RED.toString() + "You dont have permission to run this command. If you have any queestions, please contact Colin or Gruve" }
    }
}
