package gruvexp.tribes

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonIgnore
import com.fasterxml.jackson.annotation.JsonProperty
import gruvexp.tribes.menu.menus.GeneratorMenu
import org.bukkit.Bukkit
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.data.Directional
import org.bukkit.entity.Display
import org.bukkit.entity.EntityType
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.Player
import java.util.UUID

class Generator(
    @get:JsonIgnore val block: Block,
    val type: GeneratorType,
    val displayId : UUID,
    @JsonProperty("copperNuggets") private var copperNuggets: Int,
    @JsonProperty("kromer") private var kromer: Int = 0,
) {

    private var display: ItemDisplay? = null
    private val menu = GeneratorMenu(type.displayName)

    @JsonCreator
    constructor(
        @JsonProperty("block") blockLocation: Array<Int>,
        @JsonProperty("type") type: GeneratorType,
        @JsonProperty("displayId") displayId : UUID,
        @JsonProperty("copperNuggets") copperNuggets : Int,
        @JsonProperty("kromer") kromer : Int,
    ) : this(
        Main.WORLD.getBlockAt(blockLocation[0], blockLocation[1], blockLocation[2]),
        type,
        displayId,
        copperNuggets,
        kromer,
    )

    fun updateBrightness() {

        if (display?.isValid != true) display = Bukkit.getEntity(displayId) as? ItemDisplay
        val display = display ?: return

        val neighbors = NEIGHBOR_FACES.map { block.getRelative(it) }
        val blockLight = neighbors.maxOf { it.lightFromBlocks.toInt() }
        val skyLight = neighbors.maxOf { it.lightFromSky.toInt() }

        val currentBrightness = display.brightness
        val newBrightness = Display.Brightness(blockLight, skyLight)
        if (currentBrightness == newBrightness) return

        display.brightness = newBrightness
    }

    fun breakBlock() {
        display?.remove()
        block.world.dropItem(block.location, type.item)
    }

    fun onInteract(p: Player) {
        menu.open(p)
    }

    @get:JsonProperty("block")
    private val blockJson: Array<Int>
        get() = arrayOf(block.x, block.y, block.z)

    companion object {
        fun create(block: Block, type: GeneratorType): Generator {
            val display = block.world.spawnEntity(block.location.add(0.5, 0.5, 0.5), EntityType.ITEM_DISPLAY) as ItemDisplay
            display.apply {
                transformation = transformation.apply { scale.set(1.01f) }
                itemDisplayTransform = ItemDisplay.ItemDisplayTransform.NONE
                setItemStack(type.item)
                setRotation((block.blockData as Directional).facing.toYaw(), 0f)
            }
            return Generator(block, type, display.uniqueId, 0).apply { updateBrightness() }
        }

        private val NEIGHBOR_FACES = listOf(
            BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
        )

        fun BlockFace.toYaw(): Float = when (this) {
            BlockFace.SOUTH -> 0f
            BlockFace.WEST -> 90f
            BlockFace.NORTH -> 180f
            BlockFace.EAST -> -90f
            else -> 0f
        }

        fun startGenerators() {
            Bukkit.getScheduler().runTaskTimer(Main.plugin, Runnable { tickGenerators() }, 0, 10)
        }

        private fun tickGenerators() {
            Tribes.getTribes().forEach { tribe -> tribe.generators.values.forEach { it.updateBrightness() } }
        }
    }
}