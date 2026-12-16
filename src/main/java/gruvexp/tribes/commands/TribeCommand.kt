package gruvexp.tribes.commands

import gruvexp.tribes.Claims
import gruvexp.tribes.Claims.ClaimInfo
import gruvexp.tribes.Claims.ClaimResult
import gruvexp.tribes.Main
import gruvexp.tribes.Tribe
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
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
                val tribe = Tribes.getTribe(p)
                if (args.size == 1) {
                    tribe ?: return Component.text("You currently dont have a tribe, run ")
                        .append(Component.text("/tribe create", NamedTextColor.AQUA))
                        .append(Component.text(" to create a tribe and start claiming chunks"))
                    val totalChunks = Claims.getTotalChunks(tribe)
                    return Component.text("Your tribe has a size of $totalChunks chunks.").appendNewline()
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
                        tribe ?: return Component.text("You need to create a tribe to be able to claim")

                        val claimInfo = Claims.getInfo(tribe, p.chunk.x, p.chunk.z)
                        when (claimInfo) {
                            is ClaimInfo.AlreadyClaimed -> return Component.text("This chunk is already claimed by ").append(claimInfo.owner?.displayName ?: Component.text("nobody"))

                            ClaimInfo.AlreadyOwned -> return Component.text("You already own this chunk!", NamedTextColor.YELLOW)

                            is ClaimInfo.Ok -> if (args.size == 2) {
                                val distanceStr = "%.1f".format(claimInfo.distance)
                                val totalCost = claimInfo.distanceCost + claimInfo.totalChunksCost
                                return Component.text("This chunk will cost a total of ")
                                    .append(Component.text("$totalCost${claimInfo.distanceCost} kr (${distanceStr}m radius) + ${claimInfo.totalChunksCost} kr (${claimInfo.totalChunks} total chunks))", NamedTextColor.GREEN)).appendNewline()
                                    .append(Component.text("Click here", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                                            .clickEvent(ClickEvent.runCommand("/tribe chunk claim confirm")))
                                    .append(Component.text(" to confirm the buy"))
                            }

                            is ClaimInfo.Nether -> {
                                val claimed = claimInfo.claimedOverWorldChunks
                                val status = // TODO! make json save who claimed it on claim, permanently, so noone else can take over when reaching 25%. also to show if other claimed it. CLAIMED BY in orange/gold
                                    if (claimed >= 25) Component.text("CLAIMED", NamedTextColor.GREEN)
                                    else if (claimed == 0) Component.text("UNCLAIMED", NamedTextColor.RED)
                                    else Component.text("UNCLAIMED", NamedTextColor.YELLOW)
                                return Component.text("Nether chunks are claimed automatically and permanently when you have claimed 25% of the corresponding overworld chunks")
                                    .append(Component.text("Status: "))
                                    .append(status.append(Component.text(" ($claimed/25)")))
                            }
                        }
                        return when (val claimOper = args[2]) {
                            "confirm" -> {
                                val result = Claims.claimChunk(p.chunk, tribe)
                                when (result) {
                                    is ClaimResult.AlreadyClaimed -> Component.text("This chunk is already claimed by ")
                                        .append(result.owner?.displayName ?: Component.text("nobody"))

                                    is ClaimResult.CantAfford -> Component.text("Cant claim this chunk, missing ", NamedTextColor.YELLOW)
                                        .append(Component.text("${result.missing} kr", NamedTextColor.GREEN))

                                    is ClaimResult.Success -> Component.text("Chunk was claimed sucessfuly, cost ")
                                        .append(Component.text("${result.cost} kr", NamedTextColor.GREEN))

                                    is ClaimResult.NotEnoughNeighbors -> {
                                        val color = if (result.neighbors == 0) NamedTextColor.RED else NamedTextColor.YELLOW
                                        Component.text("Cant claim chunk, it isnt close enough to your other claims!", NamedTextColor.YELLOW)
                                            .append(Component.text("total chunks: ${Claims.getTotalChunks(tribe)}, neighboring claims: ", NamedTextColor.WHITE))
                                            .append(Component.text("${result.neighbors}/${result.required}", color))
                                    }

                                    ClaimResult.WrongDimension -> Component.text("You can only claim chunks in the Overworld", NamedTextColor.YELLOW)
                                }
                            }
                            else -> Component.text("invalid command argument '$claimOper'", NamedTextColor.RED)
                                .append(Component.text(" Must be [confirm] (will prob add more subcommands like claim info, that shows info and history of the claim)", NamedTextColor.YELLOW))
                        }
                    }
                    "view" -> {
                        Claims.toggleChunkVisualization(p)
                        return Component.text("Successfully toggled chunk visualization")
                    }
                    "buy" -> {
                        tribe ?: return Component.text("You need to create a tribe to buy chunks")

                        if (args.size == 2) {
                            val buyInfo = Claims.getBuyInfo(tribe, p.chunk.x, p.chunk.z)
                            when (buyInfo) {
                                Claims.BuyInfo.AlreadyOwned -> return Component.text("You already own this chunk", NamedTextColor.YELLOW)
                                Claims.BuyInfo.Nether -> return Component.text("Nether chunks cant be bought at the moment", NamedTextColor.YELLOW)
                                Claims.BuyInfo.NotClaimed -> return Component.text("This chunk is not owned by anyone", NamedTextColor.YELLOW)
                                is Claims.BuyInfo.Ok -> {
                                    val green = NamedTextColor.GREEN
                                    val red = NamedTextColor.RED
                                    val white = NamedTextColor.WHITE
                                    val valueChange = buyInfo.newValue - buyInfo.currentValue
                                    val changeColor = if (valueChange > 0) green else if (valueChange < 0) red else white

                                    val toPay =
                                        if (valueChange > 0) Component.text("You will have to pay a fee of ")
                                            .append(Component.text("$valueChange kr", red))
                                            .append(Component.text(" for the value increase"))
                                        else if (valueChange < 0) Component.text("The owner will receive")
                                            .append(Component.text("${valueChange/2} kr", green))
                                            .append(Component.text(" extra compensation for the value drop"))
                                        else Component.text("No change of value")

                                    return Component.text("When buying, the chunk will change value: ")
                                        .append(Component.text("${buyInfo.currentValue} kr", green))
                                        .append(Component.text(" -> ", changeColor))
                                        .append(Component.text("${buyInfo.newValue} kr", green)).appendNewline()
                                        .append(toPay)
                                        .append(Component.text("Click here", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                                            .clickEvent(ClickEvent.runCommand("/tribe chunk buy confirm")))
                                        .append(Component.text(" to confirm and send a buy request"))
                                }
                            }
                        }
                        return Component.text("confirming buy request coming soon")
                    }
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
