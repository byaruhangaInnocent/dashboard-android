# EBOS Dashboard for Android (foundation + dashboard + inventory + reports)

Native Java app. minSdk 24, compile/target 35, Room over SQLCipher, Retrofit/OkHttp, WorkManager, Android Keystore.

## Open in Android Studio
1. File > Open > select `dashboard-android`. Let Gradle sync (Studio downloads Gradle 8.x from `gradle/wrapper/gradle-wrapper.properties`, Android Gradle Plugin and dependencies; needs internet once).
2. If `gradlew` / `gradle-wrapper.jar` are missing (they could not be generated offline): in Studio terminal run `gradle wrapper`, or let Studio create it.
3. Debug builds call `http://10.0.2.2:8081/` (emulator -> your PC). For a real phone, change `API_BASE_URL` in `app/build.gradle`.
   Release: `-PebosReleaseApiBaseUrl=https://your-host/`.
4. Run on emulator or device. Sign-in will fail until the server implements `docs/MOBILE_API_V1.md`.

## Tests
`app/src/test` – JVM tests for the sync core (pull, outbox, retry/backoff, conflicts, tenant isolation) and the dashboard logic (aggregation, permissions, date navigation): `./gradlew testDebugUnitTest`.

## Status
Batch 2: dashboard screen (branch picker, day navigation, 8 figure tiles, 14-day sales chart), read from the local database only and limited to the items the account may see. Server mobile API: see server-mobile package. Batch 3a: Inventory screen (products, low/out of stock, dead stock, search, per-branch), database upgraded to version 2 with a real migration. Batch 3b: Reports screen (sales report with chart and day list, profit and loss, business value; presets and custom date range; branch picker), worked out on the phone from stored figures. Not yet built: cash and bank transactions and sales history (they need new data from the server).
