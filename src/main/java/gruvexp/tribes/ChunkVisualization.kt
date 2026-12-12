package gruvexp.tribes

import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Color
import org.bukkit.Particle
import org.bukkit.block.BlockFace
import org.bukkit.scheduler.BukkitRunnable
import java.util.*

class ChunkVisualization(val uuid: UUID) : BukkitRunnable() {
    var p = Bukkit.getPlayer(uuid)!!
    var chunk = p.location.chunk

    // borders between 2 chunks, that can be dynamically changed the radius these get put in etc
    val longitudePlanes = mutableMapOf<Chunk, ChunkBorderVisualization>() // along z
    val latitudePlanes = mutableMapOf<Chunk, ChunkBorderVisualization>() // along x

    var playerOriginY: Int = p.location.blockY - 8
    var tick = 0

    fun tick() { // every couple of ticks
        (longitudePlanes.values + latitudePlanes.values).forEach { it.tick() }
    }

    fun update() { // called every 2s
        chunk = p.location.chunk
        playerOriginY = p.location.blockY - 8
        //                                                                                                                                    ||
        val updatedLongitudeChunks = (-1..1).flatMap {z -> (0..1).mapNotNull { x -> // middle and top&bottom chunk, each sideplane:  ||
            if (Claims.getChunk(chunk.x + x, chunk.z + z)?.tribeId != Claims.getChunk(chunk.x + x - 1, chunk.z + z)?.tribeId) //          ||
                p.world.getChunkAt(chunk.x + x, chunk.z + z) else null
        } }
        val updatedLatitudeChunks = (-1..1).flatMap {x -> (0..1).mapNotNull { z -> // middle and left&right chunk, each top&bottom (like this: = = =)
            if (Claims.getChunk(chunk.x + x, chunk.z + z)?.tribeId != Claims.getChunk(chunk.x + x, chunk.z + z - 1)?.tribeId)
                p.world.getChunkAt(chunk.x + x, chunk.z + z) else null
        } }
        longitudePlanes.keys.retainAll { it in updatedLongitudeChunks }
        updatedLongitudeChunks.forEach { longitudePlanes.getOrPut(it) { ChunkBorderVisualization(it, false) } }
        latitudePlanes.keys.retainAll { it in updatedLatitudeChunks }
        updatedLatitudeChunks.forEach { latitudePlanes.getOrPut(it) { ChunkBorderVisualization(it, true) } }

        (longitudePlanes.values + latitudePlanes.values).forEach { it.update() }
    }

    override fun run() {
        tick++
        tick()
        if (tick % 40 == 0) update()
    }

    inner class ChunkBorderVisualization(val chunk: Chunk, goesAlongX: Boolean) {
        val originX = chunk.x * 16
        val originZ = chunk.z * 16

        val horizontalLines = Array(16) { IntArray(16) }
        val verticalLines = Array(16) { IntArray(16) }

        val dir = if (goesAlongX) BlockFace.EAST else BlockFace.SOUTH

        fun update() {
            var currentBlockY = Main.WORLD.getBlockAt(originX, playerOriginY, originZ)
            for (y in 0..15) {
                var currentBlockD = currentBlockY
                for (d in 0..15) {
                    val isCenterOccluding = currentBlockD.type.isOccluding // used to offset the particleline a bit so its not inside the ground/blocks
                    val isDirOccluding = currentBlockD.getRelative(dir).type.isOccluding
                    val isAboveOccluding = currentBlockD.getRelative(BlockFace.UP).type.isOccluding
                    verticalLines[y][d] =
                        if (isCenterOccluding && !isDirOccluding) 1
                        else if (!isCenterOccluding && isDirOccluding) -1
                        else 0
                    horizontalLines[y][d] =
                        if (isCenterOccluding && !isAboveOccluding) 1
                        else if (!isCenterOccluding && isAboveOccluding) -1
                        else 0
                    currentBlockD = currentBlockD.getRelative(dir)
                }
                currentBlockY = currentBlockY.getRelative(BlockFace.UP)
            }
        }

        fun tick() {
            for (y in 0..15) {
                for (d in 0..15) {
                    if (verticalLines[y][d] != 0) {
                        val progress = (tick + ((d + y) % 2) * 10) % 20 / 10.0
                        if (progress < 1) p.spawnParticle(
                            Particle.DUST,
                            p.world.getBlockAt(originX, playerOriginY + y, originZ)
                                .getRelative(dir, d + 1).location
                                .apply { add(0.0, progress, 0.0); add(dir.direction.multiply(verticalLines[y][d] * 0.1)) },
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.5,
                            Particle.DustOptions(Color.RED, 1f),
                            true
                        )
                    }
                    if (horizontalLines[y][d] != 0) {
                        val progress = (tick + ((d + y) % 2) * 10) % 20 / 10.0
                        if (progress < 1) p.spawnParticle(
                            Particle.DUST,
                            p.world.getBlockAt(originX, playerOriginY + y + 1, originZ)
                                .getRelative(dir, d).location
                                .apply { add(dir.direction.multiply(progress)); add(0.0, horizontalLines[y][d] * 0.1, 0.0) },
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.5,
                            Particle.DustOptions(Color.RED, 1f),
                            true
                        )
                    }
                }
            }
        }
    }
}