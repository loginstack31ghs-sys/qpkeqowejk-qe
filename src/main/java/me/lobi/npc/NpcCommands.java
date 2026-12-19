package me.lobi.npc;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class NpcCommands implements CommandExecutor, TabCompleter {

    private final NpcManager npcs;

    public NpcCommands(NpcManager npcs) {
        this.npcs = npcs;
    }

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "--- NPC Komutları ---");
        s.sendMessage(ChatColor.YELLOW + "/lobinpc ekle <id>" + ChatColor.GRAY + " - bulunduğun yere NPC koy");
        s.sendMessage(ChatColor.YELLOW + "/lobinpc sil <id>" + ChatColor.GRAY + " - NPC'yi kaldır");
        s.sendMessage(ChatColor.YELLOW + "/lobinpc liste" + ChatColor.GRAY + " - NPC'leri listele");
        s.sendMessage(ChatColor.YELLOW + "/lobinpc yenile" + ChatColor.GRAY + " - NPC'leri yeniden oluştur");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "ekle" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Bu komut sadece oyuncular içindir.");
                    return true;
                }
                if (args.length < 2) {
                    p.sendMessage(ChatColor.YELLOW + "Kullanım: /lobinpc ekle <id>");
                    return true;
                }
                if (!npcs.validId(args[1])) {
                    p.sendMessage(ChatColor.RED + "ID: a-z, 0-9, _ ve - (en fazla 16 karakter).");
                    return true;
                }
                if (!npcs.add(args[1], p.getLocation())) {
                    p.sendMessage(ChatColor.RED + "Bu ID ile bir NPC zaten var.");
                    return true;
                }
                p.sendMessage(ChatColor.GREEN + args[1] + " NPC'si yerleştirildi.");
            }
            case "sil" -> {
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.YELLOW + "Kullanım: /lobinpc sil <id>");
                    return true;
                }
                if (npcs.remove(args[1])) {
                    sender.sendMessage(ChatColor.GREEN + args[1] + " NPC'si kaldırıldı.");
                } else {
                    sender.sendMessage(ChatColor.RED + "Böyle bir NPC yok.");
                }
            }
            case "liste" -> {
                if (npcs.ids().isEmpty()) {
                    sender.sendMessage(ChatColor.GRAY + "Hiç NPC yok.");
                } else {
                    sender.sendMessage(ChatColor.GOLD + "NPC'ler: " + ChatColor.YELLOW + String.join(", ", npcs.ids()));
                }
            }
            case "yenile" -> {
                npcs.reload();
                sender.sendMessage(ChatColor.GREEN + "NPC'ler yenilendi.");
            }
            default -> help(sender);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String pref = args[0].toLowerCase(Locale.ROOT);
            return List.of("ekle", "sil", "liste", "yenile").stream()
                    .filter(s -> s.startsWith(pref)).toList();
        }
        return List.of();
    }
}
