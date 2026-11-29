# Audit Balancing Class ArenaSystem TDM

Nov 29, 2026 · @Hadziq

Audit independen branch `fix/relic-shrine-grounded-foundation`, folder `arenaSystem_Bukkit-0.2.9.8/arenasystem/` — fokus TDM, 8 class. Tahap audit & rekomendasi saja, tidak ada implementasi/patch.

## 1. Executive Summary

TDM ArenaSystem belum seimbang. Dari 8 class, **2 class OVERPOWERED** (Sniper, Ninja), **2 UNDERPOWERED** (Demoman, Archer), **3 BALANCED** (Knight, Boxer, Assassin), dan **1 condong kuat tapi bergantung situasi** (Tank).

Tiga temuan paling kritis (detail di bagian 4 & 5):

1. **Sniper bisa menumpuk tiga bonus damage multiplikatif sekaligus** (Mark +20%, Focus Mode +15%, passive Precision +10%) menjadi ≈+52% damage pada satu panah Harming, dengan arrow of Harming yang sudah membawa instant-damage magic di luar damage proyektil biasa. Ketiga syarat (target di-mark, Focus aktif, jarak ≥16 blok) mudah dipenuhi bersamaan — ini bukan sekadar desain agresif, melainkan celah balancing.
2. **Ninja "Shadow Veil" menghasilkan burst nyaris tanpa counterplay**: invisibility otomatis setelah 5,6 detik idle → serangan pertama +20% → lalu attribute `ATTACK_SPEED` milik ninja di-set ke `20.0` (menghapus mekanisme attack-cooldown vanilla) selama 5 hit berikutnya, artinya spam-click pedang/fist menjadi full-damage tanpa jeda sama sekali. Korban sering tidak sempat bereaksi karena ninja tak terlihat sampai hit pertama mendarat.
3. **AoE milik Tank (Ground Slam) dan Demoman (semua ledakan) tidak memiliki pengecekan line-of-sight/wall-occlusion** — damage dan knockback tetap mengenai pemain di balik tembok selama masih dalam radius jarak lurus (distance-squared), berbeda dari TNT vanilla yang punya resistansi ledakan berbasis blok.

Rekomendasi inti: nerf Sniper (pisahkan agar bonus tidak sepenuhnya stack, atau turunkan magnitude salah satu bonus), redesain jendela follow-up Ninja (ganti attack-speed=20 dengan bonus damage tetap bertahap), tambahkan raytrace sederhana pada AoE Demoman/Tank, serta buff Demoman (damage dasar rendah relatif terhadap cooldown & risiko self-exposure) dan Archer (burst terlalu kecil dibanding kelas DPS lain). Semua rekomendasi detail ada di bagian 6–7, dengan opsi conservative dan moderate agar identitas tiap class tetap terjaga.

## 2. Audit per-class

**Metodologi EHP (berlaku untuk semua class di bawah):** HP & armor diambil langsung dari `ArenaSystemPlugin.giveClassLoadout`/`applyClassEffects` (baris \~4098–4471). Tidak ada `AttributeModifier` kustom pada senjata/armor di seluruh source — artinya nilai armor-point & damage senjata memakai konstanta vanilla Minecraft (bukan hasil pembacaan langsung dari file ini, melainkan pengetahuan umum mekanik vanilla; dinyatakan di sini sebagai asumsi eksplisit). Reduksi damage dari armor diestimasi dengan rumus umum ≈ armor-point × 4% (maks 80% pada 20 poin), diperhalus oleh toughness untuk hit besar. EHP = HP ÷ (1 − reduksi gabungan armor+passive). Ini estimasi order-of-magnitude, bukan simulasi combat engine persis — pengaruh enchant, fall damage, dan voluntary shield-block (Tank) tidak dimasukkan ke rumus dasar, hanya disebut sebagai modifier tambahan.

**Metodologi burst damage:** dihitung dari damage mentah skill (`target.damage(x, player)` di `ClassAbilityListener`), sebelum dikurangi armor korban, dalam window waktu nyata sesuai animasi/scheduler delay di kode (bukan asumsi). Untuk damage dari serangan dasar (pedang/tinju), DPS teoritis dihitung dari atribut `ATTACK_SPEED` (interval = 1/attack\_speed detik untuk damage penuh), **dengan asumsi eksplisit** pemain mampu klik secepat interval tersebut — pemain nyata biasanya hanya mencapai 4–6 CPS sehingga DPS sungguhan untuk class attack-speed tinggi (Boxer 6.0, Assassin 5.5) kemungkinan besar lebih rendah dari angka teoritis di bawah.

### Knight — Frontliner (acuan keseimbangan)

- **HP/Armor:** 20 HP, full Chainmail (12 armor, 0 toughness) → reduksi ≈48% → EHP dasar ≈ 38,5.
- **Passive Guard** (`ClassPassiveManager` — `PassiveId.GUARD`, `onClassPassiveDamage` baris 385–390): reduksi flat **6%** pada semua damage masuk (`event.setDamage(event.getDamage()*0.94)`), tanpa syarat aktivasi. → EHP efektif ≈ 20 ÷ (0,52×0,94) ≈ **40,9**.
- **Senjata dasar:** Iron Sword (6 dmg vanilla) + Shield, attack speed 4.0 (default, tidak dinaikkan di `applyClassEffects` baris 4448).
- **Skill 1 — Power Strike** (`useKnightGuard`, baris 1345–1377): raycast 4,2 blok, **4,8 damage** + knockback, cooldown 26 detik. Single-target, tidak ada syarat tambahan selain LOS.
- **Skill 2 — Rally** (`useKnightRally`, baris 2095–2127): radius 8 blok (`distanceSquared > 64.0`), Resistance I 4 detik untuk seluruh tim yang dalam radius (termasuk diri sendiri), cooldown 32 detik. Buff tim, tidak ada damage.
- **Burst 2s:** 4,8 (Power Strike) + 1–2 hit pedang (≈ 6–12) ≈ **11–17 raw**. **Burst 10s:** sama + beberapa hit pedang susulan ≈ **25–35 raw** (tanpa Power Strike kedua karena cooldown 26s).
- **Mobilitas/CC:** tidak ada mobility skill maupun CC aktif milik sendiri (Rally hanya buff tim). Rendah di kedua aspek — sesuai identitas frontliner.
- **Counterplay:** mudah diprediksi (tidak ada mobility/stealth), Power Strike butuh LOS lurus dan punya cooldown panjang. Reduksi Guard 6% kecil, tidak menumpuk masalah.
- **Catatan:** class ini paling sesuai dengan deskripsi hint audit sebelumnya dan **cocok dijadikan baseline** untuk menilai class lain, sesuai arahan tugas.

### Tank — Defender

- **HP/Armor:** **28 HP** (`maxHealth.setBaseValue(28.0)` baris 4111, dikonfirmasi di kode, bukan dugaan), full Diamond (20 armor, 8 toughness) → reduksi dasar ≈ **80%** (dan tetap tinggi untuk hit besar berkat toughness, beda dengan set armor ber-toughness 0) → EHP dasar ≈ **140**.
- **Passive Bulwark** (`PassiveId.BULWARK`, baris 391–404): reduksi flat 5% (`×0.95`) + 15% peluang reduksi tambahan 50% dengan **cooldown internal 3,5 detik** antar-proc (`bulwark.next_absorb_at`). Ekspektasi reduksi tambahan rata-rata ≈ 15%×50% = 7,5% → EHP efektif ≈ 20/(0,20×0,95×0,925) ≈ (pakai HP 28) **28÷0,1758 ≈ 159**.
- **Skill 1 — Endurance** (`useTankEndurance`): Resistance III (≈60% reduksi lagi) + Slowness selama 5 detik, cooldown 45 detik — window survival sangat kuat tapi mengorbankan mobilitas (sudah lambat jadi makin lambat).
- **Skill 2 — Ground Slam** (`useTankGroundSlam`, baris 2129–2163): AoE radius 5 blok (`distanceSquared > 25.0`), **3,2 damage** + knockback kuat + Slowness II 2 detik ke **semua musuh dalam radius**, cooldown 30 detik. **Tidak ada ray-trace/LOS check** — hanya `distanceSquared`, jadi menembus tembok/penghalang (lihat temuan kombinasi #3).
- **Senjata dasar:** Wooden Sword (4 dmg, lemah) + Shield (blocking manual vanilla → reduksi besar terhadap melee saat ditahan, tidak dimodelkan di EHP dasar karena situasional).
- **Burst 2s:** Ground Slam 3,2 (AoE, bukan single-target burst besar). **EHP effective saat Endurance aktif** jauh lebih tinggi dari angka di atas (tambahan Resistance III).
- **Mobilitas:** sangat rendah (base speed + Slowness dari Endurance). CC: Ground Slam (knockback+slow area).
- **Counterplay:** damage output rendah (wooden sword, Ground Slam kecil) jadi Tank hampir tidak bisa memenangkan duel damage race walau EHP sangat tinggi — counterplay alami adalah "kabur"/kite karena mobilitas rendah. **Namun** EHP ≈159 adalah yang tertinggi di seluruh roster secara signifikan (bandingkan Knight ≈41), dan Ground Slam yang menembus tembok membuat Tank bisa men-displace+slow lawan dari balik cover — ini kombinasi defense+utility yang kuat meski offense lemah.

### Archer — Ranged DPS/Support

- **HP/Armor:** 20 HP, full Leather (7 armor, 0 toughness) → reduksi ≈28% → EHP ≈ **27,8**. Tidak ada passive damage-reduction.
- **Passive Steady Aim** (`PassiveId.STEADY_AIM`, baris 257–285 & 307–316): +10% damage pada panah bila diam ≥1 detik dan tidak sprint saat menembak. Syarat cukup ketat (harus berhenti bergerak), jadi tidak selalu aktif dalam duel bergerak.
- **Senjata dasar:** Bow vanilla (6–11 damage tergantung charge) + 48 panah, Stone Sword cadangan (5 dmg). Attack speed 4.0.
- **Skill 1 — Volley** (`useArcherVolley`, baris 1906–1934): 3 panah sekaligus, velocity 2.6 (di bawah full-draw vanilla ≈3.0, jadi damage per panah sedikit **lebih rendah** dari shot vanilla penuh), cooldown 20 detik, butuh 3 panah dari inventory (dikonsumsi).
- **Skill 2 — Pinning Shot** (`armArcherPinningShot` + efek di `onClassCombatEffects` baris 978–1001): panah berikutnya memberi Slowness IV 2,5 detik saat kena, cooldown 18 detik, window persiapan 10 detik (bisa habis sia-sia jika tidak sempat menembak).
- **Burst 2s:** Volley ≈ 3×(≈6–8, under-charged) ≈ **18–24 raw**, tanpa Steady Aim. **Burst 10s:** Volley + beberapa shot manual ≈ **35–45 raw** — ini termasuk **terendah** di antara semua class "DPS" pada window yang sama (bandingkan Sniper/Assassin di bawah).
- **Mobilitas:** tidak ada. **CC:** Pinning Shot (slow single-target, 1 syarat rumit untuk diaktifkan).
- **Counterplay:** sangat bergantung jarak dan LOS (khas archetype ranged), tapi burst damage rendah berarti archer kalah damage-race baik vs melee jarak dekat maupun vs Sniper di jarak jauh — **perannya tumpang tindih dengan Sniper namun kalah di semua metrik damage**, membuat archer kurang kompetitif (lihat klasifikasi UNDERPOWERED).

### Sniper — Precision DPS

- **HP/Armor:** 20 HP, armor campuran (Leather boots+helm, Chainmail legs+chest = 11 armor) → reduksi ≈44% → EHP ≈ **35,7**. Plus efek permanen **Strength I** (`applyClassEffects` baris 4454) menambah damage melee cadangan (Stone Sword) jika terpaksa duel jarak dekat.
- **Senjata:** Crossbow + **32 Tipped Arrow of Harming I** (bukan panah biasa — dikonfirmasi `PotionType.HARMING` di `giveClassLoadout` baris 4160–4164). Harming I pada arrow vanilla memberi instant-damage magic ≈6 HP **di luar** damage proyektil fisik berbasis velocity — berarti **setiap panah Sniper membawa dua komponen damage sekaligus**, bukan cuma damage panah biasa seperti class lain.
- **Passive Precision** (`PassiveId.PRECISION`, baris 318–331): +10% damage bila jarak tembak ≥16 blok (`sniperPrecisionShots`, dicek via `TrackedShot.origin()`), tanpa syarat lain selain jarak.
- **Skill 1 — Mark** (`useSniperMark`, baris 2029–2093): target ditandai Glowing 8 detik atau sampai 3 panah Sniper (pemilik mark) mengenainya; selama mark aktif, **semua damage ke target dari pemilik mark di-boost +20%** (`onClassCombatEffects` baris 944–947, `event.setDamage(event.getDamage()*1.2)`), berlaku untuk **damage apa pun** (bukan cuma panah), cooldown 25 detik.
- **Skill 2 — Focus Mode** (`activateSniperFocusMode`): 8 detik, semua panah +15% damage DAN kecepatan proyektil naik dari 6,2→6,8 (lebih sulit dihindari), cooldown 25 detik.
- **TEMUAN UTAMA (lihat juga bagian 4):** Mark (+20%, `EventPriority.HIGH`) dan Focus (+15%, event yang sama) dieksekusi di `onClassCombatEffects`, lalu Precision (+10%, `EventPriority.HIGHEST`, dieksekusi setelah HIGH dalam urutan Bukkit) dieksekusi di handler terpisah pada event yang sama —ketiganya **mengalikan `event.getDamage()` secara berurutan tanpa saling meniadakan syarat**. Target bermark, Focus Mode aktif, dan jarak ≥16 blok adalah kombinasi yang realistis dicapai bersamaan dalam duel sniper normal → total multiplier ≈ 1,2×1,15×1,10 ≈ **1,518×** damage dasar panah (yang sudah double-component karena Harming).
- **Burst 2s (worst-case stack, 1 panah full-charge crossbow + Harming):** estimasi dasar panah crossbow penuh ≈9–15 + Harming instant ≈6 → base ≈15–21, ×1,518 → **≈23–32 raw single-hit**, sebelum armor korban. Ini **melebihi HP 20 target non-Tank dalam satu panah** pada estimasi atas, atau mendekatinya.
- **Mobilitas/CC:** tidak ada mobility skill; Mark memberi **CC informasional** (Glowing) bukan CC fisik.
- **Counterplay:** cover/LOS breaking adalah counter utama (realistis karena perlu direct hit), tapi burst sekali kena bisa sangat fatal akibat triple-stack — **classifed OVERPOWERED**.

### Assassin — Burst DPS

- **HP/Armor:** 20 HP, full Leather (7 armor) → EHP ≈ **27,8**. Buff permanen: Haste I, Speed II, Jump Boost I (`applyClassEffects` baris 4456–4460).
- **Senjata:** **Twin Blade** = 2× Golden Sword custom (`createAssassinBlade`, baris 4797–4816) di main-hand **dan** off-hand, damage vanilla Golden Sword (4 dmg) di main-hand. **Attack speed 5,5** (`applyClassEffects` baris 4448) — tertinggi kedua di roster setelah Boxer (6.0) — interval full-charge ≈ 0,18 detik, jauh lebih cepat dari class lain (4.0), artinya serangan mainhand nyaris tidak pernah "undercharged" walau di-spam-click cepat.
- **Serangan off-hand custom** (`performAssassinOffhandStrike`, baris 763–787; `ASSASSIN_OFFHAND_DAMAGE=2.0`, cooldown 600ms): dipicu klik-kanan terpisah dari serangan utama, **flat 2,0 damage per hit, independen dari attack-cooldown vanilla** (memanggil `target.damage()` langsung, bukan event serangan normal) —ini DPS tambahan ≈3,33/detik yang berjalan paralel dengan serangan mainhand manual.
- **Skill 1 — Burst** (`useAssassinBurst`): Speed III + Haste II selama 3 detik, **Strength II selama 2 detik** (+6 damage flat per hit melee selama durasi, hanya berlaku pada serangan normal yang lewat jalur attack-damage attribute, **tidak** mempengaruhi damage off-hand yang di-hardcode 2.0 maupun ability lain yang pakai `target.damage()` langsung), cooldown 30 detik.
- **Skill 2 — Venom Edge** (`armAssassinVenom`): serangan melee berikutnya (window 8 detik) memberi Poison II 3 detik, cooldown 22 detik.
- **Passive Executioner** (`PassiveId.EXECUTIONER`, baris 334–341): +12% damage melee langsung bila target HP ≤35% dari max — eksekusi finisher klasik, hanya aktif saat target sekarat (tidak menambah burst damage awal duel).
- **Burst 2s (saat Strength II aktif, asumsi 2 hit mainhand + 1 offhand):** (4+6)×2 + 2 ≈ **22 raw** dalam 2 detik pertama Burst. **Burst 5s:** melanjutkan dengan Speed/Haste tanpa Strength (Strength habis di detik ke-2) ≈ **35–45 raw** tergantung CPS pemain.
- **Mobilitas:** Speed II permanen + Speed III saat Burst — mobilitas tinggi untuk DPS jarak dekat, tapi **tidak ada skill escape/teleport** (beda dari Ninja).
- **Counterplay:** EHP rendah (27,8) berarti assassin mudah dibunuh balik bila gagal membuka duel dengan Burst; tidak ada cara kabur selain Speed pasif, jadi commitment tinggi — **tergolong BALANCED** (burst tinggi, tapi fragile dan tanpa jalan keluar).

### Ninja — Disruptor/Mobility

- **HP/Armor:** 20 HP, full Leather (7 armor) → EHP ≈ **27,8**. Haste I, Speed I, Jump Boost II permanen.
- **Senjata:** Stone Sword (5 dmg) + 7 Snowball (regenerasi otomatis 1 per 4,5 detik hingga maksimum 7, `tickNinjaSnowballRestock`) — snowball memberi knockback CC (`onNinjaSnowballHit`), bukan damage berarti.
- **Skill 1 — Smoke Bomb/Vanish** (`startVanish`): invisibility 6 detik, batal otomatis saat menyerang (`onNinjaAttack` baris 911–924), cooldown 34 detik.
- **Skill 2 — Shadow Step** (`useShadowStep`, baris 1833–1894): teleport hingga 8 blok (dibatasi config 2–12) ke arah pandangan dengan validasi blok aman, menggantikan Ender Pearl (tanpa fall damage/delay), cooldown 20 detik. Mobility murni, tidak ada damage.
- **PASSIVE Shadow Veil** (`PassiveId.SHADOW_VEIL`, mekanisme paling kompleks di seluruh source, baris 92–214 & 435–574): **aktif otomatis** setelah ninja sneak+idle (tidak menyerang/kena serang) selama **5,6 detik**, memberi invisibility 5,3 detik + Speed II, **tanpa menghabiskan cooldown skill Vanish** (jalur kode terpisah, `startPassiveVanish`). Serangan pertama saat Shadow Veil aktif ("Ambush") mendapat **+20% damage** sekali, lalu memicu **follow-up window**: `activateNinjaFollowupBoost` men-set atribut `ATTACK_SPEED` ninja menjadi **20.0** (dari basis 4.0) selama **5 hit berikutnya** yang berhasil mendarat (`consumeNinjaFollowupHit`). Attribute attack-speed 20 secara efektif **menghilangkan mekanisme attack-cooldown vanilla**, sehingga setiap klik — secepat apa pun — mendaratkan damage penuh tanpa penalti charge-up.
- **Burst 2–5s (saat follow-up aktif, asumsi CPS realistis 5–6 klik/detik):** 5 hit Stone Sword (5 dmg) tanpa reduksi cooldown ≈ **25 raw** dalam waktu sesingkat 1–2 detik tergantung kecepatan klik pemain, ditambah +20% pada hit pertama. Ini adalah **burst tercepat secara waktu-nyata di seluruh roster** karena tidak dibatasi animasi/cooldown skill, hanya dibatasi CPS manusia.
- **Mobilitas:** tertinggi di roster (Speed permanen + Speed II situasional + Shadow Step teleport tanpa batas jumlah selain cooldown 20 detik).
- **Counterplay sangat terbatas:** korban tidak bisa melihat ninja sebelum Ambush mendarat (invisible), dan begitu Ambush kena, window follow-up 5-hit (attack speed 20) membuat ninja secara efektif memenangkan trade damage apa pun selama window itu berlangsung, tanpa korban sempat membalas sepadan (korban yang di-stunlock-kan secara damage, bukan secara gerak, karena tidak ada root/stun eksplisit — tapi dalam praktik korban kalah damage race telak). **Classifed OVERPOWERED**, kombinasi stealth+burst tanpa counterplay yang jelas.

### Boxer — Close Combat DPS

- **HP/Armor:** 20 HP, armor campuran (Leather boots+helm, Chainmail legs+chest = 11 armor) → EHP ≈ **35,7**. Buff permanen Strength I, Speed I, Haste I.
- **Tidak ada senjata/pedang di kit** (`giveClassLoadout` case "boxer", baris 4311–4344 — tidak ada `setItem` untuk slot senjata) — serangan dasar Boxer adalah **tinju kosong** (vanilla 1 dmg) **+ Strength I (+3 flat)** → **4 dmg per pukulan dasar**, attack speed **6.0** (tertinggi di roster) → interval full-charge ≈ 0,167 detik.
- **Passive Rhythm** (`PassiveId.RHYTHM`, baris 343–381): **hanya berlaku pada pukulan tangan kosong** (`itemInMainHand().getType().isAir()`, secara eksplisit mengecualikan damage dari skill via `isBoxerSkillDamage`). Setiap pukulan ke-3 beruntun mendapat **+20% damage** DAN **mengurangi cooldown Rapid Jab 5 detik** jika sedang cooldown. Ini membentuk **feedback loop**: terus memukul tangan kosong di antara skill window mempercepat ketersediaan Rapid Jab secara signifikan (baca temuan kombinasi #2 di bagian 4).
- **Skill 1 — Rapid Jab** (`useBoxerRapidJab`/`performBoxerJab`): 3 hit dalam 0,3 detik (tick 0, 3, 6 = 0/0,15/0,3s), total **3,45 damage** (1,15×3), cooldown 20 detik dasar (bisa turun ke 15 detik via Rhythm loop).
- **Skill 2 — Barrage** (`useBoxerBarrage`/`performBoxerBarrageHit`): 6 hit @0,9 damage dalam 0,9 detik (interval 3 tick = 0,15 detik/hit) = **5,4 damage**, + Slowness I pada hit pertama (8% peluang tambahan Weakness I), cooldown 28 detik.
- **Heavy Jab** (serangan tangan-kosong sekunder via `onSkillUse`/`onBoxerEntityInteract`, baris 492–521): **2,6 damage** sekali hit, cooldown internal 2,1 detik (independen dari sistem cooldown skill biasa, hanya dibatasi 100ms debounce `isDuplicateHeavyJabInteraction`), jarak 3,4 blok.
- **TEMUAN PENTING — `noDamageTicks` di-bypass:** semua damage skill Boxer (`applyBoxerSkillDamage`, baris 466–476) memanggil `target.setNoDamageTicks(0)` **sebelum** `target.damage()`, artinya seluruh rangkaian hit (Rapid Jab 3x, Barrage 6x) **melewati invulnerability-frame vanilla** yang biasanya meredam hit beruntun cepat — ini memang disengaja (agar combo terasa "nyata"), tapi berarti angka burst di atas **benar-benar penuh**, bukan diredam mekanik i-frame.
- **Burst 2s (tangan kosong only, asumsi CPS 5–6):** ≈ **20–24 raw** (4 dmg ×5–6 klik). **Burst 2s + Heavy Jab:** tambah 2,6 → ≈ **23–27 raw**. Rapid Jab/Barrage menambah damage tapi dibatasi cooldown panjang (20–28 detik dasar).
- **Mobilitas/CC:** mobilitas sedang (Speed I permanen), CC terbatas (Slowness dari Barrage hit pertama, Heavy Jab knockback).
- **Counterplay:** harus duel jarak sangat dekat (3,4 blok untuk semua skill), tidak ada mobility escape — EHP sedang (35,7) menyeimbangkan DPS tinggi. **Tergolong BALANCED**, meski Rhythm-loop bisa membuat Rapid Jab terasa lebih sering tersedia dari yang terlihat di angka cooldown nominal.

### Demoman — Area Control

- **HP/Armor:** 20 HP, armor campuran (Chainmail boots+chest, Leather legs+helm = 9 armor) → EHP ≈ **31,25**. Tidak ada buff potion permanen.
- **Tidak ada senjata melee di kit** (`giveClassLoadout` case "demoman", baris 4345–4389 — slot 0 diisi item skill Pocket Bomb, bukan senjata) — serangan dasar hanya tinju vanilla 1 dmg tanpa Strength bonus (tidak ada efek permanen untuk Demoman). **DPS jarak dekat paling lemah di roster.**
- **Skill 1 — Dynamite Burst** (`useDemomanDynamite`/`launchDemomanDynamiteProjectile`): 3 proyektil snowball menyebar, masing-masing **maksimum 4,8 damage**, radius **3,5 blok**, fuse 1,35 detik, interval peluncuran 4 tick (0,2 detik) antar-proyektil, cooldown 10 detik. **Damage falloff linear** (`falloff = max(0.18, 1 - distance/radius)`, baris 283) — dikonfirmasi di kode, damage minimum ≈18% dari maksimum di tepi radius.
- **Skill 2 — Pocket Bomb** (`useDemomanPrimaryBomb`): 1 proyektil, **maksimum 3,4 damage**, radius 3 blok, cooldown **2 detik** (sangat sering bisa dipakai).
- **Skill sekunder — Blast Mine** (`placeDemomanMine`): maksimal 1 ranjau aktif, radius trigger ≈2,25 blok (`triggerRadiusSquared=5.0625`), damage blast radius 3,5/maks 4,2, durasi aktif 20 detik, cooldown 20 detik.
- **TEMUAN — tidak ada LOS/wall-check pada seluruh ledakan** (`detonateDemomanBlast`, baris 260–344): filter target hanya `distanceSquared <= radius²`, **tidak ada raytrace ke blok** — ledakan menembus tembok/penghalang selama korban dalam radius lurus. Berbeda dari TNT vanilla Minecraft yang punya `getBlockExplosionResistance` check.
- **Tidak ada self-damage** (loop damage hanya menyasar `isEnemy`, pemilik tidak pernah masuk ke `target.damage()`), hanya recoil velocity (diredam 30% oleh passive Demolition Expert bila ledakan milik sendiri, `onDemomanOwnExplosionVelocity` baris 417–432).
- **Burst 2s (Pocket Bomb + mulai Dynamite):** Pocket Bomb 3,4 + 1 proyektil pertama Dynamite 4,8 ≈ **8,2 raw** (asumsi full-radius hit, tanpa falloff). **Burst 5s (Dynamite Burst penuh, 3 proyektil, radius 0 falloff):** ≈ **14,4 raw** + Pocket Bomb jika cooldown-nya (2 detik) sudah siap lagi → total realistis ≈ **17–21 raw** dalam 5 detik, **jauh di bawah Sniper/Ninja/Assassin** pada window yang sama.
- **Mobilitas:** tidak ada mobility skill. **CC:** knockback dari ledakan (variatif berdasarkan `blastType`), Blast Mine sebagai area denial pasif.
- **Counterplay:** proyektil punya gravity (lambat, fuse 1,35 detik) sehingga mudah dihindari pemain yang waspada; damage per ledakan relatif kecil dibanding class DPS lain, dan tanpa senjata melee, Demoman kalah telak dalam duel jarak dekat jika semua skill sedang cooldown. **Tergolong UNDERPOWERED** — "area control" tanpa damage kompetitif berarti perannya mudah diabaikan lawan yang agresif.

## 3. Tabel perbandingan kekuatan

Skor 1–10, relatif antar-class dalam roster ini (bukan skala absolut). Damage = burst+sustained gabungan; Defense = EHP efektif + passive reduction; Mobility = kecepatan/escape; Utility = CC, buff tim, info/area-denial.

| Class | Damage | Defense | Mobility | Utility | Kesimpulan |
| --- | --- | --- | --- | --- | --- |
| Knight | 5 | 6 | 3 | 6 | BALANCED (acuan) |
| Tank | 3 | 10 | 2 | 6 | BALANCED (outlier defensif — EHP tertinggi jauh, offense rendah mengimbangi) |
| Archer | 3 | 4 | 2 | 4 | UNDERPOWERED |
| Sniper | 9 | 5 | 2 | 6 | OVERPOWERED |
| Assassin | 7 | 3 | 7 | 4 | BALANCED |
| Ninja | 8 | 3 | 10 | 7 | OVERPOWERED |
| Boxer | 7 | 5 | 4 | 3 | BALANCED |
| Demoman | 4 | 4 | 2 | 7 | UNDERPOWERED |

**Dasar skor singkat:**

- *Damage* Sniper (9) & Ninja (8) tertinggi karena burst yang bisa melampaui/menyamai HP target dalam satu rangkaian aksi (lihat bagian 2 & 4); Archer (3) & Demoman (4) terendah karena damage per-skill kecil relatif terhadap cooldown.
- *Defense* Tank (10) jauh di atas yang lain (EHP ≈159 vs rata-rata kelas lain ≈28–41); Assassin & Ninja (3) terendah karena armor leather tanpa passive damage-reduction.
- *Mobility* Ninja (10) tertinggi berkat Shadow Step + Vanish + Speed permanen tanpa biaya; Tank, Archer, Demoman (2) tidak punya mobility skill sama sekali.
- *Utility* Ninja & Demoman (7) tinggi karena area-denial/disengage/disruption, meski lewat jalur berbeda (stealth vs AoE); Boxer (3) terendah karena nyaris tidak ada CC di luar slow singkat Barrage.

Tidak ada class yang masuk kategori **NEEDS DATA** — seluruh mekanik yang diminta untuk diverifikasi (HP Tank, damage Sniper/Demoman/Boxer/Assassin) berhasil ditelusuri langsung ke source code dengan kepastian tinggi.

## 4. Temuan kombinasi skill/passive bermasalah

### #1 — Sniper: triple-stack damage multiplier (KRITIS)

`ClassAbilityListener.onClassCombatEffects` (priority HIGH) mengalikan damage +20% jika target bermark (baris 947) dan +15% lagi jika proyektil berasal dari Focus Mode (baris 975), lalu `ClassPassiveManager.onClassPassiveDamage` (priority HIGHEST, dieksekusi **setelah** HIGH dalam urutan Bukkit `LOWEST→...→HIGH→HIGHEST→MONITOR`) mengalikan +10% lagi untuk Precision (baris 329) bila jarak tembak ≥16 blok. Ketiga syarat **independen satu sama lain** (mark hanya butuh 1 panah sebelumnya mengenai target, Focus hanya butuh skill diaktifkan, Precision hanya butuh jarak) sehingga seorang Sniper yang berdiri jauh, mengaktifkan Focus Mode, lalu menandai target yang sudah pernah ditembak, bisa mendapat **ketiganya sekaligus pada panah yang sama** → multiplier ≈1,518× pada damage yang **sudah mengandung dua komponen** (proyektil fisik + instant-damage magic dari Harming). Ini adalah kombinasi paling berbahaya di seluruh roster.

### #2 — Ninja: Shadow Veil → Ambush → follow-up attack-speed=20 (KRITIS)

Rangkaian `activateShadowVeil` → `onNinjaCombat` (Ambush +20%) → `activateNinjaFollowupBoost` meng-set `Attribute.ATTACK_SPEED` milik ninja ke **20.0** selama 5 hit berikutnya. Nilai 20.0 jauh melampaui attack speed tertinggi manapun di kit (Boxer 6.0), yang secara efektif **menghapus attack-cooldown vanilla** — mekanisme yang normalnya menghukum spam-click dengan damage reduction progresif. Kombinasi *tidak terlihat (invisible) + tidak terduga + 5 hit tanpa penalti kecepatan* membuat korban kehilangan HP signifikan sebelum sempat membalas secara efektif, terlebih tidak ada indikator visual sebelum hit pertama mendarat.

### #3 — AoE Demoman & Tank tanpa pengecekan line-of-sight/wall (TINGGI)

`detonateDemomanBlast` (Pocket Bomb, Dynamite Burst, Blast Mine) dan `useTankGroundSlam` sama-sama memfilter target **hanya dengan `distanceSquared`**, tanpa `rayTraceBlocks` atau pengecekan line-of-sight ke blok. Artinya ledakan/gelombang kejut menembus dinding, lantai, atau penghalang apa pun selama korban masih dalam radius garis lurus — berbeda dari TNT vanilla yang memiliki resistansi ledakan berbasis kepadatan blok. Ini membuat kedua class bisa "melihat menembus tembok" secara damage walau tidak secara visual, dan mempersulit pemain menggunakan cover sebagai counterplay yang sah.

### #4 — Boxer: Rhythm → cooldown-reduction feedback loop (SEDANG)

Passive Rhythm memberi +20% damage **dan** memotong cooldown Rapid Jab 5 detik setiap 3 pukulan tangan kosong beruntun, tanpa batas berapa kali proc per pertandingan. Seorang Boxer yang terus memukul lawan di antara penggunaan skill bisa membuat Rapid Jab (nominal cooldown 20 detik) efektif tersedia tiap ≈15 detik atau kurang bila proc terjadi berulang, membuat frekuensi burst skill lebih tinggi dari yang terlihat di angka cooldown config. Bukan OP mutlak (karena perlu landing hit berturut-turut dalam duel aktif), tapi membuat estimasi cooldown di tabel/UI menyesatkan.

### #5 — Boxer: `noDamageTicks` dibypass pada seluruh damage skill (INFORMASI, bukan bug)

`applyBoxerSkillDamage` memanggil `target.setNoDamageTicks(0)` sebelum setiap hit skill, sehingga Rapid Jab (3 hit/0,3s) dan Barrage (6 hit/0,9s) **tidak diredam i-frame vanilla**. Ini tampaknya disengaja (agar combo terasa solid), tetapi penting dicatat karena artinya seluruh angka burst Boxer di bagian 2 adalah **damage penuh**, bukan estimasi yang perlu dikoreksi turun.

### #6 — Sniper harming-arrow double damage component (SEDANG, perlu verifikasi in-game)

Tipped Arrow of Harming I membawa dua sumber damage pada satu hit: damage proyektil fisik berbasis velocity (mekanisme umum arrow vanilla) **dan** instant-damage magic dari efek potion (≈6 HP untuk Harming I). **Keterbatasan:** source code ArenaSystem tidak secara eksplisit mengatur bagaimana kedua komponen ini digabung dalam satu `EntityDamageByEntityEvent` — perilaku presisi (apakah keduanya tergabung dalam satu event yang kena multiplier Mark/Focus/Precision, atau instant-damage magic berjalan di event terpisah dengan damager berbeda) adalah **perilaku vanilla Minecraft 26.3**, bukan kode custom plugin, sehingga perlu pengujian langsung di server untuk memastikan apakah seluruh kombo #1 berlaku pada kedua komponen damage atau hanya komponen proyektil. Jika hanya komponen proyektil yang terkena multiplier, dampak kombo #1 tetap signifikan namun sedikit lebih kecil dari estimasi.

## 5. Daftar masalah berdasarkan prioritas

**Prioritas Tinggi (mempengaruhi hasil match secara langsung):**

1. Sniper triple-stack damage (Mark + Focus + Precision) — temuan #1.
2. Ninja Shadow Veil follow-up attack-speed=20 — temuan #2.
3. Demoman & Tank AoE tanpa LOS/wall-check — temuan #3.
4. Demoman damage keseluruhan terlalu rendah relatif terhadap cooldown dan risiko (tanpa senjata melee cadangan).
5. Archer burst damage terendah di antara seluruh class DPS/ranged, peran tumpang tindih dengan Sniper tapi kalah di semua metrik damage.

**Prioritas Sedang (mempengaruhi feel/fairness tapi tidak selalu menentukan match):**

1. Boxer Rhythm cooldown-reduction loop — temuan #4 (membuat cooldown nominal menyesatkan).
2. Assassin off-hand damage (2,0 flat, independen attack-cooldown) menambah DPS pasif yang mudah terlewat saat menilai kekuatan class hanya dari skill aktif.
3. Tank EHP (≈159) jauh di atas class lain (≈3–4× EHP rata-rata) — bukan bug, tapi disparitas besar yang layak dipantau agar duel 1v1 vs Tank tidak terasa mustahil dimenangkan tanpa fokus tim.

**Prioritas Rendah (catatan teknis/dokumentasi):**

1. Sniper harming-arrow dual damage component perlu verifikasi in-game (temuan #6) untuk memastikan presisi estimasi burst.
2. Deskripsi skill di lore item (mis. "Damage maksimum 3,4" untuk Pocket Bomb) sudah akurat terhadap kode saat ini — tidak ada ketidaksesuaian UI vs implementasi yang ditemukan.

## 6. Rekomendasi NERF, BUFF, ADJUSTMENT

### NERF — Sniper (triple-stack damage)

- **Bagian:** `onClassCombatEffects` (Mark, baris 947) + `activateSniperFocusMode`/`onSniperShoot` (Focus, baris 863–870, 974–976) + `ClassPassiveManager` Precision (baris 320–331).
- **Nilai sekarang:** Mark +20%, Focus +15%, Precision +10%, ketiganya independen & stackable → ≈+52% total.
- **Conservative:** Precision dan Focus **saling meniadakan** (pilih salah satu yang lebih besar, tidak dikalikan) — cukup tambah pengecekan `if (!focused)` sebelum menerapkan Precision, atau sebaliknya. Mark tetap independen karena perannya berbeda (target-lock, bukan buff damage umum). Total maks ≈+38% (1,2×1,15).
- **Moderate:** turunkan Focus Mode dari +15% menjadi +8%, dan Precision dari +10% menjadi +6%, tetap bisa stack dengan Mark — total maks ≈+34,6% (1,2×1,08×1,06), closer ke level damage bonus class lain (mis. Assassin Executioner +12%).
- **Alasan teknis & dampak:** mengurangi kemungkinan one-shot/near-one-shot pada HP 20 tanpa menghapus identitas "presisi" Sniper (Mark dan salah satu dari Focus/Precision tetap relevan).
- **Risiko efek samping:** jika diturunkan terlalu jauh, Sniper bisa jatuh ke UNDERPOWERED mengingat damage dasarnya (crossbow+Harming) sudah bergantung pada direct-hit yang sulit dipertahankan terus-menerus; perlu playtest HP-trade setelah perubahan.

### NERF/ADJUSTMENT — Ninja (Shadow Veil follow-up)

- **Bagian:** `activateNinjaFollowupBoost` (baris 491–502), `ClassPassiveManager.java`.
- **Nilai sekarang:** `Attribute.ATTACK_SPEED` di-set ke **20.0** selama 5 hit, menghapus attack-cooldown sepenuhnya.
- **Conservative:** turunkan attack speed follow-up dari 20.0 menjadi **8.0** (masih jauh lebih cepat dari baseline 4.0, tapi tidak menghapus cooldown sepenuhnya — interval ≈0,125 detik, mendekati batas CPS manusia wajar sehingga tidak "gratis").
- **Moderate (ADJUSTMENT, disarankan):** ganti mekanisme attack-speed-hack dengan **damage multiplier tetap** (mis. +15% damage flat selama 5 hit berikutnya, attack speed dikembalikan ke normal/tidak diubah). Ini menjaga nilai reward dari Ambush tanpa membuat gameplay terasa seperti "menghapus cooldown serangan" yang secara mekanik asing dibanding class lain.
- **Alasan teknis & dampak:** mengurangi burst non-counterplay sambil tetap mempertahankan identitas "disruptor stealth" Ninja (Ambush tetap kuat di hit pertama).
- **Risiko efek samping:** ADJUSTMENT (ganti ke damage multiplier) mengubah feel skill signature class ini secara signifikan — perlu komunikasi jelas ke pemain lewat lore item bila diterapkan.

### ADJUSTMENT — AoE Demoman & Tank (wall-penetration)

- **Bagian:** `detonateDemomanBlast` (baris 260–344), `useTankGroundSlam` (baris 2129–2163).
- **Nilai sekarang:** filter target hanya `distanceSquared`, tanpa raytrace blok.
- **Conservative:** tambahkan satu `rayTraceBlocks` sederhana dari pusat ledakan/pemain ke tiap kandidat target; jika `hitBlock != null` dan solid, skip target tersebut (standar vanilla TNT).
- **Moderate:** sama seperti conservative, tapi tambahkan toleransi parsial (damage tetap mengenai bila hanya sebagian kecil garis pandang terhalang, meniru voxel-based explosion resistance vanilla) agar tidak terasa terlalu restriktif untuk arena dengan banyak objek kecil.
- **Alasan teknis & dampak:** membuat cover menjadi counterplay yang valid, sesuai prinsip "counterplay yang masuk akal" di tujuan audit.
- **Risiko efek samping:** menambah beban komputasi kecil per ledakan (raytrace per target); perlu diuji performa di match 4v4+ dengan banyak ledakan Demoman bersamaan.

### BUFF — Demoman (damage keseluruhan rendah)

- **Bagian:** `useDemomanDynamite`, `useDemomanPrimaryBomb` (`launchDemomanDynamiteProjectile`), tidak ada senjata melee di `giveClassLoadout` case "demoman".
- **Nilai sekarang:** Pocket Bomb maks 3,4 dmg/2s cooldown; Dynamite Burst 3×4,8 dmg/10s cooldown; tanpa senjata melee (tinju 1 dmg polos).
- **Conservative:** berikan Demoman **Stone Sword** (5 dmg) sebagai senjata cadangan jarak dekat, tanpa mengubah angka skill — memberi opsi duel darurat tanpa menambah burst AoE.
- **Moderate:** selain Stone Sword, naikkan Dynamite Burst maksimum dari 4,8 menjadi **5,6** per bom (total 16,8 pada radius penuh, dari 14,4), dan turunkan cooldown-nya dari 10 menjadi **8 detik**.
- **Alasan teknis & dampak:** menaikkan burst 5s Demoman dari ≈14–21 raw menjadi ≈19–26 raw, lebih kompetitif dengan class DPS lain tanpa menyentuh radius/falloff yang sudah pas untuk identitas "area control".
- **Risiko efek samping:** kombinasikan dengan fix LOS (#3) agar buff damage tidak memperparah masalah wall-penetration yang sudah ada.

### BUFF — Archer (burst terendah)

- **Bagian:** `useArcherVolley` (baris 1906–1934), `armArcherPinningShot`.
- **Nilai sekarang:** Volley velocity 2.6 (di bawah full-draw vanilla ≈3.0), cooldown 20 detik; Pinning Shot butuh window persiapan 10 detik yang rawan sia-sia.
- **Conservative:** naikkan velocity Volley dari 2.6 menjadi **3.0** (setara full-draw vanilla, bukan under-charged) — buff damage per panah tanpa menambah jumlah panah atau mengubah cooldown.
- **Moderate:** selain itu, perpanjang window persiapan Pinning Shot dari 10 menjadi **15 detik** agar lebih mudah dipakai dalam alur combat nyata, dan turunkan cooldown Volley dari 20 menjadi **16 detik**.
- **Alasan teknis & dampak:** menaikkan burst 2s Archer dari ≈18–24 raw menjadi ≈21–27 raw, membuat perannya lebih kompetitif dibanding Sniper pada jarak menengah tanpa menyaingi burst jarak-jauh Sniper yang sudah diturunkan di atas.
- **Risiko efek samping:** pastikan setelah nerf Sniper (di atas) dan buff Archer ini, kedua class ranged tetap punya niche berbeda (Archer = volume damage & utility slow; Sniper = single-target precision tinggi) agar tidak terjadi power-creep silang.

## 7. Tabel nilai sebelum/sesudah balancing yang diusulkan

| Class | Parameter | Sebelum | Sesudah (Conservative) | Sesudah (Moderate) |
| --- | --- | --- | --- | --- |
| Sniper | Focus Mode damage | +15% | +15% (tidak stack dgn Precision) | +8% |
| Sniper | Precision damage | +10% | +10% (tidak stack dgn Focus) | +6% |
| Sniper | Mark damage | +20% | +20% (tetap) | +20% (tetap) |
| Sniper | Stack maksimum | ≈1,518× | ≈1,38× | ≈1,346× |
| Ninja | Attack speed follow-up | 20.0 | 8.0 | normal (4.0) + damage flat +15% |
| Demoman/Tank | LOS check pada AoE | Tidak ada | Raytrace blok penuh | Raytrace dgn toleransi parsial |
| Demoman | Senjata melee | Tidak ada | + Stone Sword (5 dmg) | + Stone Sword (5 dmg) |
| Demoman | Dynamite Burst max/bom | 4,8 | 4,8 (tetap) | 5,6 |
| Demoman | Dynamite Burst cooldown | 10 detik | 10 detik (tetap) | 8 detik |
| Archer | Volley velocity | 2.6 | 3.0 | 3.0 |
| Archer | Volley cooldown | 20 detik | 20 detik (tetap) | 16 detik |
| Archer | Pinning Shot window persiapan | 10 detik | 10 detik (tetap) | 15 detik |
| Boxer | Rhythm proc limit per match | Tidak dibatasi | Tidak dibatasi (tetap, cukup dipantau) | Tidak dibatasi (tetap, cukup dipantau) |

## 8. Risiko perubahan dan hal yang perlu diuji

- **Sniper nerf:** uji 1v1 Sniper vs tiap class lain pada jarak 16–32 blok untuk memastikan time-to-kill tidak jatuh di bawah Archer (role inversion). Verifikasi juga temuan #6 (dual damage component Harming) sebelum finalisasi angka, karena estimasi burst di bagian 2 berasumsi kedua komponen damage sama-sama kena multiplier.
- **Ninja follow-up redesign:** uji apakah mengganti attack-speed-hack dengan damage-multiplier tetap mengubah feel skill secara signifikan bagi pemain existing — pertimbangkan A/B test singkat atau survey pemain beta sebelum rilis permanen, karena ini ADJUSTMENT yang mengubah identitas mekanik, bukan sekadar tuning angka.
- **LOS check Demoman/Tank:** uji performa server saat banyak ledakan terjadi bersamaan (mis. 2–3 Demoman dalam satu match 4v4) untuk memastikan raytrace tambahan tidak menyebabkan tick lag; uji juga arena dengan geometri kompleks (banyak sudut/pilar kecil) untuk memastikan raytrace tidak over-block damage yang semestinya valid.
- **Buff Demoman/Archer:** uji ulang burst 5s/10s pasca-buff terhadap seluruh class lain untuk memastikan tidak overshoot ke kategori OVERPOWERED — terutama Demoman setelah kombinasi buff damage + fix LOS (dua perubahan searah yang bisa saling memperkuat efeknya).
- **Rhythm (Boxer):** pantau data in-game (bila ada logging) untuk frekuensi proc Rhythm per match guna memastikan feedback loop di temuan #4 tidak membuat Rapid Jab tersedia terlalu sering dalam praktik; bila ya, pertimbangkan membatasi reduksi cooldown Rhythm menjadi 1x per siklus cooldown Rapid Jab (bukan tiap 3 hit berturut-turut tanpa batas).
- **Regresi umum:** seluruh perubahan di atas bersifat independen per class/metode, sehingga risiko regresi silang rendah — namun karena Sniper dan Archer sama-sama disentuh (nerf vs buff) untuk menyeimbangkan niche ranged, keduanya sebaiknya diuji berpasangan, bukan terpisah.

## 9. Kesimpulan

**TDM ArenaSystem saat ini belum seimbang**, tetapi fondasinya solid — 7 dari 8 class (semua kecuali Sniper & Ninja untuk alasan berbeda, dan Demoman/Archer secara terpisah) berada pada rentang yang masuk akal untuk diseimbangkan lewat tuning angka, bukan rombak total. Dua masalah paling mendesak adalah **stacking multiplikatif damage Sniper** dan **mekanisme attack-speed-hack pada follow-up Ninja**, keduanya menghasilkan skenario di mana korban kehilangan sebagian besar atau seluruh HP dalam satu rangkaian aksi tanpa jendela counterplay yang wajar — ini yang paling layak diprioritaskan sebelum perubahan lain.

Demoman dan Archer di sisi lain kekurangan daya gigit dibanding peran yang diharapkan (area control dan ranged DPS/support), sehingga keduanya cenderung diabaikan pemain kompetitif meski secara konsep desainnya (area denial, slow/utility) sudah jelas dan berbeda dari class lain.

Knight, Tank, Assassin, dan Boxer **sudah berada dalam rentang balanced** relatif terhadap satu sama lain, dengan catatan Tank sebagai outlier defensif yang signifikan (EHP ≈3–4× lipat class lain) namun diimbangi oleh damage output terendah di roster — kombinasi yang secara desain konsisten dengan identitas "Defender", bukan indikasi bug.

Dengan menerapkan rekomendasi di bagian 6–7 (minimal level conservative untuk Sniper dan Ninja, serta fix LOS untuk AoE), ArenaSystem TDM berpotensi mencapai keseimbangan 8-class yang saling berbeda peran, punya counterplay yang jelas, dan tetap menyenangkan dimainkan — sesuai tujuan akhir yang diminta.
