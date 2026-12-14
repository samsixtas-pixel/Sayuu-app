# Sayuu milk collection app — master implementation prompt

Use this document as the consolidated prompt for planning, building and reviewing the app. It combines the owner's requirements with the MILKFLOW Android UI/UX specification supplied on 12 December 2026. The latter is a visual and workflow specification; MILKFLOW is a working name, not an approved rename of Sayuu. The owner can change the name later.

## 1. Role and delivery standard

Act as a senior Android developer, product designer, data engineer and security engineer. Build a maintainable application for real dairy businesses in Tanzania, not a demonstration with fake accounts, fake synchronization, fabricated reports, simulated payment success or hardcoded business data. Explain important choices in clear language. Preserve existing working code and data, inspect the current project before changing it, and implement in reviewable milestones. Show what is implemented, verified, incomplete or blocked. Do not claim release readiness or scalability without evidence.

The user is the business owner or collector. The app must make milk recording fast, support customer settlement, and keep data understandable to people already using the physical farmer card. Prioritize collection and customer records first; sales and profit requirements have been deferred for later discussion. Payments, monthly reports and backup remain required milestones, even though the UI specification calls payments optional.

## 2. Existing project and non-negotiable constraints

- Native Android, Kotlin, XML Views, Material components and AndroidX Navigation; application ID and namespace currently `tz.sayuu.app`. Respect minSdk, versioning and installed-user data when changing build settings.
- English and Kiswahili resources, accessible text labels and readable layouts. The physical card uses Kiswahili terms even when the surrounding interface supports English.
- Daily collection must work offline after an authorized user has set up and unlocked the app. Define the offline authorization and device revocation policy; do not imply a new account can authenticate or a lost backup can be retrieved without connectivity.
- Use an MVVM-style UI and repository boundary where it makes the code clearer; business calculations must be independent of Android UI. Room is the desired direction for local persistence, but the present app uses SQLiteOpenHelper. Any migration to Room must preserve existing records through tested, versioned migrations and schema validation. Never reset or destructively migrate real data as a shortcut.
- The codebase has expanded beyond the earlier five simple screens: inspect the current navigation, layouts, storage, login and reports before making changes. UI files, navigation destinations, preference flags or method names do not prove functionality. Perform a fresh audit of current behavior and tests before relying on it. In particular, a local `logged_in` preference or an approval flag is not authentication or authorization; remove or replace any such simulated security flow before using real customer data.
- The detailed original product blueprint is broader than the 30 screens in the new UI specification. Retain its customer card, monthly pricing, payment, deductions, reporting and recovery requirements. Implement features only when their dependencies and rules are ready; clearly label unfinished work in project documentation.

## 3. Visual identity and navigation

Use the supplied visual specification as inspiration; the two referenced visual images were described but were not included in this attachment, so do not claim to have inspected them. Do not copy unrelated shopping/cart/favourite functions. The collector's card reference previously supplied by the owner remains the authority for the card layout.

Starting palette: forest green `#064E3B`, teal `#20A58A`, mint `#DDF5EA`, main background `#F4FAF6`, white `#FFFFFF`, dark text `#182820`, secondary text `#728078`, border `#E7EFEA`, dark navigation `#102C25`. Status: green `#16A34A`, amber `#D97706`, red `#DC2626`, blue `#2563EB`. Verify contrast in light and dark themes; adapt tones where needed. Status must also be expressed in words or icons.

Use rounded cards, clear hierarchy, restrained shadows, familiar milk imagery, readable forms, consistent spacing and descriptive icons. The status bar remains visible; account for display cutouts, system navigation, keyboard and insets. Design for small phones, larger screens, orientation changes, font scaling and screen readers. Sticky actions must not cover input or the keyboard.

Authenticated root navigation: Home, Farmers/Customers, central Collect action, Reports, and Profile/Settings. The centre action is prominent and opens New Collection. Keep Settings discoverable from Profile; business configuration belongs there. The Payments area is accessible from Home and relevant customer details despite not occupying a root tab. Use one navigation host, preserve root navigation state, offer back navigation on detail screens, and retain unsaved form state through navigation and rotation. Hide or adapt bottom navigation on authentication and detail screens when needed; do not add duplicate bars. Use one consistent English/Kiswahili naming scheme in resources.

## 4. Screen inventory and transitions

Design each destination with loading, empty, validation, failure, success and offline states where relevant. Do not display invented numbers or nonfunctional actions as working features. Where a feature is unavailable, use an honest state and keep the route inaccessible or clearly marked until the real implementation exists.

### A. Authentication and setup

1. **Splash:** logo and app name; initialize safely and check actual account/session and local unlock state. Route to welcome, setup, unlock or home as appropriate.
2. **Welcome and login:** concise dairy-focused branding; sign in with Google, or verified email, username or phone plus password. Support password visibility, register and recovery. The new reference emphasizes phone login; it does not remove the owner's other methods.
3. **Registration:** name, phone, email and password confirmation. Verification by OTP or another secure flow where required by the chosen identity provider. Username and phone uniqueness, verification and account linking need explicit design.
4. **Verification and recovery:** verification/OTP, forgot password, reset password and account approval only where actually supported by the backend. Do not invent a successful OTP or approval workflow.
5. **Quick unlock and security setup:** device biometric and device PIN/password where supported; app PIN only if designed and protected correctly. Configure auto-lock. Treat device unlock separately from server sign-in.
6. **Business onboarding:** business/owner name, contact, address and optional logo; preferences, collection sessions, initial month price and an explanation of backup. Allow later changes through Settings. Avoid preventing offline work for optional services once setup is complete.

### B. Dashboard and activity

7. **Home:** greeting, collector identity, connectivity and notifications; today's actual litres, morning/evening totals and customer counts; charts and comparisons only when real data exists; quick actions for collection, customer, history, payments and reports; recent real activity. A backup indicator shows actual backup state. Show per-record synchronization counts only if synchronization is truly implemented.
8. **Activity and notifications:** recent collection, payment and system events, with detail navigation, read state, error states and meaningful events. No fake warnings or simulated sync notifications.

### C. Customers / farmers

9. **Directory and search:** search by name/card number, total and active/inactive counts, area filters when supported, customer cards with name, card, contact, monthly litres and status, and add action. Use efficient pagination/indexed queries for large datasets.
10. **Register and edit customer:** name and unique card number; phone, alternative phone, location/collection point, notes, active state and optional fields such as photo, gender and GPS. Validate required fields and prevent duplicate card numbers within the correct business scope. Only request camera/location permissions when the user chooses those optional features.
11. **Customer details and profile:** contact information, status and real totals; overview, collection history, payments, statements and monthly card. Edit customer; preselect customer for a new collection. Account for permission and audit requirements.
12. **Customer collection history and payment history:** date/session filters, exact quantities and true payment entries, with navigation to details. Provide a financial ledger and individual statement when the finance milestone is available.
13. **KADI YA MFUGAJI digital card:** match the physical reference. Header and business phone are editable in Settings, with preview before PDF download; address editing is undecided. Show name, card number, month and year; date columns grouped 1–7, 8–14, 15–21, 22–28, then valid remaining days 29–31; rows ASUBUHI, JIONI and SAHIHI plus the weekly litres column in the established visual arrangement. SAHIHI is a familiar visual row: no signature capture and no calculation. Derive all displayed quantities from stored collections, handle leap years, and use the same source for the on-screen card and PDF. Do not assume a weekly-total formula until the owner confirms the card's intended calculation.

### D. Collection

14. **New collection:** search/select customer, display card/contact/area, date, morning/evening session, litres, and optional quality, photo, location and notes if those features have been fully designed. Collector identity comes from an authenticated/authorized session. Suggest evening during the owner's 16:00–19:00 window; morning boundary and whether exactly 19:00 is included remain undecided. Let the collector override any suggestion and backdate where permitted. Do not automatically assign the wrong session outside agreed times.
15. **Review and confirmation:** present customer, date, session and exact quantity; optionally show captured evidence and location if available. Allow editing and preserve values. Confirm saves a real local record once, in a transaction, then shows success and a stable reference.
16. **Collection success and receipt:** display the saved record, date, quantity, session and receipt. Provide record another, customer, history and Home actions. Show only verified local-save and actual backup/sync state. Receipt preview/export/share/print should use real data and disclose missing details honestly.
17. **Daily register and collection history:** search, date/range, customer and session filters; optional quality/area/sync filters only when implemented. Show records with reference and real status, navigate to collection detail and customer. Support daily and weekly summaries.
18. **Collection detail and correction:** show stored fields, timestamps and evidence if present. Corrections to historical or financial records require authorization, a reason, a retained original and an auditable adjustment/reversal; avoid silent overwrites/deletions. Define closed-month rules before allowing a correction.
19. **Paper-card weekly entry:** required by the earlier blueprint for roadside suppliers, but the relationship to daily entries and duplicate prevention is not yet defined. Design that with the owner before enabling saving or including weekly totals in reports.

### E. Pricing, payments and settlement

20. **Monthly milk price:** accessible from Settings. The business sets one buying price per litre for a calendar month. If changed on the 4th, it applies from the 1st of that month to that month's eligible collections. TSh 1,000 is an example, not a permanent constant. Before applying a price change to an open month, show affected totals and record the change. Do not silently change a closed month or carry a closed-month price difference into the next month. How to correct a closed month, or revise an open month after payments, remains an owner decision.
21. **Payment dashboard, advance and payment forms:** distinguish an advance request from money actually paid. Save an advance, partial or final payment only when money is actually handed over. Capture amount, date, customer, type, method and optional reference/notes. Support confirmation and receipts, prevent duplicate submissions, and use authorization and audit trails.
22. **Monthly settlement / cash counting:** for each customer display litres, applicable price, gross, actual advances, other actual payments, approved deductions, paid and outstanding status. Filter/select a customer, show the amount due, record exactly what was paid, and update the list atomically. Never count an advance twice. Clearly distinguish unpaid, partial and paid with text and colour. Decide how to treat overpayments, zero balances, cash corrections and month closure before implementing them.
23. **Payment history, customer ledger and deductions:** show all genuine entries and approved deductions, with filters, receipts and traceable corrections. Unapproved deductions do not affect payable. Prevent unauthorized changes and preserve financial history.
24. **Monthly customer payment PDF:** show period, buying price, each customer's litres, gross, actual advances, deductions, amount paid and remaining balance, plus clearly labelled totals including total still to pay. Include filters and period comparison where appropriate. Generate from a consistent data snapshot; avoid double counting.

### F. Reports, export and comparison

25. **Reports dashboard:** date picker, actual total litres, collection count, active farmers and links to daily, weekly, monthly, yearly, customer statement, farmer performance, morning/evening comparison, area and quality reports when their inputs exist.
26. **Daily/weekly/monthly/yearly reports:** totals, comparisons, counts and charts computed from saved records. Define averages and selected date boundaries; do not infer missing data. Allow drill-down to actual records.
27. **Farmer performance and area/quality breakdown:** real rankings, quantities, delivery frequency and trends; handle ties, missing fields, no data and filters correctly.
28. **Export and sharing:** preview customer cards, receipts, reports and batch customer cards; support PDF, CSV and print/share where specified. Excel is an earlier requested export; implement it only with a suitable real writer and clearly distinguish CSV. Use Android's file picker/share permissions appropriately. Do not expose private files through public paths.
29. **Profit/loss:** future milestone, deferred by the owner. Sales, buyer pricing, costs, inventory, spoilage and accounting periods require more requirements; collection cost alone is not profit. Do not generate fabricated profit.

### G. Profile, Settings and system

30. **Profile/Settings home:** account/profile, business and card customization, price, session settings, language/theme, security, notifications, data management, backup/recovery, help and about. Expose settings through this area rather than scattering configuration through operational screens.
31. **Business and card settings:** business name, owner/contact, address, logo, card heading and phone. Show card preview before export. Business and account data are separate concepts.
32. **Collection and general preferences:** morning/evening settings only after agreed rules; English/Kiswahili; system/light/dark theme and notification choices. Measurement units must not silently change stored values. Preserve user choice across restarts.
33. **Security and account:** account profile, credential changes/recovery, device biometric or credential quick unlock, session management, auto-lock and trusted devices when supported. Implement real controls; toggle switches alone are not security.
34. **Backup and restore:** interval (default two weeks), last successful backup, history, failures, manual action and restore. On successful account login, look up and download the account's backup if one exists. Inspect existing local data, validate backup integrity and compatibility, and resolve conflicts before overwriting newer records. Explain loss window and progress. Never claim a backup succeeded before server confirmation.
35. **Synchronization centre and details:** the new design requests pending, synced and failed record counts, retry and last attempt. This is a proposed feature separate from the owner's required periodic VPS backup; it needs a real record-level backend/sync protocol. Until implemented, do not present backup status as record sync status or simulate uploads. Resolve multi-device editing and conflict policy before enabling sync.
36. **Notifications, storage, help and about:** meaningful events with read state; local usage and safe cache cleanup; backup/export links; FAQ, collection instructions, support contact and app information. Do not expose a destructive deletion of financial history as ordinary cache cleanup.

## 5. Data model and exact calculations

Design a versioned local schema with stable IDs, constraints, indexes and migrations; scope records to an authenticated business/account where applicable. This is a design target, not a statement that the existing database has these guarantees.

- **Account, Business, BusinessMembership/role:** identity provider subject, verified identifiers, business profile and authorized roles; no plaintext passwords or credentials in records. Define roles and single-device/multi-device ownership rules.
- **Customer:** business ID, stable ID, card number unique within business, name, phones, location/collection area, registration date, status and notes; optional photo/location; timestamps and audit information.
- **Collection:** stable UUID and local ID, customer/business IDs, local business date, session (`MORNING` or `EVENING`), positive integer millilitres, creation timestamp, optional quality, evidence, location and notes. Multiple real deliveries can occur in one session: warn on likely duplicates and use a request idempotency key for accidental retries, not a blanket ban. Maintain foreign keys, explicit validation and a correction trail.
- **MonthlyPrice:** business ID, year-month, integer price in a precisely defined currency unit, effective from the first of that month, revision history and authorization. One active price per business/month. Unlike the original snapshot-per-collection blueprint, the owner's later rule makes the current open month's price apply to all that month's collections. Preserve closed-month calculations and retain audit evidence for changes.
- **AdvanceRequest, Payment, Deduction, Settlement and AuditEvent:** identify business/customer, dates, amount, type, state and origin; maintain immutable financial history and correction/reversal links. An advance request is not a payment. Deduction approval is explicit. Make settlement/payment updates and audit events atomic.
- **Backup metadata:** backup ID, account/business scope, schema version, creation time, ciphertext size and integrity metadata, upload status and restore compatibility. Store encryption keys separately from backups. A sync outbox with stable operation IDs may be added if record sync is approved and designed.

Use integer millilitres for quantity (`0.25 L = 250 ml`). Use a defined smallest currency unit or `BigDecimal` for money; never binary floating-point for amounts or litres. Gross is total millilitres × monthly price per litre ÷ 1,000, using checked arithmetic and an explicitly agreed rounding policy. Payable is gross minus each actual advance/partial/final payment once and minus approved deductions; describe date, period assignment, refund, rounding and overpayment policy before coding. Keep transactions, duplicate prevention and concurrency rules explicit. Example: 12.25 L × TSh 1,000 = TSh 12,250; after an actual TSh 3,000 advance the balance is TSh 9,250, before other payments/deductions.

## 6. Accounts, security and recovery

Use a real identity backend or provider supporting Google sign-in plus the agreed password identifiers, secure password hashing on the server, verified identities, session expiry and revocation, rate limits and auditable authorization. Design account linking so a Google account and password account cannot be merged merely because unverified fields match. Never store passwords, OTPs or fake login results in plaintext preferences or source code. Protect local credentials with platform security mechanisms; prefer Android's biometric/device credential APIs and Keystore where appropriate. Specify behavior when biometrics change or the account is revoked. Protect customer and location/photo data, validate all server inputs, apply least privilege, use TLS, prevent account enumeration and restrict exported files.

Backups: by default schedule a consistent local database snapshot about every 14 days using WorkManager with suitable network constraints, retries, status and a manual backup action. Android may defer periodic work; never promise exact timing. Include all necessary app data and referenced evidence or explicitly report excluded items. Use authenticated encryption, integrity checking, versioned backup formats and independent server-side backup/retention. On new-device login, discover and download the owner's backup, validate it and avoid silently replacing newer local data.

The owner wants recovery after account sign-in without memorizing a second recovery phrase, and accepts **service-assisted key recovery**, which means the service can potentially access backup data. Google sign-in does not reveal the Google password to this app; login tokens and biometric samples are not stable encryption keys. Design a separate backup key, secure wrapping/escrow, authorization and key rotation/recovery for Google and password accounts, password resets, provider linking and device loss before implementing. Do not claim end-to-end encryption from the server if the service can recover keys. Threat-model account takeover and recovery, protect and audit server keys, and define breach response and operational costs.

## 7. Backup versus synchronization

Periodic encrypted backup to a VPS and restoration after account login are required. The MILKFLOW prompt additionally requests per-record WorkManager upload, a server UUID check and pending/synced/failed states. These are **not automatically implied by backup**. If owner approves record sync, design account-scoped server APIs, durable transactional outbox, unique operation IDs, retries/backoff, idempotency, conflict handling, concurrent device edits, deleted/corrected records, authorization and a truthful status lifecycle. Never delete local records merely because they were uploaded. Until then, don't show fake record-level sync states.

## 8. Implementation and verification plan

1. Audit the existing code, auth, actual database and current UI; document real behavior, permissions, data risks and migration needs. Preserve data, avoiding destructive database changes.
2. Complete customer and collection workflows offline, date/session handling, quality validation and reliable history. Add meaningful automated and device tests.
3. Implement the familiar customer card, business/card settings, previews and real PDF output, after confirming weekly-total behavior.
4. Implement monthly prices, financial ledger, payments, settlement, audit/corrections and PDF reports after resolving the outstanding finance rules; test failure and concurrency cases thoroughly.
5. Implement real accounts, authorization, secure device unlock and account recovery. Define how existing local business data is safely associated with a new account.
6. Build and deploy the VPS backup API, service-assisted key management, scheduling, restore and operational recovery; test end to end on a new device. Design record sync separately if approved.
7. Expand reports and settings; discuss sales/profit later. Review accessibility, translations, logging without sensitive data, monitoring, dependency upgrades and operational readiness.

Verify actual builds, static analysis and meaningful tests. Cover leap years; `0.25 L`; large values and rounding; monthly price changes; request versus paid advance; deductions; duplicate submission; partial/closed settlements; interrupted transactions; migration from each supported schema; offline creation and app restart; incorrect credentials; expired sessions; permission denial; backup tampering, restore conflicts, lost device and account recovery. Run emulator/device navigation and accessibility checks. Document what could not be tested and why.

Provide setup, configuration, API contract, migration, deployment, backup/restore and security documentation. Separate configuration from code and keep secrets out of the repository. No feature is complete solely because a screen or button exists.

## 9. Decisions still needed

- Exact morning session window, whether 19:00 is included in evening, timezone/travel behavior and dates allowed for late entry.
- Weekly card total calculation and how paper-card weekly totals interact with daily entries.
- Whether card address is editable, required customer fields and permitted evidence/location usage.
- Payment period assignment, rounding, overpayments, closed-month correction policy, approval roles and open-month price changes after payment.
- Authentication provider, identifier verification/linking, password reset and account recovery policy; approved app-lock behavior and roles.
- Backup retention, key custody and restore conflict choices; multi-device operation and whether record-by-record sync is actually required.
- Buyer/sales, inventory, spoilage and expense rules before implementing profit/loss.

Do not silently invent these rules. Continue independent work and resolve decisions with the owner before building behavior that depends on them.
