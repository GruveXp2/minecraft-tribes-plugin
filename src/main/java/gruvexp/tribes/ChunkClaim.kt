package gruvexp.tribes

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import java.util.*

data class ChunkClaim(
    @JsonProperty("tribeId") val tribeId: UUID,
    @JsonProperty("claimTime") val claimTime: Long,
    @JsonProperty("chunkEpoch") val chunkEpoch: Int,
    @JsonProperty("chunkValue") val chunkValue: Int
) { // claim time is unix epoch
    @get:JsonIgnore
    val tribe
        get() =  Tribes.getTribe(tribeId)
}
