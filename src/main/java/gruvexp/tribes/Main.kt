package gruvexp.tribes

import gruvexp.tribes.ItemManager.registerCoinItems
import gruvexp.tribes.Tribes.loadData
import gruvexp.tribes.Tribes.saveData
import gruvexp.tribes.commands.ChunkCommand
import gruvexp.tribes.commands.ChunkTabCompletion
import gruvexp.tribes.commands.JavaCommand
import gruvexp.tribes.commands.TribeCommand
import gruvexp.tribes.commands.TribeTabCompletion
import gruvexp.tribes.listeners.*
import gruvexp.tribes.tasks.NetherEndCooldown
import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.command.ConsoleCommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.io.*
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class Main : JavaPlugin() {
    /**
     * **Hoi**<br></br>
     * Welcome to my java plugin, this plugin is used for my SPM
     * 
     * It has custom blocks (like coin generators), a coin currency system, each player is a tribe that can claim chunks, and more
     */
    override fun onEnable() {
        server.pluginManager.registerEvents(DeathListener(), this)
        server.pluginManager.registerEvents(JoinLeaveListener(), this)
        server.pluginManager.registerEvents(PlayerHitPlayerListener(), this)
        server.pluginManager.registerEvents(ItemListener(), this)
        server.pluginManager.registerEvents(BlockInteractListener(), this)
        server.pluginManager.registerEvents(RightClickEntityListener(), this)
        server.pluginManager.registerEvents(MenuListener(), this)
        getCommand("tribe")!!.setExecutor(TribeCommand())
        getCommand("tribe")!!.tabCompleter = TribeTabCompletion()
        getCommand("chunk")!!.setExecutor(ChunkCommand())
        getCommand("chunk")!!.tabCompleter = ChunkTabCompletion()
        getCommand("java")!!.setExecutor(JavaCommand())
        plugin = this
        WORLD = Bukkit.getWorld(WORLD_NAME) ?: run {
            logger.info("Cant load world '$WORLD_NAME', loading testworld instead")
            Companion.dataPath = "${Secrets.SERVER_PATH}$TESTWORLD_NAME\\plugin data\\tribes.json"
            Bukkit.getWorld(TESTWORLD_NAME) ?: error("Neither '$WORLD_NAME' or '$TESTWORLD_NAME' could be loaded")
        }
        loadData() // loading json data
        registerCoinItems() // register coin items for all members from the json file
        if (WORLD.time < 41 * 24000) {
            NetherEndCooldown().runTaskTimer(this, 0L, 24000L)
        }
        Generator.startGenerators()
        logger.info("Tribe Plugin v$VERSION successfully loaded")
        Thread { this.startSocketServer() }.start() // start the server in a new thread to avoid blocking the main thread
    }

    override fun onDisable() {
        saveData()
    }

    private fun startSocketServer() {
        try {
            ServerSocket(PORT).use { serverSocket ->
                logger.info("Server listening on port $PORT")
                while (true) {
                    try {
                        serverSocket.accept().use { clientSocket ->
                            BufferedReader(InputStreamReader(clientSocket.getInputStream())).use { input ->
                                BufferedWriter(OutputStreamWriter(clientSocket.getOutputStream())).use { output ->
                                    val command = input.readLine()
                                    if (command == null || command.trim { it <= ' ' }.isEmpty()) return
                                    if (command.startsWith("@")) { // a request to the plugin to perform something
                                        if (command == "@ping") { // the discord bot pinged the plugin
                                            output.write("TribesInfinity: ${Bukkit.getOnlinePlayers().size} online") // return info about the server (how many players online etc)
                                            output.newLine()
                                            output.flush()
                                        }
                                    } else { // a minecraft command
                                        val latch = CountDownLatch(1)
                                        Bukkit.getScheduler().runTask(
                                            this,
                                            Runnable { // schedule the command execution on the main thread
                                                try {
                                                    // execute the command on the server console
                                                    val console = Bukkit.getServer().consoleSender
                                                    val result = executeCommand(console, command)

                                                    synchronized(output) {
                                                        try {
                                                            // send result back to the dc bot
                                                            output.write(result)
                                                            output.newLine()
                                                            output.flush()
                                                        } catch (e: IOException) {
                                                            logger.severe("Error sending result to client: ${e.message}")
                                                        }
                                                    }
                                                } finally {
                                                    latch.countDown() // signal that the task is complete
                                                }
                                            })

                                        try { // if the server lags so much it takes over a second to run the command, then it will quit waiting
                                            latch.await(1, TimeUnit.SECONDS)
                                        } catch (e: InterruptedException) {
                                            logger.severe("Waiting for task completion interrupted: ${e.message}")
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: IOException) {
                        logger.severe("Error handling client: ${e.message}")
                    }
                }
            }
        } catch (e: IOException) {
            logger.severe("Could not listen on port $PORT")
            e.printStackTrace()
        }
    }

    private fun executeCommand(console: ConsoleCommandSender, command: String): String {
        val outStream = ByteArrayOutputStream()
        val originalOut = System.out

        try {
            // redirect system output to capture command result (so if someone did a syntax error, they will know about it)
            System.setOut(PrintStream(outStream))

            // run the command
            Bukkit.dispatchCommand(console, command)
            logger.info(outStream.toString().trim { it <= ' ' })

            // restore original system output
            System.setOut(originalOut)

            // return the output (the output of the command)
            return outStream.toString().trim { it <= ' ' }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Error capturing command output: ${e.message}"
        }
    }

    companion object {
        lateinit var plugin: Main
            private set
        lateinit var WORLD: World
        const val TESTWORLD_NAME: String = "Tribes test server"
        const val WORLD_NAME: String = "Tribes"
        private const val PORT = 25566 // port used to communicate with the discord bot
        const val VERSION: String = "2024.08.19"
        var dataPath: String = "${Secrets.SERVER_PATH}$WORLD_NAME\\plugin data\\tribes.json"
        var gruveXp: Player? = null
    }
}
