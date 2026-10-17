package gruvexp.tribes.commands

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

class TribeTabCompletion : TabCompleter {
    override fun onTabComplete(sender: CommandSender, command: Command, label: String, args: Array<String>): MutableList<String> {
        if (args.size == 1) return mutableListOf("create", "stats", "chunk")

        when (val oper = args[0]) {
            "create", "init" -> { // create <color> <displayName>
                if (args.size == 2) return NamedTextColor.NAMES.keys().map { it.lowercase() }.toMutableList()
                if (args.size == 3) return mutableListOf("<display name>")
                return mutableListOf()
            }

            "chunk" -> {
                if (args.size == 2) return mutableListOf("claim", "view", "buy", "sell")
                if (args[1] == "claim" && args.size == 3) return mutableListOf("confirm")
                return mutableListOf()
            }

            "stats" -> {
                return mutableListOf()
            }

            else -> return mutableListOf("'$oper' is not a valid operation!")
        }
    }
}
