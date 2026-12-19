package me.lobi;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.List;

public class LobbyListener implements Listener {

    private final LobiPlugin plugin;
    private final LobbyScoreboard scoreboard;

    public LobbyListener(LobiPlugin plugin, LobbyScoreboard scoreboard) {
        this.plugin = plugin;
        this.scoreboard = scoreboard;
    }

    private boolean isExcluded(World world) {
        if (world == null) return false;
        List<String> list = plugin.getConfig().getStringList("no-lobby-worlds");
        return list.stream().anyMatch(w -> w.equalsIgnoreCase(world.getName()));
    }

    private Location getWorldSpawn(World world) {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("world-spawns." + world.getName());
        if (sec == null) return world.getSpawnLocation();
        return new Location(
                world,
                sec.getDouble("x", world.getSpawnLocation().getX()),
                sec.getDouble("y", world.getSpawnLocation().getY()),
                sec.getDouble("z", world.getSpawnLocation().getZ()),
                (float) sec.getDouble("yaw", 0.0),
                (float) sec.getDouble("pitch", 0.0)
        );
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!isExcluded(p.getWorld())) {
            Location spawn = plugin.getLobbySpawn();
            if (spawn != null) {
                p.teleport(spawn);
            } else {
                plugin.getLogger().warning("Lobi dünyası bulunamadı! config.yml -> world ayarını kontrol et.");
            }
        }
        if (scoreboard.inLobby(p)) {
            scoreboard.update(p);
        } else {
            scoreboard.remove(p);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        if (isExcluded(p.getWorld())) {
            e.setRespawnLocation(getWorldSpawn(p.getWorld()));
        } else {
            Location spawn = plugin.getLobbySpawn();
            if (spawn != null) e.setRespawnLocation(spawn);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (scoreboard.inLobby(p)) {
            scoreboard.update(p);
        } else {
            scoreboard.remove(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        scoreboard.remove(e.getPlayer());
    }
}
