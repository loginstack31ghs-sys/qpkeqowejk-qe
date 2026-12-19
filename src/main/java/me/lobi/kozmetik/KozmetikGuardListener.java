package me.lobi.kozmetik;

import me.lobi.LobiPlugin;
import me.lobi.crate.CrateManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;
import java.util.Set;

/**
 * 1) /kozmetik (ve alias'ları) komutunu sadece lobi dünyasında çalıştırır.
 * 2) /kozmetik sandik (veya /kozmetik sandık) komutunu yakalayıp blokbench tarzı
 *    kozmetik kasası modelini oyuncunun bulunduğu yere yerleştirir.
 */
public class KozmetikGuardListener implements Listener {

    private static final Set<String> ROOT_CMDS = Set.of("kozmetik", "kozmetikler", "kz");

    private final LobiPlugin plugin;
    private final CrateManager crates;

    public KozmetikGuardListener(LobiPlugin plugin, CrateManager crates) {
        this.plugin = plugin;
        this.crates = crates;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String raw = event.getMessage().trim();
        if (!raw.startsWith("/")) return;

        String[] parts = raw.substring(1).split("\\s+");
        if (parts.length == 0) return;

        String root = parts[0].toLowerCase(Locale.ROOT);
        // namespace:cmd desteği (ör: kozmetik:kozmetik)
        int colon = root.indexOf(':');
        if (colon >= 0) root = root.substring(colon + 1);

        if (!ROOT_CMDS.contains(root)) return;

        Player p = event.getPlayer();

        // /kozmetik sandik | /kozmetik sandık [sil|liste|yenile]
        if (parts.length >= 2) {
            String sub = normalize(parts[1]);
            if (sub.equals("sandik") || sub.equals("kasa") || sub.equals("kutu")) {
                event.setCancelled(true);
                handleCrateSubcommand(p, parts);
                return;
            }
        }

        // Lobi dışı dünyada kozmetik menüsünü engelle
        boolean onlyInLobby = plugin.getConfig().getBoolean("kozmetik.only-in-lobby", true);
        if (onlyInLobby) {
            String lobbyWorld = plugin.getConfig().getString("world", "lobi");
            if (!p.getWorld().getName().equalsIgnoreCase(lobbyWorld)) {
                event.setCancelled(true);
                String msg = plugin.getConfig().getString(
                        "kozmetik.blocked-message",
                        "&cKozmetik menüsü sadece lobi dünyasında kullanılabilir!"
                );
                p.sendMessage(color(msg));
            }
        }
    }

    private void handleCrateSubcommand(Player p, String[] parts) {
        if (!p.hasPermission("lobi.crate")) {
            p.sendMessage(color("&cBunun için yetkin yok."));
            return;
        }

        if (parts.length == 2) {
            // /kozmetik sandik -> otomatik benzersiz ID ile olduğu yere koy
            String autoId = crates.nextAutoId();
            crates.add(autoId, p.getLocation());
            p.sendMessage(color("&aKozmetik sandığı yerleştirildi! &7(ID: &e" + autoId + "&7)"));
            p.sendMessage(color("&7Kaldırmak için: &e/kozmetik sandik sil " + autoId));
            return;
        }

        String action = normalize(parts[2]);
        switch (action) {
            case "sil", "kaldir", "remove", "delete" -> {
                if (parts.length < 4) {
                    p.sendMessage(color("&eKullanım: /kozmetik sandik sil <id>"));
                    return;
                }
                if (crates.remove(parts[3])) {
                    p.sendMessage(color("&aSandık kaldırıldı: &e" + parts[3]));
                } else {
                    p.sendMessage(color("&cBu ID ile sandık bulunamadı: " + parts[3]));
                }
            }
            case "liste", "list" -> {
                if (crates.ids().isEmpty()) {
                    p.sendMessage(color("&7Hiç kozmetik sandığı yok."));
                } else {
                    p.sendMessage(color("&6Kozmetik Sandıkları: &e" + String.join(", ", crates.ids())));
                }
            }
            case "yenile", "reload" -> {
                crates.reload();
                p.sendMessage(color("&aKozmetik sandıkları yenilendi."));
            }
            default -> {
                // /kozmetik sandik <özel_id>
                String customId = parts[2].toLowerCase(Locale.ROOT);
                if (!crates.validId(customId)) {
                    p.sendMessage(color("&cGeçersiz ID! a-z, 0-9, _ ve - kullan (en fazla 16 karakter)."));
                    return;
                }
                if (!crates.add(customId, p.getLocation())) {
                    p.sendMessage(color("&cBu ID ile bir sandık zaten var."));
                    return;
                }
                p.sendMessage(color("&aKozmetik sandığı yerleştirildi: &e" + customId));
            }
        }
    }

    private String normalize(String s) {
        return s.toLowerCase(Locale.forLanguageTag("tr-TR"))
                .replace('ı', 'i')
                .replace('ş', 's')
                .replace('ğ', 'g')
                .replace('ü', 'u')
                .replace('ö', 'o')
                .replace('ç', 'c');
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
