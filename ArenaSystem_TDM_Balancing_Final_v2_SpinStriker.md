# ArenaSystem TDM — Dokumen Balancing Final

**Status:** rancangan balancing pra-implementasi  
**Cakupan:** 8 class TDM yang sudah diaudit + 1 kandidat class baru, SpinStriker (proposal desain; belum ada di source snapshot)  
**Audit utama:** laporan Claude, diperiksa silang dengan hasil Gemini dan source code  
**Source snapshot yang diverifikasi:** branch `fix/relic-shrine-grounded-foundation`, commit `4deaf393a11afc282b30cb50bb43856e31f78085`  
**Lokasi source pada snapshot:** `arenaSystem_Bukkit-0.2.9.8/arenasystem/`  
**Catatan versi:** snapshot branch ini menyimpan source di folder `0.2.9.8`. Dokumen ini tidak mengklaim bahwa folder tersebut identik dengan setiap JAR `0.2.10.8` yang mungkin sedang dipakai di server. Sebelum patch dibuat, source/JAR target implementasi harus dicocokkan sekali lagi.

---

## 1. Sasaran desain

Balancing tidak bertujuan membuat semua class menghasilkan damage yang sama. Setiap class harus mempunyai fungsi yang mudah dikenali, kelemahan yang bisa dieksploitasi lawan, dan kontribusi yang terasa lebih kuat ketika dimainkan bersama tim.

Prinsip keputusan:

1. Tidak ada class yang unggul pada semua situasi.
2. Setiap class memiliki kekuatan dan kelemahan yang jelas.
3. Kemampuan kuat menyediakan counterplay yang masuk akal.
4. Damage tidak harus setara jika fungsi class berbeda.
5. Kerja sama, pemilihan target, posisi, dan timing harus lebih menentukan daripada class pick semata.

## 2. Ringkasan keputusan

| Class | Hasil audit | Keputusan balancing final | Perubahan yang direncanakan |
|---|---|---|---|
| Knight | Stabil | **KEEP** | Tidak ada perubahan angka. Pertahankan sebagai baseline frontliner/support. |
| Tank | Sangat defensif; angka EHP audit tidak valid | **ADJUSTMENT** | Tambahkan pemeriksaan line-of-sight pada Ground Slam. Jangan ubah HP/armor/Bulwark sebelum playtest defensif. |
| Archer | Potensi kurang kuat, tetapi estimasi damage belum valid | **BUFF ringan** | Perpanjang jendela persiapan Pinning Shot dari 10 menjadi 15 detik. Jangan buff damage Volley sebelum pengujian critical arrow. |
| Sniper | Risiko stacking damage terkonfirmasi | **NERF** | Focus Mode dan Precision tidak boleh aktif sebagai bonus damage bersamaan pada panah yang sama. Mark tetap +20% sebagai debuff target untuk kerja sama tim. |
| Assassin | Stabil | **KEEP** | Tidak ada perubahan angka. Dokumentasikan batas i-frame pada serangan off-hand. |
| Ninja | Follow-up attack-speed terlalu ekstrem | **ADJUSTMENT** | Hapus perubahan attack speed ke 20.0. Ganti dengan +15% damage pada maksimal 5 serangan melee berikutnya, berlaku maksimal 4 detik. |
| Boxer | Kombinasi kuat tetapi cooldown bisa dipotong berulang | **ADJUSTMENT** | Rhythm tetap memberi +20% pada jab ketiga, tetapi pengurangan cooldown Rapid Jab dibatasi total 5 detik per satu siklus cooldown. |
| Demoman | Area denial berguna, damage perlu sedikit dorongan; cover bukan counterplay saat ini | **BUFF + ADJUSTMENT** | Tambahkan line-of-sight pada ledakan, tampilkan petunjuk Blast Mine kepada lawan, dan naikkan Dynamite Burst maksimum dari 4,8 menjadi 5,2 damage per bom. Cooldown tetap 10 detik. |
| SpinStriker | Belum ada di source; konsep awal dari pemilik proyek | **NEW CLASS — PROPOSAL** | Disk Thrower sebagai senjata jarak menengah; Dual Beheaded untuk burst terbatas; Vacuum Disk untuk menghambat pergerakan dengan indikator dan jalan keluar. Semua angka masih target playtest, bukan angka terverifikasi. |

**Urutan prioritas implementasi:** Sniper → Ninja → pemeriksaan LOS Tank/Demoman → counterplay Blast Mine → batas Rhythm Boxer → buff ringan Archer/Demoman.

---

## 3. Baseline mekanik yang terverifikasi

Angka di bagian ini adalah kondisi source saat audit, bukan angka perubahan yang diusulkan.

### Knight — Frontliner / team support

- **Loadout:** 20 HP, armor chainmail penuh, Iron Sword, Shield; attack speed 4.0.
- **Passive Guard:** damage masuk dikalikan 0,94 (**reduksi 6%**).
- **Power Strike:** 4,8 damage, ray trace ke lawan sampai 4,2 blok, memberi knockback; cooldown 26 detik.
- **Rally:** Resistance I selama 4 detik kepada anggota tim dalam radius 8 blok; cooldown 32 detik.
- **Identitas dan counterplay:** tahan di garis depan dan bantu tim bertahan. Tidak mempunyai teleport/stealth; Power Strike butuh target di depan dan line-of-sight.

### Tank — Defender / area disruptor

- **Loadout:** 28 HP, armor diamond penuh, Wooden Sword, Shield; attack speed 4.0.
- **Passive Bulwark:** semua damage masuk terlebih dahulu dikalikan 0,95 (**reduksi 5%**). Setiap damage event juga mempunyai peluang 15% untuk memangkas setengah damage yang tersisa. Jeda 3,5 detik baru dimulai setelah efek absorb berhasil; jika roll gagal, hit berikutnya masih bisa mencoba lagi.
- **Endurance:** Resistance III + Slowness I selama 5 detik; cooldown 45 detik.
- **Ground Slam:** radius 5 blok, 3,2 damage, knockback dan Slowness II selama 2 detik; cooldown 30 detik.
- **Masalah counterplay:** pemeriksaan target Ground Slam saat ini hanya berdasarkan jarak, tidak memeriksa blok/line-of-sight. Serangan dapat mengenai lawan di balik cover.
- **Catatan ketahanan:** jangan gunakan angka EHP `159` dari laporan Claude. Angka itu berasal dari estimasi armor sederhana dan bukan simulasi rumus damage Minecraft. HP, jenis armor, shield, Bulwark, dan Resistance harus diuji sebagai satu rangkaian.

### Archer — Ranged pressure / utility

- **Loadout:** 20 HP, armor leather penuh, Bow, 48 panah, Stone Sword; attack speed 4.0.
- **Steady Aim:** panah mendapat +10% damage jika Archer tidak bergerak setidaknya 1 detik dan tidak sedang sprint saat melepas panah.
- **Volley:** mengeluarkan 3 panah dengan sudut menyebar, velocity 2.6, cooldown 20 detik, memakai 3 panah. Source juga memanggil `setCritical(true)` pada ketiga panah.
- **Pinning Shot:** setelah diaktifkan, Archer harus melepas satu panah dalam 10 detik. Panah yang mengenai target memberi Slowness IV selama 2,5 detik. Cooldown 18 detik dimulai setelah panah dilepas; jika jendela 10 detik habis, cooldown tetap dimulai.
- **Catatan audit:** kesimpulan bahwa Volley lemah tidak boleh didasarkan pada velocity 2.6 saja. Ketiga panah disetel critical; damage aktual harus diukur di server dengan charge, jarak, armor target, dan Steady Aim yang dikontrol.

### Sniper — Precision / target caller

- **Loadout:** 20 HP, armor campuran leather dan chainmail, Crossbow, 32 Tipped Arrow of Harming I, Stone Sword, Spyglass; Strength I permanen; attack speed 4.0.
- **Mark Target:** target yang terlihat dalam jarak 32 blok mendapat Glowing dan menerima +20% damage selama 8 detik atau sampai 3 panah dari Sniper pemilik Mark mengenainya; cooldown 25 detik.
- **Penting — sifat Mark sebenarnya:** source menerapkan bonus +20% kepada serangan dari **semua lawan dalam match** terhadap target bertanda, bukan hanya serangan Sniper pemilik Mark. Ini merupakan debuff target yang dapat mendukung focus-fire tim.
- **Focus Mode:** selama 8 detik, panah yang ditembakkan mendapat +15% damage dan velocity meningkat dari 6.2 menjadi 6.8; cooldown 25 detik. Panah Focus juga disetel critical.
- **Precision:** panah yang mengenai target pada jarak minimal 16 blok mendapat +10% damage.
- **Stack saat ini:** Mark (+20%), Focus (+15%), dan Precision (+10%) dapat mengalikan nilai damage event yang sama secara berurutan. Faktor matematisnya `1.20 × 1.15 × 1.10 = 1.518` atau **+51,8%** pada nilai damage event tersebut.
- **Batas verifikasi:** source mengonfirmasi panah Harming I, tetapi tidak membuktikan bahwa komponen instant-damage potion dan damage proyektil fisik bergabung/terkena multiplier dengan cara yang sama. Klaim one-shot atau angka damage akhir dari Harming harus menunggu pengujian in-game.

### Assassin — Close-range burst

- **Loadout:** 20 HP, armor leather penuh, Twin Blade (golden sword di main-hand dan off-hand); attack speed 5.5, Haste I, Speed II, Jump Boost I.
- **Burst:** Speed III + Haste II selama 3 detik dan Strength II selama 2 detik; cooldown 30 detik.
- **Venom Edge:** melee berikutnya memberi Poison II selama 3 detik jika berhasil mengenai target dalam jendela 8 detik; cooldown 22 detik.
- **Executioner:** +12% melee damage saat HP target berada pada atau di bawah 35% dari max HP.
- **Off-hand strike:** 2,0 damage, cooldown penyerang 600 ms. Serangan ditolak ketika target masih memiliki `noDamageTicks` di atas setengah nilai maksimum. Jadi angka 600 ms bukan jaminan hit efektif setiap 600 ms.
- **Identitas dan counterplay:** burst jarak dekat dan mobilitas tinggi, tetapi armor ringan dan harus masuk ke jangkauan lawan. Tidak memiliki teleport/stealth untuk keluar dari duel.

### Ninja — Stealth / mobility / disruptor

- **Loadout:** 20 HP, armor leather penuh, Stone Sword, 7 Snowball; attack speed 4.0, Haste I, Speed I, Jump Boost II. Snowball dipulihkan satu per 4,5 detik sampai maksimum 7.
- **Smoke Bomb:** vanish selama 6 detik; cooldown 34 detik.
- **Shadow Step:** teleport aman ke arah pandangan hingga 8 blok; cooldown 20 detik. Tujuan harus memiliki ruang kepala dan lantai aman di dalam arena.
- **Shadow Veil:** setelah terus sneaking selama 5,6 detik tanpa aktivitas combat yang mereset status, Ninja mendapat vanish + Speed II selama 5,3 detik.
- **Ambush:** serangan pertama ke lawan saat Shadow Veil aktif mendapat +20% damage. Jika hit berhasil, source mengaktifkan follow-up dengan `ATTACK_SPEED = 20.0` sampai **5 hit player-sourced berikutnya berhasil mendarat**. Handler hit menerima serangan langsung maupun projectile yang ditembakkan player; atribut attack speed terutama memengaruhi serangan melee.
- **Masalah utama:** follow-up tidak memberi jendela reaksi yang sehat bagi target dan mengubah attack speed jauh di atas rentang class lain. Efek ini berbasis jumlah hit, bukan timer singkat; charge dapat bertahan sampai dikonsumsi atau dibersihkan oleh lifecycle class.

### Boxer — Melee combo / sustained pressure

- **Loadout:** 20 HP, armor campuran leather dan chainmail, tanpa senjata melee; Strength I, Speed I, Haste I; attack speed 6.0.
- **Heavy Jab:** klik kanan dengan tangan kosong; 2,6 damage, knockback, jangkauan 3,4 blok, cooldown 2,1 detik.
- **Rapid Jab:** 3 hit × 1,15 damage (total dasar 3,45), interval 3 tick, jangkauan 3,4 blok; cooldown 20 detik.
- **Barrage:** 6 hit × 0,9 damage (total dasar 5,4) pada satu target, interval 3 tick; hit pertama memberi Slowness I 4 detik dan peluang 8% memberi Weakness I 3 detik; cooldown 28 detik.
- **Hit handling:** skill Boxer mengatur `noDamageTicks` target ke 0 sebelum damage, sehingga hit kombo tidak otomatis tertahan oleh i-frame vanilla. Tiap hit tetap harus lolos validasi target, jarak, status match, dan line-of-sight.
- **Rhythm:** setiap 3 pukulan melee dasar yang berhasil (tangan kosong, bukan damage skill) memberi +20% pada jab ketiga dan memotong cooldown Rapid Jab 5 detik jika masih cooldown. Source tidak membatasi berapa kali pengurangan ini dapat terjadi dalam satu siklus cooldown.

### Demoman — Area denial / explosive control

- **Loadout:** 20 HP, armor campuran chainmail dan leather, tanpa senjata melee cadangan; attack speed 4.0.
- **Pocket Bomb:** maksimum 3,4 damage, radius 3 blok, cooldown 2 detik.
- **Dynamite Burst:** 3 bom; maksimum 4,8 damage per bom, radius 3,5 blok, jeda 4 tick (0,2 detik) antar-peluncuran; cooldown 10 detik. Proyektil memiliki gravity dan fuse internal 1.350 ms.
- **Blast Mine:** satu ranjau aktif per Demoman. Dipasang pada permukaan padat yang dibidik dalam jarak 5 blok, aktif 20 detik, meledak saat lawan masuk radius pemicu 2,25 blok. Ledakan maksimum 4,2 damage, radius 3,5 blok; cooldown 20 detik.
- **Falloff ledakan:** damage berkurang berdasarkan jarak dengan batas minimum 18% dari damage maksimum pada tepi radius.
- **Masalah counterplay:** pemeriksaan ledakan hanya menggunakan jarak; tidak ada line-of-sight/block-occlusion check. Marker Creeper Blast Mine disembunyikan dari pemain selain pemiliknya. Efek suara/partikel pemasangan masih dapat memberi petunjuk, tetapi marker itu sendiri tidak terlihat oleh lawan.
- **Demolition Expert:** recoil ledakan milik sendiri dikurangi 30% secara horizontal dan 20% secara vertikal. Loop damage ledakan custom menargetkan lawan, sedangkan pemilik menerima recoil; jangan keliru menyebut recoil sebagai self-damage.

---

## 4. Keputusan perubahan yang ditetapkan

### 4.1 Sniper — NERF pada stacking, bukan menghapus kerja sama

**Sebelum:** Mark +20%, Focus +15%, Precision +10% dapat stack menjadi 1.518× pada nilai damage event.

**Sesudah yang ditetapkan:**
- Mark tetap **+20%** selama 8 detik / maksimal 3 panah dari pemilik Mark. Bonus tetap berlaku untuk serangan semua anggota tim terhadap target bertanda.
- Focus tetap **+15%** dan Precision tetap **+10%** sebagai dua pilihan bonus yang saling eksklusif untuk satu panah.
- Jika Focus dan syarat Precision sama-sama terpenuhi, hanya bonus yang lebih besar yang dipakai; dalam nilai saat ini berarti Focus +15% menang atas Precision +10%.
- Batas maksimum jika Mark dan Focus aktif bersamaan menjadi `1.20 × 1.15 = 1.38×` (**+38%**), bukan 1.518×.
- Jangan mengubah jumlah Harming Arrow atau damage potion sebelum pengujian komponen damage di server.

**Alasan:** Sniper masih punya identitas precision, sedangkan Mark mendorong tim fokus ke satu target. Yang dihilangkan adalah stacking tiga multiplier, bukan utilitas koordinasi tim.

### 4.2 Ninja — ADJUSTMENT follow-up

**Sebelum:** Ambush +20%, lalu attack speed 20.0 sampai 5 hit melee berhasil.

**Sesudah yang ditetapkan:**
- Ambush tetap **+20%** pada serangan pembuka.
- Jangan ubah `ATTACK_SPEED` dari nilai normal class.
- Ganti follow-up menjadi **+15% damage untuk maksimal 5 hit melee berikutnya**, dengan batas waktu **4 detik** sejak Ambush berhasil.
- Hit yang gagal, diblokir event, atau tidak mengenai lawan tidak mengonsumsi charge.
- Setelah 5 hit atau 4 detik, bonus berakhir.

**Alasan:** reward setelah stealth tetap terasa, tetapi tidak lagi mematikan attack cooldown vanilla atau membuat lawan menerima rangkaian serangan supercepat tanpa jendela respons.

### 4.3 Tank — ADJUSTMENT counterplay

- Pertahankan sementara **28 HP**, full diamond armor, Shield, Bulwark, Endurance, dan damage Ground Slam.
- Tambahkan block line-of-sight check pada Ground Slam. Target di balik blok solid yang menghalangi gelombang harus aman dari damage/knockback/slow.
- Jangan menurunkan HP, armor, atau peluang Bulwark hanya berdasarkan EHP 159; angka tersebut tidak tervalidasi.
- Pantau hasil duel dan objective hold. Jika Tank tetap terlalu sulit ditumbangkan oleh fokus tim, baru lakukan tuning defensif terukur setelah playtest.

### 4.4 Archer — BUFF utilitas yang rendah risiko

- Perpanjang waktu untuk melepas panah Pinning Shot dari **10 menjadi 15 detik**.
- Cooldown tetap **18 detik setelah panah dilepas**.
- Slowness IV tetap **2,5 detik**.
- Volley tetap **3 panah critical**, velocity **2.6**, cooldown **20 detik**, biaya **3 panah** sampai damage aktual diukur.

**Alasan:** membuat utility control lebih konsisten tanpa meningkatkan burst ranged sebelum angka damage critical tervalidasi.

### 4.5 Demoman — BUFF kecil + counterplay ledakan

- Naikkan maksimum Dynamite Burst dari **4,8 menjadi 5,2 damage per bom**.
- Tetap **3 bom**, radius **3,5 blok**, interval **0,2 detik**, cooldown **10 detik**.
- Tambahkan block line-of-sight check untuk Pocket Bomb, Dynamite Burst, dan Blast Mine.
- Buat Blast Mine memiliki petunjuk yang dapat diketahui lawan—misalnya marker/partikel pemasangan yang terlihat atau tanda area yang konsisten. Jangan membuat ranjau sepenuhnya mudah diabaikan, tetapi jangan menyembunyikan seluruh indikator dari pihak lawan.
- Pocket Bomb (**3,4 / radius 3 / cooldown 2 detik**) dan Blast Mine (**4,2 / radius 3,5 / aktif 20 detik / pemicu 2,25 blok**) tidak diubah pada tahap ini.

**Alasan:** Demoman mendapat dorongan output yang terbatas, sementara cover dan kewaspadaan lawan kembali menjadi counterplay yang sah.

### 4.6 Boxer — ADJUSTMENT cooldown Rhythm

- Rhythm tetap memberi **+20%** pada setiap jab dasar ketiga yang berhasil.
- Pengurangan cooldown Rapid Jab dibatasi **maksimal 5 detik per satu siklus cooldown**. Cooldown 20 detik karenanya tidak dapat dipotong berulang kali sampai siap hanya dengan terus memukul.
- Heavy Jab, Rapid Jab, Barrage, attack speed, dan angka damage tidak diubah.

**Alasan:** mempertahankan reward mekanik jab beruntun, tetapi membuat frekuensi skill lebih mudah diprediksi dan diseimbangkan.

### 4.7 Knight dan Assassin — KEEP

- Tidak ada perubahan angka untuk tahap ini.
- Knight mempertahankan peran frontliner dan buff tim melalui Rally.
- Assassin mempertahankan burst melee, Venom, dan Executioner. Off-hand tetap 2,0 damage / 600 ms, dengan validasi i-frame target tetap berlaku.

---

## 5. Peta counterplay per class

| Class | Counterplay yang harus tetap tersedia |
|---|---|
| Knight | Jaga jarak/putus line-of-sight; hindari Power Strike lurus; pecah formasi agar Rally tidak mengenai semua anggota tim. |
| Tank | Kite dan tekan dari jarak jauh; hindari radius Ground Slam; cover solid harus memblokir Ground Slam setelah perbaikan. |
| Archer | Tekan saat harus bergerak agar Steady Aim tidak aktif; gunakan cover; hindari Volley spread dan jangan biarkan Archer menahan posisi tanpa gangguan. |
| Sniper | Putus line-of-sight untuk mencegah Mark/tembakan; bergerak dan gunakan cover; fokuskan tekanan ketika Focus Mode sedang cooldown. |
| Assassin | Jangan biarkan masuk jarak melee dengan bebas; gunakan knockback/slow; manfaatkan armor ringannya dan jendela singkat Strength II. |
| Ninja | Jaga area dan lindungi rekan; perhatikan tanda aktivasi stealth; setelah Ambush atau stealth terputus, paksa Ninja bertarung tanpa keuntungan pembuka. |
| Boxer | Jaga jarak di luar 3,4 blok, putus line-of-sight, dan bergerak keluar dari rangkaian pukulan. |
| Demoman | Baca lintasan proyektil, hindari titik ledak, gunakan cover solid, dan perhatikan tanda pemasangan Blast Mine. |
| SpinStriker | Hindari lintasan disk; keluar dari area Vacuum Disk sebelum efek kontrol aktif penuh; gunakan cover solid untuk memutus efek area. |

---

## 6. Syarat playtest sebelum rilis balancing

Angka usulan di bagian 4 adalah target implementasi, tetapi kelayakan final harus lulus pengujian berikut.

1. **Sniper:** ukur damage panah pada 16 dan 32 blok terhadap armor berbeda. Uji Mark saja, Focus saja, Precision saja, dan kombinasi Mark+Focus. Uji komponen Harming secara terpisah; jangan simpulkan one-shot dari estimasi.
2. **Ninja:** ukur jumlah hit yang benar-benar bisa mendarat sebelum target dapat membalas/keluar jangkauan. Pastikan follow-up berakhir setelah 5 hit atau 4 detik dan attack speed kembali normal.
3. **Tank:** uji burst lawan ke Tank dengan dan tanpa Endurance, Shield, serta Bulwark. Catat frekuensi Bulwark berhasil proc dan waktu tumbang saat difokuskan 2–3 pemain.
4. **Archer:** ukur damage Volley dalam kondisi critical dan non-critical, jarak berbeda, armor berbeda, serta Steady Aim aktif/tidak aktif. Pastikan tambahan waktu Pinning Shot memperbaiki konsistensi tanpa membuat slow terlalu sering.
5. **Demoman:** uji damage pada jarak pusat/tengah/tepi radius, di balik satu blok solid, sudut, dan pilar. Uji keterlihatan Blast Mine dari sisi lawan dan performa saat beberapa ledakan terjadi berdekatan.
6. **Boxer:** uji Rapid Jab dan Barrage terhadap target bergerak, termasuk saat knockback. Pastikan setiap hit mengikuti jangkauan/LOS dan cooldown Rapid Jab maksimal hanya berkurang 5 detik per siklus.
7. **Assassin/Knight:** jadikan dua class ini pembanding. Uji off-hand Assassin terhadap target yang masih memiliki i-frame dan nilai manfaat Rally Knight pada tim 2–4 pemain.
8. **SpinStriker:** ukur akurasi dan damage Disk Thrower pada jarak berbeda; uji Dual Beheaded ketika kedua disk mengenai target yang sama; uji apakah Vacuum Disk memberi waktu yang cukup untuk kabur dan apakah cover menghalangi efeknya. Bandingkan kontribusi slow/assist dengan Tank dan Archer.
9. **Uji komposisi tim:** lakukan pertandingan dengan variasi class, bukan hanya duel 1v1. Catat kill/death, assist, objective contribution, waktu bertahan, dan kemenangan per komposisi. Class tidak boleh dinilai hanya dari raw damage.

**Kriteria lulus desain:** tidak ada satu class yang konsisten unggul di semua skenario; setiap kemampuan kuat punya cara untuk dihindari/dibatasi; class utility memberi dampak nyata pada kerja sama; dan perubahan Archer/Demoman tidak membuat mereka mengambil alih peran Sniper/Ninja.

---

## 7. Koreksi terhadap dua laporan audit

Source code menjadi penentu akhir. Koreksi berikut wajib dipertahankan ketika dokumen ini digunakan untuk implementasi:

1. **Mark Sniper:** laporan Claude menyebut bonus +20% berlaku untuk damage pemilik Mark. Source tidak memeriksa kesamaan attacker dengan `mark.ownerId()` saat menerapkan multiplier; seluruh serangan musuh dalam match terhadap target bertanda mendapat bonus. Kepemilikan Mark hanya digunakan untuk menghitung 3 panah Sniper yang mengakhiri Mark.
2. **EHP Tank 159:** hapus sebagai angka faktual. Itu model kasar dan tidak cukup memperhitungkan formula armor/toughness, damage yang diterima, Resistance, serta penggunaan Shield.
3. **Volley Archer:** ketiga arrow Volley memanggil `setCritical(true)`. Estimasi damage yang mengabaikan critical tidak dapat menjadi dasar tunggal klasifikasi UNDERPOWERED.
4. **Assassin off-hand:** 2,0 damage/600 ms benar, tetapi serangan juga memeriksa `target.getNoDamageTicks()`. Interval cooldown tidak sama dengan interval hit efektif.
5. **Bulwark Tank:** 3,5 detik lockout dimulai setelah absorb berhasil. Jika peluang 15% gagal, damage event selanjutnya dapat mencoba lagi.
6. **Harming Sniper:** jenis panah Harming I terkonfirmasi, tetapi pembagian komponen instant-damage dan projectile damage belum tervalidasi dalam server. Jangan menyatakan nilai total atau one-shot sebagai angka pasti.
7. **Blast Mine Demoman:** marker Creeper disembunyikan dari semua pemain selain pemiliknya. Ini perlu masuk daftar counterplay, bukan hanya dibahas sebagai damage AoE.
8. **Boxer:** Rapid Jab/Barrage memanggil jalur damage khusus yang mereset `noDamageTicks`; angka damage per hit tidak otomatis dikurangi oleh i-frame vanilla. Namun hit tetap dapat gagal karena target keluar jarak/line-of-sight atau kondisi match tidak valid.

Laporan Claude tetap menjadi kerangka diagnosis utama. Gemini digunakan sebagai pemeriksa silang loadout dan mekanik. Angka di dokumen ini yang berlabel baseline sudah dicocokkan dengan source snapshot; angka perubahan di bagian 4 adalah keputusan desain yang diusulkan, bukan nilai yang sudah ada di source.

---

## 8. Referensi source

Semua tautan mengarah ke branch dan snapshot yang sama:

- [ArenaSystemPlugin.java — loadout, HP, attack speed, potion effects](https://github.com/au3891427-wq/proyek-arenasystem-plugin/blob/fix/relic-shrine-grounded-foundation/arenaSystem_Bukkit-0.2.9.8/arenasystem/ArenaSystemPlugin.java)
- [ClassAbilityListener.java — skill, damage, projectile, LOS, Mark, ledakan, Blast Mine](https://github.com/au3891427-wq/proyek-arenasystem-plugin/blob/fix/relic-shrine-grounded-foundation/arenaSystem_Bukkit-0.2.9.8/arenasystem/ClassAbilityListener.java)
- [ClassPassiveManager.java — Guard, Bulwark, Steady Aim, Precision, Rhythm, Shadow Veil](https://github.com/au3891427-wq/proyek-arenasystem-plugin/blob/fix/relic-shrine-grounded-foundation/arenaSystem_Bukkit-0.2.9.8/arenasystem/ClassPassiveManager.java)
- [config.yml — cooldown dan durasi skill](https://github.com/au3891427-wq/proyek-arenasystem-plugin/blob/fix/relic-shrine-grounded-foundation/arenaSystem_Bukkit-0.2.9.8/resources/config.yml)
- [Audit teknis Claude](https://github.com/au3891427-wq/proyek-arenasystem-plugin/blob/main/Audit%20Balancing%20Class%20ArenaSystem%20TDM.md)

**Kesimpulan:** rancangan ini siap menjadi acuan patch setelah source target rilis dicocokkan dan playtest dilakukan. Belum ada kode yang diubah dalam tahap dokumen ini.


---

## 9. Kandidat class baru — SpinStriker (proposal desain)

**Status:** konsep untuk dibahas; bukan hasil audit source. Source snapshot yang diperiksa hanya memuat delapan class lama. Semua angka di bawah adalah nilai awal untuk playtest dan tidak boleh dianggap sebagai konfigurasi final.

### 9.1 Identitas dan peran

- **Role:** mid-range skirmisher / area control.
- **Fungsi tim:** memberi tekanan dari jarak menengah, mengganggu posisi lawan, dan membuka kesempatan rekan satu tim mengejar atau melakukan focus-fire.
- **Bukan peran:** bukan sniper jarak jauh, bukan assassin burst jarak dekat, dan bukan tank yang bisa menahan fokus lawan.
- **Kelemahan yang disengaja:** durability ringan, tidak punya escape/mobility skill, dan performa turun ketika disk meleset atau lawan berhasil mendekat.

### 9.2 Baseline awal yang disarankan

| Parameter | Nilai awal untuk playtest | Alasan |
|---|---:|---|
| HP | 20 | Tidak membuat class kontrol ini sekaligus menjadi frontliner. |
| Armor | Full leather (7 armor) | Memberi kelemahan yang jelas jika tertangkap di jarak dekat. |
| Attack speed | 4.0 | Tidak menambah keunggulan melee yang tidak menjadi fokus class. |
| Kecepatan gerak | Normal; tanpa Speed permanen | Disk dan Vacuum sudah memberi jangkauan/utility. |
| Disk Thrower damage | 4.0 raw per direct hit | Tekanan dasar moderat; bukan damage burst setara Sniper. |
| Jangkauan efektif | Sekitar 16–18 blok | Menetapkan niche menengah, di bawah jangkauan Mark Sniper. |
| Jeda antarlempar | Sekitar 1,1–1,2 detik | Menahan sustained DPS dan memberi lawan kesempatan menghindar. |

**Disk Thrower — senjata utama:** proyektil disk yang terlihat dan dapat dihindari, tidak menembus blok solid, serta tidak menembus pemain. Satu disk hanya boleh memberi damage satu kali kepada satu target. Kecepatan, lintasan, dan aturan disk kembali/terpakai perlu dikunci setelah konsep visual dan cara kerjanya disepakati. Jangan memberi damage ganda saat disk pergi dan kembali.

### 9.3 Skill 1 — Dual Beheaded (nama kerja)

- SpinStriker meluncurkan dua disk dalam satu volley dengan sudut menyebar tipis ke kiri dan kanan.
- Setiap disk memberi sekitar **60% damage Disk Thrower normal**. Jika keduanya mengenai satu target, totalnya sekitar **120% satu hit normal**, bukan 200%.
- Kedua disk bisa mengenai target berbeda; tidak ada piercing.
- **Cooldown awal:** 24–26 detik.
- Skill ini memberi burst/coverage singkat, tetapi membutuhkan aim yang baik dan lawan masih bisa menghindari salah satu atau kedua disk.

**Catatan nama:** *beheaded* dalam bahasa Inggris berarti “dipenggal”. Jika bukan nama/lore yang memang disengaja, nama seperti **Twin Discs**, **Dual Disc Strike**, atau **Twin Blades** akan lebih mudah dipahami pemain.

### 9.4 Skill 2 — Vacuum Disk

- Melempar disk ke tanah; saat mendarat, disk menampilkan lingkaran area yang jelas.
- **Radius awal:** 3,5 blok. **Durasi area:** sekitar 3 detik. **Cooldown:** 28–30 detik. Hanya satu area Vacuum Disk aktif per SpinStriker.
- Saat area aktif, lawan di dalamnya terkena **Slowness I**. Pulse awal menarik lawan sedikit ke arah pusat (sekitar 0,5 blok), bukan menarik terus-menerus.
- Efek larangan lompat hanya berlangsung singkat pada pulse awal (sekitar **0,75 detik**), bukan selama seluruh durasi area.
- Tidak memberi damage. Rekan satu tim tidak terkena efek negatif.
- Efek tidak boleh menembus cover solid. Disk dan batas area harus terlihat oleh lawan, dengan jeda indikator singkat sebelum pulse kontrol dimulai.

**Alasan pembatasan:** Slow area + larangan lompat sepanjang durasi 3 detik akan menjadi hard CC yang terlalu kuat, terutama saat beberapa rekan satu tim memfokuskan target. Mengunci lompatan hanya pada pulse awal masih memberi rasa “terhisap/tertahan”, tetapi lawan tetap bisa bergerak keluar dan membalas.

### 9.5 Passive — masih perlu diputuskan

Setelah cara kerja senjata utama dipastikan, SpinStriker perlu passive yang memberi reward atas akurasi tanpa menambah raw damage berlebihan. Kandidat awal: **Momentum** — direct hit dengan Disk Thrower memberi satu stack singkat (maksimal dua); stack meningkatkan kecepatan proyektil berikutnya, bukan damage. Nilai dan durasi stack harus diuji bersama jangkauan serta jeda antarlempar.

Passive ini sengaja belum dikunci karena mekanik disk (termasuk apakah disk kembali ke pemain) akan menentukan apakah passive berbasis hit, catch, atau timing lebih cocok.

### 9.6 Counterplay dan batas kekuatan

- Lawan dapat menghindari disk melalui gerakan, strafe, dan cover.
- Disk tidak dapat menembus blok solid atau memberi damage berulang pada target yang sama selama satu lemparan.
- Vacuum Disk mempunyai indikator jelas, area terbatas, durasi singkat, dan tidak memberi damage.
- Larangan lompat hanya pada pulse awal; pemain tetap dapat melarikan diri dari area.
- SpinStriker tidak mendapat armor berat, Speed permanen, shield, teleport, atau burst melee tambahan.
- Dampak terbaiknya muncul saat rekan tim memanfaatkan target yang diperlambat, bukan saat SpinStriker menghabisi target sendirian.

**Keputusan desain sementara:** pertahankan dua ide skill Hadziq, tetapi jadikan Dual Beheaded burst dua proyektil yang terukur dan Vacuum Disk sebagai alat setup/team utility, bukan alat mengunci lawan tanpa respons. Jangan implementasikan angka ini sebelum mekanik utama Disk Thrower dan passive disepakati.
