package gruvexp.tribes

import org.bukkit.Bukkit
import org.bukkit.Chunk
import org.bukkit.Color
import org.bukkit.Particle
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import java.util.*

class ChunkVisualization(val uuid: UUID) {
    var p = Bukkit.getPlayer(uuid)!!
    var chunk = p.location.chunk

    // borders between 2 chunks, that can be dynamically changed the radius these get put in etc
    val longitudePlanes = mutableMapOf<Chunk, ChunkBorderVisualization>() // along z
    val latitudePlanes = mutableMapOf<Chunk, ChunkBorderVisualization>() // along x

    var playerOriginY: Int = p.location.blockY - 8
    var tick = 0

    // move stuff into bukkittask?? or make it into actual bukkittask?

    fun tick() { // every couple of ticks
        tick++
        (longitudePlanes.values + latitudePlanes.values).forEach { it.tick() }
    }

    fun update() { // called every 2s
        chunk = p.location.chunk
        playerOriginY = p.location.blockY - 8
        // remove/add planes if stuff changed, this can happen if player fex moves. alsi it.update since recalcing the blocks to see where the lines draw

        val updatedLongitudeChunks = (-1..1).flatMap {z -> (0..1).map { x -> p.world.getChunkAt(chunk.x + x, chunk.z + z) } }
        val updatedLatitudeChunks = (-1..1).flatMap {x -> (0..1).map { z -> p.world.getChunkAt(chunk.x + x, chunk.z + z) } }
        longitudePlanes.keys.retainAll { it in updatedLongitudeChunks }
        updatedLongitudeChunks.forEach { longitudePlanes.getOrPut(it) { ChunkBorderVisualization(it, false) } }
        latitudePlanes.keys.retainAll { it in updatedLatitudeChunks }
        updatedLatitudeChunks.forEach { latitudePlanes.getOrPut(it) { ChunkBorderVisualization(it, true) } }

        (longitudePlanes.values + latitudePlanes.values).forEach { it.update() }
    }

    inner class ChunkBorderVisualization(val chunk: Chunk,val goesAlongX: Boolean) {
        val originX = chunk.x * 16
        val originZ = chunk.z * 16

        val horizontalLines = Array(16) { BooleanArray(16) }
        val verticalLines = Array(16) { BooleanArray(16) }

        val dir = if (goesAlongX) BlockFace.EAST else BlockFace.SOUTH

        fun update() {
            var currentBlockY = Main.WORLD.getBlockAt(originX, playerOriginY, originZ)
            for (y in 0..15) {
                var currentBlockD: Block = currentBlockY.getRelative(BlockFace.SELF)
                for (d in 0..15) {
                    verticalLines[y][d] = currentBlockD.type.isOccluding != currentBlockD.getRelative(dir).type.isOccluding
                    horizontalLines[y][d] = currentBlockD.type.isOccluding != currentBlockD.getRelative(BlockFace.UP).type.isOccluding

                    currentBlockD = currentBlockD.getRelative(dir)
                }
                currentBlockY = currentBlockY.getRelative(BlockFace.UP)
            }
        }

        fun tick() {
            for (y in 0..15) {
                for (d in 0..15) {
                    if (verticalLines[y][d]) {
                        p.spawnParticle(
                            Particle.DUST,
                            p.world.getBlockAt(originX, playerOriginY + y, originZ)
                                .getRelative(dir, d + 1).location
                                .apply { add(0.0, tick % 20 / 20.0, 0.0) },
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.4,
                            Particle.DustOptions(Color.RED, 1f),
                            true
                        )
                    }
                    if (horizontalLines[y][d]) {
                        p.spawnParticle(
                            Particle.DUST,
                            p.world.getBlockAt(originX, playerOriginY + y + 1, originZ)
                                .getRelative(dir, d).location
                                .apply { add(dir.direction.multiply(tick % 20 / 20.0)) },
                            1,
                            0.0,
                            0.0,
                            0.0,
                            0.4,
                            Particle.DustOptions(Color.RED, 1f),
                            true
                        )
                    }
                }
            }
        }
    }
}