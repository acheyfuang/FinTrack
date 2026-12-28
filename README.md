# FinTrack

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Google Apps Script](https://img.shields.io/badge/Google-Apps%20Script-4285F4?logo=google&logoColor=white)
[![MIT License](https://img.shields.io/badge/License-MIT-lightgrey)](LICENSE)

An Android app that reads bank notifications and records the transactions in your own Google Sheet.

I use several banking apps and got tired of typing every payment into a spreadsheet. The banks already send a notification for each one, so FinTrack picks those up and fills in the sheet for me.

<p align="center">
  <img src="docs/home.png" width="300" alt="Home screen with recent transactions">
  &nbsp;&nbsp;
  <img src="docs/settings.png" width="300" alt="Settings screen with the sheet connection, bank apps and keywords">
</p>
<p align="center"><sub>Sample data</sub></p>

## Features

- **Only reads the apps you choose.** Everything else is ignored.
- **Works with new banks without code changes.** If a message isn't recognised, tap *Money in* or *Money out* and the next one like it is handled automatically.
- **Spots transfers between your own accounts**, so moving money around doesn't count as income or spending.
- **Handles repeats.** Duplicate notifications are only recorded once.
- **Works offline.** Messages wait on the phone and are sent when there's a connection.
- **Makes a new tab each month**, copied from your own `TEMPLATE` tab if you have one.

## How it works

```mermaid
flowchart LR
    A[Bank notification] --> B[FinTrack app]
    B -->|HTTPS| C[Apps Script]
    C --> D[(Google Sheet)]
    C -->|result| B
```

The app filters notifications, saves them and sends the text. The script finds the amount, date and type, then writes the row. The app shows the result for each message.

The script runs in your own Google account, so there's no server in between.

| Part | Built with |
|---|---|
| Screens | Jetpack Compose, Material 3 |
| Reading notifications | `NotificationListenerService` |
| Sending and retrying | WorkManager |
| Storage on the phone | SQLite, SharedPreferences |
| Sheet side | Google Apps Script |

## Privacy

- Notifications containing `OTP` or `รหัส` (Thai for "code") are never sent. You can add your own blocked words.
- Messages only go to your own Apps Script URL.
- The script needs a secret key, which is generated in your account and entered in the app. It isn't in this repo or the APK.
- The sheet can stay private, and app data is left out of Android backups.

## Setup

You need Android Studio, a phone with Android 8.0 or newer, and a Google account.

1. Clone this repo, open it in Android Studio and run it on your phone.
2. Open your Google Sheet, go to **Extensions > Apps Script** and paste in [`Code.gs`](app/src/main/assets/Code.gs).
3. Run `setup` once and copy the KEY from the execution log.
4. Go to **Deploy > New deployment > Web app**. Set *Execute as* to **Me** and *Who has access* to **Anyone**.
5. In FinTrack, open **Settings** and enter the web app URL and the KEY.
6. Allow notification access, add your bank apps and send a 1.00 baht test.

The same steps are in the app under **Settings > Setup guide**.

> **Anyone** lets the phone reach the script without a Google login. Requests without the right key are rejected.

Some phones stop apps in the background. If messages go missing, set FinTrack's battery use to **Unrestricted**.

## Tests

```bash
./gradlew testDebugUnitTest          # app
node app/src/test/js/Code.test.js    # script, against a fake sheet
```

## Limitations

- Tested with K PLUS and ttb touch. Other apps need a tap or two the first time.
- An advert that mentions an amount can be added as a row, but it's left out of the totals.
- Own transfers are matched by amount within 5 minutes, so two unrelated payments can occasionally be paired.
- Currencies aren't converted.

## License

[MIT](LICENSE)
