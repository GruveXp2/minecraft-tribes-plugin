package gruvexp.tribes.listeners

import gruvexp.tribes.Generator
import gruvexp.tribes.GeneratorType
import gruvexp.tribes.Tribes
import org.bukkit.Material
import org.bukkit.block.data.type.SculkShrieker
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.view.AnvilView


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

    @EventHandler
    fun onBlockBreak(e: BlockBreakEvent) {
        if (e.block.type == Material.BLAST_FURNACE) {

            val generator = Tribes.getTribes().firstNotNullOfOrNull() { it.generators.remove(e.block) } ?: return
            generator.breakBlock()
            e.isDropItems = false
        }
    }

    @EventHandler
    fun onRightClickBlock(e: PlayerInteractEvent) {
        if (e.action != Action.RIGHT_CLICK_BLOCK) return
        if (e.hand != EquipmentSlot.HAND) return

        val block = e.clickedBlock ?: return
        if (block.type != Material.BLAST_FURNACE) return
        if (e.player.isSneaking && e.item != null) return

        val generator = Tribes.getTribes().firstNotNullOfOrNull { it.generators[block] } ?: return
        e.isCancelled = true
        generator.onInteract(e.player)
    }

    // remove too expensive and make price cap 39
    @EventHandler
    fun onAnvilOpen(e: InventoryOpenEvent) {
        (e.view as? AnvilView)?.maximumRepairCost = Int.MAX_VALUE
    }

    @EventHandler
    fun onPrepareAnvil(e: PrepareAnvilEvent) {
        if (e.view.repairCost > 39) e.view.repairCost = 39
    }
}
