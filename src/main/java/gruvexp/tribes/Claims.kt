package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Location
import org.bukkit.entity.Player
import java.time.Instant
import kotlin.collections.set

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
        chunkVisualizations[p] = ChunkVisualization(p.uniqueId).apply { runTaskTimer(Main.plugin, 0, 1) }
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

    fun claimChunk(chunkKey: Long, tribe: Tribe): Boolean {
        if (claims[chunkKey] != null) return false

        claims[chunkKey] = ChunkClaim(tribe.playerId, Instant.now().epochSecond, chunkEpoch)
        Bukkit.broadcast(
            Component.empty()
                .append(tribe.displayName)
                .append(Component.text(" has claimed chunk at "))
                .append(Component.text("${chunkKey % 0xffffffffL} ${chunkKey / 0xffffffffL}", NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(Component.text("0 kr", NamedTextColor.GREEN))
        )
        return true
    }
}