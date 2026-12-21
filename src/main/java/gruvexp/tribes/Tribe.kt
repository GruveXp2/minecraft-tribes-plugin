package gruvexp.tribes

import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import org.bukkit.Bukkit
import org.bukkit.block.Block
import org.bukkit.entity.Player
import java.util.UUID
import kotlin.math.min

class Tribe(
    @JsonProperty("id") id: String,
    @JsonProperty("color") colorHex: String,
    @JsonProperty("name") var name: String,
    @JsonProperty("playerName") var playerName: String,
    @JsonProperty("generators") generators: Set<Generator>? = null,
) {
    @JsonProperty("id")
    val id: UUID = UUID.fromString(id)

    @JsonIgnore
    var color: TextColor = requireNotNull(TextColor.fromHexString(colorHex)) { "Invalid tribe color: $colorHex" }

    @get:JsonProperty("color")
    private val colorHex: String
        get() = color.asHexString()

    @get:JsonIgnore
    val displayName: Component
        get() = Component.text(name, color)

    var kromerBalance: Int = 0
        private set

    @get:JsonIgnore
    val totalChunks: Int
        get() = Claims.getTotalChunks(this)

    @get:JsonIgnore
    val carriedKromer: Int
        get() {
            val p = Bukkit.getPlayer(id) ?: return -1
            return p.inventory.contents.filterNotNull().sumOf { item -> Coin.toKromer(item) }
        }

    @get:JsonIgnore
    val generators: MutableMap<Block, Generator> = generators?.associateBy { it.block }?.toMutableMap() ?: mutableMapOf()

    constructor(p: Player, name: String, color: NamedTextColor) : this(p.uniqueId.toString(), color.asHexString(), name, p.name)

    fun addKromers(kromers: Int) {
        kromerBalance += kromers
    }

    fun removeCarriedKromers(amount: Int) {
        var krToRemove = amount

        val coins = Coin.entries
        val p = Bukkit.getPlayer(id) ?: error("Failed to remove kromers from players inventory, that player isnt online")

        val preCoins = coins.associateWith { getCoins(it, p) }
        val postCoins = preCoins.toMutableMap()

        for (coin in coins.reversed()) { // remove bigger coins first to avoid uneccesary giving change
            if (coin.value > krToRemove) continue

            val coinsToRemove = krToRemove / coin.value
            val actuallyRemoved = min(coinsToRemove, preCoins.getValue(coin))
            postCoins[coin] = postCoins.getValue(coin) - actuallyRemoved
            krToRemove -= actuallyRemoved * coin.value
        }
        if (krToRemove > 0) { // changing just like when subtracting on paper and doing borrow
            postCoins[Coin.COPPER] = postCoins.getValue(Coin.COPPER) - krToRemove
            var coinsToMove = 0
            for (coin in coins) {
                postCoins[coin] = postCoins.getValue(coin) - coinsToMove
                val currentAmount = postCoins.getValue(coin)
                if (currentAmount >= 0) {
                    coinsToMove = 0
                    continue
                }
                if (coin == Coin.NETHERITE) error("Tried to remove more coins than the player have")
                coinsToMove = (-currentAmount - 1) / 8 + 1 // lowest x to add such that currentAmount + 8x >= 0, basically borrow x coins from the next coin up that gets converted
                postCoins[coin] = postCoins.getValue(coin) + coinsToMove * 8
            }
        }
        // changing coins in inv to match the changes
        postCoins.forEach { (coin, postAmount) -> // remove first to minimize cases where items are unneccesarily dropped
            val amount = postAmount - preCoins.getValue(coin)
            if (amount < 0) removeCoins(coin, -amount, p)
        }
        postCoins.forEach { (coin, postAmount) ->
            val amount = postAmount - preCoins.getValue(coin)
            if (amount > 0) {
                val excessItems = p.inventory.addItem(coin.getItem(this).apply { this.amount = amount })
                excessItems.values.forEach { p.world.dropItem(p.location, it) }
            }
        }
    }

    private fun getCoins(coin: Coin, p: Player): Int {
        return p.inventory.contents.filterNotNull()
            .filter { Coin.toCoinType(it) == coin }
            .sumOf { it.amount }
    }

    private fun removeCoins(coin: Coin, amount: Int, p: Player) {
        var toBeRemoved = amount
        val invContents = p.inventory.contents
        for (i in invContents.indices) {
            val item = invContents[i] ?: continue
            val itemCoin = Coin.toCoinType(item) ?: continue
            if (itemCoin == coin) {
                val toReduce = min(item.amount, toBeRemoved)
                item.amount -= toReduce
                toBeRemoved -= toReduce
                if (toBeRemoved == 0) break
            }
        }
    }

    fun handleJoin(p: Player) {
        playerName = p.name
        ItemManager.registerCoinRecipes(this)
    }

    @get:JsonProperty("generators")
    private val generatorsJson: Set<Generator>
        get() = generators.values.toSet()
}
