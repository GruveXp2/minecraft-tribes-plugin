package gruvexp.tribes

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.*
import org.bukkit.entity.Player
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.util.UUID

object Tribes {
    // A class that might break some SOLID rules
    var friendlyFire: Boolean = false
    private var tribes = mutableMapOf<UUID, Tribe>()
    private val tribeIds = mutableMapOf<String, Tribe>()
    var kromerPool: Int = 0
        private set

    fun addTribe(p: Player, tribe: Tribe) {
        tribes[p.uniqueId] = tribe
        receiveKromersFromPool(tribe, 8)
        p.sendMessage(
            Component.text("Here are 8 starter coins! You can use them to claim your first chunk").appendNewline()
                .append(Component.text("To claim a chunk, run "))
                .append(Component.text("/tribe chunk claim", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                    .clickEvent(ClickEvent.runCommand("/tribe chunk claim")))
        )
    }

    fun tribeExists(tribeID: String): Boolean {
        return tribeIds.containsKey(tribeID)
    }

    fun getTribe(tribeId: String): Tribe? {
        return tribeIds[tribeId]
    }

    fun getTribe(p: Player): Tribe? {
        return tribes[p.uniqueId]
    }

    fun getTribe(playerId: UUID): Tribe? {
        return tribes[playerId]
    }

    fun getTribes(): MutableCollection<Tribe> {
        return tribes.values
    }

    fun messagePlayers(message: Component) {
        Bukkit.getOnlinePlayers().forEach { p: Player -> p.sendMessage(message) }
    }

    fun debugMessage(message: String) { // used 4 debugging stuff by printing it in the chat
        messagePlayers(Component.text("[DEBUG]: $message", NamedTextColor.GRAY))
        Main.plugin.logger.info("[DEBUG]: $message")
    }

    fun addKromersToPool(kromer: Int) {
        kromerPool += kromer
    }

    fun payKromersToPool(payer: Tribe, amount: Int) {
        payer.removeCarriedKromers(amount)
        addKromersToPool(amount)
    }

    fun receiveKromersFromPool(receiver: Tribe, amount: Int) {
        val coinItems = ItemManager.toItems(amount, null)
        val receiverPlayer = Bukkit.getPlayer(receiver.playerId) ?: error("trying to give coins to player not online")
        coinItems.forEach { receiverPlayer.inventory.addItem(it) }
        addKromersToPool(-amount)
    }

    fun saveData() {
        if (tribes.isEmpty()) {
            return
        }
        // {kromerPool: 69, tribes: {}}
        val data = HashMap<String, Any>(2)
        data["kromerPool"] = kromerPool
        data["friendlyFire"] = friendlyFire
        data["tribes"] = tribes
        data["chunkEpoch"] = Claims.chunkEpoch
        data["claims"] = Claims.claims

        val mapper = ObjectMapper()
        try {
            val json = mapper.writeValueAsString(data)
            val fileWriter = FileWriter(Main.dataPath)
            fileWriter.write(json)
            fileWriter.close()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    fun loadData() {
        Main.WORLD.setGameRule(GameRules.ADVANCE_TIME, true)
        Main.WORLD.setGameRule(GameRules.BLOCK_DROPS, true)
        Main.WORLD.setGameRule(GameRules.MOB_DROPS, true)
        Main.WORLD.setGameRule(GameRules.SPAWN_MOBS, true)
        Main.WORLD.setGameRule(GameRules.ENTITY_DROPS, true)
        Main.WORLD.setGameRule(GameRules.FALL_DAMAGE, true)
        Main.WORLD.setGameRule(GameRules.RANDOM_TICK_SPEED, 3)
        Main.WORLD.difficulty = Difficulty.HARD
        val mapper = ObjectMapper()
        try {
            val file = File(Main.dataPath)
            val jsonData = mapper.readValue(file, object : TypeReference<JsonData>() {
                // JsonData er wrapper class, som wrapper alle variablene i en class så går jackson fortere og lettere
            })
            kromerPool = jsonData.kromerPool
            friendlyFire = jsonData.friendlyFire()
            tribes = jsonData.tribes.toMutableMap()

            Claims.init(jsonData.chunkEpoch, jsonData.claims)
            Main.plugin.logger.info("Successfully loaded ${tribes.size} tribes")
        } catch (e: IOException) {
            Main.plugin.logger.warning("Error occurred while loading JSON data:")
            e.printStackTrace()
        }
    }
}
