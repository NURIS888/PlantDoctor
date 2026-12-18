# Android app

Kotlin, Jetpack Compose, TensorFlow Lite, Room, WorkManager. Android 8.0 or newer.

## Build and run
1. Install [Android Studio](https://developer.android.com/studio) (any recent version).
2. **File → Open** and choose this `android` folder. Wait for "Gradle sync" to finish; Android Studio downloads Gradle and the libraries the first time (needs internet, 5–15 minutes). If it offers to upgrade the Android Gradle Plugin, you can accept.
3. Connect your phone with a USB cable (turn on **Developer options → USB debugging**) or start an emulator.
4. Press **Run ▶**.

If the first build shows an error, copy the red error text and fix it before going on; it is normal for a first build to need small fixes (for example a library version that Android Studio wants newer).

## Set the server address
In `app/build.gradle.kts` change:
```kotlin
buildConfigField("String", "API_URL", "\"https://api.example.kg\"")
```
to your server, for example `"https://api.yourname.kg"`. For a server running on your own computer and the emulator, use `"http://10.0.2.2:8000"`.

## Replace the model
The app contains the first model from Section 3.6 (`app/src/main/assets/model.tflite`, 0.64 MB, 128 × 128).
After training the better model on Colab, replace that file with the new `model_int8.tflite` (rename it to `model.tflite`). The app reads the input size from the model, so no code changes are needed. Keep `labels.txt` in the same order: early_blight, late_blight, healthy.

## Release build for the field test
**Build → Generate Signed App Bundle / APK → APK**, create a new key store (keep the file and password safe, you need them for every update), choose `release`. Install the APK on the test phone, or upload it to a closed test track in Google Play Console.

## Where things are
| File | What it does |
| --- | --- |
| `MainActivity.kt` | Screens: home, analysing, result, "new photo" (low confidence), history, settings |
| `ml/DiseaseClassifier.kt` | Loads the model, prepares the photo, runs it, returns class, confidence and time |
| `ml/ImageLoader.kt` | Opens a photo, reduces its size, turns it upright |
| `ui/Texts.kt` | All texts in Kyrgyz and Russian, including disease advice (to be checked by an agronomist, FR4) |
| `data/Database.kt` | Local history (Room / SQLite) |
| `data/Settings.kt` | Language, region, consent to send reports (off by default) |
| `work/ReportWorker.kt` | Sends unsent reports when the phone is online |
