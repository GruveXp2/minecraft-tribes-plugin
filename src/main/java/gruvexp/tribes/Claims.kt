package gruvexp.tribes

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Location
import java.time.Instant

object Claims {
    private var _chunkEpoch = 0
    val chunkEpoch: Int
        get() = _chunkEpoch
    private val claims = mutableMapOf<Long, ChunkClaim>()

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