package me.lobi.npc;

import me.lobi.LobiPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class NpcManager {

    private static class Part {
        final Material mat;
        final Vector3f min;
        final Vector3f size;
        final boolean glow;
        BlockDisplay entity;

        Part(Material mat, float x, float y, float z, float sx, float sy, float sz, boolean glow) {
            this.mat = mat;
            this.min = new Vector3f(x, y, z);
            this.size = new Vector3f(sx, sy, sz);
            this.glow = glow;
        }
    }

    private static class Npc {
        final String id;
        final String world;
        final double x, y, z;
        final float yaw;
        float curYaw;
        Interaction hit;
        TextDisplay text;
        final List<Part> parts = new ArrayList<>();
        final List<BlockDisplay> orbs = new ArrayList<>();

        Npc(String id, String world, double x, double y, double z, float yaw) {
            this.id = id;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.curYaw = yaw;
        }
    }

    private final LobiPlugin plugin;
    private final NamespacedKey key;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, Npc> npcs = new LinkedHashMap<>();
    private BukkitTask task;
    private long tick = 0;

    public NpcManager(LobiPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "npc");
        this.file = new File(plugin.getDataFolder(), "npcs.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    private List<Part> blueprint() {
        List<Part> list = new ArrayList<>();
        // Ayaklar / bacaklar
        list.add(new Part(Material.NETHERITE_BLOCK, -0.24f, 0.00f, -0.14f, 0.22f, 0.72f, 0.28f, false));
        list.add(new Part(Material.NETHERITE_BLOCK, 0.02f, 0.00f, -0.14f, 0.22f, 0.72f, 0.28f, false));
        // Gövde + kırmızı şerit
        list.add(new Part(Material.BLACKSTONE, -0.26f, 0.72f, -0.16f, 0.52f, 0.74f, 0.32f, false));
        list.add(new Part(Material.REDSTONE_BLOCK, -0.10f, 0.96f, 0.14f, 0.20f, 0.24f, 0.06f, true));
        // Kollar
        list.add(new Part(Material.NETHERITE_BLOCK, -0.48f, 0.74f, -0.14f, 0.20f, 0.70f, 0.28f, false));
        list.add(new Part(Material.NETHERITE_BLOCK, 0.28f, 0.74f, -0.14f, 0.20f, 0.70f, 0.28f, false));
        // Kafa + parlayan gözler
        list.add(new Part(Material.POLISHED_BLACKSTONE, -0.26f, 1.46f, -0.26f, 0.52f, 0.52f, 0.52f, false));
        list.add(new Part(Material.REDSTONE_BLOCK, -0.16f, 1.66f, 0.24f, 0.10f, 0.08f, 0.05f, true));
        list.add(new Part(Material.REDSTONE_BLOCK, 0.06f, 1.66f, 0.24f, 0.10f, 0.08f, 0.05f, true));
        return list;
    }

    public void start() {
        stop();
        npcs.clear();
        ConfigurationSection sec = data.getConfigurationSection("npcs");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                String w = sec.getString(id + ".world", plugin.getConfig().getString("world", "Lobi"));
                double x = sec.getDouble(id + ".x");
                double y = sec.getDouble(id + ".y");
                double z = sec.getDouble(id + ".z");
                float yaw = (float) sec.getDouble(id + ".yaw", 0.0);
                Npc npc = new Npc(id, w, x, y, z, yaw);
                npcs.put(id, npc);
                World world = Bukkit.getWorld(w);
                if (world != null) spawn(npc, new Location(world, x, y, z, yaw, 0f));
            }
        }
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 2L, 2L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Npc npc : npcs.values()) despawn(npc);
    }

    public void reload() {
        start();
    }

    public boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,16}");
    }

    public boolean add(String id, Location loc) {
        if (!validId(id) || npcs.containsKey(id) || loc.getWorld() == null) return false;
        Npc npc = new Npc(id, loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ(), loc.getYaw());
        npcs.put(id, npc);
        data.set("npcs." + id + ".world", npc.world);
        data.set("npcs." + id + ".x", npc.x);
        data.set("npcs." + id + ".y", npc.y);
        data.set("npcs." + id + ".z", npc.z);
        data.set("npcs." + id + ".yaw", npc.yaw);
        saveFile();
        spawn(npc, loc);
        return true;
    }

    public boolean remove(String id) {
        Npc npc = npcs.remove(id);
        if (npc == null) return false;
        despawn(npc);
        data.set("npcs." + id, null);
        saveFile();
        return true;
    }

    public Set<String> ids() {
        return Collections.unmodifiableSet(npcs.keySet());
    }

    public String idOf(Entity entity) {
        if (entity == null) return null;
        return entity.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    private void saveFile() {
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("npcs.yml kaydedilemedi: " + e.getMessage());
        }
    }

    private void tickAll() {
        tick++;
        double lookRange = plugin.getConfig().getDouble("npc.look-range", 8.0);
        for (Npc npc : npcs.values()) {
            World w = Bukkit.getWorld(npc.world);
            if (w == null) continue;
            Location base = new Location(w, npc.x, npc.y, npc.z, npc.curYaw, 0f);
            if (npc.hit == null || !npc.hit.isValid()) {
                spawn(npc, base);
                continue;
            }
            Player nearest = null;
            double best = lookRange * lookRange;
            for (Player p : w.getPlayers()) {
                double d = p.getLocation().distanceSquared(base);
                if (d < best) {
                    best = d;
                    nearest = p;
                }
            }
            if (nearest != null) {
                double dx = nearest.getLocation().getX() - npc.x;
                double dz = nearest.getLocation().getZ() - npc.z;
                npc.curYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            }
            Quaternionf rotY = new Quaternionf().rotateY((float) Math.toRadians(-npc.curYaw));
            for (Part p : npc.parts) {
                if (p.entity == null || !p.entity.isValid()) continue;
                Vector3f t = new Vector3f(p.min);
                rotY.transform(t);
                p.entity.setInterpolationDelay(0);
                p.entity.setTransformation(new Transformation(t, new Quaternionf(rotY), new Vector3f(p.size), new Quaternionf()));
            }
            if (plugin.getConfig().getBoolean("npc.orbs", true)) {
                float a0 = tick * 0.09f;
                for (int i = 0; i < npc.orbs.size(); i++) {
                    BlockDisplay orb = npc.orbs.get(i);
                    if (orb == null || !orb.isValid()) continue;
                    float a = a0 + i * (float) (Math.PI * 2.0 / npc.orbs.size());
                    orb.setInterpolationDelay(0);
                    orb.setTransformation(new Transformation(
                            new Vector3f((float) Math.cos(a) * 0.85f - 0.07f, (float) Math.sin(a * 2f) * 0.16f, (float) Math.sin(a) * 0.85f - 0.07f),
                            new Quaternionf().rotateY(a),
                            new Vector3f(0.14f, 0.14f, 0.14f),
                            new Quaternionf()
                    ));
                }
            }
            if (tick % 20 == 0 && npc.text != null && npc.text.isValid()) {
                npc.text.setText(hologramText());
            }
        }
    }

    private String hologramText() {
        String target = plugin.getConfig().getString("npc.target-world", "pvp");
        int pvpOnline = 0;
        World tw = Bukkit.getWorld(target);
        if (tw != null) pvpOnline = tw.getPlayers().size();
        int total = Bukkit.getOnlinePlayers().size();
        List<String> lines = plugin.getConfig().getStringList("npc.hologram");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(ChatColor.translateAlternateColorCodes('&',
                    lines.get(i).replace("%pvp_online%", String.valueOf(pvpOnline)).replace("%total%", String.valueOf(total))));
        }
        return sb.toString();
    }

    private void spawn(Npc npc, Location base) {
        despawn(npc);
        World w = base.getWorld();
        if (w == null) return;
        npc.parts.clear();
        npc.parts.addAll(blueprint());
        Quaternionf rotY = new Quaternionf().rotateY((float) Math.toRadians(-npc.curYaw));
        for (Part p : npc.parts) {
            Vector3f t = new Vector3f(p.min);
            rotY.transform(t);
            p.entity = w.spawn(base, BlockDisplay.class, e -> {
                e.setBlock(p.mat.createBlockData());
                e.setPersistent(false);
                e.setInterpolationDuration(2);
                if (p.glow) e.setBrightness(new Display.Brightness(15, 15));
                e.setTransformation(new Transformation(t, new Quaternionf(rotY), new Vector3f(p.size), new Quaternionf()));
                e.getPersistentDataContainer().set(key, PersistentDataType.STRING, npc.id);
            });
        }
        npc.orbs.clear();
        if (plugin.getConfig().getBoolean("npc.orbs", true)) {
            for (int i = 0; i < 3; i++) {
                npc.orbs.add(w.spawn(base.clone().add(0, 1.2, 0), BlockDisplay.class, e -> {
                    e.setBlock(Material.REDSTONE_BLOCK.createBlockData());
                    e.setPersistent(false);
                    e.setBrightness(new Display.Brightness(15, 15));
                    e.setInterpolationDuration(2);
                    e.getPersistentDataContainer().set(key, PersistentDataType.STRING, npc.id);
                }));
            }
        }
        npc.hit = w.spawn(base, Interaction.class, e -> {
            e.setInteractionWidth(1.0f);
            e.setInteractionHeight(2.1f);
            e.setResponsive(true);
            e.setPersistent(false);
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, npc.id);
        });
        double hy = plugin.getConfig().getDouble("npc.hologram-height", 2.75);
        npc.text = w.spawn(base.clone().add(0, hy, 0), TextDisplay.class, e -> {
            e.setBillboard(Display.Billboard.CENTER);
            e.setShadowed(true);
            e.setPersistent(false);
            e.setText(hologramText());
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, npc.id);
        });
    }

    private void despawn(Npc npc) {
        if (npc.hit != null && npc.hit.isValid()) npc.hit.remove();
        if (npc.text != null && npc.text.isValid()) npc.text.remove();
        for (BlockDisplay o : npc.orbs) if (o != null && o.isValid()) o.remove();
        npc.orbs.clear();
        for (Part p : npc.parts) if (p.entity != null && p.entity.isValid()) p.entity.remove();
        npc.parts.clear();
    }
}
