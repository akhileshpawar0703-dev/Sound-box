# PayChime: review fixes and additions

## Bugs fixed
- **Wrong amounts announced.** Amounts of ₹1,000 or more written without commas were cut short: ₹1500 was announced as ₹150 and ₹12000 as ₹120. Fixed in `UpiNotificationParser`.
- **Balance read as the payment.** Bank SMS that mention the balance first ("Avl Bal Rs 45,000. Rs 750 credited") announced ₹45,000. Balance figures are now ignored.
- **False alarms.** Salary and interest credits, Amazon refunds and WhatsApp chat messages that mention money were announced as customer payments. SMS alerts now need UPI wording, and chat or shopping apps need UPI or payment wording.
- **Missed payments.** Names such as "Hotpot Cafe" (contains "otp") and phrases like "₹250 sent to you" were rejected. Keywords now match whole words.
- **Double announcements.** A bank SMS arriving more than 5 seconds after the app alert was announced again. The window is now 90 seconds for app plus SMS, still 5 seconds between two UPI apps (see `PaymentDeduplicator`).
- **"Reset Data" deleted real payments** with one tap. It now removes demo payments only, after a confirmation.
- **QR could pay a stranger.** Before setup, the QR code used the sample ID `mystore@okaxis`. No QR, share or UPI launch happens until a real UPI ID is saved, and UPI IDs are validated properly.
- **Invented UPI handles.** Real payments were saved with made-up IDs like `rahul47@gpay` and shown on receipts. Only an ID that is really in the alert is stored now.
- **Counter QR payments** were filed under a randomly chosen UPI app. They are now recorded as "Counter QR".
- **Wrong totals.** "All-time" and today's totals were worked out from the latest 200 payments, counted demo money in the daily report after setup, and did not reset at midnight while the app stayed open. Totals now come from the database, exclude demo payments after setup, and roll over at midnight.
- **Silent alerts.** When the chosen language's voice is not installed, the English voice was given Hindi or Tamil text and stayed silent. It now speaks the English wording. The voice engine also gets 8 seconds (was 2.5) to start when the app is woken by a notification.
- **Possible crash** when background mode was switched off while the service was still starting. Fixed in `SoundboxForegroundService`.
- **Every bold text rendered as regular.** All font weights pointed at the Regular font file. Real Medium, SemiBold and Bold files are now bundled (SIL Open Font License, from the official Plus Jakarta Sans and JetBrains Mono repos).
- **Blank status-bar icon** for the background notification; it now uses a proper white speaker icon.
- A damaged settings file no longer crashes the app.

- **"App not installed" when updating.** The build workflow created a new signing key on every build, so each APK clashed with the one already on the phone. A fixed debug key (`debug.keystore.base64`) is now in the repo, so future APKs install over each other. Uninstall the old app once before installing the first new build.
- **Notification access** now opens PayChime's own switch on Android 11 and newer, instead of the full list of apps.

- **GPay-style redesign.** Clean light theme with a blue accent, white cards, round shortcut buttons and a blue "Today's collection" hero card that counts up, compares with yesterday and shows goal progress. Dark theme follows the phone. Navigation fades between screens and the tab icons spring when selected.
- **Payment received moment.** When a payment arrives while the app is open, a full-screen card shows a tick that draws itself and the amount counting up. Big payments get a gold tick and confetti.
- **Thank-you message.** An optional line (up to 80 characters) spoken after the amount, for example "Thank you, visit again".
- **Big payment alert.** Choose a limit (500 to 10,000 rupees). Payments at or above it are announced as a big payment and celebrated on screen.
- **App lock.** Optional fingerprint, face or phone PIN to open the app. Payment alerts keep working while it is locked, and it relocks after 30 seconds in the background.
- **CSV export.** Share payments (today, last 7 days, this month or all time) as a CSV file for Excel or Google Sheets. Names that start with a formula character are neutralised so a payer name cannot run as a spreadsheet formula.
- **Top customers.** The dashboard lists this week's biggest payers.
- **Mute tile.** A Quick Settings tile mutes and unmutes the soundbox from the notification shade.

- **Clearer notification-access setup.** On Android 13 and newer, an APK installed outside the Play Store has Notification access greyed out until "Allow restricted settings" is chosen once. Android enforces this rule and an app cannot turn it off, so PayChime now shows the three steps in the right order (try the switch first, then App info, then switch it on). The old hint listed App info first, but that menu only appears after the first blocked attempt. Installing from an app store that uses the session-based installer, such as Google Play, avoids the extra step.

## New features
- **Say today's total**: a second key on the soundbox card speaks today's collection and payment count in the chosen language.
- **Daily goal**: pick a target in Settings; progress shows as a segment meter on the soundbox display and in the shared daily report.
- **Say which app received it**: optional, e.g. "Payment received on Google Pay".
- **Repeat each announcement**: optional, for noisy counters.
- **Last 7 days chart** on the dashboard, with yesterday's total.
- The daily report now includes the date and the goal.

## Tests
`UpiParserRegressionTest` and `AnnouncementLogicTest` cover the fixes above (21 tests). The existing tests still pass.

- **Profile page.** Tap the shop photo on Home, or the profile card in Settings. Add a shop photo (cropped square and re-saved without location data), owner name, mobile number, business type and address, and manage your UPI ID and QR. It shows today's and all-time totals and a live privacy checklist.
- **Privacy and security.**
  - PayChime asks for no internet permission, so it cannot send anything online. The profile page checks this on the phone itself, and the build now fails if the permission is ever added.
  - Cloud backup and device-to-device copying are switched off, so payments never reach Google Drive or another backup.
  - "Block screenshots" stops screenshots and screen recording and hides the app in the recent-apps list.
  - "Hide amounts" shows ₹ •••• on Home and payment lists; the eye on the Home card shows them for 5 seconds. Voice alerts are not changed.
  - "Erase all data" deletes payments, profile, photo and settings from the phone after a confirmation.
  - App lock moved to the profile page.

## Code audit fixes
- **Silent soundbox after a reboot.** If the phone's voice engine failed to start once (common just after boot), PayChime never tried again and stayed silent until the app was restarted. It now retries, and restarts a voice engine that stops working.
- **Mute did not stop a repeated announcement.** With "say it twice" on, pressing mute (or the Quick Settings tile) cut the first sentence but the second still played. Stopping now cancels the whole announcement.
- **Voice cut off by an old sentence ending.** A "stopped" signal from a previous sentence could end the next one early. Each sentence now only reacts to its own signal.
- **Google Pay for Business was not recognised.** Payments received in the Google Pay for Business app (the one most shops use) were only caught if the text happened to say "UPI". It is now treated as Google Pay.
- **Settlements and daily summaries announced as payments.** Business apps send "settled to your bank", "payout" and "today's collection" alerts. These could be spoken as a customer payment and added to the total. They are now ignored.
- **QR code carried a one-time reference.** The printed or shared QR included a transaction reference that stayed the same on every scan, which UPI apps and banks can treat as a duplicate. The QR now has none (the "pay with UPI app" button still sends one).
- **A save error could silence an alert.** If saving a payment failed (for example, storage full), the spoken alert was skipped too. The alert now plays regardless.
- **Old CSV exports kept customer names** in the app's temporary storage. They are removed before each new export.
- The payment chime no longer blocks a background thread while it plays, and an app-check helper no longer uses an Android 13-only class on older phones.

## Voices, udhar khata, app details and account-based demo mode
- **Voice and sound style (Settings).** Pick any offline voice installed on the phone for the chosen language (each can be played first), a tone (standard, deep, warm, bright), how much is said (short, standard, detailed with the payer's name), and one of four payment sounds (bell, soft ding, coin, digital). Only voices that work without internet are listed; "Get more voices" opens the phone's own voice settings.
- **Udhar khata (new tab, works fully offline).** Add customers, note udhar given and money received, see who owes what, who is overdue and since when. Payments clear the oldest udhar first. Send a polite reminder in English or Hindi through WhatsApp, SMS, a call or any share app; PayChime only opens those apps, it never sends anything itself. Export the ledger as CSV. Data lives in its own database on the phone and is removed by "Delete account". Home shows the total udhar baaki; Reports moved to a button on Home.
- **App details.** Settings and Profile open a page with version, build number, commit, build date, install and update dates, Android version, phone model, the permissions the app holds and what each is for, and whether it can reach the internet. One tap copies it for support.
- **Demo mode and account.** Creating the shop account (shop name and a real UPI ID) hides every demo control and removes leftover sample payments. They return only after "Delete account and erase all data".
- Version is now 1.2.0, and the build number counts up with every build.
- Tests: `KhataRulesTest` and `VoiceStyleTest` (23 more; 64 in total on the offline suite).

## Home-screen widget
- Long-press the home screen, choose Widgets, and add **PayChime today** (4x2, resizable). It shows the shop name, today's total and payment count, and the udhar baaki.
- Three buttons work without opening the app: **Replay** the last payment, **Say total**, and **Mute / Unmute**. Tapping anywhere else opens PayChime.
- It updates by itself when a payment arrives, when udhar changes, when settings change, at midnight and every 30 minutes.
- Privacy: because a widget sits where anyone can see it, amounts show as "₹ ••••" whenever "Hide amounts" or "App lock" is on. It reads only the databases on the phone and needs no internet.
- Tests: `WidgetRulesTest` (4 more; 68 in the offline suite).

## Missed first payment, and the Dashboard tab
- **Dashboard is back on the bottom bar**, where Udhar was. Udhar is still there as a screen opened from the Udhar card on Home.
- **Payments that arrive while the app is asleep are now caught.** On OnePlus and similar phones, swiping PayChime away can stop the alert listener, so the first payment after that went unheard. The alert is still waiting in the notification shade, so when the listener reconnects PayChime now reads the recent alerts there (up to 6 hours old), saves any payment it never counted and speaks it if it is fresh (under 10 minutes). It never counts a payment twice, and it does not bring back a payment you deleted or anything from before "Delete account".
- **Settings > Payment not heard?** shows whether notification access is on and the listener is connected, has Reconnect and Find missed buttons, and lists the latest alerts from payment apps with the reason each one was counted or skipped. The list stays in memory only. OTP-style messages and ordinary chats are never listed.
- Alerts that hold their text in an inbox list or ticker line are now read too.
- Tests: `DetectionAndCatchUpTest` checks that a ₹1 payment is counted in seven common alert styles, plus the skip reasons and the late-scan rules (78 in the offline suite).

## Nicer widget and a simpler khata
- **Widget restyle.** The PayChime widget now has a blue gradient card (dark blue in night mode), a large today's total, and five round icon buttons: **Replay**, **Say total**, **Mute / Unmute**, **QR** and **Udhar**. A small yellow "Muted" chip shows when sound is off. QR and Udhar open PayChime straight on that screen (after the app lock, if it is on). The widget is a little taller (4x2, at least 120dp) so the buttons are easy to tap. Amounts are still hidden when "Hide amounts" or "App lock" is on.
- **Udhar screen, two big buttons.** **Udhar diya** and **Paisa mila** sit at the top. Pick a customer with one tap or type a new name, enter the amount, save. A new name adds the customer on the spot, so there is no separate "Add customer" step. The mobile number is only asked for a new customer and can be left empty.
- **Fewer controls until you need them.** Search appears only with more than 6 customers, and the Overdue filter only when someone is overdue.
- **Plain status on every customer.** "Overdue by 3 days", "Due in 5 days", "Udhar for 12 days", "Udhar today", "All clear" or "Paid in advance". A promised date is used when one was set.
- **One-tap reminders.** A bell on each customer who owes opens a small box with English / Hindi, a preview, and big WhatsApp, SMS, Call and other-app buttons. The customer page has one "Send reminder" button instead of a long card.
- **Customer page.** A clear sentence on top ("Ramesh owes you ₹500"), the status below, and "Udhar diya" / "Paisa mila" stay at the bottom of the screen while you scroll the history.
- Confirmation messages name the customer ("Udhar of ₹500 given to Ramesh.").
- Tests: `KhataStatusTextTest` (3 more; 81 in the offline suite).
