# Nostr Mesajlaşma Uygulaması

Bu proje, Nostr protokolünü kullanan merkeziyetsiz, uçtan uca şifreli (NIP-04) bir Android mesajlaşma uygulamasıdır. Herhangi bir merkezi sunucuya ihtiyaç duymadan doğrudan açık Nostr röleleri üzerinden haberleşme sağlar. 

Uygulama, kullanıcıların güvenli bir şekilde birbirleriyle mesajlaşmasını, arkadaş eklemesini ve genel sohbet odalarına katılmasını sağlamak amacıyla geliştirilmiştir.

## ✨ Özellikler

- **Merkeziyetsiz Kimlik:** Kimliğiniz bir `secp256k1` anahtar çiftinden ibarettir. E-posta veya telefon numarası gerekmez.
- **Uçtan Uca Şifreli DM'ler (NIP-04):** Özel mesajlar gönderici ve alıcı arasında şifrelenir. Röleler veya ağ üzerindeki başkaları içeriği okuyamaz.
- **Genel ve Grup Sohbetleri:** Uygulamaya özel tanımlanmış olay (event) türleri ile genel veya grup içi şifresiz mesajlaşma yeteneği.
- **Kişi Yönetimi:** Kullanıcı arama, kişi ekleme isteği gönderme ve kabul etme akışları.
- **Çevrimdışı Destek:** Gelen ve giden mesajlar cihaz üzerinde Room veritabanında saklanır. Çevrimdışı iken eski mesajlara erişilebilir.
- **Otomatik Röle Yönetimi:** Bağlantı koptuğunda üstel geri çekilme (exponential backoff) mantığıyla otomatik olarak rölelere yeniden bağlanır.

## 🛠 Kullanılan Teknolojiler

- **Platform:** Android
- **Dil:** Kotlin
- **Arayüz:** Jetpack Compose
- **Yerel Veritabanı:** Room (SQLite)
- **Ağ İletişimi:** OkHttp (WebSocket)
- **Mimari:** MVVM (Model-View-ViewModel)
- **Kriptografi:** Secp256k1 (Bitcoin kriptografisi), AES-256-CBC

## 🏗️ Mimari ve Çalışma Mantığı

Uygulamanın kendi sunucusu **yoktur**. Bunun yerine 3 farklı genel Nostr rölesine eşzamanlı olarak bağlanır:
- `wss://relay.damus.io`
- `wss://nos.lol`
- `wss://relay.nostr.band`

Bu röleler mesajların iletilmesinden ve (gecici olarak) saklanmasından sorumludur.

### Mesaj Akışı:
1. **Gönderici**, mesajı (NIP-04 ile şifreleyerek) bağlı olduğu rölelere yayınlar.
2. **Röleler**, gönderilen olayı (event) geçici bir süre saklar.
3. **Alıcı**, uygulamayı açıp rölelere bağlandığında özel filtresiyle (kendi açık anahtarını içeren) kendisine gelen son mesajları çeker ve yerel Room veritabanına kaydeder.

Detaylı mimari açıklamaları için [architecture_explanationTR.md](architecture_explanationTR.md) dosyasına göz atabilirsiniz.

## 🚀 Kurulum ve Çalıştırma

1. Projeyi bilgisayarınıza klonlayın.
2. Android Studio'yu açıp projeyi import edin.
3. Gradle senkronizasyonunun tamamlanmasını bekleyin.
4. Android sanal cihazında (Emülatör) veya fiziksel bir cihazda uygulamayı derleyip çalıştırın.

> **Uyarı:** Projede üretilen özel anahtar (Private Key) şifrelenmeden `SharedPreferences` üzerinde saklanmaktadır. Üretim (production) sürümlerinde Android Keystore kullanımı önerilir.
