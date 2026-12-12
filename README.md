# RailHop — Android

**Home to hostel, today itself.** RailHop matches parcel senders with verified
student train travellers. Launch route: **Lucknow ↔ Delhi/Ghaziabad**,
station-to-station, parcels up to 5 kg, fixed pricing
(₹149 up to 1 kg · ₹249 for 1–3 kg · ₹349 for 3–5 kg; carrier earns 80%,
platform fee 20%).

This is a real working app, not a demo: it starts from an **empty
marketplace** and everything (profiles, verification submissions, trips,
parcels, requests/bookings, chat, notifications, reviews, disputes, payouts)
is created by users in the app and persisted on-device across restarts.
Sample data exists only behind **Admin → Load TEST DATA**, is clearly
labelled, and can be cleared in one tap.

> Honest scope: verification review and payment collection are **manual
> workflows** in this build (admin approves/rejects; payment marked
> collected/released/refunded by hand). There is no live KYC, IRCTC/PNR
> verification, or Razorpay processing yet — see "Production integration".

## Open and run

1. Install **Android Studio** (Hedgehog or newer) with JDK 17.
2. **File → Open** this folder (`railhop-android`) and let Gradle sync.
   Android Studio will create `local.properties` pointing at your SDK.
3. Run on a device/emulator (minSdk 24, targetSdk 34):
   - Android Studio: green ▶ **Run 'app'**
   - CLI: `./gradlew assembleDebug` →
     `app/build/outputs/apk/debug/app-debug.apk`
   - Unit tests: `./gradlew testDebugUnitTest`

## What works end to end

- **Profiles** — create/edit sender/carrier/both profiles, switch profiles.
- **Verification centre** — phone, college ID, government ID, train
  ticket/PNR submitted for **manual review**; admin approves/rejects in the
  Admin queue. References only — never store full ID numbers.
- **Send** — create/edit/cancel parcels (category, contents, weight ≤ 5 kg,
  declared value, stations, date, receiver), automatic fixed price,
  prohibited-items + contents declarations, carrier matching with
  verified-only / minimum-rating filters and rating sort.
- **Carry** — post/edit/cancel train trips (train, route, date, times,
  coach/seat, capacity, max parcel value), see parcels that fit your trip.
- **Matching** — route (Delhi/Ghaziabad treated as one cluster), date,
  capacity and declared-value rules; a user never matches their own parcel.
- **Booking lifecycle** — requested → accepted → pickup scheduled →
  open-box inspection checklist → sealed with unique seal code → pickup OTP →
  in transit → arrived → delivery OTP → delivered → rated, plus
  rejected/cancelled/expired/disputed. Only valid transitions are offered.
- **Chat** per booking with quick replies; **notifications/activity** feed.
- **Ratings** both sides, trust display (rating + completed deliveries).
- **Disputes** — raise from a booking; admin resolves as refund sender /
  release carrier / reject.
- **Earnings & payouts** — 80/20 split, payout ledger, admin marks paid.
- **Admin** — marketplace counts, verification queue, disputes, payouts,
  all bookings, TEST DATA load/clear.

## Architecture

```
app/src/main/java/com/railhop/app/
  MainActivity.kt          single activity, Compose entry point
  domain/Models.kt         serializable entities + AppState
  domain/Logic.kt          Pricing, Matching, BookingRules (pure, unit-tested)
  data/Repository.kt       RailHopRepository interface + DataStore local impl
                           + ApiConfig (future backend base URL)
  viewmodel/AppViewModel.kt  all state mutations, notifications, ledger
  ui/App.kt                navigation (bottom bar: Home/Send/Carry/Bookings/Profile)
  ui/MainScreens.kt        onboarding, home, send, carry, matching, bookings
  ui/BookingScreens.kt     booking detail, timeline, OTP, chat, rating, dispute
  ui/ProfileAdminScreens.kt profile, verification, activity, admin
  ui/Components.kt         theme + shared components
app/src/test/...           PricingTest, MatchingTest, BookingRulesTest
```

- **Kotlin + Jetpack Compose, Material 3**, single module, package
  `com.railhop.app`, AGP 8.5.2 / Kotlin 2.0.20 / Compose BOM 2024.09.00.
- **Persistence:** whole `AppState` serialized to JSON in **DataStore**
  (`LocalRailHopRepository`). UI/ViewModel depend only on the
  `RailHopRepository` interface.
- **Backend-ready:** set `ApiConfig.BASE_URL` and implement
  `RailHopRepository` against your API; no screen code changes needed.

## Production integration (still needed for public launch)

1. **Hosted backend + auth** — multi-user accounts (phone OTP sign-in),
   Postgres, REST/WebSocket API mirroring `AppState` entities, server-side
   matching, OTP generation and state-transition enforcement, admin role
   protection. Deploy (e.g. Render/Railway/AWS) and set `ApiConfig.BASE_URL`.
2. **Payments** — Razorpay (or Cashfree) merchant account + KYC of the
   business; collect at booking, hold, release to carrier on delivery OTP,
   refunds on cancellation/dispute; carrier payouts via RazorpayX/UPI.
   Requires business registration, bank account, GST as applicable.
3. **KYC provider** — e.g. Digio/Signzy/HyperVerge for college/government ID
   verification; store only verification status + provider reference.
4. **PNR/ticket verification** — no official public IRCTC API for this;
   options are manual ticket-screenshot review (current), or a licensed
   rail-data provider. Check Indian Railways rules on carrying others'
   parcels as personal luggage and take legal advice before launch.
5. **Push notifications** — Firebase Cloud Messaging (add `google-services.json`,
   FCM service, server-side triggers for request/accept/OTP events).
6. **Play Console** — developer account, signed release AAB
   (`./gradlew bundleRelease` with your keystore), privacy policy, data-safety
   form, store listing; trademark/domain check for the name "RailHop".
7. **Ops & safety** — prohibited-items policy, parcel value caps, insurance/
   protection fund, support/grievance process, terms & refund policy.

## Safety rules baked into the app

No cash, jewellery, medicines, alcohol, flammables, weapons or illegal
goods; contents must be declared; carrier inspects openly at the station
and may reject; parcel sealed with a unique code; pickup and delivery only
against OTPs shared in person.
