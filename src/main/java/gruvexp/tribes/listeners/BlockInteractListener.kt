package gruvexp.tribes.listeners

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
        }
    }
}
