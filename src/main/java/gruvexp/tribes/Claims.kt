package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Player
import java.time.Instant
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.pow

object Claims {
    var chunkEpoch = 0
        private set
    val claims: Map<Long, ChunkClaim>
        field = mutableMapOf<Long, ChunkClaim>()

    fun init(chunkEpoch: Int, claims: Map<Long, ChunkClaim>) {
        if (this.chunkEpoch != 0) return
        this.chunkEpoch = chunkEpoch
        claims.forEach { (chunkId, claim) -> this.claims[chunkId] = claim }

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

    fun getChunk(chunk: Chunk): ChunkClaim? {
        return claims[chunk.chunkKey]
    }

    fun getChunk(x: Int, z: Int): ChunkClaim? {
        return claims[Chunk.getChunkKey(x, z)]
    }

    fun getChunk(location: Location): ChunkClaim? {
        return claims[Chunk.getChunkKey(location)]
    }

    fun claimChunk(chunk: Chunk, tribe: Tribe): ClaimResult {
        val chunkKey = chunk.chunkKey
        val claim = claims[chunkKey]
        if (claim != null) return ClaimResult.AlreadyClaimed(claim.tribe)

        val p = Bukkit.getPlayer(tribe.playerId)
        if (p != null && p.world.environment != World.Environment.NORMAL) return ClaimResult.WrongDimension

        val chunkX = chunk.x
        val chunkZ = chunk.z
        val totalChunks = getTotalChunks(tribe)
        val neighbors = claims.filter { it.value.tribeId == tribe.playerId }
            .keys.count {
                val itX = it.toInt()
                val itZ = it shr 32
                abs(itX - chunkX) <= 1 && abs(itZ - chunkZ) <= 1
            }
        when (totalChunks) {
            1 -> if (neighbors == 0) return ClaimResult.NotEnoughNeighbors(neighbors, 1)
            2,3,4 -> if (neighbors < 2) return ClaimResult.NotEnoughNeighbors(neighbors, 2)
            else -> if (neighbors < 3) return ClaimResult.NotEnoughNeighbors(neighbors, 3)
        }

        val distancePrice = calcDistancePrice(tribe, chunk.x, chunk.z)
        val totalChunksPrice = calcTotalChunksPrice(tribe)
        val totalPrice = distancePrice + totalChunksPrice

        val carriedKromer = tribe.carriedKromer
        if (carriedKromer < totalPrice) return ClaimResult.CantAfford(totalPrice - carriedKromer)

        Tribes.payKromersToPool(tribe, totalPrice)
        claims[chunkKey] = ChunkClaim(tribe.playerId, Instant.now().epochSecond, chunkEpoch)

        Bukkit.broadcast(
            Component.empty()
                .append(tribe.displayName)
                .append(Component.text(" has claimed chunk at "))
                .append(Component.text("$chunkX $chunkZ", NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(Component.text("$totalPrice kr", NamedTextColor.GREEN))
        )
        return ClaimResult.Success(totalPrice)
    }

    fun getInfo(tribe: Tribe, chunkX: Int, chunkZ: Int): ClaimInfo {
        val p = Bukkit.getPlayer(tribe.playerId)
        if (p != null && p.world.environment == World.Environment.NETHER) {
            val overworldChunks = (0..<8).flatMap { x -> (0..<8).map { z ->
                Chunk.getChunkKey(chunkX * 8 + x, chunkZ * 8 + z)
            } }
            val claimedCount = overworldChunks.count { claims[it]?.tribeId == tribe.playerId }

            return ClaimInfo.Nether(claimedCount) //TODO: include who actually owns it (nullable)
        }

        getChunk(chunkX, chunkZ)?.let {
            val owner = Tribes.getTribe(it.tribeId)
            return if (owner == tribe) ClaimInfo.AlreadyOwned
            else ClaimInfo.AlreadyClaimed(owner)
        }
        val distancePrice = calcDistancePrice(tribe, chunkX, chunkZ)
        val distance = calcDistance(tribe, chunkX, chunkZ)
        val totalChunksPrice = calcTotalChunksPrice(tribe)
        val totalChunks = getTotalChunks(tribe)
        return ClaimInfo.Ok(distancePrice, distance, totalChunksPrice, totalChunks)
    }

    fun calcDistance(tribe: Tribe, chunkX: Int, chunkZ: Int): Double {
        val chunkKeys = claims.filter { it.value.tribe == tribe }
            .map { it.key }
        if (chunkKeys.isEmpty()) return 0.0

        val centerX = chunkKeys.sumOf { it.toInt() } / chunkKeys.size
        val centerZ = chunkKeys.sumOf { it shr 32 } / chunkKeys.size
        return hypot((chunkX - centerX).toDouble(), (chunkZ - centerZ).toDouble()) * 16 // chunk -> block
    }

    fun calcDistancePrice(tribe: Tribe, chunkX: Int, chunkZ: Int): Int {
        val distanceToCenter = calcDistance(tribe, chunkX, chunkZ)
        return ceil(distanceToCenter.pow(1.5) / 25).toInt()
    }

    fun getTotalChunks(tribe: Tribe): Int {
        return claims.count { it.value.tribeId == tribe.playerId }
    }

    fun calcTotalChunksPrice(tribe: Tribe): Int {
        return getTotalChunks(tribe) / 5 // placeholder
    }

    fun calcTotalPrice(tribe: Tribe, chunkX: Int, chunkZ: Int): Int {
        return calcDistancePrice(tribe, chunkX, chunkZ) + calcTotalChunksPrice(tribe)
    }

    fun getBuyInfo(tribe: Tribe, chunkX: Int, chunkZ: Int): BuyInfo {
        val p = Bukkit.getPlayer(tribe.playerId)
        if (p != null && p.world.environment == World.Environment.NETHER) {
            return BuyInfo.Nether
        }
        val chunkKey = Chunk.getChunkKey(chunkX, chunkZ)
        val claim = claims[chunkKey] ?: return BuyInfo.NotClaimed
        val owner = claim.tribe
        if (owner == tribe) return BuyInfo.AlreadyOwned

        val newValue = calcTotalPrice(tribe, chunkX, chunkZ)
        val currentValue = calcTotalPrice(owner, chunkX, chunkZ)

        return BuyInfo.Ok(currentValue, newValue, owner)
    }

    sealed interface ClaimResult {
        data class Success(val cost: Int) : ClaimResult
        data class AlreadyClaimed(val owner: Tribe?) : ClaimResult
        data class CantAfford(val missing: Int) : ClaimResult
        data class NotEnoughNeighbors(val neighbors: Int, val required: Int) : ClaimResult
        data object WrongDimension : ClaimResult
    }

    sealed interface ClaimInfo {
        data class Ok(val distanceCost: Int, val distance: Double, val totalChunksCost: Int, val totalChunks: Int) : ClaimInfo
        data class Nether(val claimedOverWorldChunks: Int) : ClaimInfo
        data class AlreadyClaimed(val owner: Tribe?) : ClaimInfo
        data object AlreadyOwned : ClaimInfo
    }

    sealed interface BuyInfo {
        data class Ok(val currentValue: Int, val newValue: Int, val owner: Tribe) : BuyInfo
        data object Nether : BuyInfo
        data object NotClaimed : BuyInfo
        data object AlreadyOwned : BuyInfo
    }
}