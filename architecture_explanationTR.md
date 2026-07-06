# Nostr Mesajlaşma Uygulaması — Mimari Detaylı İnceleme

## 1. Kimlik Sistemi

Kimliğiniz bir **secp256k1 anahtar çiftidir** (Bitcoin ile aynı kriptografi).

```mermaid
flowchart LR
    A[İlk Açılış] --> B[PreferencesManager]
    B -->|"Anahtar var mı?"| C{SharedPreferences Kontrol}
    C -->|Hayır| D[Yeni KeyPair Oluştur]
    C -->|Evet| E[Mevcut özel anahtarı yükle]
    D --> F[SharedPreferences'a kaydet]
    F --> G[NostrDataSource başlatıldı]
    E --> G
```

- **Özel anahtar (Private Key)** → Android `SharedPreferences` içinde hex olarak saklanır (`nostr_prefs` → `private_key_hex`)
- **Açık anahtar (Public Key)** → özel anahtardan türetilir, benzersiz kimliğiniz olarak kullanılır (kullanıcıların paylaştığı "hex kodu")
- **Sunucu hesabı yok** — kimliğiniz anahtar çiftinizin kendisidir. Özel anahtarı kaybederseniz = kimliği kaybedersiniz.

> [!WARNING]
> Özel anahtar şifrelenmemiş `SharedPreferences` içinde saklanır. Root'lanmış cihazlarda erişilebilir. Üretim uygulamasında Android Keystore kullanılmalıdır.

---

## 2. Ağ Katmanı — Nostr Röleleri

Uygulamanın **kendi sunucusu YOKTUR**. Bunun yerine, WebSocket üzerinden **3 halka açık Nostr rölesine** eşzamanlı olarak bağlanır:

| Röle | URL |
|------|-----|
| Damus | `wss://relay.damus.io` |
| nos.lol | `wss://nos.lol` |
| Nostr Band | `wss://relay.nostr.band` |

```mermaid
flowchart TB
    App[Uygulamanız] -->|WebSocket| R1[relay.damus.io]
    App -->|WebSocket| R2[nos.lol]
    App -->|WebSocket| R3[relay.nostr.band]
    
    R1 <-->|Olaylar| Other1[Diğer Kullanıcılar]
    R2 <-->|Olaylar| Other2[Diğer Kullanıcılar]
    R3 <-->|Olaylar| Other3[Diğer Kullanıcılar]
```

### Neden birden fazla röle?
- **Yedeklilik** — bir röle çökerse, mesajlar diğerleri üzerinden ulaşır
- **Teslimat olasılığı** — alıcının aynı rölelerden yalnızca BİRİNE abone olması yeterlidir
- **Her giden olay TÜM bağlı rölelere gönderilir** (`sendToAllRelays()`)

### Bağlantı yaşam döngüsü:
1. `connect()` → 3 rölenin tümüne OkHttp WebSocket bağlantıları oluşturur
2. Her başarılı bağlantıda → `subscribeAll()` filtre abonelikleri gönderir
3. Hata durumunda → **otomatik yeniden bağlanma** üstel geri çekilme ile (3sn → 6sn → 12sn → ... → maks 30sn)
4. Ping aralığı: Bağlantıları canlı tutmak için 30 saniye

---

## 3. Mesajlar Nasıl İletilir?

### Özel Mesajlar (DM'ler) — NIP-04

Özel mesajlar **Nostr kind 4** (NIP-04 şifreli DM'ler) kullanır:

```mermaid
sequenceDiagram
    participant A as Gönderen Uygulama
    participant R as Röle(ler)
    participant B as Alıcı Uygulama
    
    A->>A: NIP-04 ile içeriği şifrele (gönderen privkey + alıcı pubkey ile paylaşılan sır)
    A->>R: kind:4 olayı yayınla (şifreli içerik + alıcı "p" etiketi)
    R->>R: Olayı sakla
    B->>R: Filtre ile abone ol: {kinds:[4], #p:[benimPubKey]}
    R->>B: Eşleşen olayları ilet
    B->>B: NIP-04 ile şifre çöz (alıcı privkey + gönderen pubkey ile paylaşılan sır)
```

**Şifreleme:** NIP-04, gönderenin özel anahtarı ile alıcının açık anahtarı arasında ECDH (Eliptik Eğri Diffie-Hellman) ile türetilen paylaşılan bir sır kullanarak AES-256-CBC şifrelemesi yapar.

### Şifreli yükün içindeki mesaj formatı:

Uygulama **önek tabanlı çoklama** kullanır — tek bir DM kanalı birden fazla veri türü taşır:

| Önek | Format | Amaç |
|------|--------|------|
| `REQ:` | `REQ:kullanıcıadı` | Kişi isteği |
| `ACC:` | `ACC:kullanıcıadı` | Kişi kabul |
| `MSG:` | `MSG:kullanıcıadı:içerik` | Gönderen adıyla sohbet mesajı |
| `GINV:` | `GINV:grupId:grupAdı` | Grup daveti |
| `GACC:` | `GACC:grupId` | Grup daveti kabulü |
| *(yok)* | düz metin | Eski/yedek mesaj |

### Genel Sohbet — Kind 20001 (Geçici)

Genel sohbet **özel olay türü 20001** kullanır (geçici aralık 20000-29999):
- **Şifreli DEĞİLDİR** — içerik düz metindir
- `["c", "nostr-messaging-app"]` ile etiketlenir, böylece yalnızca bu uygulamanın kullanıcıları görür
- Bu uygulamanın herhangi bir kullanıcısına görünür, diğer Nostr istemcilerinde görünmez

### Grup Sohbeti — Kind 20002 (Geçici)

Grup mesajları **özel olay türü 20002** kullanır:
- **Şifreli DEĞİLDİR** — içerik JSON formatındadır: `{"text": "...", "senderName": "..."}`
- `["c", "nostr-messaging-app"]` VE `["group", "grupId"]` ile etiketlenir
- `groupId`'yi bilen herhangi bir kullanıcı bunları okuyabilir (gruba özel şifreleme yoktur)

> [!CAUTION]
> Genel sohbet ve grup sohbet mesajları **ŞİFRELİ DEĞİLDİR**. Rölede herkese açık olaylardır, yalnızca özel `kind` numarası ve uygulama etiketi ile korunur — diğer Nostr istemcileri bunları görmezden gelir. Kind 20001/20002 için filtre yazan herhangi biri bunları okuyabilir.

---

## 4. Çevrimdışı Mesajlar Nerede Saklanır?

Kilit soru budur. Cevap: **rölelerde**.

```mermaid
flowchart LR
    subgraph "B çevrimdışıyken A mesaj gönderir"
        A[Kullanıcı A] -->|Olayı yayınla| Relay[(Röle Depolaması)]
    end
    
    subgraph "Daha sonra B çevrimiçi olur"
        Relay -->|"REQ filtresi: son 100 DM"| B[Kullanıcı B]
    end
```

### Kullanıcı çevrimdışıyken akış:

1. **Gönderen** şifreli DM olayını 3 rölenin tümüne yayınlar
2. **Röleler olayı** kendi veritabanlarında saklar (her rölenin kendi saklama politikası vardır)
3. **Alıcı çevrimiçi olur** → rölelere bağlanır → abonelik filtresi gönderir:
   ```json
   {"kinds": [4], "limit": 100, "#p": ["alıcı_pubkey"]}
   ```
4. **Röle** bu filtreye uyan tüm saklanan olaylarla yanıt verir
5. **Uygulama** şifreleri çözer ve yerel Room veritabanına kaydeder

### Röleler mesajları ne kadar süre saklar?

Bu tamamen her rölenin saklama politikasına bağlıdır:

| Röle | Tipik Saklama Süresi |
|------|---------------------|
| relay.damus.io | Birkaç hafta ile aylar arası |
| nos.lol | Haftalar ile aylar arası |
| relay.nostr.band | Aylar (aynı zamanda bir indeksleyici) |

> [!IMPORTANT]
> **Rölelerin mesajlarınızı ne kadar süre saklayacağını SİZ kontrol edemezsiniz.** Röleler, gönüllüler/şirketler tarafından işletilen üçüncü taraf sunuculardır. Eski olayları istedikleri zaman temizleyebilirler. Alıcı çevrimiçi olmadan önce 3 rölenin tümü bir olayı silerse, o mesaj **kalıcı olarak kaybolur**. Uygulama abonelik başına son 100 olayı ister — daha eski mesajlar getirilmeyebilir.

### Olay Tekilleştirme

Uygulama 3 röleye bağlı olduğundan, aynı olay 3 kez gelebilir. Uygulama, kopyaları atmak için işlenmiş olay kimliklerinin bir `ConcurrentHashMap`'ini tutar (5000 ile sınırlı).

---

## 5. Yerel Depolama — Room Veritabanı

Mesajlar ulaştığında, yerel olarak bir **Room (SQLite) veritabanında** kalıcı hale getirilir (`nostr_chat_database`):

```mermaid
erDiagram
    MessageEntity {
        string id PK
        string content
        boolean isMe
        long timestamp
        string chatPubKeyHex
    }
    ContactEntity {
        string pubKeyHex PK
        string name
        boolean isApproved
        boolean isPending
    }
    ContactRequestEntity {
        string fromPubKeyHex PK
        string name
        long timestamp
        string status
    }
    UserProfileEntity {
        string pubKeyHex PK
        string username
    }
    GroupEntity {
        string groupId PK
        string name
        string creatorPubKeyHex
    }
    GroupMemberEntity {
        string id PK
        string groupId
        string pubKeyHex
    }
    GroupMessageEntity {
        string id PK
        string groupId
        string content
        string senderPubKeyHex
        string senderName
        long timestamp
    }
    GlobalChatMessageEntity {
        string id PK
        string content
        string senderPubKeyHex
        long timestamp
    }
```

Bu şu anlama gelir:
- **Daha önce aldığınız mesajlar çevrimdışıyken** yerel veritabanınızdan erişilebilir
- Uygulama, zaten sahip olduğunuz mesajları yeniden indirmez (olay `id`'si ile eşleştirilir)
- Ancak abonelik filtrelerindeki `limit: 100`, yeniden bağlanmada yalnızca son 100 DM'nin getirildiği anlamına gelir

---

## 6. Kişi Yönetimi Akışı

```mermaid
sequenceDiagram
    participant A as Kullanıcı A
    participant R as Röle
    participant B as Kullanıcı B
    
    A->>A: addContact(B'nin hex'i) → ContactEntity kaydet (isPending=true, isApproved=false)
    A->>R: B'ye şifreli DM gönder "REQ:kullanıcıadı"
    R->>B: DM'yi ilet
    B->>B: Kişi İstekleri ekranında göster
    B->>B: acceptContactRequest() → ContactEntity kaydet (isApproved=true)
    B->>R: A'ya şifreli DM gönder "ACC:kullanıcıadı"
    R->>A: Kabulü ilet
    A->>A: observeContactAcceptances() → approveContact()
    Note over A,B: Her iki tarafta da isApproved=true, sohbet aktif
```

**Karşılıklı ekleme kısayolu:** A, B'ye istek gönderir ve B bağımsız olarak A'ya istek gönderirse, uygulama mevcut bekleyen giden kişiyi algılar ve her iki tarafı da otomatik olarak onaylar.

---

## 7. Kullanıcı Adı Sistemi

Kullanıcı adları **özel olay türü 30078** (parametreli değiştirilebilir) kullanır:
- `["d", "nostr-messaging-app-profile"]` ve `["c", "nostr-messaging-app"]` ile etiketlenir
- İçerik: `{"username": "seçilen_ad"}`
- Kind 30078 (değiştirilebilir) olduğundan, röleler yalnızca en son olayı saklar — kullanıcı adı değişiklikleri eskisinin üzerine yazar
- Uygulama tüm kişiler için her 10 saniyede bir profil kontrolü yapar
- Bu **uygulamaya özeldir** — diğer Nostr istemcilerindeki profilinizi etkilemez

---

## 8. Özet: Veri Akışı Genel Görünümü

```mermaid
flowchart TB
    subgraph "Yerel Cihaz"
        UI[Compose Arayüzü]
        VM[ChatViewModel]
        Repo[MessageRepository]
        DB[(Room Veritabanı)]
    end
    
    subgraph "Ağ"
        NDS[NostrDataSource]
        WS1[WebSocket 1]
        WS2[WebSocket 2]
        WS3[WebSocket 3]
    end
    
    subgraph "İnternet"
        R1[relay.damus.io]
        R2[nos.lol]
        R3[relay.nostr.band]
    end
    
    UI <--> VM
    VM <--> Repo
    Repo <--> DB
    Repo <--> NDS
    NDS <--> WS1
    NDS <--> WS2
    NDS <--> WS3
    WS1 <--> R1
    WS2 <--> R2
    WS3 <--> R3
```

### Temel mimari kararlar:
1. **Özel arka uç yok** — tamamen halka açık Nostr röle altyapısına dayanır
2. **NIP-04 şifreleme** DM'ler için — uçtan uca şifreli, röleler içeriği okuyamaz
3. **Özel olay türleri** uygulamaya özel özellikler için (genel sohbet, gruplar, kullanıcı adları)
4. **Çevrimdışı mesaj teslimi** röle depolama süresine bağlıdır — garanti edilmez
5. **Yerel Room veritabanı** daha önce alınan mesajlara hızlı çevrimdışı erişim için
6. **Tekil (Singleton) NostrDataSource** tek bir WebSocket bağlantı seti sürdürmek için tüm ViewModel'ler arasında paylaşılır
