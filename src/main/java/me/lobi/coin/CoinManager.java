package me.lobi.coin;

import me.lobi.LobiPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CoinManager implements CommandExecutor {

    private final LobiPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID, Integer> secondsOnline = new HashMap<>();
    private BukkitTask task;

    public CoinManager(LobiPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "coins.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public void start() {
        stop();
        // Her 1 saniyede bir giriş yapmış oyuncuların süresini sayar
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        save();
    }

    private void tick() {
        int interval = Math.max(10, plugin.getConfig().getInt("coins.interval-seconds", 300));
        int amount = Math.max(1, plugin.getConfig().getInt("coins.amount-per-interval", 1));
        boolean onlyInLobby = plugin.getConfig().getBoolean("coins.only-in-lobby", false);
        boolean notify = plugin.getConfig().getBoolean("coins.notify-player", true);
        String msgTemplate = plugin.getConfig().getString(
                "coins.notify-message",
                "&6+&e%amount% Coin &7kazandın! &8(Toplam: &e%coins%&8)"
        );
        String lobbyWorld = plugin.getConfig().getString("world", "lobi");

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.getAuth().isLoggedIn(p.getUniqueId())) {
                continue;
            }
            if (onlyInLobby && !p.getWorld().getName().equalsIgnoreCase(lobbyWorld)) {
                continue;
            }

            UUID id = p.getUniqueId();
            int elapsed = secondsOnline.getOrDefault(id, 0) + 1;
            if (elapsed >= interval) {
                secondsOnline.put(id, 0);
                addCoins(id, amount);
                if (notify) {
                    String msg = msgTemplate
                            .replace("%amount%", String.valueOf(amount))
                            .replace("%coins%", String.valueOf(getCoins(id)));
                    p.sendMessage(color(msg));
                }
            } else {
                secondsOnline.put(id, elapsed);
            }
        }
    }

    public void clearSession(UUID uuid) {
        secondsOnline.remove(uuid);
    }

    public int getCoins(UUID uuid) {
        return Math.max(0, data.getInt("players." + uuid + ".coins", 0));
    }

    public int getCoins(Player player) {
        return getCoins(player.getUniqueId());
    }

    public void setCoins(UUID uuid, int amount) {
        int safe = Math.max(0, amount);
        data.set("players." + uuid + ".coins", safe);
        OfflinePlayer op = Bukkit.getOfflinePlayer(uuid);
        if (op.getName() != null) {
            data.set("players." + uuid + ".name", op.getName());
        }
        save();
    }

    public void addCoins(UUID uuid, int amount) {
        setCoins(uuid, getCoins(uuid) + amount);
    }

    // Kozmetik-2.0 veya başka pluginlerin doğrudan kullanabilmesi için Player overload
    public void addCoins(Player player, int amount) {
        addCoins(player.getUniqueId(), amount);
    }

    public boolean takeCoins(UUID uuid, int amount) {
        if (amount < 0) return false;
        int current = getCoins(uuid);
        if (current < amount) return false;
        setCoins(uuid, current - amount);
        return true;
    }

    public boolean takeCoins(Player player, int amount) {
        return takeCoins(player.getUniqueId(), amount);
    }

    public void save() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("coins.yml kaydedilemedi: " + e.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Kullanım: /coin <ver|al|ayarla> <oyuncu> <miktar>");
                return true;
            }
            int bal = getCoins(p);
            int interval = Math.max(10, plugin.getConfig().getInt("coins.interval-seconds", 300));
            int amount = Math.max(1, plugin.getConfig().getInt("coins.amount-per-interval", 1));
            int left = Math.max(0, interval - secondsOnline.getOrDefault(p.getUniqueId(), 0));
            p.sendMessage(color("&6Coin Bakiyen: &e" + bal));
            p.sendMessage(color("&7Sonraki &e" + amount + " Coin&7 için kalan süre: &f" + formatTime(left)));
            return true;
        }

        if (!sender.hasPermission("lobi.coin.admin")) {
            sender.sendMessage(color("&cBunun için yetkin yok."));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(color("&eKullanım: /coin <ver|al|ayarla> <oyuncu> <miktar>"));
            return true;
        }

        String sub = args[0].toLowerCase();
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(color("&cOyuncu çevrimiçi değil: " + args[1]));
            return true;
        }

        int amt;
        try {
            amt = Integer.parseInt(args[2]);
            if (amt < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            sender.sendMessage(color("&cGeçerli bir pozitif sayı gir."));
            return true;
        }

        switch (sub) {
            case "ver", "add", "give" -> {
                addCoins(target.getUniqueId(), amt);
                sender.sendMessage(color("&a" + target.getName() + " &7adlı oyuncuya &e" + amt + " coin &7verildi."));
            }
            case "al", "take", "remove" -> {
                if (!takeCoins(target.getUniqueId(), amt)) {
                    sender.sendMessage(color("&cOyuncunun yeterli coini yok."));
                } else {
                    sender.sendMessage(color("&a" + target.getName() + " &7adlı oyuncudan &e" + amt + " coin &7alındı."));
                }
            }
            case "ayarla", "set" -> {
                setCoins(target.getUniqueId(), amt);
                sender.sendMessage(color("&a" + target.getName() + " &7coin miktarı &e" + amt + " &7olarak ayarlandı."));
            }
            default -> sender.sendMessage(color("&eKullanım: /coin <ver|al|ayarla> <oyuncu> <miktar>"));
        }
        return true;
    }

    private String formatTime(int sec) {
        int m = sec / 60;
        int s = sec % 60;
        if (m > 0) return m + "dk " + s + "sn";
        return s + "sn";
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
