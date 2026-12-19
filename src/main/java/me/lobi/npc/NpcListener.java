package me.lobi.npc;

import me.lobi.LobiPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class NpcListener implements Listener {

    private final LobiPlugin plugin;
    private final NpcManager npcs;
    private final Map<UUID, Long> cooldown = new HashMap<>();

    public NpcListener(LobiPlugin plugin, NpcManager npcs) {
        this.plugin = plugin;
        this.npcs = npcs;
    }

    private void handle(Player p) {
        long now = System.currentTimeMillis();
        if (now - cooldown.getOrDefault(p.getUniqueId(), 0L) < 1000L) return;
        cooldown.put(p.getUniqueId(), now);

        if (!plugin.getAuth().isLoggedIn(p.getUniqueId())) {
            p.sendMessage(ChatColor.RED + "Önce giriş yapmalısın!");
            return;
        }

        String cmd = plugin.getConfig().getString("npc.command", "mv tp %player% pvp")
                .replace("%player%", p.getName());
        boolean console = plugin.getConfig().getBoolean("npc.run-as-console", true);
        String msg = plugin.getConfig().getString("npc.message", "");
        if (!msg.isEmpty()) {
            p.sendMessage(ChatColor.translateAlternateColorCodes('&', msg));
        }
        if (console) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        } else {
            p.performCommand(cmd);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (npcs.idOf(e.getRightClicked()) == null) return;
        e.setCancelled(true);
        handle(e.getPlayer());
    }

    @EventHandler
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (npcs.idOf(e.getRightClicked()) == null) return;
        e.setCancelled(true);
        handle(e.getPlayer());
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (npcs.idOf(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cooldown.remove(e.getPlayer().getUniqueId());
    }
}
