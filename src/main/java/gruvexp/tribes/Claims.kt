package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.World
import org.bukkit.entity.Player
import java.lang.Integer.min
import java.time.Instant
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

object Claims {
    const val CHUNK_MIN_PRICE = 0
    var chunkEpoch = 0
        private set
    val claims: Map<Long, ChunkClaim>
        field = mutableMapOf<Long, ChunkClaim>()

    private val buyRequests = mutableSetOf<BuyRequest>()

    fun init(chunkEpoch: Int, claims: Map<Long, ChunkClaim>) {
        if (this.chunkEpoch != 0) return
        this.chunkEpoch = chunkEpoch
        claims.forEach { (chunkKey, claim) -> this.claims[chunkKey] = claim }

    }

    private val chunkVisualizations = mutableMapOf<Player, ChunkVisualization>()

    fun enableChunkVisualization(p: Player): Boolean {
        if (p in chunkVisualizations) return false
        chunkVisualizations[p] = ChunkVisualization(p).apply { runTaskTimer(Main.plugin, 0, 1) }
        return true
    }

    fun disableChunkVisualization(p: Player) {
        chunkVisualizations[p]?.cancel()
        chunkVisualizations.remove(p)
    }

    fun toggleChunkVisualization(p: Player) {
        if (p in chunkVisualizations) disableChunkVisualization(p) else enableChunkVisualization(p)
    }

    fun getClaim(chunk: Chunk): ChunkClaim? {
        return claims[chunk.chunkKey]
    }

    fun getClaim(x: Int, z: Int): ChunkClaim? {
        return claims[Chunk.getChunkKey(x, z)]
    }

    fun claimChunk(tribe: Tribe, chunk: Chunk): ClaimResult {
        val chunkKey = chunk.chunkKey
        val claim = claims[chunkKey]
        if (claim != null) return ClaimResult.AlreadyClaimed(claim.tribe)

        if (chunk.world.environment != World.Environment.NORMAL) return ClaimResult.WrongDimension

        val neighbors = getAdjacentClaims(tribe, chunk)
        when (getTotalChunks(tribe)) {
            0 -> {}
            1 -> if (neighbors == 0) return ClaimResult.NotEnoughNeighbors(neighbors, 1)
            2,3,4 -> if (neighbors < 2) return ClaimResult.NotEnoughNeighbors(neighbors, 2)
            else -> if (neighbors < 3) return ClaimResult.NotEnoughNeighbors(neighbors, 3)
        }

        val totalPrice = calcTotalPrice(tribe, chunk)

        val carriedKromer = tribe.carriedKromer
        if (carriedKromer < totalPrice) return ClaimResult.CantAfford(totalPrice - carriedKromer)

        Tribes.payKromersToPool(tribe, totalPrice)
        claims[chunkKey] = ChunkClaim(tribe.playerId, Instant.now().epochSecond, chunkEpoch)

        Bukkit.broadcast(
            Component.empty()
                .append(tribe.displayName)
                .append(Component.text(" has claimed chunk (${chunk.x}, ${chunk.z}) at "))
                .append(Component.text("${chunk.x * 16 + 8} ${chunk.z * 16 + 8}", NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(Component.text("$totalPrice kr", NamedTextColor.GREEN))
        )
        return ClaimResult.Success(totalPrice)
    }

    fun getInfo(tribe: Tribe, chunk: Chunk): ClaimInfo {
        if (chunk.world.environment == World.Environment.NETHER) {
            val overworldChunks = (0..<8).flatMap { x -> (0..<8).map { z ->
                Chunk.getChunkKey(chunk.x * 8 + x, chunk.z * 8 + z)
            } }
            val claimedCount = overworldChunks.count { claims[it]?.tribe == tribe }

            return ClaimInfo.Nether(claimedCount) //TODO: include who actually owns it (nullable)
        }

        getClaim(chunk)?.let {
            val owner = Tribes.getTribe(it.tribeId)
            return if (owner == tribe) ClaimInfo.AlreadyOwned
            else ClaimInfo.AlreadyClaimed(owner)
        }
        val distancePrice = calcDistancePrice(tribe, chunk)
        val distance = calcDistance(tribe, chunk)
        val totalChunksPrice = calcTotalChunksPrice(tribe)
        val totalChunks = getTotalChunks(tribe)
        val totalPrice = calcTotalPrice(tribe, chunk)
        return ClaimInfo.Ok(distancePrice, distance, totalChunksPrice, totalChunks, totalPrice)
    }

    fun calcDistance(tribe: Tribe, chunk: Chunk): Double {
        val chunkKeys = claims.filter { it.value.tribe == tribe }
            .map { it.key }
        if (chunkKeys.isEmpty()) return 0.0

        val centerX = chunkKeys.sumOf { it.toInt() } / chunkKeys.size
        val centerZ = chunkKeys.sumOf { it shr 32 } / chunkKeys.size
        return hypot((chunk.x - centerX).toDouble(), (chunk.z - centerZ).toDouble()) * 16 // chunk -> block
    }

    fun calcDistancePrice(tribe: Tribe, chunk: Chunk): Int {
        val distanceToCenter = calcDistance(tribe, chunk).toInt() // meter
        return max(distanceToCenter / 16 - 3, 0)
    }

    fun getTotalChunks(tribe: Tribe): Int {
        return claims.count { it.value.tribe == tribe }
    }

    fun calcTotalChunksPrice(tribe: Tribe): Int {
        return when (getTotalChunks(tribe)) {
            in 1..4 -> 0
            in 5..9 -> 10
            in 10..14 -> 12
            in 15..24 -> 15
            in 25..39 -> 20
            in 40..49 -> 25
            else -> 30
        }
    }

    fun calcTotalPrice(tribe: Tribe, chunk: Chunk): Int {
        return calcDistancePrice(tribe, chunk) + calcTotalChunksPrice(tribe) + CHUNK_MIN_PRICE
    }

    fun getAdjacentClaims(tribe: Tribe, chunk: Chunk): Int {
        return claims.filter { it.value.tribe == tribe }
            .keys.count {
                val itX = it.toInt()
                val itZ = it shr 32
                abs(itX - chunk.x) <= 1 && abs(itZ - chunk.z) <= 1
            }
    }

    fun getBuyInfo(tribe: Tribe, chunk: Chunk): BuyInfo {
        if (chunk.world.environment == World.Environment.NETHER) return BuyInfo.Nether

        val chunkKey = Chunk.getChunkKey(chunk.x, chunk.z)
        val claim = claims[chunkKey] ?: return BuyInfo.NotClaimed
        val owner = claim.tribe
        if (owner == tribe) return BuyInfo.AlreadyOwned

        val newValue = calcTotalPrice(tribe, chunk)
        val currentValue = calcTotalPrice(owner, chunk)

        return BuyInfo.Ok(currentValue, newValue, owner)
    }

    fun sendBuyRequest(tribe: Tribe, chunk: Chunk): BuyRequestResult {
        if (chunk.world.environment == World.Environment.NETHER) return BuyRequestResult.Nether

        val chunkKey = Chunk.getChunkKey(chunk.x, chunk.z)
        val claim = claims[chunkKey] ?: return BuyRequestResult.NotClaimed
        val owner = claim.tribe
        if (owner == tribe) return BuyRequestResult.AlreadyOwned

        val neighbors = getAdjacentClaims(tribe, chunk)
        when (getTotalChunks(tribe)) {
            1 -> if (neighbors == 0) return BuyRequestResult.NotEnoughNeighbors(neighbors, 1)
            2,3,4 -> if (neighbors < 2) return BuyRequestResult.NotEnoughNeighbors(neighbors, 2)
            else -> if (neighbors < 3) return BuyRequestResult.NotEnoughNeighbors(neighbors, 3)
        }


        val newValue = calcTotalPrice(tribe, chunk)
        val currentValue = calcTotalPrice(owner, chunk)

        val valueChange = newValue - currentValue
        if (valueChange > 0) {
            val carriedKromer = tribe.carriedKromer
            if (carriedKromer < valueChange) return BuyRequestResult.CantAfford(valueChange - carriedKromer)
        }

        val ownerPlayer = Bukkit.getPlayer(owner.playerId) ?: return BuyRequestResult.OwnerNotOnline

        buyRequests.add(BuyRequest(tribe, owner, chunkKey, currentValue, newValue))
        val retainedValue = min(newValue, currentValue)
        ownerPlayer.sendMessage(
            Component.empty()
                .append(Component.text("=====BUY OFFER=====\n", NamedTextColor.YELLOW))
                .append(tribe.displayName)
                .append(Component.text(" wants to buy your chunk at "))
                .append(Component.text("${chunk.x * 16 + 8} ${chunk.z * 16 + 8}\n", NamedTextColor.AQUA))
                .append(Component.text("Price suggestions:\n"))
                .append(Component.text(" - "))
                .append(Component.text("${retainedValue / 2} kr", NamedTextColor.GOLD))
                .append(Component.text(" (same as if you just sell to the server)\n", NamedTextColor.GRAY))
                .append(Component.text(" - "))
                .append(Component.text("$retainedValue kr"))
                .append(Component.text(" (same as buyer would pay if buying from server)\n", NamedTextColor.GRAY))
                .append(Component.text(" - "))
                .append(Component.text("${newValue / 2} kr", NamedTextColor.GREEN))
                .append(Component.text(" (you get 100% of the value back)\n", NamedTextColor.GRAY))
                .append(Component.text("[DECLINE]", NamedTextColor.RED, TextDecoration.BOLD, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/tribe chunk decline_offer ${tribe.playerId} $chunkKey")))
                .append(Component.text("                    "))
                .append(Component.text("[ACCEPT]", NamedTextColor.GREEN, TextDecoration.BOLD, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/tribe chunk accept_offer ${tribe.playerId} $chunkKey")))
        )

        return BuyRequestResult.Success(owner)
    }

    fun getBuyRequest(buyer: Tribe, chunkKey: Long): BuyRequest? {
        return buyRequests.firstOrNull { it.buyer == buyer && it.chunkKey == chunkKey }
    }

    fun getSellInfo(seller: Tribe, chunk: Chunk): SellInfo {
        if (chunk.world.environment == World.Environment.NETHER) return SellInfo.Nether

        val claim = claims[chunk.chunkKey] ?: return SellInfo.NotClaimed

        if (claim.tribe != seller) return SellInfo.AlreadyClaimed(claim.tribe)

        val sellValue = calcSellPrice(seller, chunk)
        val isLastChunk = getTotalChunks(seller) == 1
        return SellInfo.Ok(sellValue, isLastChunk)
    }

    fun sellChunk(seller: Tribe, chunk: Chunk): SellResult {
        if (chunk.world.environment == World.Environment.NETHER) return SellResult.Nether

        val claim = claims[chunk.chunkKey] ?: return SellResult.NotClaimed

        if (claim.tribe != seller) return SellResult.AlreadyClaimed(claim.tribe)

        val sellValue = calcSellPrice(seller, chunk)
        claims.remove(chunk.chunkKey)
        Tribes.receiveKromersFromPool(seller, sellValue)

        Bukkit.broadcast(
            Component.empty()
                .append(seller.displayName)
                .append(Component.text(" sold chunk (${chunk.x}, ${chunk.z}) at "))
                .append(Component.text("${chunk.x * 16 + 8} ${chunk.z * 16 + 8}", NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(Component.text("$sellValue kr", NamedTextColor.GREEN))
        )

        return SellResult.Success(sellValue)
    }

    fun calcSellPrice(seller: Tribe, chunk: Chunk): Int {
        val chunkValue = calcTotalPrice(seller, chunk)
        val isLastChunk = getTotalChunks(seller) == 1
        return  if (isLastChunk) chunkValue else chunkValue / 2
    }

    sealed interface ClaimInfo {
        data class Ok(val distanceCost: Int, val distance: Double, val totalChunksCost: Int, val totalChunks: Int, val totalCost: Int) : ClaimInfo
        data class Nether(val claimedOverWorldChunks: Int) : ClaimInfo
        data class AlreadyClaimed(val owner: Tribe?) : ClaimInfo
        data object AlreadyOwned : ClaimInfo
    }

    sealed interface ClaimResult {
        data class Success(val cost: Int) : ClaimResult
        data object WrongDimension : ClaimResult
        data class AlreadyClaimed(val owner: Tribe?) : ClaimResult
        data class CantAfford(val missing: Int) : ClaimResult
        data class NotEnoughNeighbors(val neighbors: Int, val required: Int) : ClaimResult
    }

    sealed interface BuyInfo {
        data class Ok(val currentValue: Int, val newValue: Int, val owner: Tribe) : BuyInfo
        data object Nether : BuyInfo
        data object NotClaimed : BuyInfo
        data object AlreadyOwned : BuyInfo
    }

    sealed interface BuyRequestResult {
        data class Success(val owner: Tribe) : BuyRequestResult
        data object Nether : BuyRequestResult
        data object NotClaimed : BuyRequestResult
        data object AlreadyOwned : BuyRequestResult
        data class CantAfford(val missing: Int) : BuyRequestResult
        data class NotEnoughNeighbors(val neighbors: Int, val required: Int) : BuyRequestResult
        data object OwnerNotOnline : BuyRequestResult
    }

    sealed interface BuyResult {
        data class Success(val valueChange: Int) : BuyResult
        data class BuyerCantAffordFees(val buyerCarried: Int, val valueChange: Int) : BuyResult
        data object BuyerNotOnlineAndFees : BuyResult
    }

    sealed interface SellInfo {
        data class Ok(val sellValue: Int, val isLastChunk: Boolean) : SellInfo
        data object Nether : SellInfo
        data class AlreadyClaimed(val owner: Tribe?) : SellInfo
        data object NotClaimed : SellInfo
    }

    sealed interface SellResult {
        data class Success(val sellValue: Int) : SellResult
        data object Nether : SellResult
        data class AlreadyClaimed(val owner: Tribe?) : SellResult
        data object NotClaimed : SellResult
    }

    class BuyRequest(val buyer: Tribe, val seller: Tribe, val chunkKey: Long, val currentValue: Int, val newValue: Int) {

        val timeoutTask = Bukkit.getScheduler().runTaskLater(Main.plugin, Runnable {buyRequests.remove(this)}, 5 * 60 * 20)

        fun cancel() {
            timeoutTask.cancel()
            buyRequests.remove(this)
        }

        fun decline() {
            cancel()
            val buyerPlayer = Bukkit.getPlayer(buyer.playerId) ?: return

            buyerPlayer.sendMessage(Component.text("Your buy request was declined ", NamedTextColor.RED))
        }

        fun accept(): BuyResult {
            val buyerPlayer = Bukkit.getPlayer(buyer.playerId)

            val valueChange = newValue - currentValue
            val buyerCarried = buyer.carriedKromer
            if (buyerCarried < valueChange) {
                if (buyerPlayer == null) return BuyResult.BuyerNotOnlineAndFees

                buyerPlayer.sendMessage(Component.text("Your buy request was apporoved but you cant afford the fee ", NamedTextColor.GOLD)
                        .append(Component.text("($buyerCarried/$valueChange kr)", NamedTextColor.RED)))

                return BuyResult.BuyerCantAffordFees(buyerCarried, valueChange)
            }

            val claim = claims[chunkKey] ?: error("tried to buy chunk thats no longer claimed")

            if (valueChange > 0) Tribes.payKromersToPool(buyer, valueChange)
            if (valueChange < 0) Tribes.receiveKromersFromPool(seller, - valueChange / 2)

            claims[chunkKey] = ChunkClaim(buyer.playerId, Instant.now().epochSecond, claim.chunkEpoch)

            timeoutTask.cancel()
            buyRequests.remove(this)
            buyRequests.filter { it.chunkKey == chunkKey }.forEach {
                it.cancel()
                Bukkit.getPlayer(it.buyer.playerId)?.sendMessage(Component.text("One of your buy offers got sold to another player", NamedTextColor.YELLOW))
            }
            val chunkX = chunkKey.toInt()
            val chunkZ = chunkKey shr 32
            Bukkit.broadcast(
                Component.empty()
                    .append(buyer.displayName)
                    .append(Component.text(" bought chunk (${chunkX}, ${chunkZ}) from"))
                    .append(seller.displayName)
                    .append(Component.text(" at "))
                    .append(Component.text("${chunkX * 16 + 8} ${chunkZ * 16 + 8}", NamedTextColor.AQUA))
            )

            buyerPlayer?.sendMessage(Component.text("Your buy request got accepted!", NamedTextColor.GREEN))
            if (valueChange > 0) buyerPlayer?.sendMessage(Component.text("Fee paid for value increase: $valueChange kr"))

            return BuyResult.Success(valueChange)
        }
    }
}