package me.lobi.kozmetik;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Kozmetik-2.0.jar içindeki me.kozmetik.Cos ve me.kozmetik.Kozmetik sınıflarına
 * reflection ile doğrudan bağlanır. Kozmetik plugininde ek API olmasa bile
 * var olan tüm kozmetikleri (ALL) ve sahiplik listesini (data.yml) okur/yazar.
 */
public class KozmetikBridge {

    public record Entry(String id, String name, int tier, String tierLabel) {}

    public boolean isAvailable() {
        Plugin kz = Bukkit.getPluginManager().getPlugin("Kozmetik");
        return kz != null && kz.isEnabled();
    }

    @SuppressWarnings("unchecked")
    public List<Entry> getAllCosmetics() {
        List<Entry> list = new ArrayList<>();
        Plugin kz = Bukkit.getPluginManager().getPlugin("Kozmetik");
        if (kz == null || !kz.isEnabled()) return list;

        try {
            ClassLoader cl = kz.getClass().getClassLoader();
            Class<?> cosCls = Class.forName("me.kozmetik.Cos", true, cl);
            Field allField = cosCls.getDeclaredField("ALL");
            allField.setAccessible(true);
            Field tierNamesField = cosCls.getDeclaredField("TIER");
            tierNamesField.setAccessible(true);
            String[] tierNames = (String[]) tierNamesField.get(null);

            Field idF = cosCls.getDeclaredField("id");
            Field nameF = cosCls.getDeclaredField("name");
            Field tierF = cosCls.getDeclaredField("tier");
            idF.setAccessible(true);
            nameF.setAccessible(true);
            tierF.setAccessible(true);

            List<?> all = (List<?>) allField.get(null);
            for (Object obj : all) {
                String id = (String) idF.get(obj);
                String name = (String) nameF.get(obj);
                int tier = tierF.getInt(obj);
                String tierLabel = (tier >= 0 && tier < tierNames.length) ? tierNames[tier] : "§7Sıradan";
                list.add(new Entry(id, name, tier, tierLabel));
            }
        } catch (Throwable t) {
            Bukkit.getLogger().warning("[LobiPlugin] Kozmetik listesi okunamadı: " + t.getMessage());
        }
        return list;
    }

    /**
     * Oyuncuya kozmetiği verir.
     * @return true: yeni kazanıldı, false: zaten sahipti
     */
    public boolean grantCosmetic(Player player, String cosId) {
        Plugin kz = Bukkit.getPluginManager().getPlugin("Kozmetik");
        if (kz == null || !kz.isEnabled()) return false;

        try {
            Class<?> kzCls = kz.getClass();
            Field dataField = kzCls.getDeclaredField("data");
            dataField.setAccessible(true);
            YamlConfiguration data = (YamlConfiguration) dataField.get(kz);

            Method keyMethod = kzCls.getDeclaredMethod("key", Player.class);
            keyMethod.setAccessible(true);
            String path = keyMethod.invoke(kz, player) + ".owned";

            List<String> owned = new ArrayList<>(data.getStringList(path));
            if (owned.contains(cosId)) {
                return false;
            }
            owned.add(cosId);
            data.set(path, owned);

            Method saveMethod = kzCls.getDeclaredMethod("save");
            saveMethod.setAccessible(true);
            saveMethod.invoke(kz);
            return true;
        } catch (Throwable t) {
            Bukkit.getLogger().warning("[LobiPlugin] Kozmetik verilemedi: " + t.getMessage());
            return false;
        }
    }
}
