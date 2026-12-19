package me.lobi.crate;

import me.lobi.LobiPlugin;
import me.lobi.kozmetik.KozmetikBridge;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * BlockDisplay kullanarak Blockbench tarzı animasyonlu Kozmetik Kasası oluşturur.
 * - Alt gövde: Dark Oak / Obsidian + Altın köşebentler ve şeritler
 * - Kapak: Açılır/kapanır menteşeli (sağ tıklandığında yukarı kalkar)
 * - Üstte dönen ametist/elmas kristal + etrafında dönen küçük parlak küreler
 * - Üstte hologram yazı
 */
public class CrateManager {

    private static class Part {
        final Material mat;
        final Vector3f min;
        final Vector3f size;
        final boolean lid;
        final boolean glow;
        BlockDisplay entity;

        Part(Material mat, float x, float y, float z, float sx, float sy, float sz, boolean lid, boolean glow) {
            this.mat = mat;
            this.min = new Vector3f(x, y, z);
            this.size = new Vector3f(sx, sy, sz);
            this.lid = lid;
            this.glow = glow;
        }
    }

    private static class Crate {
        final String id;
        final String world;
        final double x, y, z;
        final float yaw;
        Interaction hit;
        TextDisplay text;
        BlockDisplay gem;
        final List<BlockDisplay> orbs = new ArrayList<>();
        final List<Part> parts = new ArrayList<>();
        int openTicks = 0;

        Crate(String id, String world, double x, double y, double z, float yaw) {
            this.id = id;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
        }
    }

    private final LobiPlugin plugin;
    private final KozmetikBridge bridge;
    private final NamespacedKey key;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, Crate> crates = new LinkedHashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private BukkitTask task;
    private long tick = 0;

    public CrateManager(LobiPlugin plugin, KozmetikBridge bridge) {
        this.plugin = plugin;
        this.bridge = bridge;
        this.key = new NamespacedKey(plugin, "kozmetik_crate");
        this.file = new File(plugin.getDataFolder(), "crates.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    private List<Part> blueprint() {
        List<Part> list = new ArrayList<>();
        // Kaide (koyu prizmarin / obsidyen basamak)
        list.add(new Part(Material.POLISHED_BLACKSTONE, -0.60f, 0.00f, -0.50f, 1.20f, 0.14f, 1.00f, false, false));
        list.add(new Part(Material.GOLD_BLOCK, -0.63f, 0.12f, -0.53f, 1.26f, 0.04f, 1.06f, false, false));

        // Ana sandık gövdesi
        list.add(new Part(Material.DARK_OAK_PLANKS, -0.50f, 0.16f, -0.40f, 1.00f, 0.56f, 0.80f, false, false));

        // Altın köşebentler (4 dikey sütun)
        float[][] corners = {{-0.53f, -0.43f}, {0.43f, -0.43f}, {-0.53f, 0.33f}, {0.43f, 0.33f}};
        for (float[] c : corners) {
            list.add(new Part(Material.GOLD_BLOCK, c[0], 0.16f, c[1], 0.10f, 0.58f, 0.10f, false, false));
        }

        // Ön / arka alt altın şerit
        list.add(new Part(Material.GOLD_BLOCK, -0.52f, 0.38f, -0.42f, 1.04f, 0.07f, 0.84f, false, false));

        // Ön kilit plakası + parlayan çekirdek
        list.add(new Part(Material.GOLD_BLOCK, -0.11f, 0.52f, 0.38f, 0.22f, 0.24f, 0.08f, false, false));
        list.add(new Part(Material.AMETHYST_BLOCK, -0.05f, 0.58f, 0.43f, 0.10f, 0.10f, 0.05f, false, true));

        // Menteşeli Kapak (lid = true)
        list.add(new Part(Material.DARK_OAK_PLANKS, -0.50f, 0.72f, -0.40f, 1.00f, 0.26f, 0.80f, true, false));
        list.add(new Part(Material.GOLD_BLOCK, -0.53f, 0.72f, -0.43f, 1.06f, 0.07f, 0.86f, true, false));
        list.add(new Part(Material.GOLD_BLOCK, -0.53f, 0.94f, -0.43f, 1.06f, 0.06f, 0.86f, true, false));
        // Üst kapak şeridi
        list.add(new Part(Material.AMETHYST_BLOCK, -0.14f, 0.98f, -0.14f, 0.28f, 0.06f, 0.28f, true, true));

        return list;
    }

    public void start() {
        stop();
        crates.clear();

        ConfigurationSection sec = data.getConfigurationSection("crates");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                String w = sec.getString(id + ".world", plugin.getConfig().getString("world", "lobi"));
                double x = sec.getDouble(id + ".x");
                double y = sec.getDouble(id + ".y");
                double z = sec.getDouble(id + ".z");
                float yaw = (float) sec.getDouble(id + ".yaw", 0.0);
                Crate c = new Crate(id, w, x, y, z, yaw);
                crates.put(id, c);
                World world = Bukkit.getWorld(w);
                if (world != null) {
                    spawn(c, new Location(world, x, y, z, yaw, 0f));
                }
            }
        }

        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 2L, 2L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Crate c : crates.values()) {
            despawn(c);
        }
    }

    public void reload() {
        start();
    }

    public boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,16}");
    }

    public String nextAutoId() {
        int i = 1;
        while (crates.containsKey("sandik" + i)) {
            i++;
        }
        return "sandik" + i;
    }

    public boolean add(String id, Location loc) {
        if (!validId(id) || crates.containsKey(id) || loc.getWorld() == null) return false;
        // Oyuncuya baksın (180 derece çevir)
        float yaw = loc.getYaw() + 180f;
        double x = loc.getBlockX() + 0.5;
        double y = loc.getY();
        double z = loc.getBlockZ() + 0.5;

        Crate c = new Crate(id, loc.getWorld().getName(), x, y, z, yaw);
        crates.put(id, c);

        data.set("crates." + id + ".world", c.world);
        data.set("crates." + id + ".x", x);
        data.set("crates." + id + ".y", y);
        data.set("crates." + id + ".z", z);
        data.set("crates." + id + ".yaw", yaw);
        saveFile();

        spawn(c, new Location(loc.getWorld(), x, y, z, yaw, 0f));
        return true;
    }

    public boolean remove(String id) {
        Crate c = crates.remove(id);
        if (c == null) return false;
        despawn(c);
        data.set("crates." + id, null);
        saveFile();
        return true;
    }

    public Set<String> ids() {
        return Collections.unmodifiableSet(crates.keySet());
    }

    public String idOf(Entity entity) {
        if (entity == null) return null;
        return entity.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    private void saveFile() {
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("crates.yml kaydedilemedi: " + e.getMessage());
        }
    }

    private void spawn(Crate c, Location base) {
        despawn(c);
        World w = base.getWorld();
        if (w == null) return;

        c.parts.clear();
        c.parts.addAll(blueprint());
        Quaternionf rotY = new Quaternionf().rotateY((float) Math.toRadians(-c.yaw));

        for (Part p : c.parts) {
            Vector3f t = new Vector3f(p.min);
            rotY.transform(t);
            BlockDisplay bd = w.spawn(base, BlockDisplay.class, e -> {
                e.setBlock(p.mat.createBlockData());
                e.setPersistent(false);
                e.setTeleportDuration(2);
                e.setInterpolationDuration(2);
                if (p.glow) {
                    e.setBrightness(new Display.Brightness(15, 15));
                }
                e.setTransformation(new Transformation(t, new Quaternionf(rotY), new Vector3f(p.size), new Quaternionf()));
                e.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.id);
            });
            p.entity = bd;
        }

        // Üstte dönen kristal
        Location gemLoc = base.clone().add(0, 1.35, 0);
        c.gem = w.spawn(gemLoc, BlockDisplay.class, e -> {
            e.setBlock(Material.AMETHYST_CLUSTER.createBlockData());
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setInterpolationDuration(2);
            e.setTransformation(new Transformation(
                    new Vector3f(-0.16f, -0.16f, -0.16f),
                    new Quaternionf(),
                    new Vector3f(0.32f, 0.32f, 0.32f),
                    new Quaternionf()
            ));
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.id);
        });

        // Etrafında dönen 3 küçük altın/parlak küre
        c.orbs.clear();
        Material[] orbMats = {Material.GOLD_BLOCK, Material.DIAMOND_BLOCK, Material.AMETHYST_BLOCK};
        for (Material om : orbMats) {
            BlockDisplay orb = w.spawn(base.clone().add(0, 1.0, 0), BlockDisplay.class, e -> {
                e.setBlock(om.createBlockData());
                e.setPersistent(false);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setInterpolationDuration(2);
                e.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.id);
            });
            c.orbs.add(orb);
        }

        // Sağ tık için görünmez Interaction hitbox
        c.hit = w.spawn(base, Interaction.class, e -> {
            e.setInteractionWidth(1.4f);
            e.setInteractionHeight(1.35f);
            e.setResponsive(true);
            e.setPersistent(false);
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.id);
        });

        // Hologram
        double holoY = plugin.getConfig().getDouble("crate.hologram-height", 1.85);
        c.text = w.spawn(base.clone().add(0, holoY, 0), TextDisplay.class, e -> {
            e.setBillboard(Display.Billboard.CENTER);
            e.setSeeThrough(false);
            e.setShadowed(true);
            e.setPersistent(false);
            e.setText(hologramText());
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, c.id);
        });
    }

    private void despawn(Crate c) {
        if (c.hit != null && c.hit.isValid()) c.hit.remove();
        if (c.text != null && c.text.isValid()) c.text.remove();
        if (c.gem != null && c.gem.isValid()) c.gem.remove();
        for (BlockDisplay o : c.orbs) {
            if (o != null && o.isValid()) o.remove();
        }
        c.orbs.clear();
        for (Part p : c.parts) {
            if (p.entity != null && p.entity.isValid()) p.entity.remove();
        }
        c.parts.clear();
    }

    private String hologramText() {
        int cost = plugin.getConfig().getInt("crate.cost", 50);
        List<String> lines = plugin.getConfig().getStringList("crate.hologram");
        if (lines.isEmpty()) {
            lines = List.of("&6&lKOZMETİK KASASI", "&7Sağ tıkla ve rastgele kozmetik aç!", "&eFiyat: &6%cost% Coin");
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(color(lines.get(i).replace("%cost%", String.valueOf(cost))));
        }
        return sb.toString();
    }

    private void tickAll() {
        tick++;
        float angle = (tick * 0.08f);
        for (Crate c : crates.values()) {
            World w = Bukkit.getWorld(c.world);
            if (w == null) continue;
            if (c.hit == null || !c.hit.isValid()) {
                spawn(c, new Location(w, c.x, c.y, c.z, c.yaw, 0f));
                continue;
            }

            // Dönen üst kristal
            if (c.gem != null && c.gem.isValid()) {
                float hover = (float) Math.sin(angle * 1.4f) * 0.08f;
                Quaternionf q = new Quaternionf().rotateY(angle).rotateX(0.25f);
                Vector3f t = new Vector3f(-0.16f, hover - 0.16f, -0.16f);
                c.gem.setInterpolationDelay(0);
                c.gem.setTransformation(new Transformation(t, q, new Vector3f(0.32f, 0.32f, 0.32f), new Quaternionf()));
            }

            // Etrafında dönen küçük küreler
            for (int i = 0; i < c.orbs.size(); i++) {
                BlockDisplay orb = c.orbs.get(i);
                if (orb == null || !orb.isValid()) continue;
                float a = angle + (i * (float) (Math.PI * 2.0 / c.orbs.size()));
                float ox = (float) Math.cos(a) * 0.92f - 0.08f;
                float oz = (float) Math.sin(a) * 0.92f - 0.08f;
                float oy = (float) Math.sin(a * 2f) * 0.18f;
                Quaternionf q = new Quaternionf().rotateY(a * 2f).rotateX(a);
                orb.setInterpolationDelay(0);
                orb.setTransformation(new Transformation(
                        new Vector3f(ox, oy, oz),
                        q,
                        new Vector3f(0.16f, 0.16f, 0.16f),
                        new Quaternionf()
                ));
            }

            // Kapak açılma animasyonu
            if (c.openTicks > 0) {
                c.openTicks--;
                float progress = (c.openTicks > 10) ? Math.min(1f, (25 - c.openTicks) / 8f) : (c.openTicks / 10f);
                float lidAngle = -progress * (float) Math.toRadians(58.0);
                applyLid(c, lidAngle);
                if (c.openTicks % 3 == 0) {
                    w.spawnParticle(Particle.END_ROD, c.x, c.y + 1.0, c.z, 3, 0.35, 0.25, 0.35, 0.02);
                }
            } else {
                applyLid(c, 0f);
            }

            if (tick % 10 == 0 && c.text != null && c.text.isValid()) {
                c.text.setText(hologramText());
            }
        }
    }

    private void applyLid(Crate c, float lidAngle) {
        Quaternionf rotY = new Quaternionf().rotateY((float) Math.toRadians(-c.yaw));
        Quaternionf lidRot = new Quaternionf().rotateX(lidAngle);
        Vector3f pivot = new Vector3f(0f, 0.72f, -0.40f); // arka menteşe

        for (Part p : c.parts) {
            if (!p.lid || p.entity == null || !p.entity.isValid()) continue;
            Vector3f rel = new Vector3f(p.min).sub(pivot);
            lidRot.transform(rel);
            rel.add(pivot);
            rotY.transform(rel);

            Quaternionf totalQ = new Quaternionf(rotY).mul(lidRot);
            p.entity.setInterpolationDelay(0);
            p.entity.setTransformation(new Transformation(rel, totalQ, new Vector3f(p.size), new Quaternionf()));
        }
    }

    public void handleOpen(Player player, String crateId) {
        Crate c = crates.get(crateId);
        if (c == null) return;

        // Çift tıklama koruması
        String ck = player.getUniqueId().toString();
        long now = System.currentTimeMillis();
        if (now - cooldowns.getOrDefault(ck, 0L) < 1500L) return;
        cooldowns.put(ck, now);

        if (!plugin.getAuth().isLoggedIn(player.getUniqueId())) {
            player.sendMessage(color(plugin.getConfig().getString("crate.messages.need-login", "&cÖnce giriş yapmalısın!")));
            return;
        }

        List<KozmetikBridge.Entry> all = bridge.getAllCosmetics();
        if (all.isEmpty()) {
            player.sendMessage(color(plugin.getConfig().getString("crate.messages.no-cosmetics",
                    "&cKozmetik eklentisi bulunamadı veya kozmetik listesi boş!")));
            return;
        }

        int cost = Math.max(0, plugin.getConfig().getInt("crate.cost", 50));
        int current = plugin.getCoins().getCoins(player.getUniqueId());
        if (current < cost) {
            String msg = plugin.getConfig().getString("crate.messages.not-enough",
                            "&cYeterli coinin yok! Gereken: &e%cost% &7(Sende: &e%coins%&7)")
                    .replace("%cost%", String.valueOf(cost))
                    .replace("%coins%", String.valueOf(current));
            player.sendMessage(color(msg));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }

        if (!plugin.getCoins().takeCoins(player.getUniqueId(), cost)) {
            return;
        }

        // Animasyonu başlat
        c.openTicks = 25;
        World w = Bukkit.getWorld(c.world);
        if (w != null) {
            w.playSound(new Location(w, c.x, c.y + 0.8, c.z), Sound.BLOCK_CHEST_OPEN, 1f, 1.15f);
            w.spawnParticle(Particle.TOTEM_OF_UNDYING, c.x, c.y + 1.1, c.z, 25, 0.4, 0.4, 0.4, 0.15);
        }

        player.sendMessage(color(plugin.getConfig().getString("crate.messages.opening", "&eKasa açılıyor...")));

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;

            KozmetikBridge.Entry prize = rollWeighted(all);
            boolean newlyGranted = bridge.grantCosmetic(player, prize.id());

            if (newlyGranted) {
                String msg = plugin.getConfig().getString("crate.messages.won",
                                "&aTebrikler! &f%name% &7(%tier%&7) &akazandın!")
                        .replace("%name%", prize.name())
                        .replace("%tier%", prize.tierLabel());
                player.sendMessage(color(msg));
                player.sendTitle(color("&6&lKOZMETİK KAZANDIN!"), color(prize.tierLabel() + " &f" + prize.name()), 10, 50, 15);
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
            } else {
                int refund = Math.max(0, plugin.getConfig().getInt("crate.duplicate-refund", 15));
                plugin.getCoins().addCoins(player.getUniqueId(), refund);
                String msg = plugin.getConfig().getString("crate.messages.duplicate",
                                "&eZaten sende vardı: &f%name%&e! &6+%refund% Coin &eiade edildi.")
                        .replace("%name%", prize.name())
                        .replace("%tier%", prize.tierLabel())
                        .replace("%refund%", String.valueOf(refund));
                player.sendMessage(color(msg));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.0f);
            }
        }, 20L);
    }

    private KozmetikBridge.Entry rollWeighted(List<KozmetikBridge.Entry> all) {
        Map<Integer, List<KozmetikBridge.Entry>> byTier = new HashMap<>();
        for (KozmetikBridge.Entry e : all) {
            byTier.computeIfAbsent(e.tier(), k -> new ArrayList<>()).add(e);
        }

        int[] weights = {
                Math.max(0, plugin.getConfig().getInt("crate.chances.common", 50)),
                Math.max(0, plugin.getConfig().getInt("crate.chances.rare", 28)),
                Math.max(0, plugin.getConfig().getInt("crate.chances.epic", 14)),
                Math.max(0, plugin.getConfig().getInt("crate.chances.legendary", 6)),
                Math.max(0, plugin.getConfig().getInt("crate.chances.mythic", 2))
        };

        int total = 0;
        for (int t = 0; t < weights.length; t++) {
            if (byTier.containsKey(t) && !byTier.get(t).isEmpty()) {
                total += weights[t];
            }
        }

        Random rng = ThreadLocalRandom.current();
        if (total <= 0) {
            return all.get(rng.nextInt(all.size()));
        }

        int r = rng.nextInt(total);
        int acc = 0;
        for (int t = 0; t < weights.length; t++) {
            List<KozmetikBridge.Entry> bucket = byTier.get(t);
            if (bucket == null || bucket.isEmpty() || weights[t] <= 0) continue;
            acc += weights[t];
            if (r < acc) {
                return bucket.get(rng.nextInt(bucket.size()));
            }
        }
        return all.get(rng.nextInt(all.size()));
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
