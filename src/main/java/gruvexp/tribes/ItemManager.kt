package gruvexp.tribes

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.OfflinePlayer
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.ShapelessRecipe
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType

object ItemManager { // items and recipes
    val playerCoins = mutableMapOf<Tribe, Map<Coin, ItemStack>>()
    val poolCoins = Coin.entries.associateWith { it.getItem(null) }
    private val tribesThatRegisteredRecipes = mutableSetOf<Tribe>()

    fun registerCoinItems() {
        Tribes.getTribes().forEach { registerCoinItems(it) }
    }

    fun getPoolCoins(coin: Coin, amount: Int): ItemStack {
        return poolCoins.getValue(coin).apply { this.amount = amount }
    }

    fun toItems(kromer: Int, tribe: Tribe): List<ItemStack> { // owner = playerName /TODO GJØR AT TRIBE KAN VÆRE NULLABLE DA BLIR DET KROMERPOOL KROMERS
        var kromersLeft = kromer
        val coins = playerCoins[tribe] ?: error("Error when making coins: owner \"${tribe.name}\" isnt registered")
        val returnedCoins = mutableListOf<ItemStack>()
        Coin.entries.sortedBy { it.value }.forEach { coin ->
            val coinAmount = kromersLeft / coin.value
            if (coinAmount > 0) {
                kromersLeft -= coinAmount * coin.value
                returnedCoins.add(coins.getValue(coin).apply { amount = coinAmount })
            }
        }
        return returnedCoins
    }

    fun getHead(p: OfflinePlayer, deathMessage: Component): ItemStack {
        val item = ItemStack(Material.PLAYER_HEAD)
        val itemMeta = checkNotNull(item.itemMeta as SkullMeta)
        itemMeta.persistentDataContainer.set(
            NamespacedKey(Main.plugin, "uuid"),
            PersistentDataType.STRING,
            p.uniqueId.toString()
        )
        itemMeta.owningPlayer = p
        itemMeta.lore(listOf(deathMessage))
        item.itemMeta = itemMeta
        return item
    }

    fun registerCoinItems(tribe: Tribe) { // only when new player joins
        if (playerCoins.containsKey(tribe)) return

        playerCoins[tribe] = Coin.entries
            .associateWith { it.getItem(tribe) }
    }

    fun registerCoinRecipes(tribe: Tribe) { // recipes with coins
        if (tribesThatRegisteredRecipes.contains(tribe)) return

        val coins = playerCoins.getValue(tribe)
        listOf(
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_CopperIronRecipe"),
                coins.getValue(Coin.IRON)
            ).apply { addIngredient(8, coins.getValue(Coin.COPPER)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_IronGoldRecipe"),
                coins.getValue(Coin.GOLD)
            ).apply { addIngredient(8, coins.getValue(Coin.IRON)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_GoldDiamondRecipe"),
                coins.getValue(Coin.DIAMOND)
            ).apply { addIngredient(8, coins.getValue(Coin.GOLD)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_DiamondNetheriteRecipe"),
                coins.getValue(Coin.NETHERITE)
            ).apply { addIngredient(8, coins.getValue(Coin.DIAMOND)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_IronCopperRecipe"),
                coins.getValue(Coin.COPPER).apply { amount = 8 }
            ).apply { addIngredient(1, coins.getValue(Coin.IRON)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_GoldIronRecipe"),
                coins.getValue(Coin.IRON).apply { amount = 8 }
            ).apply { addIngredient(1, coins.getValue(Coin.GOLD)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_DiamondGoldRecipe"),
                coins.getValue(Coin.GOLD).apply { amount = 8 }
            ).apply { addIngredient(1, coins.getValue(Coin.DIAMOND)) },
            ShapelessRecipe(
                NamespacedKey(Main.plugin, "${tribe.playerId}_NetheriteGoldRecipe"),
                coins.getValue(Coin.DIAMOND).apply { amount = 8 }
            ).apply { addIngredient(1, coins.getValue(Coin.NETHERITE)) }
        ).forEach { Bukkit.addRecipe(it) }
        tribesThatRegisteredRecipes.add(tribe)
    }
}
