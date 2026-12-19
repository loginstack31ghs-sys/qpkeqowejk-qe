# LobiPlugin (v1.1.0) — Coin, Scoreboard & Kozmetik Kasası

Minecraft 1.21 (Spigot/Paper) için lobi eklentisi genişletmesi.

## Özellikler
- **Yavaş Zaman Bazlı Coin Sistemi (`CoinManager`):** Oyuncular sunucuda zaman geçirdikçe yavaşça coin kazanır (varsayılan: 5 dakikada 1 coin, `config.yml` üzerinden ayarlanabilir).
- **Lobiye Özel Scoreboard (`LobbyScoreboard`):** Sadece `lobi` dünyasında sağda görünür; `%coin%` (ve `%coins%`) yer tutucusunu destekler.
- **Lobiye Özel `/kozmetik` Kısıtlaması (`KozmetikGuardListener`):** `/kozmetik`, `/kozmetikler` ve `/kz` komutları lobi dışındaki dünyalarda engellenir.
- **BlockDisplay Kozmetik Kasası (`CrateManager` & `CrateListener`):** `/kozmetik sandik` (veya `/kozmetik sandık`) komutuyla bulunduğun yere Blockbench tarzı animasyonlu sandık koyulur. Sağ tıklandığında coin ile `Kozmetik-2.0` eklentisindeki kozmetikler ağırlıklı ihtimalle rastgele açılır.
- **GitHub Actions Otomatik Build:** Depoya push attığında `.github/workflows/build.yml` Java 21 + Maven ile `LobiPlugin-1.1.0.jar` çıktısını otomatik derleyip **Artifacts** altında indirilebilir yapar.

## Kurulum & Derleme
1. Bu ZIP içindeki dosyaları GitHub deposuna yükle.
2. Mevcut `LobiPlugin` kaynak dosyalarını (`LobiPlugin.java`, `Auth*.java`, `LobbyListener.java`, `npc/*.java`) `src/main/java/me/lobi/` içine ekle ve `KURULUM.md` içindeki 3 satırlık bağlantıyı `LobiPlugin.java`'ya yapıştır.
3. GitHub'da **Actions** sekmesine gir → **Build LobiPlugin JAR** çalışsın → bitince **Artifacts → LobiPlugin-jar** kısmından `.jar` dosyasını indir.

## Komutlar
- `/coin` — Coin bakiyesi ve sonraki coin için kalan süre
- `/coin ver|al|ayarla <oyuncu> <miktar>` — Admin coin yönetimi (`lobi.coin.admin`)
- `/kozmetik sandik` — Bulunduğun yere kozmetik kasasını otomatik yerleştir (`lobi.crate`)
- `/kozmetik sandik sil <id>` — Kasayı kaldır
- `/kozmetik sandik liste` — Kurulu kasaları listele
- `/kozmetik sandik yenile` — Kasaları yenile
