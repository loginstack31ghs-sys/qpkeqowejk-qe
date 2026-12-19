# LobiPlugin + Kozmetik 2.0 Entegrasyon Rehberi

Bu paket; **yavaş zaman bazlı coin sistemi**, **sadece lobi scoreboard'ında coin göstergesi**, **lobiye özel `/kozmetik` kısıtlaması** ve **`/kozmetik sandik` ile otomatik koyulan BlockDisplay (Blockbench tarzı) kozmetik kasası** kodlarını içerir.

## 1. Mevcut `LobiPlugin.java` İçine Eklenecek Satırlar
Elinizdeki `LobiPlugin.java` kaynağına şu 3 satırı ekleyip `src/main/java/me/lobi/` içine koyun:

```java
// Alanlar (fields):
private me.lobi.coin.CoinManager coins;
private me.lobi.crate.CrateManager crates;

// onEnable() içine:
me.lobi.kozmetik.KozmetikBridge bridge = new me.lobi.kozmetik.KozmetikBridge();
this.coins = new me.lobi.coin.CoinManager(this);
this.coins.start();
if (getCommand("coin") != null) {
    getCommand("coin").setExecutor(this.coins);
}

this.crates = new me.lobi.crate.CrateManager(this, bridge);
this.crates.start();

Bukkit.getPluginManager().registerEvents(new me.lobi.crate.CrateListener(this.crates), this);
Bukkit.getPluginManager().registerEvents(new me.lobi.kozmetik.KozmetikGuardListener(this, this.crates), this);

// onDisable() içine:
if (this.coins != null) this.coins.stop();
if (this.crates != null) this.crates.stop();

// /lobi reload içine:
if (this.crates != null) this.crates.reload();

// Getter metodu (LobbyScoreboard, CrateManager ve Kozmetik-2.0 için):
public me.lobi.coin.CoinManager getCoins() {
    return this.coins;
}
```

## 2. `Kozmetik-2.0` Coin Bağlantısı (SkillPvP Yerine LobiPlugin)
Mevcut `Kozmetik-2.0.jar` içinde `coins(Player)` ve `take(Player, int)` metotları `SkillPvP` eklentisini arıyordu. `Kozmetik.java` içinde o iki metodu `LobiPlugin`'e bağlamak için:

```java
private me.lobi.coin.CoinManager lobiCoins() {
    org.bukkit.plugin.Plugin p = org.bukkit.Bukkit.getPluginManager().getPlugin("LobiPlugin");
    if (p == null || !p.isEnabled()) return null;
    try {
        return (me.lobi.coin.CoinManager) p.getClass().getMethod("getCoins").invoke(p);
    } catch (Exception e) {
        return null;
    }
}

private int coins(org.bukkit.entity.Player p) {
    me.lobi.coin.CoinManager cm = lobiCoins();
    return cm != null ? cm.getCoins(p.getUniqueId()) : 0;
}

private boolean take(org.bukkit.entity.Player p, int amount) {
    me.lobi.coin.CoinManager cm = lobiCoins();
    return cm != null && cm.takeCoins(p.getUniqueId(), amount);
}
```

## 3. Derleme (JAR Oluşturma)
Bilgisayarınızda **Java 21** ve **Maven** kuruluysa bu klasörde:
```bash
mvn clean package
```
Çıktı `target/LobiPlugin-1.1.0.jar` olarak oluşur.

## 4. Kullanılan Komutlar
- `/coin` → Oyuncunun coin bakiyesi ve sonraki coin için kalan süre
- `/coin ver|al|ayarla <oyuncu> <miktar>` → Admin coin yönetimi (`lobi.coin.admin`)
- `/kozmetik` → Sadece `lobi` dünyasında açılır (diğer dünyalarda engellenir)
- `/kozmetik sandik` (veya `/kozmetik sandık`) → Bulunduğun yere BlockDisplay kozmetik kasasını otomatik koyar (`lobi.crate`)
- `/kozmetik sandik sil <id>` → Kasayı kaldırır
- `/kozmetik sandik liste` → Kurulu kasaları listeler
- `/kozmetik sandik yenile` → Kasaları yeniden yükler
