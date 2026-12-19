package gruvexp.tribes

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonProperty

class JsonData @JsonCreator constructor(
    @param:JsonProperty("kromerPool") val kromerPool: Int,
    @param:JsonProperty("friendlyFire") private val friendlyFire: Boolean,
    @param:JsonProperty("tribes") val tribes: Set<Tribe>,
    @param:JsonProperty("chunkEpoch") val chunkEpoch: Int,
    @param:JsonProperty("claims") val claims: Map<Long, ChunkClaim>,
) {
    fun friendlyFire(): Boolean {
        return friendlyFire
    }
}
