package gruvexp.tribes

import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Particle
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import java.util.*

class ChunkVisualization(val uuid: UUID) {
    var p = Bukkit.getPlayer(uuid)!!
    var chunk = p.location.chunk

    val horizontalLines = Array(16) { BooleanArray(16) } // make these again, inside a 4-array, so side,y,d since 4 sides all need this effect
    val verticalLines = Array(16) { BooleanArray(16) }

    var originX: Int = 0
    var originZ: Int = 0
    var playerOriginY: Int = 0
    var tick = 0

    // move stuff into bukkittask?? or make it into actual bukkittask?

    fun tick() { // every couple of ticks
        tick++
        listOf(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST).forEach { direction ->
            tickChunkPlace(direction)
        }
    }

    fun tickChunkPlace(direction: BlockFace) {
        val absDir = if (direction == BlockFace.WEST || direction == BlockFace.NORTH) direction.oppositeFace else direction
        val rotatedDir = if (absDir == BlockFace.EAST) BlockFace.SOUTH else BlockFace.EAST
        for (y in 0..15) {
            for (d in 0..15) {
                if (verticalLines[y][d]) {
                    p.spawnParticle(
                        Particle.DUST,
                        p.world.getBlockAt(originX, playerOriginY + y, originZ)
                            .getRelative(rotatedDir, d + 1).location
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
                            .getRelative(rotatedDir, d).location
                            .apply { add(rotatedDir.direction.multiply(tick % 20 / 20.0)) },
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

    fun update() { // called every 2s
        chunk = p.location.chunk
        listOf(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST).forEach { direction ->
            updateChunkPlane(direction)
        }
    }

    fun updateChunkPlane(direction: BlockFace) { // updates/calculates where each border-line will go
        originX = chunk.x * 16 + if (direction.modX == 1) 15 else 0
        originZ = chunk.z * 16 + if (direction.modZ == 1) 15 else 0
        playerOriginY = p.location.blockY - 8

        val absDir = if (direction == BlockFace.WEST || direction == BlockFace.NORTH) direction.oppositeFace else direction
        val rotatedDir = if (absDir == BlockFace.EAST) BlockFace.SOUTH else BlockFace.EAST

        var currentBlockY = Main.WORLD.getBlockAt(originX, playerOriginY, originZ)
        for (y in 0..15) {
            var currentBlockD: Block = currentBlockY.getRelative(BlockFace.SELF)
            for (d in 0..15) {
                verticalLines[y][d] = currentBlockD.type.isOccluding != currentBlockD.getRelative(rotatedDir).type.isOccluding
                horizontalLines[y][d] = currentBlockD.type.isOccluding != currentBlockD.getRelative(BlockFace.UP).type.isOccluding

                currentBlockD = currentBlockD.getRelative(rotatedDir)
            }
            currentBlockY = currentBlockY.getRelative(BlockFace.UP)
        }
    }
}