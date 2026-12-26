package gruvexp.tribes

import org.bukkit.Chunk
import org.bukkit.Color
import org.bukkit.Particle
import org.bukkit.block.BlockFace
import org.bukkit.entity.Player
import org.bukkit.scheduler.BukkitRunnable

class ChunkVisualization(val p: Player) : BukkitRunnable() {
    var playerChunk = p.location.chunk
    private var lastLocation = p.location

    // borders between 2 chunks, that can be dynamically changed the radius these get put in etc
    val xPlanes = mutableMapOf<Chunk, ChunkPlane>() // normal to x, along z
    val zPlanes = mutableMapOf<Chunk, ChunkPlane>() // normal to z, along x

    var playerOriginY: Int = p.location.blockY - 8
    var tick = 0

    fun tick() { // every couple of ticks
        (xPlanes.values + zPlanes.values).forEach { it.tick() }
    }

    fun update() { // called every 2s
        if (lastLocation.world != p.location.world) lastLocation = p.location

        val velocity = p.location.subtract(lastLocation)
        playerChunk = p.location.apply { add(velocity) }.chunk
        playerOriginY = p.location.blockY - 16
        //                                                                                                                                                     ||
        val updatedXChunks = (-1..1).flatMap { z -> (0..1).mapNotNull { x -> // middle and top&bottom chunk, each sideplane:             like this: ||
            if (Claims.getClaim(playerChunk.x + x, playerChunk.z + z)?.tribeId != Claims.getClaim(playerChunk.x + x - 1, playerChunk.z + z)?.tribeId) //   ||
                playerChunk.getRelative(x, z) else null
        } }
        val updatedZChunks = (-1..1).flatMap { x -> (0..1).mapNotNull { z -> // middle and left&right chunk, each top&bottom (like this: = = =)
            if (Claims.getClaim(playerChunk.x + x, playerChunk.z + z)?.tribeId != Claims.getClaim(playerChunk.x + x, playerChunk.z + z - 1)?.tribeId)
                playerChunk.getRelative(x, z) else null
        } }
        xPlanes.keys.retainAll { it in updatedXChunks }
        updatedXChunks.forEach { xPlanes.getOrPut(it) { ChunkPlane(it, false) } }
        zPlanes.keys.retainAll { it in updatedZChunks }
        updatedZChunks.forEach { zPlanes.getOrPut(it) { ChunkPlane(it, true) } }

        (xPlanes.values + zPlanes.values).forEach { it.update() }
    }

    override fun run() {
        tick++
        tick()
        if (tick % 40 == 0) update()
        if (tick % 20 == 0)
            lastLocation = p.location
    }

    private fun Chunk.getRelative(x: Int, z: Int): Chunk {
        return p.world.getChunkAt(this.x + x, this.z + z)
    }

    private fun Chunk.getRelative(direction: BlockFace): Chunk {
        return p.world.getChunkAt(this.x + direction.modX, this.z + direction.modZ)
    }

    inner class ChunkPlane(chunk: Chunk, val goesAlongX: Boolean) {
        val alongDir = if (goesAlongX) BlockFace.EAST else BlockFace.SOUTH
        val normalDir = if (goesAlongX) BlockFace.SOUTH else BlockFace.EAST

        val negativeSide = PlaneSide(chunk, false)
        val positiveSide = PlaneSide(chunk, true)

        fun update() {
            negativeSide.update()
            positiveSide.update()
        }

        fun tick() {
            negativeSide.tick()
            positiveSide.tick()
        }

        inner class PlaneSide(chunk: Chunk, val isPositive: Boolean) {

            val relevantChunk = if (isPositive) chunk else chunk.getRelative(normalDir.oppositeFace)
            val relevantClaim = Claims.getClaim(relevantChunk)
            var isClaimed = relevantClaim != null
            var claimColor: Color? = relevantClaim?.tribe?.color?.value()?.let { Color.fromRGB(it) }

            val originX = chunk.x * 16 + if (!isPositive && !goesAlongX) - 1 else 0
            val originZ = chunk.z * 16 + if (!isPositive && goesAlongX) - 1 else 0

            val horizontalLines = Array(24) { IntArray(16) }
            val verticalLines = Array(24) { IntArray(16) }

            fun update() {
                val relevantClaim = Claims.getClaim(relevantChunk)
                isClaimed = relevantClaim != null
                claimColor = relevantClaim?.tribe?.color?.value()?.let { Color.fromRGB(it) }
                var currentBlockY = Main.WORLD.getBlockAt(originX, playerOriginY, originZ)
                for (y in 0..15) {
                    var currentBlockD = currentBlockY
                    for (d in 0..15) {
                        val isCenterOccluding = currentBlockD.type.isOccluding // used to offset the particleline a bit so its not inside the ground/blocks
                        val isAlongDirOccluding = currentBlockD.getRelative(alongDir).type.isOccluding
                        val isAboveOccluding = currentBlockD.getRelative(BlockFace.UP).type.isOccluding
                        verticalLines[y][d] =
                            if (isCenterOccluding && !isAlongDirOccluding) 1
                            else if (!isCenterOccluding && isAlongDirOccluding) -1
                            else 0
                        horizontalLines[y][d] =
                            if (isCenterOccluding && !isAboveOccluding) 1
                            else if (!isCenterOccluding && isAboveOccluding) -1
                            else 0
                        currentBlockD = currentBlockD.getRelative(alongDir)
                    }
                    currentBlockY = currentBlockY.getRelative(BlockFace.UP)
                }
            }

            fun tick() {
                if (!isClaimed) return
                val normalOffset = normalDir.direction.multiply(if (isPositive) 0.1 else 0.9)
                for (y in 0..15) {
                    for (d in 0..15) {
                        if (verticalLines[y][d] != 0) {
                            val progress = (tick + ((d + y) % 2) * 10) % 20 / 10.0
                            if (progress < 1) p.spawnParticle(
                                Particle.DUST,
                                p.world.getBlockAt(originX, playerOriginY + y, originZ)
                                    .getRelative(alongDir, d + 1).location
                                    .apply {
                                        add(0.0, progress, 0.0)
                                        add(alongDir.direction.multiply(verticalLines[y][d] * 0.1))
                                        add(normalOffset)
                                    },
                                1,
                                0.0,
                                0.0,
                                0.0,
                                0.5,
                                Particle.DustOptions(claimColor!!, 1f),
                                true
                            )
                        }
                        if (horizontalLines[y][d] != 0) {
                            val progress = (tick + ((d + y) % 2) * 10) % 20 / 10.0
                            if (progress < 1) p.spawnParticle(
                                Particle.DUST,
                                p.world.getBlockAt(originX, playerOriginY + y + 1, originZ)
                                    .getRelative(alongDir, d).location
                                    .apply {
                                        add(alongDir.direction.multiply(progress))
                                        add(0.0, horizontalLines[y][d] * 0.1, 0.0)
                                        add(normalOffset)
                                    },
                                1,
                                0.0,
                                0.0,
                                0.0,
                                0.5,
                                Particle.DustOptions(claimColor!!, 1f),
                                true
                            )
                        }
                    }
                }
            }
        }
    }
}