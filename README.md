# 🛡️ Kavach — Strict Mode (Phone + Tablet + Laptop)

<p>
<img src="docs/screens/3_home_active.png" width="200"/>
<img src="docs/screens/6_blocklist.png" width="200"/>
<img src="docs/screens/5_focus_running.png" width="200"/>
<img src="docs/screens/8b_blocked_app.png" width="200"/>
</p>

Banking exam की तैयारी के लिए एक ऐसा lock जो **चुने हुए दिनों (जैसे 200 दिन) तक किसी भी तरह नहीं हटता**।

## क्या-क्या block होता है

| Category | क्या होगा |
|---|---|
| Social media | Instagram, Threads, Facebook, Messenger, X (Twitter), Snapchat, Pinterest, TikTok… — app + website |
| Telegram (सारे) | Telegram, Telegram X, Plus, Nekogram, Graph, iMe, Vidogram… **और हर नया Telegram-based app** (code से पहचान) |
| Short video | ShareChat, Moj, Josh, Chingari, MX TakaTak, Roposo, Likee |
| LinkedIn, Reddit, Discord | app + website |
| WhatsApp Business | सिर्फ Business — normal WhatsApp चलता रहेगा |
| Dating / live chat | Tinder, Bumble, Hinge, Bigo Live… |
| AI girlfriend / companion | Character.AI, Replika, Chai, Talkie, Janitor… (ChatGPT, Gemini, Claude चलते रहेंगे) |
| Lock तोड़ने वाले tools | **हर VPN app** (अपने-आप पहचान), Parallel Space / Dual Space / VMOS, APKPure / Aptoide / F-Droid / GetApps, Shizuku, LADB, Termux, DNS changers, Tor |
| दूसरे browsers | Firefox, Opera, Brave, Edge, UC, Mi Browser… **और हर नया browser** (अपने-आप पहचान) — सिर्फ Chrome चलेगा |
| Adult content | Family DNS (adult + proxy sites बंद, Google/YouTube SafeSearch) + Chrome SafeSites + गलत search typing पर रोक |
| YouTube Shorts | YouTube चलेगा, Shorts नहीं |

## और features

- **🆘 SOS (Urge) button:** मन भटके तो दबाइए — 60 सेकंड breathing, आपका लक्ष्य, "कितने दिन से strong", और क्या करें।
- **⏱️ Deep Focus timer:** 25 / 50 / 90 / 120 मिनट; Focus में YouTube भी बंद। रोज़ के मिनट, 🔥 streak, कुल घंटे।
- **📊 Stats:** कितने दिन से strong, आज कितनी बार रोका, कुल कितनी बार।

## Lock कितना पक्का है (Device Owner mode)

Lock के दौरान ये सब **बंद** रहता है:

- Kavach को uninstall / force stop / data clear करना
- Accessibility बंद करना (बंद करें तो अपने-आप फिर चालू)
- Safe Mode, Settings से factory reset
- APK file से कोई भी app install करना
- Blocked app Play Store से download करना (download हुआ तो तुरंत अपने-आप uninstall)
- VPN, Private DNS बदलना, date/time बदलना
- USB debugging / ADB, दूसरा user, guest, work profile, Dual apps / Second space
- Chrome Incognito

**अगर कोई data clear करके lock तोड़ने की कोशिश करे → lock फिर से 200 दिन का हो जाता है।**

### ईमानदारी से — जो कोई app नहीं रोक सकता
- **Recovery mode से पूरा phone wipe** (power + volume buttons) — इसमें सारा data चला जाता है।
- दूसरा phone/device।
- आप ख़ुद developer हैं — नया code लिखकर "कमज़ोर" version बनाना। इससे बचने के लिए setup के बाद signing key किसी भरोसेमंद व्यक्ति को दे दें।

---

## 📱 Phone / Tablet setup (Xiaomi Pad 8, OnePlus Nord 5)

> ⚠️ Device Owner सिर्फ तब बनता है जब phone में **कोई account न हो** और **एक ही user** हो। Data नहीं जाता, बस accounts कुछ मिनट के लिए हटाने हैं।

### Step 1 — Laptop पर ADB
1. यहाँ से **SDK Platform-Tools for Windows** download करें: https://developer.android.com/tools/releases/platform-tools
2. ZIP को `C:\platform-tools` में extract करें।
3. उस folder में address bar पर `cmd` लिखकर Enter दबाएँ।

### Step 2 — Phone तैयार करें
1. **Developer options चालू करें:**
   - Xiaomi: Settings › About › *OS version* पर 7 बार tap
   - OnePlus: Settings › About device › Version › *Build number* पर 7 बार tap
2. Developer options में **USB debugging** चालू करें।
   - Xiaomi पर **"USB debugging (Security settings)"** और **"Install via USB"** भी चालू करें (ये Mi account से sign-in माँगता है — इसे accounts हटाने से **पहले** करें)।
3. **Dual apps / Second space (Xiaomi)** या **Parallel apps / App cloner (OnePlus)** बंद करें, उनके clone apps हटाएँ।
4. **सारे accounts हटाएँ:** Settings › Accounts & sync / Users & accounts › Google, Mi account / OnePlus account, WhatsApp वगैरह सब remove करें।

### Step 3 — Kavach install + Device Owner
1. `Kavach.apk` download करें: https://github.com/Ravijha11/Social-media-block/raw/main/releases/Kavach.apk
2. Phone को USB से laptop से जोड़ें, phone पर "Allow USB debugging" → Allow।
3. Laptop के cmd में:
   ```
   adb devices
   adb install Kavach.apk
   adb shell dpm set-device-owner com.ravi.kavach/.AdminReceiver
   adb shell pm grant com.ravi.kavach android.permission.WRITE_SECURE_SETTINGS
   ```
   `Success: Device owner set to package…` दिखना चाहिए।
4. अब सारे accounts **वापस जोड़ लें**।

### Step 4 — App में
1. Kavach खोलें › **Setup** tab: सारे steps हरे ✅ होने चाहिए
   (Accessibility अपने-आप चालू हो जाएगी, Battery छूट + Autostart दें)।
2. **Block list** tab में देख लें क्या-क्या block होगा।
3. **होम** › 200 दिन › अपना लक्ष्य लिखें › **Strict Mode शुरू करें** › `मैं तैयार हूँ` लिखें।

दूसरे device (tablet) पर Step 2–4 दोहराएँ।

### आम errors
| Error | हल |
|---|---|
| `there are already some accounts on the device` | कोई account बाकी है — Settings › Accounts में सब हटाएँ |
| `there are already several users on the device` | Dual apps / Second space / Parallel apps बंद करें, फिर phone restart |
| `Not allowed to set the device owner because… provisioned` | Phone पहले से किसी MDM में है — पहले उसे हटाना होगा |
| Xiaomi पर `SecurityException` | "USB debugging (Security settings)" चालू करें |

---

## 💻 Laptop (Windows 10/11)

1. इस repo के `laptop` folder से `Kavach-Laptop-Setup.ps1` और `Run-Kavach-Setup.bat` एक ही folder में download करें (या पूरा repo ZIP: Code › Download ZIP)।
2. `Run-Kavach-Setup.bat` पर double-click › "Yes" (Admin)।
3. `I AM READY` लिखें।

ये करता है: Chrome + Edge में सारी websites block, SafeSearch, Incognito बंद, पूरे laptop का Family DNS, Telegram Desktop / Discord / Firefox / Brave / Opera… नहीं खुलेंगे, हर घंटे दोबारा लागू, 200 दिन बाद अपने-आप unlock।

> ⚠️ **ज़रूरी:** आप laptop के Administrator हैं, तो admin बनकर ये हटा सकते हैं। असली lock के लिए:
> रोज़ का काम एक **Standard (non-admin) account** से करें और admin password किसी भरोसेमंद व्यक्ति को दे दें।

---

## 🔄 Update
Lock के दौरान APK file से install बंद रहता है। इसलिए: नया signed APK repo में `releases/Kavach.apk` पर push करें (versionCode बड़ा होना चाहिए) → app में **Setup › Update देखें**।
App वहीं से (`raw.githubusercontent.com/.../main/releases/Kavach.apk`) download करके install कर लेता है। इसके लिए repo **public** रहना चाहिए।

सबसे ताज़ा APK हमेशा: https://github.com/Ravijha11/Social-media-block/raw/main/releases/Kavach.apk

## 🔐 Signing key
APK हमेशा एक ही key से sign होना चाहिए (GitHub Secrets: `KAVACH_KEYSTORE_B64`, `KAVACH_STORE_PASS`)। Key बदली तो Device Owner वाला app update नहीं होगा।

## Lock खत्म होने के बाद
सब अपने-आप normal हो जाता है (छुपे हुए apps वापस, DNS normal)। चाहें तो Setup › **Device Owner हटाएँ** › फिर Kavach uninstall करें।
