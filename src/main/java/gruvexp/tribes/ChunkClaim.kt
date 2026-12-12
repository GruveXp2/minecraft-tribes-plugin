package gruvexp.tribes

import java.util.UUID

data class ChunkClaim(val tribeId: UUID, val claimTime: Long, val chunkEpoch: Int) { // claim time is unix epoch
    val tribe = Tribes.getTribe(tribeId)
}
