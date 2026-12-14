# Kitchen Builder: Cooking Game

A tap-to-cook restaurant game for Android where you design the kitchen. Before each day you place the grill, fryer and drinks machine on a small grid; the chef walks between them, so a smart layout means faster service.

- `app/src/main/java/com/kitchenbuilder/cooking/engine/` is the game engine (pure Kotlin, unit tested): grid pathing, cook timers, customers, scoring, the 100-day script and a bot that sets each day's star targets.
- The Android app draws everything in code (`Art.kt`, `KitchenView.kt`), with ads from the AdMob Next-Gen SDK (test IDs in debug) and a Remove ads purchase via Play Billing (product id `remove_ads`).
- CI (`.github/workflows/build.yml`) runs the unit tests and builds a debug APK and a release bundle. `smoke.yml` runs the game on an emulator and pushes screenshots to the `smoke-results` branch.

Release signing and real ad IDs come from these GitHub secrets: `KB_KEYSTORE_BASE64`, `KB_KEYSTORE_PASSWORD`, `KB_KEY_ALIAS`, `KB_KEY_PASSWORD`, `ADMOB_APP_ID`, `ADMOB_INTERSTITIAL_ID`, `ADMOB_REWARDED_ID`.
