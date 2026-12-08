# NurKalem

**Huawei MatePad 12X** ve **3. Nesil M-Pencil** uyumlu; el yazısı, gerçek zamanlı ortak belge düzenleme, çevrimdışı/bulut senkronizasyonu, PDF işaretleme, sesli not, OCR araması, uçtan uca şifreleme (AES-256-GCM) ve **Risale-i Nur Okuma Programı (`com.yukselis.okuma`)** entegrasyonuna sahip modern Android not uygulaması.

---

## Temiz Mimari ve Paket Yapısı

Uygulama Kotlin, Jetpack Compose (Material 3) ve MVVM + Repository mimarisiyle modüler olarak tasarlanmıştır:

```text
app/src/main/java/com/example/
├── MainActivity.kt                        # Edge-to-edge, App Check, Deep Link & Auth Gate
├── security/
│   ├── AppCheckConfig.kt                  # Firebase App Check yapılandırması
│   └── E2eeCryptoManager.kt               # AES-256-GCM donanım + PBKDF2 çapraz cihaz kasası
├── data/
│   ├── model/NoteModels.kt                # Firestore & domain veri modelleri
│   ├── local/                             # Room SQLite çevrimdışı önbellek & DataStore ayarları
│   └── remote/                            # Firestore gerçek zamanlı senkronizasyon & Gemini OCR
├── features/
│   ├── handwriting/                       # M-Pencil basınç/avuç içi reddetme tuvali & kalem uçları
│   ├── pdf/                               # Native PdfRenderer işaretleme & PdfDocument dışa aktarma
│   ├── audio/                             # MediaRecorder / MediaPlayer sesli not modülü
│   └── notifications/                     # Zamanlanmış çalışma hatırlatıcıları
├── integration/risale/
│   ├── RisaleCatalog.kt                   # Risale-i Nur Külliyatı dizini & otomatik atıf ayrıştırıcı
│   └── RisaleDeepLinkContract.kt          # nurkalem:// URL şeması & Intent paylaşım köprüsü
└── ui/
    ├── theme/                             # Kağıt Açık, Gece Koyu ve Sepya Okuma temaları
    ├── auth/                              # Jetpack Credential Manager Google Sign-In
    ├── workspace/                         # MatePad tablet bölünmüş ekran & telefon kabuğu
    ├── editor/                            # Metin, El Yazısı, PDF ve Ses birleşik stüdyosu
    ├── risale/                            # Özelleştirilebilir okuma stüdyosu & URL test köprüsü
    ├── notifications/                     # Uygulama içi bildirim merkezi
    └── settings/                          # Tema, çevrimdışı mod, M-Pencil ve E2EE ayarları
```

---

## Risale-i Nur Okuma Programı (`com.yukselis.okuma`) Entegrasyonu

NurKalem, okuma uygulamasından doğrudan metin aktarımı ve risale etiketleme için üç standart arayüz sunar:

1. **Özel URL Şeması (`nurkalem://`)**:
   ```text
   nurkalem://import?book=Sözler&section=Birinci+Söz&page=11&text=<Alıntı>&tags=iman,tefekkür&source=com.yukselis.okuma
   nurkalem://risale?book=Mektubat&section=Birinci+Mektup
   nurkalem://note/<noteId>
   ```
2. **Metin Seçim Menüsü (`ACTION_PROCESS_TEXT`)**: Okuma uygulamasında metin seçildiğinde açılan menüde doğrudan **"NurKalem'e Aktar"** eylemi görünür.
3. **Android Paylaş Hedefi (`ACTION_SEND`, `text/plain`)**: Paylaş menüsünden NurKalem seçildiğinde eser, bölüm ve sayfa bilgisi otomatik algılanarak yeni nota aktarılır.

---

## GitHub Üzerinde Otomatik APK Oluşturma

Projede hazır bulunan [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) iş akışı sayesinde kodu GitHub'a gönderdiğinizde APK otomatik üretilir:

### 1. Hızlı Debug APK (Ek ayar gerekmez)
1. AI Studio'dan projeyi **GitHub'a Gönder** seçeneğiyle deponuza aktarın.
2. GitHub deponuzda **Actions > Build NurKalem APK** sekmesine gidin.
3. Tamamlanan işin altındaki **Artifacts > NurKalem-APK** bağlantısından `NurKalem-debug.apk` dosyasını indirin.

### 2. GitHub Releases Üzerinde Sürüm Yayınlama
Bir sürüm etiketi (`v1.0.0` gibi) oluşturup gönderdiğinizde APK otomatik olarak **Releases** sayfasına eklenir:
```bash
git tag v1.0.0
git push origin v1.0.0
```

### 3. İmzalı Release APK için Opsiyonel GitHub Secrets
Üretim (release) imzalı APK oluşturmak için **GitHub Repo > Settings > Secrets and variables > Actions** bölümüne şu anahtarları ekleyebilirsiniz:
- `KEYSTORE_BASE64`: Upload `.jks` dosyanızın Base64 metni (alias: `upload`)
- `STORE_PASSWORD`: Keystore parolası
- `KEY_PASSWORD`: Anahtar parolası
- `GOOGLE_SERVICES_JSON_BASE64` *(opsiyonel)*: `app/google-services.json` dosyası depoda yoksa Base64 hali
