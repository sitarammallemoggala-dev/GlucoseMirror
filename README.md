# Glucose Mirror – setup guide (Firebase)

One app works on **both** phones:
- **Your phone (sender):** reads the glucose number from Vixaa's notification and uploads it to Firebase.
- **Old phone (display):** shows the latest value on a big always-on screen and checks for new data every 30 seconds.

```
Vixaa notification -> Glucose Mirror (your phone) -> Firebase -> Glucose Mirror (old phone, big screen)
```

The app uses Firebase's REST API, so you do **not** need google-services.json or any Firebase SDK.

---------------------------------------------------------------------
## STEP 1 - Create the free Firebase database (10 min, browser only)
---------------------------------------------------------------------
1. Go to https://console.firebase.google.com and sign in with a Google account.
2. Click **Create a project**, name it `glucose-mirror`, and turn Google Analytics OFF. Then click **Create**.
3. In the left menu, click **Build > Realtime Database > Create Database**.
4. Choose a location (Singapore `asia-southeast1` is closest to India). Select **Start in locked mode** and click **Enable**.
5. Open the **Rules** tab, replace everything with the rules below, and click **Publish**:

```json
{
  "rules": {
    ".read": false,
    ".write": false,
    "glucose": {
      "$code": {
        ".read": true,
        ".write": true
      }
    }
  }
}
```

6. Open the **Data** tab and copy the URL at the top. It looks like
   `https://glucose-mirror-xxxxx-default-rtdb.asia-southeast1.firebasedatabase.app`

Privacy note: only someone who knows your 16-character pairing code can read the value. Keep the code private.

---------------------------------------------------------------------
## STEP 2 - Get the APK (choose A or B)
---------------------------------------------------------------------

### Option A - Build in the cloud with GitHub (no software to install)
1. Create a free account at https://github.com.
2. Click **+ > New repository**, name it `glucose-mirror`, choose **Private**, and click **Create repository**.
3. Click **uploading an existing file**. Unzip GlucoseMirror.zip on your PC and drag **all the contents** of the
   `GlucoseMirror` folder (app, gradle, build.gradle, settings.gradle, ...) into the page. Then click **Commit changes**.
4. Open the **Actions** tab. A job named **Build APK** starts automatically and takes about 3-5 minutes.
   - If it doesn't appear (Windows/Mac sometimes skip the hidden `.github` folder), go to **Actions > New workflow >
     set up a workflow yourself**, paste the contents of `.github/workflows/build-apk.yml`, and click **Commit**.
5. When the job shows a green tick, open it. Under **Artifacts**, download **GlucoseMirror-APK**,
   then unzip it to get **app-debug.apk**.

### Option B - Android Studio on your PC
1. Install Android Studio from https://developer.android.com/studio.
2. Click **File > Open** and select the `GlucoseMirror` folder. Wait for "Gradle sync" to finish. If you're asked to
   download Gradle or the SDK, click Yes.
3. Click **Build > Build App Bundle(s)/APK(s) > Build APK(s)**, then click **locate** in the popup.
   The file is `app/build/outputs/apk/debug/app-debug.apk`.

---------------------------------------------------------------------
## STEP 3 - Install the APK on BOTH phones
---------------------------------------------------------------------
1. Copy `app-debug.apk` to each phone using a USB cable, Google Drive, WhatsApp "send to yourself", or similar.
2. Tap the file. When Android asks, allow **Install unknown apps** for that source (Files / Drive / Chrome).
3. If Play Protect warns you, tap **More details > Install anyway**. The app is unsigned for the Play Store, which is normal for a personal app.
4. Open **Glucose Mirror**.

---------------------------------------------------------------------
## STEP 4 - Set up YOUR phone (sender, where Vixaa runs)
---------------------------------------------------------------------
1. Paste the Firebase URL. Keep the generated **pairing code** and write it down.
2. Leave "Vixaa package name" empty for now and tap **SAVE SETTINGS**.
3. **A. Android 13 or newer:** tap button A, then the **three-dot menu at the top right > Allow restricted settings**.
   (Android blocks notification access for sideloaded apps until you do this.)
4. **B.** Tap button B and turn ON **Glucose Mirror**.
5. **C.** Tap button C and set Glucose Mirror to **Don't optimise / Unrestricted**. On Xiaomi, Oppo, Vivo, Realme,
   or Samsung, also turn on **Autostart** and set battery to **No restrictions** in App info.
6. **D.** Tap **Send TEST value**. You should see "OK: Sent 123". In Firebase > Data you'll see glucose > your code.
7. Wait for the next Vixaa reading. The status section shows the notification text and "Sent 125 ..." or similar.
   - If it says "Last Vixaa notification: none yet", look at the "Apps that recently posted notifications" list,
     find Vixaa's package name, copy it into the "Vixaa package name" box, and tap Save.
   - Vixaa must show a **persistent notification with the glucose number**. Turn that on in Vixaa's settings if needed.

---------------------------------------------------------------------
## STEP 5 - Set up the OLD phone (bedroom display)
---------------------------------------------------------------------
1. Enter the **same Firebase URL** and the **same pairing code** as your phone, then tap SAVE.
2. Tick **Open the big display automatically** and tap **START BIG DISPLAY**.
3. The screen shows:
   - a big number with a trend arrow: green 70-180, orange 181-250, red below 70 or above 250 (mmol is converted)
   - "x min ago" below it
   - grey with **NO NEW DATA** if nothing new has arrived for 10 minutes
4. Tap the screen to switch between dim and bright (dim is good for the bedroom at night). Long-press to open settings.
5. Recommended phone settings:
   - Keep it plugged into a charger.
   - Settings > Display > Screen timeout = maximum. The app keeps the screen on while it's open.
   - Settings > Security > **App pinning / Screen pinning** ON, then pin Glucose Mirror so it can't be closed by accident.
   - Keep it connected to home Wi-Fi.

---------------------------------------------------------------------
## Troubleshooting
---------------------------------------------------------------------
| Problem | Fix |
|---|---|
| TEST says HTTP 401 / Permission denied | Firebase rules weren't published, or the URL is wrong |
| TEST says Error: Unable to resolve host | Check the URL and internet connection |
| Old phone shows "Waiting for first reading" | Check that the pairing code is identical on both phones |
| Sender stops after some time | Battery optimisation / Autostart (Step 4.5) |
| "No glucose number found in: ..." | Send me the exact text shown and I'll adjust GlucoseParser.java |
| Very old phone (Android 5/6) can't connect | Install Google Play Services updates, or use an Android 7+ phone |

## Safety
This is a convenience display only. It may lag, stop, or show wrong values if Vixaa changes
its notification. Keep Vixaa's own alarms ON, and use Vixaa or your meter for all treatment decisions.
