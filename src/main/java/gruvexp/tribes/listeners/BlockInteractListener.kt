package gruvexp.tribes.listeners

import gruvexp.tribes.Generator
import gruvexp.tribes.GeneratorType
import gruvexp.tribes.Tribes
import org.bukkit.Material
import org.bukkit.block.data.type.SculkShrieker
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockPlaceEvent

class BlockInteractListener : Listener {
    @EventHandler
    fun onBlockPlace(e: BlockPlaceEvent) {
        if (e.block.type == Material.SCULK_SHRIEKER) {
            e.block.apply { blockData = (blockData as SculkShrieker).apply { isCanSummon = true } }
        } else if (e.block.type == Material.BLAST_FURNACE) {
            val p = e.player
            val tribe = Tribes.getTribe(p) ?: return

            val generatorType = GeneratorType.toType(e.itemInHand) ?: return
            val generator = Generator.create(e.block, generatorType)
            tribe.generators[e.block] = generator
        }
    }
}
