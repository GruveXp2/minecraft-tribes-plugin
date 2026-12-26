package gruvexp.tribes.commands

import gruvexp.tribes.Claims
import gruvexp.tribes.Claims.BuyInfo
import gruvexp.tribes.Claims.BuyRequestResult
import gruvexp.tribes.Claims.BuyResult
import gruvexp.tribes.Claims.ClaimInfo
import gruvexp.tribes.Claims.ClaimResult
import gruvexp.tribes.Claims.SellInfo
import gruvexp.tribes.Claims.SellResult
import gruvexp.tribes.Tribes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor.AQUA
import net.kyori.adventure.text.format.NamedTextColor.GOLD
import net.kyori.adventure.text.format.NamedTextColor.GRAY
import net.kyori.adventure.text.format.NamedTextColor.GREEN
import net.kyori.adventure.text.format.NamedTextColor.RED
import net.kyori.adventure.text.format.NamedTextColor.WHITE
import net.kyori.adventure.text.format.NamedTextColor.YELLOW
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import kotlin.uuid.Uuid
import kotlin.uuid.toJavaUuid

class ChunkCommand : CommandExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        val message = runCommandAndMessage(sender, args)
        sender.sendMessage(message)
        return true
    }

    private fun runCommandAndMessage(sender: CommandSender, args: Array<String>): TextComponent {
        val p = sender as? Player ?: return Component.text("Only players can run this command")

        val tribe = Tribes.getTribe(p)
        if (args.isEmpty()) {
            tribe ?: return Component.text("You currently dont have a tribe, run ")
                .append(Component.text("/tribe create", AQUA))
                .append(Component.text(" to create a tribe and start claiming chunks"))

            return Component.text("Your tribe has a size of ${tribe.totalChunks} chunks.\n")
                .append(Component.text("/chunk claim", AQUA, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/chunk claim")))
                .append(Component.text(" to claim the chunk youre standing in\n"))
                .append(Component.text("/chunk view", AQUA, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/chunk view")))
                .append(Component.text(" to visually see the borders of your tribe\n"))
                .append(Component.text("/chunk buy", AQUA, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/chunk buy")))
                .append(Component.text(" to buy the chunk youre standing in from another player\n"))
                .append(Component.text("/chunk sell", AQUA, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/chunk sell")))
                .append(Component.text(" to sell the chunk youre standing in to the server"))
        }
        when (val oper = args[0]) {
            "claim" -> {
                tribe ?: return Component.text("You need to create a tribe to be able to claim")

                val claimInfo = Claims.getInfo(tribe, p.chunk)
                when (claimInfo) {
                    is ClaimInfo.AlreadyClaimed -> return Component.text("This chunk is already claimed by ")
                        .append(claimInfo.owner?.displayName ?: Component.text("nobody"))

                    ClaimInfo.AlreadyOwned -> return Component.text("You already own this chunk!", YELLOW)

                    is ClaimInfo.Ok -> if (args.size == 1) {
                        val distanceStr = "%.1f".format(claimInfo.distance)
                        return Component.empty()
                            .append(Component.text("=====Claiming chunk=====\n", AQUA, TextDecoration.BOLD))
                            .append(Component.text("This chunk will cost a total of "))
                            .append(Component.text("${claimInfo.totalCost} kr\n", GREEN))
                            .append(Component.text(" = ${claimInfo.distanceCost}", GREEN))
                            .append(Component.text(" (${distanceStr}m radius)", GRAY))
                            .append(Component.text(" + ${claimInfo.totalChunksCost}", GREEN))
                            .append(Component.text(" (${claimInfo.totalChunks} total chunks)\n", GRAY))
                            .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                .clickEvent(ClickEvent.runCommand("/chunk claim ${p.chunk.chunkKey}")))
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
                val chunkKey = args[1].toLongOrNull() ?: return Component.text("Invalid chunk key", RED)
                val chunk = p.world.getChunkAt(chunkKey)
                val result = Claims.claimChunk(tribe, chunk)
                return when (result) {
                    is ClaimResult.AlreadyClaimed -> Component.text("This chunk is already claimed by ")
                        .append(result.owner?.displayName ?: Component.text("nobody"))

                    is ClaimResult.CantAfford -> Component.text("Cant claim this chunk, missing ", YELLOW)
                        .append(Component.text("${result.missing} kr", GREEN))

                    is ClaimResult.Success -> Component.text("Chunk was claimed successfuly, cost ")
                        .append(Component.text("${result.cost} kr", GREEN))

                    is ClaimResult.NotEnoughNeighbors -> {
                        val color = if (result.neighbors == 0) RED else YELLOW
                        Component.text("Cant claim chunk, it isnt close enough to your other claims!\n", YELLOW)
                            .append(Component.text("total chunks: ${tribe.totalChunks}, neighboring claims: ", WHITE))
                            .append(Component.text("${result.neighbors}/${result.required}", color))
                    }

                    ClaimResult.WrongDimension -> Component.text("You can only claim chunks in the Overworld", RED)
                }
            }
            "view" -> {
                Claims.toggleChunkVisualization(p)
                return Component.text("Successfully toggled chunk visualization")
            }
            "buy" -> {
                tribe ?: return Component.text("You need to create a tribe to buy chunks")

                if (args.size == 1) {
                    val buyInfo = Claims.getBuyInfo(tribe, p.chunk)
                    when (buyInfo) {
                        BuyInfo.AlreadyOwned -> return Component.text("You already own this chunk", YELLOW)
                        BuyInfo.Nether -> return Component.text("You can only buy chunks in the Overworld.\n" +
                                "To take ownership of this chunk, you would need to own atleast 25% of overworld chunks, " +
                                "and current owner must sell chunks until they have less than 25% related overworld chunks", YELLOW)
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
                                .append(Component.text("=====Requesting to buy chunk=====\n", GREEN, TextDecoration.BOLD))
                                .append(Component.text("When buying, the chunk will change value: "))
                                .append(Component.text("${buyInfo.currentValue} kr", GREEN))
                                .append(Component.text(" -> ", changeColor))
                                .append(Component.text("${buyInfo.newValue} kr\n", GREEN))
                                .append(toPayComponent).appendNewline()
                                .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                    .clickEvent(ClickEvent.runCommand("/chunk buy ${p.chunk.chunkKey}")))
                                .append(Component.text(" to confirm and send a buy request"))
                        }
                    }
                }
                val chunkKey = args[1].toLongOrNull() ?: return Component.text("Invalid chunk key", RED)
                val chunk = p.world.getChunkAt(chunkKey)
                val result = Claims.sendBuyRequest(tribe, chunk)
                return when (result) {
                    is BuyRequestResult.Success -> Component.text("Successfully sent buy request to ")
                        .append(result.owner.displayName)

                    BuyRequestResult.Nether -> Component.text("You cant buy chunks in the nether", RED)

                    BuyRequestResult.AlreadyOwned -> Component.text("You already own this chunk!", YELLOW)

                    BuyRequestResult.NotClaimed -> Component.text("This chunk isnt owned by anyone!\n" +
                            "Run /chunk claim to claim it from the server", YELLOW)
                    is BuyRequestResult.CantAfford -> Component.text("Claiming this chunk requires a fee as the chunkvalue increases, youre missing ", YELLOW)
                        .append(Component.text("${result.missing} kr", GREEN))

                    is BuyRequestResult.NotEnoughNeighbors -> {
                        val color = if (result.neighbors == 0) RED else YELLOW
                        Component.text("Cant buy chunk, it isnt close enough to your other claims\n", YELLOW)
                            .append(Component.text("total chunks: ${tribe.totalChunks}, neighboring claims: ", WHITE))
                            .append(Component.text("${result.neighbors}/${result.required}", color))
                    }

                    is BuyRequestResult.OwnerNotOnline -> Component.text("Cant send buy request right now, the owner is not online", YELLOW)
                }
            }
            "sell" -> {
                tribe ?: return Component.text("You need to create a tribe to be able to sell chunks")

                if (args.size == 1) {
                    val sellInfo = Claims.getSellInfo(tribe, p.chunk)
                    return when (sellInfo) {
                        is SellInfo.Ok -> {
                            val returnInfo =
                                if (sellInfo.isLastChunk) Component.text("Since its your last chunk, you get 100% value back: ")
                                else Component.text("Selling this chunk will return 50% of the value: ")
                            Component.empty()
                                .append(Component.text("=====Selling chunk to server=====\n", RED, TextDecoration.BOLD))
                                .append(returnInfo)
                                .append(Component.text("${sellInfo.sellValue} kr\n", GREEN))
                                .append(Component.text("Click here", AQUA, TextDecoration.UNDERLINED)
                                    .clickEvent(ClickEvent.runCommand("/chunk sell ${p.chunk.chunkKey}")))
                                .append(Component.text(" to confirm and sell the chunk"))
                        }

                        SellInfo.Nether -> Component.text("You cant sell chunks in the nether, they are claimed aslong as you have atleast 25% correspnding chunks in overworld", YELLOW)
                        is SellInfo.AlreadyClaimed -> Component.text("You cant sell others chunks xd (owned by ${sellInfo.owner?.name ?: "deleted_used"})", YELLOW)
                        SellInfo.NotClaimed -> Component.text("This chunk isnt claimed and cant be sold", YELLOW)
                    }
                }
                val chunkKey = args[1].toLongOrNull() ?: return Component.text("Invalid chunk key", RED)
                val chunk = p.world.getChunkAt(chunkKey)
                val result = Claims.sellChunk(tribe, chunk)
                return when (result) {
                    is SellResult.Success -> Component.text("Chunk sold successfully, you received ")
                        .append(Component.text("${result.sellValue} kr", GREEN))
                    SellResult.Nether -> Component.text("You cant sell chunks in the nether", RED)
                    is SellResult.AlreadyClaimed -> Component.text("This chunk is owned by ${result.owner?.name ?: "deleted_user"} and cant be sold", RED)
                    SellResult.NotClaimed -> Component.text("This chunk isnt claimed and cant be sold", RED)
                }
            }
            "accept_offer" -> {
                if (args.size < 3) return Component.text("You need to specify player uuid and chunk key of the buy offer\n" +
                        "(click 'accept' in the offer)", GOLD)

                val playerId = Uuid.parseOrNull(args[1])?.toJavaUuid() ?: return Component.text("Invalid player uuid", RED)
                val buyer = Tribes.getTribe(playerId) ?: return Component.text("That player doesnt have a tribe on this server", RED)

                val chunkKey = args[2].toLongOrNull() ?: return Component.text("Invalid chunk key, must be a number", RED)
                val buyRequest =  Claims.getBuyRequest(buyer, chunkKey) ?: return Component.text("No buy request exist with that buyer and chunk (maybe it was canceled)", YELLOW)
                val result = buyRequest.accept()
                return when (result) {
                    is BuyResult.Success -> Component.text("Success! Remember that the chosen price still have to be paid manually", GREEN).let {
                        if (result.valueChange < 0) it.append(Component.text("\nYou also got extra compensation for the value loss: ")
                            .append(Component.text("+${-result.valueChange / 2} kr", GREEN))) else it
                    }

                    is BuyResult.BuyerCantAffordFees -> Component.text("Transaction failed, the buyer cant afford the fee ", YELLOW)
                        .append(Component.text("(${result.buyerCarried}/${result.valueChange} kr)", RED))

                    BuyResult.BuyerNotOnlineAndFees -> Component.text("Transaction failed, the buyer is not online to pay the fee (make them join and try again)", YELLOW)
                }
            }
            "decline_offer" -> {
                if (args.size < 3) return Component.text("You need to specify player uuid and chunk key of the buy offer\n" +
                        "(click 'decline' in the offer)", GOLD)

                val playerId = Uuid.parseOrNull(args[1])?.toJavaUuid() ?: return Component.text("Invalid player uuid", RED)
                val buyer = Tribes.getTribe(playerId) ?: return Component.text("That player doesnt have a tribe on this server", RED)

                val chunkKey = args[2].toLongOrNull() ?: return Component.text("Invalid chunk key, must be a number", RED)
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
}