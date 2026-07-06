# NOSTR PROTOKOLÜ ÜZERİNDE MERKEZİYETSİZ ANLIK MESAJLAŞMA UYGULAMASI - POSTER TASLAĞI

Bu belge, yüklediğiniz proje raporu ve poster şablonları baz alınarak, posterinizin bölümlerini, yazılarını ve görsel yerleşim önerilerini içermektedir.

---

## 📌 POSTER YERLEŞİM PLANI (GENEL HATLAR)

**Üst Kısım (Header):**
- Başlık, Alt Başlık, Yazar ve Danışman bilgileri.
- Üniversite ve Bölüm logoları.

**Sol Sütun:**
- Giriş ve Amaç
- *Görsel:* Merkezi vs Merkeziyetsiz Ağ Şeması

**Orta Sütun (En Geniş Alan):**
- Bulgular (Geliştirilen mimari ve teknik özellikler)
- *Ekran Görüntüleri:* Uygulama arayüzünden seçilmiş 2-3 adet çarpıcı ekran fotoğrafı.
- *Grafik/Şema:* Uygulamanın 4 Katmanlı Mimari Şeması (Clean Architecture).

**Sağ Sütun:**
- QR Kod Entegrasyonu & Ek Özellikler (Kısa madde)
- Sonuç ve Öneriler
- *Tablo Önerisi:* Nostr Event Kind Tablosu veya Referanslar

---

## 📝 POSTER METİNLERİ

### 1. BAŞLIK BÖLÜMÜ
**Başlık:** NOSTR Protokolü Üzerinde Merkeziyetsiz Anlık Mesajlaşma Uygulaması
**Alt Başlık:** Android, Kotlin, Jetpack Compose ve Clean Architecture ile Güvenli İletişim
**Öğrenci:** [Adınız Soyadınız]  |  **Danışman:** [Danışman Adı]

---

### 2. GİRİŞ VE AMAÇ
Günümüzde popüler anlık mesajlaşma uygulamaları (WhatsApp, Telegram vb.) merkezi sunucu mimarilerine bağımlıdır. Bu durum; **sansür riski**, **tek nokta hatası (single point of failure)** ve **kullanıcı verilerinin üçüncü taraflarca kontrol edilmesi** gibi temel yapısal sorunlar barındırır.

Bu projenin amacı; merkezi bir otoriteye ihtiyaç duymadan kriptografik anahtarlarla çalışan Nostr (Notes and Other Stuff Transmitted by Relays) protokolü üzerinde, tamamen merkeziyetsiz, güvenli ve "Clean Architecture" prensiplerine uygun modern bir Android anlık mesajlaşma uygulaması geliştirmektir.

> **💡 Görsel Önerisi (Buraya):** Geleneksel merkezi sunucu yapısını (ortada tek bir sunucu, etrafında cihazlar) ve Nostr'un merkeziyetsiz relay yapısını (dağıtık ağ) karşılaştıran basit ve şık bir vektörel ikon/grafik eklenebilir.

---

### 3. BULGULAR (Teknik Altyapı ve Özellikler)
Proje kapsamında gerçekleştirilen temel geliştirme ve bulgular şunlardır:

- **Kriptografik Güvenlik:** NIP-04 standardı ile AES-256-CBC tabanlı uçtan uca şifreli özel mesajlaşma (DM) sağlandı. Kimlik doğrulamaları için *secp256k1* eğrisi üzerinde **Schnorr imzaları** kullanıldı.
- **Kesintisiz ve Merkeziyetsiz Bağlantı:** Üç farklı bağımsız Nostr relay sunucusuna (Damus, Nos.lol, Nostr.band) eş zamanlı WebSocket bağlantısı kurularak sansüre karşı direnç elde edildi.
- **Gelişmiş Algoritmalar:** Relay'lerden gelen mükerrer verileri engellemek için *ConcurrentHashMap tabanlı Event Deduplikasyon (Tekilleştirme)* algoritması ve kopmalara karşı *Üstel Geri Çekilme (Exponential Backoff)* yeniden bağlantı mekanizması geliştirildi.
- **Modern Arayüz ve "Offline-First":** Uygulama arayüzü Jetpack Compose kullanılarak "Liquid Glass" (Cam tasarımı) diliyle inşa edildi. Room Database kullanılarak veriler önce yerele kaydedildi ve kullanıcılara gecikmesiz bir deneyim sunuldu.

> **📱 Ekran Görüntüsü Önerileri (Bu bölümün çevresine):**
> 1. **Sohbet Listesi (HomeScreen):** "Liquid Glass" tasarımını ve koyu lacivert/cyan renk paletini gösteren ana sayfa. (İnsanların uygulamanın modernliğini görmesi için çok önemli).
> 2. **Sohbet Detay Ekranı (ChatDetailScreen):** Şifreli özel mesajlaşmayı kanıtlamak adına mesajlaşma balonlarını gösteren sayfa.
> 3. **QR Kod Ekranı:** Public key paylaşımını gösteren bölüm (Merkeziyetsiz kimlik yönetimini vurgular).

> **📊 Grafik/Şema Önerisi (Bulguların altına veya yanına):** 
> Rapordaki *"4 Katmanlı Clean Architecture"* (UI -> ViewModel -> Repository -> Veri Katmanı) şemasını buraya eklemek uygulamanın mühendislik kalitesini gösterecektir.

---

### 4. SONUÇ VE ÖNERİLER
Proje sonucunda; merkezi sunucu risklerinden tamamen arındırılmış, NIP standartlarıyla tam uyumlu, kriptografik olarak güvenli ve yüksek performanslı bir Android mesajlaşma uygulaması başarıyla hayata geçirilmiştir. Nostr protokolünün, ifade özgürlüğünü ve mahremiyeti koruyan iletişim sistemleri için güçlü bir altyapı sunduğu kanıtlanmıştır.

**Gelecek Çalışmalar ve Öneriler:**
- Mevcut NIP-04 şifrelemesi yerine bilinen zafiyetleri gideren daha güvenli **NIP-44 (Versioned Encryption)** standardına geçilmesi.
- Private key (Özel anahtar) güvenliğinin en üst düzeye çıkarılması için donanım destekli **Android Keystore** entegrasyonunun sağlanması.
- Ağsız ortamlarda mesaj gönderimi için çevrimdışı mesaj kuyruğu (offline queue) sisteminin eklenmesi planlanmaktadır.

> **📋 Tablo Önerisi (Boşluk kalırsa sağ alt köşeye):**
> Nostr yeteneklerini göstermek için rapordaki *Çizelge 1.1 (Temel Özellikler ve Nostr Event Kind'ları)* tablosu sadeleştirilerek eklenebilir. (Örn: Özel Mesaj -> Kind 4, Genel Sohbet -> Kind 20001).
