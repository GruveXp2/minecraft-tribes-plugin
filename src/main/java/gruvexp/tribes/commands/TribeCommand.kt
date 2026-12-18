package gruvexp.tribes.commands

import gruvexp.tribes.Claims
import gruvexp.tribes.Claims.ClaimInfo
import gruvexp.tribes.Claims.ClaimResult
import gruvexp.tribes.Claims.BuyInfo
import gruvexp.tribes.Claims.BuyRequestResult
import gruvexp.tribes.Claims.BuyResult
import gruvexp.tribes.Claims.SellInfo
import gruvexp.tribes.Claims.SellResult
import gruvexp.tribes.Main
import gruvexp.tribes.Tribe
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.NamedTextColor.GREEN
import net.kyori.adventure.text.format.NamedTextColor.AQUA
import net.kyori.adventure.text.format.NamedTextColor.RED
import net.kyori.adventure.text.format.NamedTextColor.YELLOW
import net.kyori.adventure.text.format.NamedTextColor.WHITE
import net.kyori.adventure.text.format.NamedTextColor.GOLD
import net.kyori.adventure.text.format.NamedTextColor.GRAY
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
            .append(Component.text("/tribe chunk", AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/tribe chunk")))
            .append(Component.text(" to see the chunks you have claimed, and to claim new chunks"))

        when (val oper = args[0]) {
            "stats" -> {
                val tribes = Tribes.getTribes()
                val totalCoins = tribes.sumOf { it.kromerBalance }
                val lines = 100 // # of '|' symbols
                return Component.text().apply {
                    it.append(Component.text("Kromer pool: "))
                    it.append(Component.text("${Tribes.kromerPool} kr", GREEN))
                    it.appendNewline()
                    it.append(Component.text("Kromer distribution: "))
                    if (totalCoins > 0) tribes.forEach { tribe ->
                        it.append(Component.text("|".repeat(tribe.kromerBalance * lines / totalCoins), tribe.color))
                    }
                    it.appendNewline()

                    tribes.forEach { tribe ->
                        it.append(tribe.displayName)
                        it.append(Component.text(" (${tribe.playerName}): "))
                        it.append(Component.text("${tribe.kromerBalance} kr", GREEN))
                        it.append(Component.text(", territory: "))
                        it.append(Component.text("${tribe.totalChunks} chunks", AQUA))
                        it.appendNewline()
                    }
                }.build()
            }

            "chunk" -> {
                p ?: return Component.text("Only players can run this command")
                val tribe = Tribes.getTribe(p)
                if (args.size == 1) {
                    tribe ?: return Component.text("You currently dont have a tribe, run ")
                        .append(Component.text("/tribe create", AQUA))
                        .append(Component.text(" to create a tribe and start claiming chunks"))

                    return Component.text("Your tribe has a size of ${tribe.totalChunks} chunks.").appendNewline()
                        .append(Component.text("/tribe chunk claim", AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk claim"))
                        ).append(Component.text(" to claim the chunk youre standing in")).appendNewline()
                        .append(Component.text("/tribe chunk view", AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk view"))
                        ).append(Component.text(" to visually see the borders of your tribe")).appendNewline()
                        .append(Component.text("/tribe chunk buy", AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk buy"))
                        ).append(Component.text(" to buy the chunk youre standing in from another player")).appendNewline()
                        .append(Component.text("/tribe chunk sell", AQUA, TextDecoration.UNDERLINED)
                            .clickEvent(ClickEvent.runCommand("/tribe chunk sell"))
                        ).append(Component.text(" to sell the chunk youre standing in to the server")).appendNewline()
                }
                when (val oper = args[1]) {
                    "claim" -> {
                        tribe ?: return Component.text("You need to create a tribe to be able to claim")

                        val claimInfo = Claims.getInfo(tribe, p.chunk)
                        when (claimInfo) {
                            is ClaimInfo.AlreadyClaimed -> return Component.text("This chunk is already claimed by ").append(claimInfo.owner?.displayName ?: Component.text("nobody"))

                            ClaimInfo.AlreadyOwned -> return Component.text("You already own this chunk!", YELLOW)

                            is ClaimInfo.Ok -> if (args.size == 2) {
                                val distanceStr = "%.1f".format(claimInfo.distance)
                                val totalCost = claimInfo.distanceCost + claimInfo.totalChunksCost
                                return Component.empty()
                                    .append(Component.text("=====Claiming chunk=====", AQUA, TextDecoration.BOLD))
                                    .append(Component.text("This chunk will cost a total of "))
                                    .append(Component.text("$totalCost kr", GREEN)).appendNewline()
                                    .append(Component.text(" = ${claimInfo.distanceCost}", GREEN))
                                    .append(Component.text(" (${distanceStr}m radius)", GRAY))
                                    .append(Component.text(" + ${claimInfo.totalChunksCost}", GREEN))
                                    .append(Component.text(" (${claimInfo.totalChunks} total chunks)", GRAY)).appendNewline()
                                    .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                            .clickEvent(ClickEvent.runCommand("/tribe chunk claim confirm")))
                                    .append(Component.text(" to confirm the buy"))
                            }

                            is ClaimInfo.Nether -> {
                                val claimed = claimInfo.claimedOverWorldChunks
                                val status = // TODO! make json save who claimed it on claim, permanently, so noone else can take over when reaching 25%. also to show if other claimed it. CLAIMED BY in green/orange/gold
                                    if (claimed >= 25) Component.text("CLAIMED", GREEN)
                                    else if (claimed == 0) Component.text("UNCLAIMED", RED)
                                    else Component.text("UNCLAIMED", YELLOW)
                                return Component.text("Nether chunks are claimed automatically and permanently when you have claimed 25% of the corresponding overworld chunks")
                                    .append(Component.text("Status: "))
                                    .append(status.append(Component.text(" ($claimed/25)")))
                            }
                        }
                        return when (val claimOper = args[2]) {
                            "confirm" -> {
                                val result = Claims.claimChunk(tribe, p.chunk)
                                when (result) {
                                    is ClaimResult.AlreadyClaimed -> Component.text("This chunk is already claimed by ")
                                        .append(result.owner?.displayName ?: Component.text("nobody"))

                                    is ClaimResult.CantAfford -> Component.text("Cant claim this chunk, missing ", YELLOW)
                                        .append(Component.text("${result.missing} kr", GREEN))

                                    is ClaimResult.Success -> Component.text("Chunk was claimed sucessfuly, cost ")
                                        .append(Component.text("${result.cost} kr", GREEN))

                                    is ClaimResult.NotEnoughNeighbors -> {
                                        val color = if (result.neighbors == 0) RED else YELLOW
                                        Component.text("Cant claim chunk, it isnt close enough to your other claims!", YELLOW)
                                            .append(Component.text("total chunks: ${tribe.totalChunks}, neighboring claims: ", WHITE))
                                            .append(Component.text("${result.neighbors}/${result.required}", color))
                                    }

                                    ClaimResult.WrongDimension -> Component.text("You can only claim chunks in the Overworld", YELLOW)
                                }
                            }
                            else -> Component.text("invalid command argument '$claimOper'", RED)
                                .append(Component.text(" Must be [confirm] (will prob add more subcommands like claim info, that shows info and history of the claim)", YELLOW))
                        }
                    }
                    "view" -> {
                        Claims.toggleChunkVisualization(p)
                        return Component.text("Successfully toggled chunk visualization")
                    }
                    "buy" -> {
                        tribe ?: return Component.text("You need to create a tribe to buy chunks")

                        if (args.size == 2) {
                            val buyInfo = Claims.getBuyInfo(tribe, p.chunk)
                            when (buyInfo) {
                                BuyInfo.AlreadyOwned -> return Component.text("You already own this chunk", YELLOW)
                                BuyInfo.Nether -> return Component.text("Nether chunks cant be bought at the moment", YELLOW)
                                BuyInfo.NotClaimed -> return Component.text("This chunk is not owned by anyone", YELLOW)
                                is BuyInfo.Ok -> {
                                    val valueChange = buyInfo.newValue - buyInfo.currentValue
                                    val changeColor = if (valueChange > 0) GREEN else if (valueChange < 0) RED else WHITE

                                    val toPayComponent =
                                        if (valueChange > 0) Component.text("- You will have to pay a fee of ")
                                            .append(Component.text("$valueChange kr", RED))
                                            .append(Component.text(" for the value increase"))
                                        else if (valueChange < 0) Component.text("- The owner will receive")
                                            .append(Component.text("${valueChange/2} kr", GREEN))
                                            .append(Component.text(" extra compensation for the value drop"))
                                        else Component.text("No change of value")

                                    return Component.empty()
                                        .append(Component.text("=====Requesting to buy chunk=====", GREEN, TextDecoration.BOLD))
                                        .append(Component.text("When buying, the chunk will change value: "))
                                        .append(Component.text("${buyInfo.currentValue} kr", GREEN))
                                        .append(Component.text(" -> ", changeColor))
                                        .append(Component.text("${buyInfo.newValue} kr", GREEN)).appendNewline()
                                        .append(toPayComponent).appendNewline()
                                        .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                            .clickEvent(ClickEvent.runCommand("/tribe chunk buy confirm")))
                                        .append(Component.text(" to confirm and send a buy request"))
                                }
                            }
                        }
                        return when (val claimOper = args[2]) {
                            "confirm" -> {
                                val result = Claims.sendBuyRequest(tribe, p.chunk)
                                when (result) {
                                    is BuyRequestResult.Success -> Component.text("Successfully sent buy request to ")
                                        .append(result.owner.displayName)

                                    BuyRequestResult.Nether -> Component.text("You can only buy chunks in the Overworld at the moment, " +
                                            "you can contact the server admins to make them prioritize adding it. You still have to own atleast 25% of the corresponding overworld chunks", YELLOW)

                                    BuyRequestResult.AlreadyOwned -> Component.text("You already own this chunk!", YELLOW)

                                    BuyRequestResult.NotClaimed -> Component.text("This chunk isnt owned by anyone! " +
                                            "Run /tribe chunk claim to claim it from the server", YELLOW)
                                    is BuyRequestResult.CantAfford -> Component.text("Claiming this chunk requires a fee as the chunkvalue increases, you are missing ", YELLOW)
                                        .append(Component.text("${result.missing} kr", GREEN))

                                    is BuyRequestResult.NotEnoughNeighbors -> {
                                        val color = if (result.neighbors == 0) RED else YELLOW
                                        Component.text("Cant buy chunk, it isnt close enough to your other claims!", YELLOW)
                                            .append(Component.text("total chunks: ${tribe.totalChunks}, neighboring claims: ", WHITE))
                                            .append(Component.text("${result.neighbors}/${result.required}", color))
                                    }

                                    is BuyRequestResult.OwnerNotOnline -> Component.text("Cant send buy request right now, the owner is not online", YELLOW)
                                }
                            }
                            else -> Component.text("invalid command argument '$claimOper'", RED)
                                .append(Component.text(" Must be [confirm] (will prob add more subcommands like claim info, that shows info and history of the claim)", YELLOW))
                        }
                    }
                    "sell" -> {
                        tribe ?: return Component.text("You need to create a tribe to be able to sell chunks")

                        val sellInfo = Claims.getSellInfo(tribe, p.chunk)
                        if (args.size == 2) return when (sellInfo) {
                            is SellInfo.Ok -> Component.empty()
                                .append(Component.text("=====Selling chunk to server=====", RED, TextDecoration.BOLD))
                                .append(Component.text("Selling this chunk will return 50% of the value: "))
                                .append(Component.text("${sellInfo.sellValue} kr", GREEN)).appendNewline()
                                .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                    .clickEvent(ClickEvent.runCommand("/tribe chunk sell confirm")))
                                .append(Component.text(" to confirm and sell the chunk (you must stand in the chunk while confirming)"))

                            SellInfo.Nether -> Component.text("You cant sell chunks in the nether, they are claimed permanently", YELLOW)
                            is SellInfo.AlreadyClaimed -> Component.text("You cant sell others chunks xd (owned by ${sellInfo.owner?.name ?: "deleted_used"})", YELLOW)
                            SellInfo.NotClaimed -> Component.text("This chunk isnt claimed and cant be sold", YELLOW)
                        }
                        return when (val claimOper = args[2]) {
                            "confirm" -> { //TODO check that they dont sell a chunk that would split the territory in 2
                                val result = Claims.sellChunk(tribe, p.chunk)
                                when (result) {
                                    is SellResult.Ok -> {
                                        Component.text("Chunk sold successfully, you received ")
                                            .append(Component.text("${result.sellValue} kr", GREEN))
                                    }
                                    SellResult.Nether -> Component.text("You cant sell chunks in the nether, they are claimed permanently", RED)
                                    is SellResult.AlreadyClaimed -> Component.text("This chunk is owned by ${result.owner?.name ?: "deleted_user"} and cant be sold", RED)
                                    SellResult.NotClaimed -> Component.text("This chunk isnt claimed and cant be sold", RED)
                                }
                            }
                            else -> Component.text("invalid command argument '$claimOper'", RED)
                                .append(Component.text(" Must be [confirm] (will prob add more subcommands like claim info, that shows info and history of the claim)", YELLOW))
                        }
                    }
                    "accept_offer" -> {
                        if (args.size < 4) return Component.text("You need to specify player uuid and chunk key of the buy offer " +
                                "(click 'accept' in the offer)", GOLD)

                        val playerId = args[2]
                        val buyer = Tribes.getTribe(playerId) ?: return Component.text("Invalid player uuid", RED)

                        val chunkKey = args[3].toLongOrNull() ?: return Component.text("Invalid chunk key, must be a number", RED)
                        val buyRequest =  Claims.getBuyRequest(buyer, chunkKey) ?: return Component.text("No buy request exist with that buyer and chunk (maybe it was canceled)", YELLOW)
                        val result = buyRequest.accept()
                        return when (result) {
                            is BuyResult.Success -> Component.text("Success! Remember that the chosen price still have to be paid manually", GREEN).let {
                                if (result.valueChange < 0) it.append(Component.text("You also got extra compensation for the value loss: ")
                                    .append(Component.text("+${-result.valueChange / 2} kr", GREEN))) else it
                            }

                            is BuyResult.BuyerCantAffordFees -> Component.text("Transaction failed, the buyer cant afford the fee ", YELLOW)
                                .append(Component.text("(${result.buyerCarried}/${result.valueChange} kr)", RED))

                            BuyResult.BuyerNotOnlineAndFees -> Component.text("Transaction failed, the buyer is not online to pay the fee (make them join and try again)", YELLOW)
                        }
                    }
                    "decline_offer" -> {
                        if (args.size < 4) return Component.text("You need to specify player uuid and chunk key of the buy offer " +
                                "(click 'decline' in the offer)", GOLD)

                        val playerId = args[2]
                        val buyer = Tribes.getTribe(playerId) ?: return Component.text("Invalid player uuid", RED)

                        val chunkKey = args[3].toLongOrNull() ?: return Component.text("Invalid chunk key, must be a number", RED)
                        val buyRequest =  Claims.getBuyRequest(buyer, chunkKey) ?: return Component.text("No buy request exist with that buyer and chunk (maybe it was canceled)", YELLOW)
                        buyRequest.decline()

                        return Component.text("Buy request from ")
                            .append(buyer.displayName)
                            .append(Component.text(" was declined"))
                    }
                    else -> return Component.text("invalid command argument '$oper'", RED)
                        .append(Component.text(" Must be [claim|view|buy|sell]", YELLOW))
                }
            }

            "create", "init" -> { // create <color> <displayName>
                if (args.size == 2) return Component.text("you need to specify an id for your tribe\n", RED)
                    .append(Component.text("Usage: ", WHITE))
                    .append(Component.text("/tribe create <tribe-id> <color?> <display-name>", GREEN))

                if (p == null) return Component.text("tribes must be created ingame", YELLOW)

                val alreadyExistingTribe = Tribes.getTribe(p)
                if (alreadyExistingTribe != null) return Component.text("You already registered your tribe!\n", YELLOW)
                    .append(Component.text("(Your tribe is called ", WHITE)
                        .append(alreadyExistingTribe.displayName)
                        .append(Component.text(")")))

                val color = args.getOrNull(1)?.lowercase()?.let {
                    NamedTextColor.NAMES.value(it)
                } ?: WHITE
                if (args.size > 2) {
                    val displayName = args.drop(2).joinToString(" ")
                    Tribes.addTribe(p, Tribe(p, displayName, color))
                    Bukkit.broadcast(Component.text("New tribe created: $displayName", GREEN))
                } else {
                    val displayName = "${p.name}'s tribe"
                    Tribes.addTribe(p, Tribe(p, displayName, color))
                    Bukkit.broadcast(Component.text("New tribe created: $displayName", GREEN))
                }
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

            "version" -> return Component.text("Plugin was last updated " + Main.VERSION)
            else -> return Component.text("'$oper' is not a valid operation!", RED)
        }
    }
}
