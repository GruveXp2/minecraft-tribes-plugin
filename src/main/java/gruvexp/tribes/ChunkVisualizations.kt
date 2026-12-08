package gruvexp.tribes

import java.util.UUID

object ChunkVisualizations {

    private val visualizations = mutableMapOf<UUID, ChunkVisualization>()

    fun enableChunkVisualization(p: UUID) {
        visualizations[p] = ChunkVisualization(p)
    }

}