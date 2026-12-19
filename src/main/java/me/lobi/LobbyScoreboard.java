package me.lobi;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class LobbyScoreboard {

    private final LobiPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private BukkitTask task;

    public LobbyScoreboard(LobiPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        long ticks = Math.max(5L, plugin.getConfig().getLong("scoreboard.update-ticks", 20L));
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (inLobby(p)) {
                    update(p);
                } else {
                    remove(p);
                }
            }
        }, 10L, ticks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        boards.clear();
    }

    public void reload() {
        boards.clear();
        start();
    }

    public boolean inLobby(Player p) {
        String lobbyWorld = plugin.getConfig().getString("world", "lobi");
        return p.getWorld().getName().equalsIgnoreCase(lobbyWorld);
    }

    public void remove(Player p) {
        if (boards.remove(p.getUniqueId()) != null) {
            if (Bukkit.getScoreboardManager() != null) {
                p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
    }

    public void update(Player p) {
        List<String> lines = plugin.getConfig().getStringList("scoreboard.lines");
        if (lines.isEmpty()) return;

        Scoreboard board = boards.computeIfAbsent(p.getUniqueId(), uuid -> create(lines.size()));
        Objective obj = board.getObjective("lobby");
        if (obj != null) {
            String title = plugin.getConfig().getString("scoreboard.title", "&6&lLOBİ");
            obj.setDisplayName(color(title));
        }

        int lobbyOnline = (int) Bukkit.getOnlinePlayers().stream().filter(this::inLobby).count();
        int totalOnline = Bukkit.getOnlinePlayers().size();
        int ping = p.getPing();
        int coins = plugin.getCoins().getCoins(p.getUniqueId());

        int size = Math.min(15, lines.size());
        for (int i = 0; i < size; i++) {
            String raw = lines.get(i)
                    .replace("%player%", p.getName())
                    .replace("%online%", String.valueOf(lobbyOnline))
                    .replace("%total%", String.valueOf(totalOnline))
                    .replace("%ping%", String.valueOf(ping))
                    .replace("%coin%", String.valueOf(coins))
                    .replace("%coins%", String.valueOf(coins));

            Team team = board.getTeam("line" + i);
            if (team != null) {
                team.setPrefix(color(raw));
            }
        }

        if (p.getScoreboard() != board) {
            p.setScoreboard(board);
        }
    }

    private Scoreboard create(int lineCount) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("lobby", "dummy", color("&6&lLOBİ"));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        int size = Math.min(15, lineCount);
        for (int i = 0; i < size; i++) {
            Team team = board.registerNewTeam("line" + i);
            String entry = ChatColor.values()[i].toString();
            team.addEntry(entry);
            obj.getScore(entry).setScore(size - i);
        }
        return board;
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
