package me.lobi.crate;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

public class CrateListener implements Listener {

    private final CrateManager crates;

    public CrateListener(CrateManager crates) {
        this.crates = crates;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        String id = crates.idOf(event.getRightClicked());
        if (id == null) return;
        event.setCancelled(true);
        crates.handleOpen(event.getPlayer(), id);
    }

    @EventHandler
    public void onInteractAt(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        String id = crates.idOf(event.getRightClicked());
        if (id == null) return;
        event.setCancelled(true);
        crates.handleOpen(event.getPlayer(), id);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (crates.idOf(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }
}
