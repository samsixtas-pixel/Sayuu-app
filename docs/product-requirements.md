# Sayuu product requirements

Working record of the owner's requirements and open decisions. The app is at an early stage; the features below are requirements, not claims of completed implementation.

## Purpose and users

Sayuu helps a milk collector record deliveries from customers, calculate monthly amounts owed, pay customers accurately, and understand business performance. Daily work must be available offline. The owner or collector administers the business; detailed staff roles and permissions remain to be defined.

## Collections and the customer's card

- Record the customer, date, session and quantity for each delivery. Accept fractional litres, including 0.25 litres, without floating-point financial calculations.
- Suggest morning (Asubuhi) or evening (Jioni) using the device's local time. Evening is from 16:00 to 19:00; the precise morning window, the treatment of 19:00 and other times, and the timezone policy remain to be confirmed. The collector must be able to override the suggestion, including for late entries.
- Customer details must include a monthly digital card familiar to the customer, following the supplied KADI YA MFUGAJI photo. Show the customer's name and card number, month and year; days grouped as 1–7, 8–14, 15–21, 22–28 and 29–31; session rows for each group; and a weekly litres column as on the card. Only display valid dates for the selected month.
- The card's third row is labelled **SAHIHI**. Retain it as a familiar visual row on the digital card, preview and PDF. Customers do not sign it; no signature capture or collection calculations are required for this row. It is not a milk collection session.
- Let the collector edit the card heading and phone number and preview the filled customer card before downloading it as a PDF. The card also displays an address in the supplied reference; whether the address is editable remains to be confirmed. The preview and PDF should use the same customer and collection data.
- The card presents the recorded data; it must not become a second independent copy of collections. The blueprint also requests entry of paper-card weekly totals for roadside suppliers; how these relate to daily entries needs defining to prevent double counting.

## Monthly price and settlement

- The owner sets one buying price per litre for a calendar month. A price entered or changed on the 4th applies from the 1st of that same month. TSh 1,000 per litre is an example, not a permanent fixed price.
- For an open month, show the impact of a price change before saving and recalculate that month's values. Preserve a history of price changes. Rules for changing prices after an advance or partial payment within an open month need detailed design.
- A closed month stays closed; a price difference is not carried into the following month. The exact authorized correction procedure for an already closed month remains to be agreed; do not silently change settled balances.
- Monthly gross is the month's collected litres multiplied by its monthly price. Subtract actual advances, other actual payments, and approved deductions once each. A request for an advance alone is not a payment.
- Show a customer settlement list and a payment screen to assist cash counting. Clearly show due, partially paid and paid amounts. Save payments atomically and prevent duplicate confirmation. Keep a traceable history and correction records.
- Generate a monthly PDF listing customers, quantities, amounts and the total payable; support comparisons with other months. Define how zero balances, overpayments and rounding are represented before implementation.

## Profit and loss

- Track business profit and losses and compare periods. Sales, expenses, inventory, spoilage and the timing of revenue and costs require further requirements. Customer payments alone do not establish profit.
- The owner has not yet specified whether milk is sold to one buyer or multiple buyers, or how unsold milk is handled. Do not present an estimate as final profit without these rules.
- The owner has deferred sales and profit requirements; focus on collections first.

## Accounts, quick unlock and backup

- Sign in with Google or with a password and an email address, username or phone number. Account identity, verification, account linking and password recovery still need design.
- Support convenient unlock using phone biometrics or a PIN/password, while retaining secure account authentication and recovery. Exact app-lock and session policies remain to be designed.
- Back up to a VPS every two weeks by default; show last successful backup, failures and allow a manual backup. Background scheduling and internet availability can delay a backup.
- After successful account login, the app checks whether that account has a server backup and downloads it if present. The restore flow must avoid overwriting newer local data without a safe conflict decision and must validate the backup before replacing data.
- The owner wants encrypted backups to restore after account login without a separate recovery phrase and is comfortable with service-assisted key recovery. This means the service can potentially access backup contents; the earlier owner-only recovery-secret design is superseded. Design key management, account verification and recovery for Google sign-in, password resets and account linking before implementation. Google sign-in does not provide the user's Google password to this app, and login tokens or device biometrics are not stable encryption secrets. Do not claim automatic encrypted recovery is implemented.
- Protect the server API and account ownership, encrypt transport, retain backup versions, and back up the VPS itself. The backup server and its deployment are not yet implemented.

## Architecture and operational requirements

- Put configuration in the app's Settings page, organized into understandable sections. This includes business and card heading/contact details, milk prices, collection preferences, language, security, backup and recovery. Operational actions such as recording collections and payments belong in their respective workflows; Settings may link to relevant management screens.
- Kotlin, XML Views, AndroidX Navigation, MVVM and Room are the proposed stack. Room is the local source of truth; business calculations belong outside the UI.
- Use exact quantities and money (for example, integer millilitres and appropriately scaled money); decide rounding, range and currency rules explicitly. Keep financial history and audit corrections.
- Support English and Kiswahili using string resources. Payment statuses need text as well as colour.
- Test financial calculations, price changes, fractional quantities, settlement and duplicate payment prevention; test offline workflows and backup/restore failures. Protect customer data and sensitive actions.

## Current implementation status

Local offline-first workflows now implemented in SQLite (`sayuu.db` v3) + pure domain logic (`tz.sayuu.app.domain`) + XML/Navigation UI:
- Pure Kotlin domain calculations (`MilkCalculator`, `FarmerCardBuilder`, `SettlementCalculator`) using integer millilitres and `BigDecimal`/integer TSh with unit tests.
- Local Workspace Setup onboarding (without simulated passwords, fake OTPs, or fake approval flags), plus honest disclosure where server auth is unavailable.
- Real optional Camera (`TakePicture` via `FileProvider`) and GPS (`LocationManager`) evidence capture with runtime permission requests on action only.
- Digital `KADI YA MFUGAJI` monthly card (`FarmerCardFragment`) with `1–7`..`29–31` day groups, `ASUBUHI`/`JIONI`, visual-only `SAHIHI`, editable card heading/phone, and real `PdfDocument` export.
- Monthly buying price management with pre-save impact preview, `price_history` audit, month-closing lock, auditable collection reversal corrections, payment/advance/deduction ledger (`MalipoFragment`), and Monthly Payment PDF export.
- Real CSV and PDF export via `FileProvider` share intents, bilingual EN/SW strings, and Sayuu/MILKFLOW palette with edge-to-edge `WindowInsetsCompat`.

Items still requiring backend deployment or future owner sign-off:
- Server authentication (Google Sign-In, password/OTP verification, admin approval, password recovery).
- Biometric quick-unlock (`BiometricPrompt`) + key management policy.
- Remote VPS encrypted backup/restore server and record-level synchronization endpoint.
- Migration from `SQLiteOpenHelper` (`sayuu.db` v3) to Room (must use tested versioned migrations when introduced).
- Open owner business rules (19:00 evening boundary, roadside weekly paper totals, closed-month authorized correction procedure, sales/profit rules).

## Consolidated implementation prompt

The owner supplied the MILKFLOW UI/UX specification on 12 December 2026. Its visual and screen requirements have been merged with the earlier Sayuu requirements in [MASTER_APP_PROMPT.md](MASTER_APP_PROMPT.md). The master prompt records conflicts and open decisions; it is a target specification, not evidence that the current app implements all listed features. In particular, record-level synchronization is distinct from the requested VPS backup, and payments remain required even though the new design calls them optional.
