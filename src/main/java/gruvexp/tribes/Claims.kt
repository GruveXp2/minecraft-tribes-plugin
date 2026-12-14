package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Location
import org.bukkit.entity.Player
import java.time.Instant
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

        val distancePrice = calcDistancePrice(tribe, chunk.x, chunk.z)
        val totalChunksPrice = calcTotalChunksPrice(tribe)
        val totalPrice = distancePrice + totalChunksPrice

        val carriedKromer = tribe.carriedKromer
        if (carriedKromer < totalPrice) return ClaimResult.CantAfford(totalPrice - carriedKromer)

        Tribes.payKromersToPool(tribe, totalPrice)
        claims[chunkKey] = ChunkClaim(tribe.playerId, Instant.now().epochSecond, chunkEpoch, totalPrice)

        Bukkit.broadcast(
            Component.empty()
                .append(tribe.displayName)
                .append(Component.text(" has claimed chunk at "))
                .append(Component.text("${chunkKey.toInt()} ${chunkKey shr 32}", NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(Component.text("$totalPrice kr", NamedTextColor.GREEN))
        )
        return ClaimResult.Success(totalPrice)
    }

    fun getInfo(tribe: Tribe, chunkX: Int, chunkZ: Int): ClaimInfo {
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
        val chunkKeys = claims.filter { it.value.tribeId == tribe.playerId }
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
        return getTotalChunks(tribe) / 5
    }

    sealed interface ClaimResult {
        data class Success(val cost: Int) : ClaimResult
        data class AlreadyClaimed(val owner: Tribe?) : ClaimResult
        data class CantAfford(val missing: Int) : ClaimResult
    }

    sealed interface ClaimInfo {
        data class Ok(val distanceCost: Int, val distance: Double, val totalChunksCost: Int, val totalChunks: Int) : ClaimInfo
        data class AlreadyClaimed(val owner: Tribe?) : ClaimInfo
        data object AlreadyOwned : ClaimInfo
    }
}