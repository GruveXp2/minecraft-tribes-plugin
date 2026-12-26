package gruvexp.tribes.commands

import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

class ChunkTabCompletion : TabCompleter {
    override fun onTabComplete(sender: CommandSender, command: Command, label: String, args: Array<String>): List<String> {
        if (args.size == 1) return mutableListOf("claim", "view", "buy", "sell")

        if (args[0] in listOf("claim", "buy", "sell") && args.size == 2) {
            val p = sender as? Player ?: return mutableListOf("<chunk key>")
            return mutableListOf("${p.chunk.chunkKey}")
        }
        return mutableListOf()
    }
}