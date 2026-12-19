package me.lobi;

import org.bukkit.configuration.file.YamlConfiguration;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class AuthManager {

    private final LobiPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Set<UUID> loggedIn = new HashSet<>();

    public AuthManager(LobiPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public boolean isRegistered(UUID uuid) {
        return data.contains("players." + uuid + ".hash");
    }

    public boolean isLoggedIn(UUID uuid) {
        return loggedIn.contains(uuid);
    }

    public void setLoggedIn(UUID uuid, boolean state) {
        if (state) loggedIn.add(uuid);
        else loggedIn.remove(uuid);
    }

    public void register(UUID uuid, String name, String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String hashed = hash(password, salt);
        data.set("players." + uuid + ".name", name);
        data.set("players." + uuid + ".salt", Base64.getEncoder().encodeToString(salt));
        data.set("players." + uuid + ".hash", hashed);
        save();
    }

    public boolean checkPassword(UUID uuid, String password) {
        String saltB64 = data.getString("players." + uuid + ".salt");
        String storedHash = data.getString("players." + uuid + ".hash");
        if (saltB64 == null || storedHash == null) return false;
        byte[] salt = Base64.getDecoder().decode(saltB64);
        return storedHash.equals(hash(password, salt));
    }

    private String hash(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 65536, 256);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return Base64.getEncoder().encodeToString(skf.generateSecret(spec).getEncoded());
        } catch (Exception e) {
            throw new RuntimeException("Şifre hashlenemedi", e);
        }
    }

    public void save() {
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("players.yml kaydedilemedi: " + e.getMessage());
        }
    }
}
