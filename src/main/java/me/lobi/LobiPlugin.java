package me.lobi;

import me.lobi.coin.CoinManager;
import me.lobi.crate.CrateListener;
import me.lobi.crate.CrateManager;
import me.lobi.kozmetik.KozmetikBridge;
import me.lobi.kozmetik.KozmetikGuardListener;
import me.lobi.npc.NpcCommands;
import me.lobi.npc.NpcListener;
import me.lobi.npc.NpcManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class LobiPlugin extends JavaPlugin {

    private AuthManager auth;
    private LobbyScoreboard scoreboard;
    private NpcManager npcs;
    private CoinManager coins;
    private CrateManager crates;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.auth = new AuthManager(this);
        this.coins = new CoinManager(this);
        this.coins.start();

        this.scoreboard = new LobbyScoreboard(this);
        this.scoreboard.start();

        this.npcs = new NpcManager(this);
        this.npcs.start();

        KozmetikBridge bridge = new KozmetikBridge();
        this.crates = new CrateManager(this, bridge);
        this.crates.start();

        AuthCommands authCmd = new AuthCommands(this, auth);
        if (getCommand("register") != null) getCommand("register").setExecutor(authCmd);
        if (getCommand("login") != null) getCommand("login").setExecutor(authCmd);
        if (getCommand("lobi") != null) getCommand("lobi").setExecutor(this);
        if (getCommand("coin") != null) getCommand("coin").setExecutor(coins);

        NpcCommands npcCmd = new NpcCommands(npcs);
        if (getCommand("lobinpc") != null) {
            getCommand("lobinpc").setExecutor(npcCmd);
            getCommand("lobinpc").setTabCompleter(npcCmd);
        }

        Bukkit.getPluginManager().registerEvents(new AuthListener(this, auth), this);
        Bukkit.getPluginManager().registerEvents(new LobbyListener(this, scoreboard), this);
        Bukkit.getPluginManager().registerEvents(new NpcListener(this, npcs), this);
        Bukkit.getPluginManager().registerEvents(new CrateListener(crates), this);
        Bukkit.getPluginManager().registerEvents(new KozmetikGuardListener(this, crates), this);

        getLogger().info("LobiPlugin v" + getDescription().getVersion() + " aktif.");
    }

    @Override
    public void onDisable() {
        if (coins != null) coins.stop();
        if (crates != null) crates.stop();
        if (npcs != null) npcs.stop();
        if (scoreboard != null) scoreboard.stop();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("lobi")) {
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                if (scoreboard != null) scoreboard.reload();
                if (npcs != null) npcs.reload();
                if (crates != null) crates.reload();
                sender.sendMessage(ChatColor.GREEN + "Config yenilendi.");
                return true;
            }
            sender.sendMessage(ChatColor.YELLOW + "Kullanım: /lobi reload");
            return true;
        }
        return false;
    }

    public Location getLobbySpawn() {
        String worldName = getConfig().getString("world", "lobi");
        World w = findWorldIgnoreCase(worldName);
        if (w == null) return null;
        return new Location(
                w,
                getConfig().getDouble("spawn.x", w.getSpawnLocation().getX()),
                getConfig().getDouble("spawn.y", w.getSpawnLocation().getY()),
                getConfig().getDouble("spawn.z", w.getSpawnLocation().getZ()),
                (float) getConfig().getDouble("spawn.yaw", 0.0),
                (float) getConfig().getDouble("spawn.pitch", 0.0)
        );
    }

    private World findWorldIgnoreCase(String name) {
        World exact = Bukkit.getWorld(name);
        if (exact != null) return exact;
        for (World w : Bukkit.getWorlds()) {
            if (w.getName().equalsIgnoreCase(name)) return w;
        }
        return null;
    }

    public AuthManager getAuth() {
        return auth;
    }

    public CoinManager getCoins() {
        return coins;
    }

    public CrateManager getCrates() {
        return crates;
    }
}
