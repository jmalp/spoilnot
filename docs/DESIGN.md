# Spoil Not: Product and Technical Design Document

Version 1.2 · October 8, 2026, kept current since (section 17) · Android, and a web app for iPhone since October 31, 2026 (section 18) · Written for Claude Code to build from

## Summary for non-technical readers

**What Spoil Not is.** An Android app, with a web app for iPhone since October 31, 2026, that helps a family or a group of friends stop wasting food. You record the food you have at home, and the app warns you before it expires so you can use it in time.

**What it does**

- **Pantry:** a list of everything you have, with how many, where it is stored (fridge, freezer, pantry) and when it expires.
- **Reminders:** a daily notification on your phone about food that expires in 3, 2 or 1 days, expires today, or has gone bad and should be thrown away.
- **Grocery list:** a shared shopping list. Add things yourself, and the app adds an item for you when you are running low (you choose the minimum for each product). After shopping, the checked items move into the pantry in one step.
- **Recipes:** save recipes from websites with one tap, cook from the app, and send a recipe's ingredients to the grocery list.
- **Households:** one person creates a household and gets a code. Others enter the code and the owner approves them. Everyone then shares the same pantry, grocery lists and recipes, and a change on one phone shows up on the others within about a second.
- **Added after the first version:** a shared meal planner for the week, a monthly picture of what was used and what was thrown away, suggestions for recipes that use what expires soon, a short app tour, color themes and a new look (sections 5.5 to 5.9, 6.4 and 19).

**How it is built, in plain terms.** It is an Android app, shared with your testers through Firebase App Distribution, and since October 31, 2026 also a web app that iPhone users add to their Home Screen (section 18); both share the same households. The shared information is stored online with Google's Firebase service on its free plan, and the app keeps working with a weak connection and catches up when the connection returns. The daily reminders are sent by a small free scheduled program. There are no ads, and people outside your household cannot see your data.

**What it costs.** Nothing to run at this size.

**Not in the first version.** A meal planner and an iPhone version came after it (sections 5.9 and 18). Camera features (barcode scanning, reading expiry dates with the camera, and receipt scanning) and Android home-screen widgets were permanently dropped; section 16 has what is still to come.

**How to read the rest.** The rest of the document is technical and written for Claude Code, the AI that will build the app. Sections 1 to 5 describe the product in plain terms, and section 15 lists the decisions that have been made.

## 0. How to use this document

This is the single source of truth for building Spoil Not v1. It is written for Claude Code (the builder) and for the human who owns the project.

- **MUST** is a requirement, **SHOULD** is a strong default, **MAY** is optional.
- Read the whole document before writing code, then build milestone by milestone (section 14). Do not start a milestone until the previous one meets its acceptance criteria.
- Some steps only the human can do: creating accounts, pasting keys, paying fees. They are listed in section 3. When you reach one, stop and ask the human for it with exact step-by-step instructions. Never invent credentials and never commit secrets.
- Vendor facts (prices, free quotas, package status) were verified on October 7, 2026 and are listed with sources in Appendix C. Use the latest stable versions of the Android Gradle Plugin, Kotlin, Jetpack Compose and the Firebase BoM at build time, and re-verify anything that affects cost or security.
- Record every deviation from this document in `docs/DECISIONS.md` (date, decision, reason).
- **After v1.** Milestones M0 to M7 are complete (October 18, 2026). The document is now kept up to date with the app: every change updates the sections it affects and adds a row to section 17, and every decision still goes in `docs/DECISIONS.md`. Changes keep the same bar as the milestones: tests, checks and the other documents (runbook, QA script, privacy summary, security review) updated in the same pull request.

## 1. Product overview

**Pitch.** Spoil Not is a shared household app that tracks the food you own, warns you before it expires, stores your recipes, and builds your grocery list for you.

**The problem.** Food gets forgotten and thrown away, household members cannot see what the others bought, and shopping lists are disconnected from what is actually at home.

**Users.** Families and friends sharing a household (typically 2 to 6 people) on Android phones and, since October 31, 2026, on iPhones through the web app (section 18). Distribution is private, to people the owner knows. It is not a public store release.

**Platforms** (the one place for this fact). v1 was Android only. After v1 the owner asked for a version iPhone users install from the web (2026-10-29): a second front end in `web/`, on the same Firebase project, data and rules, released on 2026-10-31 (section 18). Everything below is about both apps unless it says Android or the web app; section 18 lists what the web app does differently.

**The five pillars**

1. **Pantry:** everything edible you own, with quantity, location and expiration date.
2. **Reminders:** notifications 3, 2 and 1 days before an item expires, on the day, and when it is no longer good.
3. **Grocery list:** shared and live, with items added by hand or automatically when stock runs low.
4. **Recipes:** save a recipe from any recipe website in one tap, cook from the app, send ingredients to the grocery list.
5. **Households:** create one, or join with a code and the owner's approval. Everyone sees changes within about a second.

**Goals for v1**

- All five pillars in one native Android app.
- Two people in one household see each other's changes almost instantly (target: under 2 seconds on a normal connection).
- Usable on a weak connection (grocery stores); changes sync when the connection returns.
- Backend running cost of $0 at family-and-friends scale.
- A sleek, modern Material 3 interface with light and dark themes.

**Non-goals for v1**

- Public store release, ads, in-app purchases, or an iPhone version (v1 is Android only; after v1 the web app for iPhone was added, *Platforms* above).
- Meal planner (came after v1, 5.9). Camera features (barcode scanning, camera expiry-date reading, receipt scanning) are permanently out of scope (section 16).
- Push notifications about household activity (live in-app updates only).
- More than one household per user, a web app (after v1 the web app for iPhone, 18), voice assistants, nutrition tracking.

**Success criteria**

- A new user can install, create a household, add 5 pantry items and receive the first expiry notification within 10 minutes of setup. *After v1 (2026-11-13, owner's decision of 2026-11-08):* the criterion stays. The first digest comes only with the reminder job's next run after the chosen hour (10.3), hours later at best, so right after Turn on the app shows a local **You're set** notification with the reminder time and tomorrow's items (5.4); that is the first notification within the 10 minutes.
- An item added on phone A appears on phone B in under 2 seconds (median) with both online.
- Recipe import works on at least 9 of 10 popular recipe sites tested (section 11).
- Nobody outside a household can read or change its data, proven by rules tests (section 12).

## 2. Decisions and assumptions

Rows marked **You** are decisions you made. The rest are my defaults: change any of them before building starts.

| Topic | Decision | Basis |
| --- | --- | --- |
| Audience | Family and friends only | You |
| Platform | Android only (no iOS version) in v1. After v1 (2026-10-29) also a web app for iPhone, a second front end on the same Firebase project (1, *Platforms*; 18) | You |
| Application ID | `com.parcha.spoilnot` (dev builds: `com.parcha.spoilnot.dev`) | You |
| v1 scope | Core only: pantry, reminders, grocery list, recipes, households | You |
| App framework | Native Android: Kotlin with Jetpack Compose and Material 3; after v1 the web app is Vite, React and TypeScript (18.3) | Android only, so no cross-platform layer is needed; best Material 3 fidelity; first-party Firebase and Android APIs. The web app is a port, not a shared layer: its colors, strings and icons are generated from the Android sources |
| Backend | Firebase free Spark plan: Authentication, Firestore, Cloud Messaging, Crashlytics | Real-time sync and offline built in, no server to run, $0 |
| Server code | One small scheduled Node.js job that sends expiry reminders, nothing else | Cloud Functions need the paid Blaze plan |
| Sign-in | Email and password; no social login in v1 | No OAuth or SHA-1 fingerprint setup; Google sign-in is on the roadmap |
| Households | One per user. Joining needs the code and the owner's approval. The owner can rotate the code and remove members (after v1, 2026-11-13, Pause joining was removed: approval already guards joining, R12) | You |
| Reminders | One server-sent digest per person per day at a chosen hour (default 9 AM) covering 3, 2, 1, 0 days and expired | Same for every member and works with the app closed; you chose this over the on-device option in 10.6 |
| Offline | Offline-first; writes queue and sync later | Grocery stores have bad signal |
| Item model | Product (what it is) plus stock batches (each purchase with its own expiry date) | Real life: three yogurts, three dates |
| Date types | Each batch is Use by (safety) or Best before (quality). Since beta 2 (DECISIONS 2026-10-18) the form has no date type, so new purchases are Use by; Best before stays on purchases saved before, with its softer wording. Kept as is after review UX-04 (owner's decision, 2026-11-13) | Changes the warning wording |
| Language, units | English with strings externalized; no unit conversion in v1 | Keeps v1 small |
| Telemetry | Crash reports only, with an off switch; no analytics, no ads | Privacy |
| Distribution | Firebase App Distribution (free) | You |
| Source code | GitHub repository on the free plan: private in v1, public since 2026-10-20 (the one place for this fact; DECISIONS 2026-10-20) | You |

## 3. What the human must provide, and what it costs

| # | Item | Needed by | Cost |
| --- | --- | --- | --- |
| 1 | A Google account to own two Firebase projects, `spoilnot-dev` and `spoilnot-prod`, both on the free Spark plan (no card needed) | M0 | $0 |
| 2 | A GitHub repository (code, CI, reminder job); private at first, public since 2026-10-20 (2) | M0 | $0 |
| 3 | Android Studio (free) with the Android SDK, plus an Android phone or the emulator | M0 | $0 |
| 4 | The permanent application ID `com.parcha.spoilnot` (decided; it cannot change after release) | M0 | $0 |
| 5 | The email addresses of your testers (Firebase App Distribution invites them by email) | M6 | $0 |
| 6 | Approval of the app name, icon and colors (Claude Code can propose a first icon) | M6 | $0 |

**Running cost.** $0. Hosting, reminders and tester distribution all run on free plans.

**How the free tier behaves.** The Spark plan has no payment method attached, so it cannot generate a bill. Firestore's free daily quota is 50,000 reads, 20,000 writes and 20,000 deletes, plus 1 GiB stored and 10 GiB per month of outbound data. If a quota runs out, that product stops working until the quota resets instead of charging you. The app MUST handle this gracefully (section 7.5), and section 9.7 shows that expected usage is well below the limits.

**Do not do any of these**, because each silently moves the project to the paid Blaze plan: linking a Cloud Billing account, using Google Cloud services such as Cloud Run or Pub/Sub in the same project, deploying Cloud Functions.

## 4. Concepts

| Term | Meaning |
| --- | --- |
| Household | A group of people sharing one pantry, grocery lists and recipe box |
| Owner, member | The owner created the household and controls the invite code and members; everyone else is a member. A household has exactly one owner. Members delete shared things by marking them deleted (tombstones, 8.1); only the owner deletes them for real, when deleting the household |
| Product | A kind of food in the household catalog, such as Milk. Holds its unit, category and minimum quantity |
| Stock batch | A quantity of one product with one expiration date and one location, for example 2 cartons of milk expiring Oct 12 in the fridge. A product can have many batches |
| Date type | Use by (safety date) or Best before (quality date) |
| Status | Derived from the expiration date: expired, today, tomorrow, soon (2 to 3 days), week (4 to 7 days), fresh, no date |
| Keep at least | Per-product minimum. When total stock falls below it, the product goes on the grocery list |
| Digest | The daily notification that summarizes what needs attention |
| Join request | Someone's request to join with the code; the owner approves or declines it. After v1 it shows the requester's masked sign-in email ("ro***@example.com") and when it was sent. The requester's own app finishes the join after approval, even if the request itself was removed by then |

## 5. Feature specifications

### 5.1 Accounts and households

**Sign-up and sign-in.** Email and password. Sign-up asks for display name, email and password (minimum 8 characters); email verification was permanently removed (2026-12-18, DECISIONS). Password reset by email. After v1 (2026-11-17, the new look, step 8, 19.12) an error from the server that belongs to a field (a wrong email or password, an email already in use, a weak password) shows on that field, which takes the focus; other errors show under the form. Sign-out; after v1 (2026-11-10), when this phone has changes that haven't reached the server within a few seconds, it asks "Sign out anyway? Some changes haven't synced yet. They're only on this phone, and signing out deletes them." first (from Settings and the gate, both apps). **Delete account** in Settings (Google Play requires it for apps with accounts, and it is good practice even for a private app): removes the profile and device tokens, leaves the household and deletes the sign-in (recent re-authentication may be required). An owner must first transfer ownership or delete the household. After v1 (2026-11-10) a missing profile is created only right after sign-up or sign-in on this phone (an interrupted sign-up, or a failed Delete account whose sign-in remains); a profile that disappears at any other time was deleted with its account, maybe on another phone, so that phone signs out instead and the profile isn't brought back. After an interrupted sign-up the app therefore starts at sign-in, and signing in creates the profile.

**Household gate.** After sign-in, a user with no household sees two large cards on the main screen: **Create a household** (name field) and **Join with a code** (10-character field, auto-uppercase, hyphen after 5 characters, paste supported). Nothing else is reachable until one is done. The menu offers Sign out and, after v1 (2026-11-08), Delete account with the same password dialog as Settings, so someone who never joined a household can also delete their account; if the deletion fails after the gate gave way to Loading, the gate comes back with the dialog and the error.

**Create.** Generates a 10-character invite code from the alphabet `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` (no I, O, 0, 1) with a cryptographically secure random source (`java.security.SecureRandom`). The household, owner membership, invite code, default grocery list and the user's `householdId` are written together in batched writes.

**Join.** The app looks up the code and asks “Send a request to join *The Smiths*?” showing the household name. On confirm it sends a join request and shows “Waiting for the owner to approve”, which updates by itself when the owner decides: approved means the user is in the household, declined shows “The owner declined your request.” The user can cancel a waiting request, has one waiting request at a time, and unanswered requests are removed after 7 days. After v1 (2026-11-10): the waiting screen says the owner gets no notification ("The owner doesn't get a notification, so let them know you asked"); the gate asks for the code from "someone in the household" (every member can share it); the confirm dialog asks once ("Join *The Smiths*?" / "The owner needs to approve your request…"); an expired request says a new request with the same code works. A request that disappeared is Expired only when no membership exists: when the owner approved it and it was removed before the joiner's app opened, the app finishes the join instead. The job removes approved requests only once the join is finished (10.1). A wrong or replaced code shows: “That code doesn't work. It may have been replaced: ask someone in the household for the current one.” (after v1, 2026-11-13; it said “isn't active” when codes could be paused). A code's `active` field is no longer read (R12): a code an older build paused takes requests again once the 2026-11-13 rules are deployed (DECISIONS).

**Household settings** (Settings > Household)

- Member list with names, roles and join dates.
- Invite card: the code in large type with Copy and Share (system share sheet with a ready-made message). Every member can see and share the code. The owner also gets Regenerate (*New code*), which ends the old code at once. After v1 (2026-11-25, S5) removing a member does the same in the same batch, since the removed person knows the code: the confirmation says the code changes, and requests already sent stay (owner's choice, DECISIONS 2026-11-25). After v1 (2026-11-13, review R12) there is no Pause or Resume joining: the owner approves every request, and New code covers a leaked one; codes still carry `active: true` for older builds, and the screen no longer listens to the code document.
- Owner only: approve or decline join requests; after v1 (2026-11-10) each shows the name, the requester's masked sign-in email (first two characters, `***`, the domain; computed by the rules from the sign-in, so it can't be someone else's) and "Sent: 3 hours ago", under "Only approve people you invited." Requests from builds before this have no email and show the rest (a badge on the Settings avatar and a Join requests card on Home show when someone is waiting; there is no push notification for this in v1), rename household, remove a member, transfer ownership, delete household. Members: leave household.
- **Clear household data (owner, after v1).** The last button in Settings, after Delete account. It asks "Clear all household data?" (what goes, what stays, that it cannot be undone, and to export first), then the owner's password. It leaves the household as it was when created: the name, members, roles, invite code and join requests stay; every product, pantry purchase, recipe, grocery item and planned meal is removed (as tombstones, so other phones' changes-only listeners drop them, 9.8), extra grocery lists, recent activity and Insights counts are deleted, and the default list is named Groceries again and forgets its store order. Last it logs "Sam cleared the household's data"; Recent activity never shows events from before the newest clear, so stale events cached on a phone stay hidden. There is no Undo; the nightly export and restore (13.4, RUNBOOK) bring the data back if needed. After v1 (2026-11-10) it refuses to start offline (it reads from the server first, so the owner sees "You're offline") and, when a chunk times out on a connection that stalls half-way, it queues the remaining chunks behind it instead of stopping, so the clear is never left half done; it then says "Clearing will finish when you're online".

**Rules.** A user belongs to one household at a time; joining another requires leaving the first, with a confirmation that explains the local copy is cleared. The owner cannot leave without transferring ownership or deleting the household. A removed member is returned to the household gate within seconds while the app is open (membership watcher, section 9.1).

### 5.2 Pantry

**List**

- One row per purchase (stock batch; `PantryItems`), plus one **Out** row for every **staple** (a product with Keep at least set) that has nothing left. Since beta 2 (2026-10-18, DECISIONS); v1 had one row per product that expanded into its batches, and its code was deleted after the 2026-11 review (CODE-01). Only Home still totals a product's stock (`PantryList.rows`).
- A row shows the purchase's name, amount, status and place (since the 2026-11 look a status tile, then the status in words, the location and Opened, below). Tapping it opens the Edit window (9.4), which edits the purchase and its product, name included. v1's product rows showed the total and the soonest batch's status chip, and v1's product detail and its save (`updateProduct`) are gone (below).
- **Sort:** soonest expiry (default), name, recently added. **Group by:** none (default), location, category.
- **Filter chips:** Fridge, Freezer, Pantry, Other, Needs attention (expired or expiring within 3 days), Expired, Low stock. After v1 (2026-11-12, review R8) *Needs attention* replaced *Expiring soon*, which left the expired out: it is the one set Home's card counts and the daily reminder opens (5.4, 5.6), with its expired folded at the top as below. A search bar filters by name as you type. After v1 there is no *All* chip: no filter is the default, and tapping the chosen filter again clears it. Since R04 (2026-12-22) the row is Needs attention, Auto-restock, the locations, then Expired and Low stock: 20.9's order, with those two kept at its end because Home's expired line opens Expired, and a chosen filter needs its chip to be turned off.
- Empty state: one sentence explaining the app and a button, “Add your first item”.
- **Search and filters (owner, 2026-11-21).** The search field shows what was typed at once, from its own copy in the view model, never the list's state, which comes back later (it had lost and doubled letters while typing). A new search, filter, sort or grouping starts the list at its top: with nothing in Use first, the default view and a filtered list share row keys, so taking a filter off left the list on the filtered list's first row with the rows above it out of sight. Both apps.
- **After v1, row and list polish.** The status chip alone showed the status (a second status icon at the start of the row only repeated it), until the 2026-11 look's status tile replaced the chip (19.6). The amount at the end reads "× 3" for pieces, "× 1" for a single piece (nothing until 2026-12), and "500 g" for other units; an Out row shows only its badge. Names sort the way people expect: case and accents ignored and numbers by value ("Bag 2" before "Bag 10"), here and on the grocery list and in Recipes A to Z. With **3 or more expired** purchases, and no search or Expired filter, they fold into one header at the top ("65 expired items" with *Show*), so a backlog does not push everything else off the screen. Each is thrown away from its row as usual (the bulk *Throw away all* button was removed after beta 7, owner feedback).
- **The 2026-11 look (19.6, 19.12; step 3, 2026-11-16).** Rows are grouped (19.5) and each starts with a status tile; the second line says the status in words in its color, then the location and Opened ("Tomorrow · Fridge · Opened"), and an Out staple's says "Out" in the Expired color. In the default view (soonest expiry, no grouping, search or filter) the list splits into *Use first* (the Needs attention set) and *Everything else*, with the folded expired line as Use first's first row. The line above the title counts every row of the unfiltered list ("8 items"). A fresh purchase's date shows its day when it is this year or within six months ("Jan 4" on December 21), and month and year further off in another year ("Mar 2027"); the date field of Add item and Edit always shows the full date ("Jan 4, 2027"). Before, every date in another year lost its day, so in late December all new food read "Jan 2027" (after v1, 2026-12-21, review UI-01). A row's identity in the list is its own, not its group's, so a row that changes group (the last Use first row goes and the list becomes one) slides to its new place; it used to fade out while a copy faded in (2026-12-21, review UI-04). The empty pantry shows a kitchen in a leaf above its sentence. Since R04 the sort button is in the list's first heading, which shows the sort's name when the first group has none, and a phone has no line above the title.
- **Selecting (R04, 20.9).** Holding a row, or *Select* in a wide window, starts it. The search and the filters stay in use while selecting. The toolbar has Still good, the freezer, Throw away and *Used up*. Still good moves on by 3 days only the selected purchases that need attention, and is off when none does. Each action has one Undo for everything it changed (`PantryService`).

**Add item** (extended FAB; a bottom sheet that grows to full screen)

| Field | Behavior |
| --- | --- |
| Name | Required. Autocompletes from existing products (case-insensitive). Choosing one fills unit, location, category and typical shelf life. After v1 (2026-11-13, UX-09) the keyboard opens on it when the sheet opens from Add item (not from an Out row, whose product is chosen already, and not in Edit) |
| Quantity | Required. Stepper plus keyboard, decimals allowed, default 1 |
| Unit | pcs, g, kg, oz, lb, ml, l, fl oz. Default pcs. Fixed once a product has stock (no conversion in v1); after v1 Add to pantry fixes it the same way (5.3) |
| Expiration date | Date picker plus quick chips: +3 days, +1 week, +2 weeks, +1 month (after v1: no *No expiry* chip, since no date is the default; tapping the chosen chip again clears the date). Pre-filled from the product's typical shelf life when known |
| Location | Fridge, Freezer, Pantry, Other |
| Category | Produce, Dairy and eggs, Meat and fish, Bakery, Frozen, Pantry staples, Drinks, Snacks, Other. After v1 (2026-11-13, UX-09) a name with no product takes the aisle Groceries guesses for it (5.3: "Greek yogurt" is Dairy and eggs), until a category is picked by hand; Other when nothing matches. Before, every new product was Other |
| Keep at least (advanced) | Optional number. Helper text: “Adds it to the grocery list when you have fewer than this” (after v1, 2026-11-12; “Add to the grocery list when fewer than this remain” before). Since the beta it shows only with the switch below on (required, above 0) |
| Keep some in stock (advanced) | Toggle, called *Add to grocery list automatically* until 2026-11-12 (after v1, review UX-07: it named the mechanism, not the idea, and the idea only appeared once it was on). While off it says “Puts it on the grocery list when it runs low”. Since the beta, turning it on shows Keep at least and an optional buy quantity, and turning it off clears both. After v1 (2026-11-09) a product from before the beta with Keep at least but the switch off (an *older staple*) keeps its Keep at least when edited with the switch left off, since the form never showed it |

**Date type and notes (after v1).** The form has neither since beta 2 (DECISIONS 2026-10-18): every new purchase is Use by and has no note. Purchases saved before keep their date type, so an old Best before item still reads "Past its best before date. Check before using" and is counted with the expired; a new one past its date reads "Expired … Throw it away", rice and pasta included. The owner kept it so (2026-11-13, review UX-04, DECISIONS): the status table below describes both wordings because both exist. From 2026-12-16 until R05 (2026-12-22) the form offered an optional note again. The apps no longer read or write notes; the saved ones stay in Firestore, untouched, until R15 deletes them (20.20).

After v1 the form is laid out by how often each field changes: Name; a compact quantity stepper beside the Unit (stacked at large text sizes); the date button with its four quick chips as equal tiles in one row (two rows at large text sizes); Location as four equal tiles with an icon over the label (a 2 by 2 grid at large text sizes; the chosen one has a border, a fill and a bold label); then Category, which the product or the name usually fills in. Add to pantry uses the same date chips and location tiles. In the 2026-11 look (19.9, 19.10; step 3) every label sits above its field, the stepper joins − and + to the amount, the quick dates are a connected group (radio buttons from 1.5× text), and the chosen location tile is filled `primaryContainer`, rounder and heavier. Since R05 (2026-12-22) 20.10 has the form's fields and their order.

Saving writes a batch. If a batch for the same product, date and location already exists, its quantity is incremented instead of creating a duplicate.

- **Batch actions** (swipe or row menu; every swipe action MUST have a menu equivalent): −1 and +1 (*Use 1* and *Add 1* in the menu; the form's stepper says *Remove 1* and *Add 1*, after v1, 2026-11-13), **Used up** (deletes the batch), **Throw away** (asks a reason: Expired, Spoiled, Didn't like it, Other; deletes the batch and logs the event), Edit, Move location. After v1 (2026-12-18):
  - **Multi-select bulk actions:** long-press a pantry row (or pick *Select* in ⋮) to enter selection mode and bulk-apply **Used up**, **Throw away** (with reason), or **Move to Freezer** across selected batches in one batch write with one Undo.
  - **Quick snooze:** expired and expiring batches show **Still good (+3 days)** in ⋮ to extend the expiry date by 3 days with Undo.
  - **Inline quantity stepper:** tapping the quantity pill (`× N` or amount) on a row expands an inline `-` / `+` stepper directly on the row. *Redesign: 20.9 draws the amount as plain text.*
  - **Custom storage locations:** households can add up to 6 custom storage locations (1–40 chars, stored on `households/{hid}.customLocations`, managed in Settings > Household, synced across Android and Web); they appear alongside Fridge, Freezer, Pantry and Other in Pantry filters, Add/Edit/Move and Groceries' Add to pantry.
  Every destructive action shows an Undo snackbar for 8 seconds, or longer when the phone asks for more: on Android (after v1, 2026-11-12) the time comes from the accessibility manager's recommended timeout, which follows Accessibility > "Time to take action" and what a screen reader requests, and is never under 8 seconds (review A11Y-02). The web app (2026-11-13) keeps 8 seconds, not counting the time its snackbar has focus or the pointer over it: the timer waits and then goes on with the time that was left, since a web page can't read the iPhone's accessibility settings.

**Product detail** (v1 only; removed in beta 2, DECISIONS 2026-10-18). v1 had a product page with totals, all batches, product settings, rename, an editable typical shelf life and the last 20 events. There is none now: a product's name, unit, category, Keep at least, Keep some in stock and buy quantity are edited in the Edit window of any of its purchases (9.4), its typical shelf life is only learned (below), and its history is Home's Recent activity.

**Learning shelf life.** When a batch is saved, set the product's `typicalShelfLifeDays` to the median of (expiry date minus date added) over its last 5 batches. It is only used to pre-fill the date.

**Estimated dates (after v1, 2026-12-23).** Food without a date of its own yet gets a typical one when it is unpacked: common foods have their own days and place (`FoodLife`: spinach 5 days in the fridge, potatoes 30 in the pantry), other food its category's. Food that keeps for more than 90 days, such as rice, and things that aren't recognized get none. An estimate is stored as one (`dateEstimated`, 8.2) and shown with "~" ("~5 days"; "in 5 days, estimated" for screen readers) until someone changes the date. Nothing is learned from it. Add item only suggests the same days.

**Add several items (after v1, 2026-12-23).** Add item has a button for it, and so has the grocery list's menu (5.3, where the sheet is described). In the pantry each item gets its usual place, amount unit and date, or a typical one, shown under it before it is added.

**Always have this (after v1, 2026-12-23).** A switch in the Edit window for food that is always at home, such as salt (`products.alwaysHave`, 8.2). Recipes and the week's ingredients leave it unticked, with *Always have*, whether it is in stock or not (5.5, 5.9). It doesn't restock anything; that is *Keep some in stock*.

**Opened (after v1).** A sealed batch's ⋮ menu has *Mark opened*: "Use within" 1 day, 3 days, 5 days, 1 week, 2 weeks or 1 month (and the product's remembered number if it is another), starting from what was chosen for that product last time (`openedShelfLifeDays`), else 1 week. The batch's date becomes today plus that, but never later than the date it has, and the sheet shows the result. For a batch kept in pieces with more than one, it asks how many were opened (default 1) and moves those to their own batch. Opened batches say "Opened" (in their second line since the 2026-11 look, with an icon before it; ", opened" to screen readers), no longer offer Mark opened, and new stock is not added to them. Undo puts the batch back.

**Status rules.** With `days = expiryDate - today` in the user's local calendar:

| days | Status | Use by wording | Best before wording |
| --- | --- | --- | --- |
| below 0 | Expired | Expired N days ago. Throw it away | Past its best before date. Check before using |
| 0 | Today | Expires today | Best before today |
| 1 | Tomorrow | Expires tomorrow | Best before tomorrow |
| 2 to 3 | Soon | Expires in N days | Best before in N days |
| 4 to 7 | Week | In N days | In N days |
| above 7 | Fresh | Date only | Date only |
| no date | No date | No expiry date | No expiry date |

### 5.3 Grocery lists and automatic restocking

**Lists.** Each household has a default list named “Groceries”. Users can add more lists (for example “Costco”), rename and delete them. Low-stock items always go to the default list. After v1 the list's name in the top bar is the switcher ("Groceries ▾"), with the lists and New, Rename and Delete list; a bare list icon did not say which list was open. After v1 (2026-12-18) households with two or more lists also get a horizontal row of store/list switcher chips above Quick Add, and adding an item already unchecked on another list checks on demand (zero standing listeners) and offers **Move here** (with Undo) or **Add here anyway**. Since 2026-12-16 a product can name its own list for low stock (`preferredListId`, DECISIONS). Since R09 (2026-12-22) 20.14 has the switcher, in the row under the title with every list's count in its menu, and the chips are gone; 20.10 shows the product's list in Add item.

**Items.** Name (required), optional quantity and unit, note, category (used to group by aisle), checked state, who added it and when, and a source badge (Manual, Low stock, Recipe). Adding a name that is already on the list unchecked shows “Already on the list” with Increase quantity or Add anyway; after v1 (2026-11-13, UX-18) it says how much: “Add 2 more to the 6 on the list, or add it as a separate item?” with *Add more* and *Add separately* (an item without an amount counts as 1). After v1 (2026-11-11) Increase quantity is offered only when the units match or one side has none; for "2 kg rice" with "Rice 500 g" on the list it says "Rice is already on the list as 500 g. Amounts in different units aren't added together." with Add anyway only (there is no conversion). After v1, tapping an item's Edit also changes its name; the item then links to the household product of that name, if there is one, or to none. After v1 each source badge has its own icon (Low stock, Recipe) and Back in stock sits on the same line as the badges with its Remove.

**What the app did by itself (after v1, 2026-11-13, review UX-08).** An item the restock engine added says **Added automatically** (it said "Low stock", which read as a status), and its Edit sheet says why: "Added automatically: you have 0 and keep at least 2." (from the product as it is now; "Added automatically when it ran low." when the product is gone or has no Keep at least). When its stock is back, the row shows one line, **Back in stock · Remove**, instead of a Low stock badge beside a Back in stock one. Once a list has learned a store order and has two aisles or more, a hint under the first aisle says "Aisles follow the order you shop in. They move as you check things off in the store." until *Got it* on that phone (a local preference, `aisle_hint_done`). Aisle and In cart headers are in sentence case ("Dairy and eggs", not capitals; 6.9).

**Aisle guess (after v1).** An item typed without a matching product gets a guessed aisle so it groups (and follows the store order) instead of landing in Other: first from the household's own products (the product with the most words that are all in the name, so "oat milk, barista" takes the household's Oat milk aisle), then from a built-in English word list where longer phrases win ("peanut butter" is a pantry staple, "frozen peas" frozen). After v1 (2026-11-13, review LOGIC-17) modifier words decide before the food word they come with: how it is kept ("frozen", "canned", "tinned") wins over everything but a phrase that contains it ("frozen ground beef" is frozen), and what kind of product it is ("broth", "stock", "sauce", "paste", "dressing", "juice") wins over single food words ("chicken broth" and "tomato paste" are pantry staples, "apple juice" a drink). Before, the longer single word won, so "chicken broth" went to Meat and fish. Unknown names stay in Other. The same guess applies to recipe ingredients that link to no product.

**Interactions.** A quick-add field stays at the top; typing suggests pantry products and previously used names. It reads a leading amount and unit ("2 kg rice"); after v1 (2026-11-11) it also takes the recipe parser's words for the pantry's units ("3 lbs apples", "2 litres milk", "1 kilo flour"), a unit right after the number ("2l milk", "500g rice"; a name never, so "7up" stays a name), and treats an amount of 0 as none ("0 eggs" is eggs). After v1 (2026-12-18) Quick Add also parses inline notes written after a spaced dash (`2 lb chicken - organic`) or trailing parentheses (`milk (oat)`), while keeping hyphenated foods (`stir-fry veggies`) intact. Tap to check (strike-through; the item moves to a collapsed In cart section). After v1 (2026-11-13, review UX-10) a **swipe right checks the item off** (or, in the cart, puts it back) and a **swipe left deletes it** with Undo; while the row moves, the background shows a check and "Check off" ("Back to list" in the cart) or a trash can and "Delete". Before, either swipe deleted, the opposite of what Pantry's swipe right (Used up) teaches. The tap and the ⋮ menu (Edit, Delete) do the same (6.8). Items are sorted by category, then time added. *Clear cart* (called Clear checked before 2026-11-13) removes everything in the cart, with Undo. In the 2026-11 look (19.5, 19.10; step 4, 2026-11-16) the line above the list's name says how many are left to buy ("4 to buy"); the quick-add field is the page's round field with a filled + at its end; each aisle is a group of rows under its pinned heading, every row with its checkbox, the amount beside the name and the source as a label chip ("Added automatically", "Meal plan", "Recipe"; Back in stock in the person chip's colors); In cart is a heading in `onSurfaceVariant` with Clear cart beside it, its rows a step darker and struck through. Since R09 20.14 has the page: the count beside the list's name, source chips without icons, and who added or checked off an item in words. Add to pantry's lines are a group of rows that each open in place, with Add item's stepper, unit, quick dates and location tiles. After v1 (2026-12-05; the iPhone web app, Android to follow) an add made before the list and its own items have loaded is kept, its text still in the field, and made once they have, checked for Already on the list against that list. Before, it was dropped without a word while the list was loading (right after a household is created its listeners wait for the creation to reach the server, 9.1's `retryAfterOwnWrites`), and right after a list switch it was checked against the old list's items.

**Add several items (after v1, 2026-12-23).** Say, type or paste a list, check it, and add it in one tap with one Undo (`AddManySheet`). It opens from the list's menu, from Shop's microphone when more than one item was said, and from quick-add text with commas. One certain item said to Shop's microphone only fills the field.

- **Speech** (`SpokenItems`; `spokenItems.ts`) is read by rules on the device, not by a service: it leaves out the words around the items ("so I would like to add to the list"), follows a change of mind ("no, make that three", "scratch that", "actually no eggs"), reads number words, weights and containers ("a dozen", "two and a half pounds", "a loaf of"), and cuts a run without commas at the foods it knows, the household's products first. Both apps run the phrases in `app/src/test/resources/spoken-items.txt`; one that a phone gets wrong is added there first.
- **Not sure:** what someone said "maybe" about starts unticked with *Not sure*, and what is already on the list starts unticked with *Already on the list*. *Change* fixes a line. The field and its microphone add more to the same list.
- **Typed or pasted text** is one item for each comma or line, and "and" between two items splits them too, unless it is a product's name.
- The items go on the open list, without quick add's move to a product's preferred list.

**Before you buy (after v1, 2026-12-23).** Quick add says when the food is already at home ("Milk added. You already have some at home.") or was thrown away on 3 or more of the last 60 days ("Thrown away 3 times lately. Buy less?"), with Undo; nothing is said otherwise. *Add several items* shows the same under each line, with the amount (`BuyHints`). Expired food doesn't count as at home. The days are in `products.thrownOn` (8.2), counted from the version that writes them.

**Store order (after v1).** Aisles (item categories) on each list follow the order the household walks that store, learned from check-offs and saved on the list (`aisleOrder`), since lists are often for different stores. During a trip (check-offs on one list with no gap over 2 hours), when the first item of an aisle goes into the cart and the saved order puts that aisle before one already visited this trip, it moves to just after the last visited one; the first aisle of a trip changes nothing. A few trips settle the order; aisles never seen keep the default order after the learned ones. Items without a category stay in Other.

**Done shopping, then Pantry.** Since 2026-12-23 **Unpack** adds the cart in one tap, with Undo, when every item has an amount and is a known product or food; items skipped before on this phone are skipped again. If any isn't known, the sheet below opens instead, with those items first and marked *Check*. *Check before unpacking* in the list's menu, and leaving a store, always open it. When at least one item is checked, an **Add to pantry** button appears. It opens a sheet with one row per checked item: name, quantity, unit, expiry quick chips (pre-filled from typical shelf life) and location. After v1 each row is one line summing up what will be added ("2 · Fridge · Oct 26"); tapping it opens that row's editor, and the button reads **Add all N to pantry** when nothing is skipped (Remove from the list when everything is). An invalid amount opens its row. Confirming creates the stock batches, creates products that do not exist yet, and removes those items from the list in a single batched write. Skip removes an item without adding stock. Since R09 the button is *Unpack N to pantry* (20.14), and the sheet says that dates and places are filled in from last time.

After v1 (2026-11-11):

- **It adds to the product the item is linked to** (a Low stock item, a recipe item that matched a product, a quick-add of a known name), even after the product was renamed; only an item with no link, or whose product is gone, goes by its name. Before, a renamed staple got a second product and stayed Out.
- **The unit follows the product.** For a product with stock the row's unit is the product's and can't be changed ("Set while in stock", as in Add item), and the item's amount is used only in that unit or when the item has none. "2 kg rice" for Rice kept in grams starts from the amount last added to Rice, or empty to type, instead of adding 2 g.
- **What was typed stays** while the sheet is open: through rotation, Android closing the app in the background, and other members checking items off or unchecking them. Each row's edits are kept by item, so a new check-off adds a row and an unchecked item's row leaves without touching the others; rows nobody touched follow their item. Closing the sheet clears them.
- **Undo and summary (after v1, 2026-11-11, updated 2026-12-18):** confirming shows a summary snackbar ("Added X · Y skipped" when some items were skipped, "Added X items to pantry" when none were skipped, or "Removed from the list" when all were skipped) with both **View in Pantry** (jumps to the Pantry tab) and **Undo** (8 seconds). Undo takes the addition back in one write: the new purchases and any products it created are deleted (tombstones), an amount it added to an existing purchase comes off again, the product's learned shelf life and last amount go back, its activity entries go, and the items come back to the cart as they were. A recipe name it taught an existing product stays.

**Two phones, one cart (after v1, 2026-11-09).** When two people press Add to pantry for the same items, at the same moment or one of them offline in the store, the items go into the pantry once: the first write to reach the server wins, and the rules refuse the other phone's whole write, its purchases and new products included (8.5). That phone rolls it back and says why: "Sam already took these off the list. Nothing was added to the pantry." The same holds for Clear checked or a delete of items another member already took off the list ("Sam already took that off the list."), and for an item added to a list as another member deletes it: "That list was deleted, so the change wasn't saved." The name comes from the member list; when it is the same account on another phone, or someone who left, the message says it without a name.

**Keep at least and automatic add.** Each product has *Keep at least N* and *Add to grocery list automatically*. When total stock drops below N, the product is added once to the default list as a Low stock item with quantity equal to the buy quantity (default: N minus current stock, minimum 1). The state machine is in section 9.6. Guarantees:

- It is added exactly once per dip, even if two phones notice at the same moment. After v1 (2026-11-09) usually only one phone writes it: the phone whose own change caused the dip at once, the others only after a few seconds and only if it still needs writing.
- If someone deletes the auto-added item, it is not added again until stock has recovered to N or more and then dropped again.
- When stock recovers while the item is still unchecked, the item stays but shows “Back in stock” with a one-tap remove. This includes Undo of Used up or Throw away on the last batch: the stock comes back and the item the dip added stays, with Back in stock (DECISIONS 2026-11-09).
- After v1 (2026-11-09): an item that comes back after Add to pantry, Clear checked or a delete comes back **unchecked**, to buy, never in the In cart section; an item still on the list keeps its checked state.
- After v1 (2026-11-09): a phone's first sync never adds staples. The engine waits until the phone has read both the products and the stock from the server (or read them in full before), so a staple whose stock has not arrived yet is not taken for empty.

**Store mode (after v1, 2026-12-23).** The phone's location alone starts and ends it, and the household sees who is at which store: 20.15 and 20.16. The app reads the location only while it is on screen. It starts only with the app open. The arrival and leaving notifications of 1.7 and 1.8 are gone (owner, 2026-12-23).

### 5.4 Expiry reminders (behavior)

The system design is in section 10. Behavior:

- Each member gets **one notification per day** at the hour they choose (default 4 PM local since 2026-12-30, in time to decide about dinner; it was 9 AM, which accounts created before keep), and only if something needs attention.
- It groups items by stage: **Throw away** (expired and not yet reported), **Check if still good** (the same, when the date is the app's estimate, 5.2), **Today**, **Tomorrow**, **In 2 to 3 days**. Each of the stages 3, 2, 1 and 0 days can be switched off. Best-before items use softer wording (“past best before”). An estimated date that passed never says the food has expired or to throw it away (2026-12-30): alone it reads “Spinach may have expired. Check it”. Before its date, estimated food reads like any other.
- Expired items are reported once by default. Setting: Expired reminder = once, every day for two weeks, or never. The daily mode lasts as long as the digest's stock read reaches back, 14 days (10.1); after v1 (2026-11-13, review LOGIC-07) the setting says so ("Every day for two weeks"; it said "Every day until it is removed").
- Tapping the notification opens the Pantry filtered to Needs attention (5.2). After v1 (2026-11-12, review R8) the digest, Home's Needs attention card and that filter use **one set**: every purchase in stock that has expired or expires within 3 days (`NeedsAttention` in both apps, `needsAttention` in the job). The digest lists that set narrowed by the member's own choices (stages, expired once, daily or never) and by its stock read, which reaches 14 days back (10.3). Before, the tap opened *Expiring soon*, which left out the expired items the digest had just named. The route keeps its old name, `/pantry?filter=expiring`, so released builds still understand it (they open Expiring soon).
- After v1 (5.9), a member listed as a cook for today's meals gets a last line "You're cooking: Pancakes (breakfast), Tacos (dinner)." (meals not yet cooked, breakfast first; since 2026-12-30 breakfast is left out from 11 AM and lunch from 3 PM, local time). With nothing expiring, the meals make their own notification ("You're cooking Tacos for dinner", or "You're cooking 2 meals today"), and tapping it opens the Plan tab. Settings > Notifications has **Meals I'm cooking** (on by default) under the daily reminder.
- Permission is requested after a short explanation, once per phone (after v1, 2026-11-13, review UX-02; the rule is `NotificationPrompt` in `feature/notifications/domain`, with tests). A household that **opens with dated food** on this phone asks at once, on whichever tab is open: a member who joins, or anyone signing in on a new phone, is asked without adding anything. A household that opens with none (a new one) asks once it has **three dated items**, whoever added them, so the owner's first items are not interrupted (2026-10-19; it was the first item). Dated food is a purchase in stock that expires today or later; "opens with" is the first pantry read from the server, so a new phone's empty cache doesn't count as a new household. It asks only while the phone blocks notifications and the member's daily reminder is on, and after the app tour (5.8). A phone that already allows notifications is marked explained without asking. Before, only Pantry's Add item asked, after this phone saved the third dated item: members who never added food by hand were never asked. The explanation names the time ("Spoil Not sends one notification a day, at 4:00 PM, when something is about to expire."; it said "around 9:00 AM" until 2026-11-22, then that the reminder came "often a few hours later" until the job started on time on 2026-11-24, 10.4). If denied, Settings > Notifications shows a banner with a button that opens the system settings.
- **When this phone blocks reminders** the member wants (after v1, review UX-02): once the explanation was answered, Home's Needs attention card ends with "Reminders are off on this phone · Turn on" (with a crossed-out bell), and Settings' Notifications row says **Off on this phone** instead of the time. Turn on asks for the permission while Android still asks, and otherwise opens the app's notification settings; both are checked again when the app comes back. Before, Settings said "Daily, shortly after 9:00 AM" while Android dropped every digest.
- **You're set** (after v1, owner's decision of 2026-11-08, review UX-03): right after a Turn on that works (the explanation, Home's line or Settings' banner), a local notification on the expiry channel says "Spoil Not reminds you once a day, at 4:00 PM, when food is about to expire. Tomorrow's reminder: Chicken, Spinach and 2 more." (or "Nothing is due tomorrow."). Tomorrow's items are what the member's own stages pick for tomorrow, soonest first, one name per product, up to three; expired food is left out, since whether it is named again depends on what was already reported. It opens Pantry on Needs attention, like a digest. Nothing is shown when the daily reminder is off. `YoureSet` (domain) builds it, with tests.
- Settings has **Send test notification**, which fires a local notification to verify permission and channel.

Example for three items. Title: “3 items need attention”. Body: “Throw away: Milk. Tomorrow: Yogurt, Eggs.”

### 5.5 Recipes

**Recipe box.** Cards with image, title, total time and a favorite star. Search by title, ingredient and tag. Chips: **Ready to cook**, **Uses expiring** (after v1, 2026-12-18: sorting recipes by % of ingredients in stock, or by how much expiring food they use), Favorites and user tags; after v1 (2026-11-13, R16) there is no *All* chip, as on Pantry: no filter is the default, and tapping the chosen chip again clears it. Sort: recent, A to Z. After v1 a recipe without a photo shows its first letter on one of the theme's container colors (chosen by the title, so it stays the same), titles always take two lines and the time row keeps its place, so cards side by side match. An empty box offers the three ways to add one right there: Paste a link, Browse the web, Create manually. The filters, the cards and the add menu are 20.12's.

**Add a recipe** (FAB with three choices)

1. **Import from the web:** paste a link, or open the built-in browser.
2. **From the share sheet:** in any browser or app, Share, then Spoil Not. The app opens on a preview of the extracted recipe with a Save button.
3. **Create manually:** title, optional image URL, servings, times, ingredients (one per line), steps (one per line), notes, tags.

**Built-in browser.** A web view with an address and search bar. After every page load the app checks for a recipe. When one is found, a bottom bar slides up: “Recipe found: *Title*. Save”. This is the Paprika-style experience you described; details are in section 11.

**Recipe detail.** Hero image, title, chips (time, servings, source site), a servings stepper that scales the quantities that could be parsed, an ingredient checklist (after v1, 2026-12-18: tapping an ingredient checks it off with strikethrough, and missing ingredients show a 1-tap cart button to add that single ingredient to the grocery list with Undo), numbered steps, notes, an Open original link, and the actions Favorite, Edit, Share and Delete. In the 2026-11 look (19.12, step 6) a recipe without a photo has its letter in a leaf as the hero, the facts are pills, the checklist and the steps are groups of rows, and Back, Favorite, Edit and ⋮ are round buttons over the hero. Since R07 (2026-12-22) the page and its bottom bar are 20.12's.

After v1 (2026-11-13, review LOGIC-13) the stepper goes up to 100 or the recipe's own servings when it makes more ("Makes 120 meatballs"; recipes keep 1 to 1,000), and a scaled amount under 1/16 reads "a pinch of" and the ingredient, without its unit ("1/8 tsp salt" at a tenth is "a pinch of salt"; it read "0 tsp salt"). The words come from strings.xml (`recipe_scaled_pinch`).

After v1 (2026-11-13, review UX-12, R9, R10, R13):

- **One servings control.** The servings chip shows only when there is no stepper (no ingredients, or servings only as text such as "Makes 12"); it repeated the stepper's number a few lines down.
- **One source line.** "By …" shows only when it names someone other than the site chip ("By Kenji López-Alt"); "By recipes.example.test" or "By BBC Good Food" under the bbcgoodfood.com chip is left out (`SourceUrl.namesSite`: letters and digits, with or without the site's ending).
- **Start cooking** (it was *Cook*) is the main button in a bar under the content (20.12), not a floating button; the content scrolls clear of it. Shown when the recipe has steps.
- **Delete** deletes at once and goes back to the recipe box, which offers Undo (6.1); there is no "Delete recipe?" dialog.
- **Add to grocery list** with nothing selected says "Select items to add" and is disabled (it read "Add 0 items").

**Cook mode** (*Start cooking*). The screen stays awake, large type, one step at a time with swipe, ingredients in a bottom sheet. After v1 (2026-12-18), step text is parsed for durations (e.g. "25 min", "1 hr 30 min", "10–15 minutes" using the lower bound) and rendered as tappable duration pills on the step card; active timers persist in a bar across steps with countdown, Pause/Resume, Reset, Dismiss, an assertive completion announcement and an audio chime (notification ringtone/tone + haptic on Android; Web Audio triad on Web). In the 2026-11 look (19.12, step 6) Back and the recipe's name are at the top with "Step 1 of 2" as a chip, a bar per step shows where the cook is, the step sits on a card with its number in a leaf, and Back, Ingredients and Next are joined at the bottom. Since R08 (2026-12-22) the screen is 20.13's. **Timers outlive the screen (Android, 2026-12-23):** they belong to the app (`CookTimers`), so rotating the phone, leaving Cook mode or closing the app loses none. Each running one has an exact alarm of the phone, and when it ends away from its Cook mode a "Timer done!" notification names the recipe and step, heard on silent too (`cook_timer` channel). The first timer asks for the notification permission. Signing out clears them, and one that ended 12 hours ago is forgotten.

**Add to grocery list.** Choose all or some ingredients. Ones that look like pantry items are pre-unchecked and tagged “In pantry” (simple name matching, section 11.5). Added items carry the source Recipe.

After v1, each ingredient is added as something you would buy, and the sheet shows it under the line ("Adds as Onions × 3 lb"):

- **Shopping name.** Size, preparation and freshness words are dropped ("1 extra-large onion, finely diced" becomes "Onion"), as is anything after a comma, in parentheses, after "or", and phrases such as "to taste" or "for garnish". Words that change what is bought stay (ground, whole, frozen, baby, hot). Since 2026-12-23 portion words go too ("8 slices bacon" and "3 sprigs thyme" are Bacon and Thyme), and what a food is sold in ("1/4 bunch cilantro" is Cilantro, "2 jars salsa" Salsa), and "juice of 1/2 lemon" is a Lemon.
- **Linked to the household's product.** If a product means the same thing, in stock or not, the item takes its name, unit and category and its product link, so Add to pantry adds to that product instead of creating a near-duplicate. A product matches when its words are all in the ingredient with at most one more ("Black pepper" for "ground black pepper"); the most shared words win. A product with more words than the ingredient never matches ("Green onions" is not "onion"). After v1 (2026-11-13, review LOGIC-16) words are compared in a form where both singulars of a plural meet ("cookies" links to Cookie, "chilies" to Chili, "brownies" to Brownie), "-ves" meets "-f" and "-fe" ("bay leaves" to Bay leaf, while "olives" still meets Olive), and "extra-virgin" or "extra virgin" is a grade, not a word ("extra-virgin olive oil" links to Olive oil); the shopping name drops it too. An unchecked item already on the list for the same product counts as already on the list.
- **Shopping amount.** Recipe measures (teaspoons, cups, grams) are never the item's amount. A linked product brings its usual amount: its Buy quantity, or how much was added last time (`lastAddedQuantity`). Otherwise only a count is kept ("3 eggs", "2 cans tomatoes"), since 2026-12-23 always rounded up to whole items, also at the recipe's own servings ("½ onion" is 1). A portion ("8 slices bacon") and a spice or oil without a package ("3/4 paprika") get no amount. Tap water starts unchecked.
- **Note.** The recipe and its line ("Pancakes: 1 extra large onion, diced"). Lines that become the same item are added once, with their notes joined and counts added up.
- **Change.** Each line has a Change button that opens "Add to the list as": a name field with the household's products that contain what is typed. Picking a product uses its name and usual amount.
- **I cooked this (after v1).** Next to Add to grocery list, *I cooked this* opens "What did you use?": every in-stock product the recipe uses (matched as above), with how much the household has and an amount at the detail screen's servings. Lines the pantry can count start checked with the recipe's amount (a count for a product kept in pieces, or the same unit: "500 g rice" from rice in grams; after v1, 2026-11-13, LOGIC-13, a scaled count is rounded up to whole pieces like the grocery list, so 1.5 times "3 eggs" takes 5, not 4.5, while the recipe's own "½ onion" stays as written); measures it cannot count ("2 tbsp soy sauce" from a bottle) start unchecked with the whole stock, so checking means "finished it". Amounts can be changed. The amounts come off the batches that expire first; a batch taken to 0 is used up and counted for Insights (5.7). Recent activity shows "Sam cooked Omelette". One Undo puts everything back.
- **Learning.** A change teaches the household's app the recipe's name for that product (`aliases`, name keys, at most 30 per product). A change to an existing product is remembered when the items are added; one to a new name rides on the grocery item (`aliasOf`) and is remembered when Add to pantry creates or finds the product. From then on that ingredient links to the product by itself, before any word matching. Changing a line back to the recipe's own name teaches nothing.

**Duplicates.** Saving a URL that is already in the box shows “Already saved” with Open or Save a copy.

### 5.6 Home, activity and settings

**Home** (first tab) has these cards: *Needs attention* (expired and expiring within 3 days; opens the filtered Pantry), after v1 *Today* (today's planned meals with their cooks and Cooked, breakfast first, and *Open plan*; shown only when something is planned, 5.9), after v1 (2026-12-18) *Thaw for tomorrow* (shown when tomorrow's uncooked planned meals rely on Freezer-only stock: "Thaw Chicken for tomorrow's Curry" with 1-tap **Move to Fridge** and Undo; Home extends its meal window to `max(weekEnd, tomorrow)`), after v1 *Use it up* (below), *Grocery list* (what is left to buy and what is running low; opens the list), *Your kitchen this month* (after v1, 5.7; opens Insights, called *Your kitchen* on screen) and *Recent activity* (last 10 events such as “Sam added Eggs to Groceries”). The household owner also sees a *Join requests* card while someone is waiting for approval. After v1 (2026-11-15, the new look, 19.12) *Your kitchen this month* comes right after *Today*, before *Use it up*, and the whole card opens Insights.

Since R03 (2026-12-22) 20.8 has Home's cards, their order and how many rows each shows, and 20.20 what left Home. They replace what the rest of this part says about Home's cards where the two differ. Home keeps the first-step hint for Keep some in stock on its Groceries row, and the calm card of a new household.

After v1 (2026-11-12, review UX-01, UX-06, UX-07, R1, R2, R8):

- **Needs attention** is the one set of 5.4: every purchase that has expired or expires within 3 days, one row per purchase as in Pantry. It lists what can still be used first (today, tomorrow, in 2 to 3 days, soonest first, up to four) and folds the expired into one line ("8 expired items to throw away or check"), so a backlog of old food no longer hides what to use today. *See all N in Pantry* counts the whole set and opens Pantry's Needs attention filter, which lists exactly those purchases; when everything is already on the card (no expired, four or fewer to use) the button says *Open in Pantry* instead (after v1, 2026-11-13, UX-18: "See 1 in Pantry" sat next to the one item shown). Before, the card listed the oldest expired products first and its button opened Expiring soon, a list without them.
- **One Grocery list card** instead of *Low stock* and *Grocery list*: the number of items to buy, then up to four products running low with their Out or Low badge ("and 2 more" after that), and *Open list*. Keep at least comes only with Keep some in stock, so every low product is already on the list; the Low stock card said it twice and sent people to Pantry, where nothing can be done about an empty bottle. Pantry's Low stock filter stays.
- **A new household is told how to start** instead of seeing "all done" checks: with nothing in the pantry Needs attention says "Add food with its date, and what to use first shows here." (with a kitchen icon, not a check), and while no product has Keep some in stock on the Grocery list card says "Turn on Keep some in stock for food you always want at home, and it goes on the list when it runs low." User text no longer says "staples".

After v1 (2026-11-13, review UX-02), while this phone blocks reminders the member wants, Needs attention ends with one line "Reminders are off on this phone · Turn on" (5.4), in its full and its compact form. It sits with the food the reminders are about, under the offline banner and the quota banner (6.7) rather than as a third banner.

After v1, a card with nothing to show (nothing needs attention, no activity yet) is one compact row with a check and its title, so the cards with something to do stand out.

**Use it up (after v1).** Up to three saved recipes that use food expiring today or within 3 days (not expired: the usable part of Needs attention), with what each uses and when ("Uses Spinach (Tomorrow), Yogurt (3 days)"); tapping one opens the recipe. Recipes using the most expiring products come first, then the one using the soonest, then favorites. After v1 (2026-11-12, review UX-05) recipes already planned from today to the end of the week, cooked or not, are left out, on Home and in Plan's picker: two of three suggestions used to be tonight's and this morning's planned meals. The food they will use is not counted as taken. Ingredients are matched to products the same way as Add to grocery list (5.5: shopping name, remembered names, word match). The card shows only when there is a match. Home therefore reads the recipes on every open (with the changes-only listener, 9.8), not only after the first visit to Recipes. To stay quick with a large recipe box, product words are worked out once per pass, and only lines sharing a word with an expiring product (or one of its remembered names) are matched; every link needs such a word, so the result is the same.

**Activity log.** Clients write events for: pantry item added, grocery item added, recipe saved, member joined, items thrown away (with reason), and after v1 a recipe cooked and the household's data cleared. Events older than 30 days are pruned by the reminder job. After v1 (2026-11-12, review UX-16, R15) checking off a grocery item is no longer logged: the list shows who checked what, and one shopping trip pushed every other event out of the ten lines. Check-offs written by older builds still show until newer events push them out.

**Settings.** Account, Household, Notifications, Appearance (System, Light or Dark; Colors: Wallpaper on Android 12 and later, Spoil Not green or a preset theme (6.4; the chosen swatch's check sits on its own dot so it shows on any color); metric or imperial units shown first in the unit menus, *Units shown first* after v1, 2026-11-13; it was *Units for new items*, though new items stay in pieces), Data (Export household data as JSON; after v1 its line reads "Save a copy of all your household's data as a file."), About (version, licenses, privacy summary; the licenses are the libraries' and, after v1, 2026-11-24, the two bundled fonts' with their SIL Open Font License, 6.4), and a Crash reports toggle. After v1, *Take the app tour* starts the tour (5.8) again. From 2026-11-17 (the new look, step 7, 19.12) the page reads, top to bottom: the account (a highlight card), Household and Notifications, Appearance, Data (Export household data, which starts the export with a tap on its row, and Send crash reports), the tour and About, then Sign out, Delete account and, for the owner, Clear household data. Since R10 (2026-12-22) 20.17 has the page's order, *Your kitchen* opens from here too, and Sign out asks first.

### 5.7 Insights (after v1)

How the household is doing at using food before it spoils, shown so it feels good to look at rather than as a scolding.

- **What is counted.** A batch (one purchase) counts once when it is finished: **used** when it is used up (swipe right, Used up, Use 1 or an edit down to 0) and **thrown away** with its reason. Using part of a batch counts only when it is finished. Counts are of batches, not quantities, because units differ. Undo takes the count back off the same month. Counting starts with the version that added it (October 2026, which the note on the screen now names); nothing earlier is filled in.
- **Home card** *Your kitchen this month*: a small ring with the share used (solid for used, dashed for thrown away), the counts ("11 used · 1 thrown away"), a friendly line by share (90% or more "Amazing! Almost nothing went to waste.", 75% "Nice work!", 50% "Good start.", below that an encouraging line pointing to Needs attention) and *See your kitchen* (*See insights* before 2026-11-13: one screen had three names; it is *Your kitchen* everywhere, Settings' clear and delete texts included). With nothing finished yet, it explains what it will show. Since R03 the card is 20.8's *Used before expiring*, and the comparison with last month is only on Your kitchen. Since R10 20.17 has the month on Your kitchen.
- **Insights screen:** this month's ring with a legend and (after v1, 2026-12-18) a month-over-month waste comparison line with directional icon ("N% less waste than September", "N% more waste than September", or "Same waste as September"); the last 6 months as bars (solid used, striped thrown away, the number above each bar; after v1 each month can be tapped, the latest selected first, and its details show below: the counts, the share used and the reasons, e.g. "Thrown away: Expired 4, Spoiled 1"); the best month (highest share used, at least 5 batches, when two months qualify); the streak (days since anything was thrown away, or days of counting with nothing thrown away; counting starts with the first month with counts, or the household's first day when that is later, so a household made on December 21 has no "best streak: 20 days" from December 1 to 20; after v1, 2026-12-21, review UI-03); why things were thrown away (striped bars by reason); **Top rescued items** (after v1, 2026-12-18: top products used within 0–3 days of expiry, read from cached `products.rescuedCount` with zero extra server reads); a note on what is counted. From 2026-11-17 (the new look, step 7, 19.8) this month's name sits above the title, this month is the `primary` card Home has (the percentage large, the counts, the ring and the friendly line), the months and the reasons are plain cards with the chosen month's details in a box of the page's color, and the streak is an accent card with the days large ("15 days" over "with nothing thrown away").
- **Accessibility.** Thrown away is never shown by color alone: dashed in the ring, striped in bars, always with a text legend and numbers. Each chart has a spoken summary; the months chart is read one month at a time, each a tab that says whether it is selected, and the selected month is marked by a tinted background and a bold label, not color alone. Charts grow in over 700 ms, or appear at once with reduce motion on; from 2026-11-17 they grow in the draw phase (6.4, review PERF-03). Colors come from the theme (primary for used, tertiary for thrown away).
- **Months** follow the phone's local date.

### 5.8 App tour (after v1)

A short follow-along tour teaches new users the app and its main actions. The owner chose it instead of two other ideas from the post-v1 list.

- **When.** Once per phone, the first time the household app opens (a local preference, `tour_done`; nothing is stored in Firestore). Finishing it or tapping *Skip tour* at any step ends it for good; Settings > *Take the app tour* starts it again.
- **How it looks.** The screen is dimmed except for a rounded hole around one element, outlined in the theme's primary color, with a card next to it ("3 of 9", the text, *Skip tour* and *Next*; *Done* on the last step). The card goes below a target in the top half and above one in the bottom half, or covers a target too tall to leave room. Taps on the dimmed part do nothing; taps in the hole reach the app.
- **Follow along.** Steps that point at a tab move on when the user opens that tab, and steps that point at a button (Add item, Add recipe) move on when it is tapped, so the user learns by doing. *Next* always works too, and opens the tab the next step needs, at its root: taken from Settings, the first step closes Settings even on the Home tab (after v1; it used to stay open with nothing highlighted).
- **Steps.** Welcome; Home's Needs attention card; tap Pantry; Add item (dates and reminders); pantry rows (swipe right used up, left throw away, Undo, tap to edit, ⋮ for Mark opened); tap Plan (after v1, 5.9); tap Recipes; Add recipe (the floating button, or the empty recipe box's three buttons; share sheet, built-in browser, missing ingredients to the list); tap Shop; the quick-add field (check off with a tap or a swipe right, swipe left deletes, Unpack; after v1, 2026-11-13); the Settings button (invite the household, replay the tour). A target that is not on screen (an empty pantry has no rows) shows its card in the middle; in a new household only the pantry's rows are missing, which `TourUiTest` checks.
- **Accessibility.** The card is a pane announced politely when it changes, every step has a text and a button, so it works without seeing the highlight, and text follows the font scale (buttons wrap at 200%).

### 5.9 Meal planner (after v1)

A fifth tab, **Plan** (Home, Pantry, Plan, Recipes, Groceries), shows one week of meals for the household, shared by every member.

- **Week.** The header shows the week ("Oct 26 – Nov 1") with Previous and Next week buttons, and *Go to this week* when another week is shown. In the 2026-11 look (19.12, step 5) the week is a round bar under the title with the row of the week's days under it, and both stay in place while the days scroll; "This week" sits above the title while this week shows. The week starts on the first day of the phone's region (Sunday in the US, Monday in most places). This week opens scrolled to today. In the web app (after v1, 2026-11-12) Settings > Appearance > *Week starts on* chooses it (Automatic, Sunday, Monday or Saturday), because a web app cannot read the iPhone's own First Day of Week setting (18.1).
- **Days.** One card per day with three slots, **Breakfast, Lunch and Dinner**. Today has a thicker border and a *Today* label (never color alone); past days have a quieter title. In the 2026-11 look (step 5) today is the highlight card with a *Today* badge and every other day a heading over a group of rows: an empty slot is a row with its name and **+**, a slot with meals has a row per meal (the slot's name over the meal's), and the slot's first meal carries its **+**, so each slot has one. Since R06 (2026-12-22) phones show one day at a time, as 20.11 has it, for this bullet and the one above. A wide window keeps the week (20.19).
- **Adding.** **+** on a slot opens "Dinner · Thursday, Oct 29": *Who's cooking?* (any members, as chips with their names), *Something else* (a typed meal without a recipe such as "Leftovers" or "Eat out"), and the recipe box with a search. Tapping a recipe adds it at once with the recipe's servings. A slot can hold several meals; new ones go after the others. Since R06 the sheet can also change the day and the meal it opened on.
- **A planned meal** shows its name, servings and cooks (chips with a person icon and the name, "You" for the user). Tapping it opens its sheet: servings (− and +, or not set; up to 100, or the recipe's own servings when it makes more, after v1, 2026-11-13, LOGIC-13: a recipe for 120 was planned at 100, so the week's list used 0.83 of it; meals keep 1 to 1,000, also in the rules), cooks, a note, *Open recipe* (when the recipe still exists) and *Remove from plan* with Undo. A meal whose recipe was deleted keeps its name and says *Recipe deleted*; a member who left disappears from the cooks.
- **Who may change it.** Every member, like the rest of the household's data. Planning is not logged in Recent activity, to keep it useful; cooking still is (5.5).
- **Data and cost.** One document per meal (8.2), so two phones editing the same day never overwrite each other. The tab listens changes-only to the dates on screen (9.8): a week seen for the first time on a phone is read in full, then only changes (with a full read every 6 days). The daily job deletes meals more than 28 days past and their tombstones after 7 days (10.3).
- **Use it up while picking.** The recipe list in the add sheet starts with up to three *Use it up* recipes (5.6) with what they use ("Uses Spinach, Yogurt"); tapping one adds it like any recipe. After v1 (2026-11-12) recipes the shown week already plans from today on are left out. The pantry is listened to only while the sheet is open.
- **The week's grocery list.** A cart button in the top bar (shown when the week has recipes still to cook) opens *This week's ingredients*: after v1 (2026-12-18) toggleable day chips at the top let you pick which days of the week to shop for (all selected by default); for each selected recipe meal from today on that is not cooked, under its name and "Dinner · Thursday, Oct 29 · 4 servings", the ingredient lines chosen the same way as Add to grocery list (5.5): shopping names, *Probably in pantry* and *On the list* unchecked, *Change*, a list to add to and select all or none. A meal's servings scale the recipe: counts round up to whole items ("4½ eggs" buys 5) and the note shows the scaled line. The same item from two meals becomes one item with both notes. Items carry the source **Meal plan**: the recipe icon with the words *Meal plan* on the list. Recent activity says "Sam added 6 ingredients from the meal plan to Groceries".
- **Cooked.** *Cooked* in the meal's sheet: for a meal with a saved recipe it opens "What did you use?" (5.5) at the meal's servings, and the button also works with nothing checked (*Mark as cooked*); a meal without a recipe is marked at once. The meal shows a check and *Cooked* (never color alone), its sheet says "Cooked by Sam" with *Not cooked yet* for mistakes (the pantry is not touched then), and a recipe meal logs "Sam cooked Tacos". One Undo puts back the pantry, the mark and the event. Cooked meals are left out of the week's grocery list. After v1 (2026-11-09) a meal is marked cooked once: when two people press Cooked for the same meal, the second phone's whole write, its pantry takes and event included, is refused (8.5) and it says "Sam already marked this meal cooked. Nothing was taken from the pantry." *Not cooked yet* or Undo clears the mark, and it can be cooked again. After v1 (2026-11-22) a Cooked made offline shows at once: `cookedAt` is read with the phone's estimate of the server time (`instant("cookedAt")` on Android, `millis(s, 'cookedAt')` on the web, 8.6), as tombstones are (9.8), so the meal shows *Cooked* and its sheet *Not cooked yet* before the write reaches the server, and Cooked can't be pressed a second time. Undo of *Remove* brings a cooked meal back still cooked, also when Cooked, Remove and Undo were all offline: Undo removes only the tombstone (2026-11-10) and never writes `cookedAt` back, which the rules accept only as the stored value.
- **Elsewhere.** Clear household data (5.1) removes planned meals; Settings > Export and the nightly export include them (13.4); the tour has a step for the tab (5.8); Home's Today card listens to the same week window as the tab (9.8), on the web with its *Week starts on* (18.1).
- **Move.** *Move* in the meal's sheet: a day of its week and a slot, as chips with a check; the meal goes after the meals there. Undo puts it back.
- **An empty week** (after v1, 2026-11-12, review UX-15) starts with "Nothing planned this week. Tap + on a meal, or copy last week's meals." and a *Copy last week* button, and opens there instead of on today; before, it was 21 empty slots with no words. The button shows on every empty week (knowing whether last week has meals would cost a read each time); with nothing to copy it says "Last week has no meals to copy".
- **Copy a previous week, Saved week templates, and Clear this week** in the Plan tab's ⋮ menu. *Copy last week* (and after v1, 2026-12-18, *Copy a previous week…* picking 1–4 weeks back) puts that week's meals on the same weekdays and slots of the week shown (recipe, servings, cooks and note; not Cooked), after what is there, skipping a meal already in that slot with the same name, so copying twice adds nothing; after v1 (2026-11-13, review LOGIC-14) meals of the same name are counted, so two "Leftovers" in last Monday's lunch become two (as many as that week had, minus those already there); the source week is read from the server when it answers within 5 seconds. After v1 (2026-12-18), *Save week as template* stores the week's meals (day-of-week offset, slot, title, recipeId, servings, note) under `households/{hid}/mealTemplates/{id}`, and *Week templates* (observed only while open — zero standing listeners) lets members apply a template to the current week (skipping duplicates, with Undo) or delete it (with Undo). Clear removes the week's meals at once, with Undo (after v1, 2026-11-13, R13: it asked first, "Removes all 6 meals planned for Oct 25 – Oct 31", and then offered Undo too). Both have one Undo; Copy says "Copied 5 meals from last week".
- **The daily reminder** names the meals the user cooks today (5.4, 10.3).

**Did you cook this? (after v1, 2026-12-23).** From 8 p.m. until noon the next day, Home asks about the planned dinner if it is from a saved recipe and isn't marked cooked (`CookedPrompt`). *Yes* marks it cooked and takes out of the pantry what the Cooked sheet would have ticked, with Undo. *No* is remembered on that phone only. It is a card, not a notification. On the first day of the week Home reads yesterday's meals too, so its window differs from Plan's that day.

## 6. UX and visual design

After v1 (2026-11-15) the app is getting a new look, described in section 19. It replaces 6.4's *Shape and surface* and 6.5's component patterns one screen at a time; a screen that has not been rebuilt yet keeps what this section says, and the rest of this section holds for both. The redesign of December 2026 is described in section 20, which replaces what this section says where the two differ, in the same way: one screen at a time.

**6.1 Principles.** Glanceable (what needs attention comes first), fast capture (adding an item takes under 10 seconds with thumb-reachable controls), calm (color is reserved for status), trustworthy (Undo on every destructive action, visible sync state). After v1 (2026-11-12) "calm" holds on every theme: the presets' filled buttons and floating buttons keep their hue at least 45° (OKLCH) from the Soon, Today/Tomorrow and Expired colors, so what needs attention stands out next to them (review UX-17), and Undo stays as long as the phone's accessibility timeout asks (5.2). After v1 (2026-11-11), Add to pantry has Undo too; the household actions, Clear household data and Delete list ask first instead (DECISIONS). **One rule for confirmations** (after v1, 2026-11-13, review UX-11, R13): an action with Undo never asks first (Delete recipe and Clear this week asked, then offered Undo too), and only an action without Undo asks (Delete list, Leave, Remove member, Transfer ownership, New code, Delete household, Clear household data, Delete account, Sign out with unsynced changes). Forms and sheets keep what was typed or picked through rotation, theme and font changes and Android closing the app: the Add to pantry rows, Plan's Add meal sheet (open, with its title and cooks) and a meal's cooks, cook mode's ticked ingredients, a recipe's Add to grocery list choices and renames, and I cooked this amounts. In the web app (after v1, 2026-11-12) the Add to pantry rows and Plan's Add meal sheet (cooks and typed meal) and meal sheet (servings, cooks and note) also come back, still open, when iOS reloads a page it discarded in the background (18.3).

**6.2 Navigation.** A bottom `NavigationBar` with four destinations: Home, Pantry, Recipes, Groceries (after v1, five: Plan between Pantry and Recipes, 5.9). Settings opens from the person button in each tab's header (20.6). Each tab keeps its own back stack (Navigation 3) so scroll position and sub-screens survive tab switches. Portrait-first; landscape and tablets MUST NOT break (use window size classes, center content, maximum width 640 dp). After v1 (2026-11-13, review UX-14, A11Y-11) the bar sits under the screen in the layout, so Tab from a keyboard (and switch access) reaches the screen before the five tabs; tab labels stay on one line, growing with the phone's text size up to 1.2× (`TAB_LABEL_MAX_FONT_SCALE`) next to their icons, where at 2× they broke mid-word ("Pantr / y"). The iPhone web app (18.2) has the same order and labels (2026-11-13): the screen comes before the tab bar in the page, and labels stop at 1.2×, or at 3.3% of the screen's width where that is less, since an iPhone's fifth is narrower.

Since R02 (2026-12-22) the fifth tab is named *Shop*, on the bar and the rail, and 20.7 and 20.6 have the bar's and the header's measures. The bar is hidden while items are selected and while the keyboard is open. Home's floating button opens a menu: *Pantry item* (Add item), *Grocery item* (Shop with the cursor in Add an item), *Meal* (Plan with Add meal for today's dinner) and *Recipe* (Recipes with the ways to add one).

*Redesign: section 20 replaces 6.2 where the two differ.*

**6.3 Screens**

| Screen | Key elements |
| --- | --- |
| Welcome, Sign in, Sign up | Logo, email, password, display name (sign-up), reset link |
| Household gate | Create card, Join card; menu with Sign out and Delete account (after v1) |
| Home | The cards of 5.6: Needs attention, Today, Your kitchen this month, Use it up, Grocery list, Recent activity, and Join requests for the owner (four in v1) |
| Pantry | Search bar, filter chips, grouped list, extended FAB |
| Add or edit batch | Bottom sheet form (5.2) |
| Groceries | List switcher, quick-add field, grouped items, Add to pantry button |
| Add to pantry sheet | One row per checked item |
| Plan (after v1) | The week, its days and slots, the Add meal and meal sheets, This week's ingredients (5.9) |
| Recipes, detail, cook mode, edit | See 5.5 |
| Import: paste, browser, preview | See section 11 |
| Settings and sub-pages | Account, Household (members, invite), Notifications, Appearance, Data, About, the app tour (5.8); Your kitchen opens from Home and from here (5.7) |

v1 also had a Product detail screen; it was removed in beta 2 (5.2).

**6.4 Design tokens**

*Redesign: section 20 replaces 6.4 where the two differ. 20.2 has the type, 20.3 the shapes, 20.4 the color roles and 20.5 the motion. Both apps have all four since R01 (2026-12-22).*

**Color.** Build the light and dark `ColorScheme`s from the seed `#2E7D5B` (leafy green) with the Material Theme Builder. On Android 12 and later, dynamic color (Material You, through `dynamicLightColorScheme` and `dynamicDarkColorScheme`) is an Appearance option, on by default.

**Color themes (after v1).** Settings > Appearance > Colors offers *Wallpaper* (Material You, Android 12 and later, the default), *Spoil Not green* and five presets from the owner's Coolors palettes: *Fiery Palette*, *Summer Fun*, *Enchanted Forest*, *Watermelon Sorbet* and *Contrast Pop*. Each preset names four palette colors (main, second, accent, background tint) in `tools/themes/themes.json`; `tools/themes/generate-themes.mjs` builds the light and dark schemes with Material Color Utilities (fidelity variant) into `PresetColors.kt`. After beta 7 the presets are bolder (owner feedback "uninspiring"): containers (chips, the FAB, the selected tab, segmented buttons) use deeper tones (80 in light, 35 in dark, instead of about 90 and 30), light backgrounds sit two tones deeper (surface 96), and backgrounds take a stronger tint of the theme (neutral chroma 26 and 32 instead of 10 and 14). Spoil Not green and Wallpaper are unchanged. After v1 (2026-11-12) Fiery Palette's buttons take its teal (main `0f4c5c`, the orange moves to the accent) and Watermelon Sorbet's its mint (main `06d6a0`, the pink moves to the second color), because their orange and pink buttons had the hue of the Expired and Today colors (review UX-17); backgrounds and the swatch keep each palette's look. `ColorThemesContrastTest` checks every fixed theme, light and dark: text 4.5:1 on its background, chart and icon colors 3:1, the status colors 4.5:1 on its surfaces and on their own tint (the chip and swipe backgrounds), and `primary` and `primaryContainer` at least 45° of hue from Soon, Today/Tomorrow and Expired. The choice is stored on the phone; the picker shows each theme as a swatch with its name and marks the choice with a ring and a check. Older phones keep their choice (the old switch off means Spoil Not green).

**System bars (after v1, 2026-12-04).** The status bar and navigation bar are transparent (edge-to-edge), and their icons follow the app's own light or dark, not the phone's: dark icons when Appearance resolves to light (Light, or System on a light phone), light icons when it resolves to dark, for every color theme, and they change the moment the setting does (`SpoilNotAppTheme` in `core/designsystem/theme/SystemBars.kt`). Before, `enableEdgeToEdge()`'s defaults followed the phone, so a dark phone with the app set to Light (or the reverse) had white icons on the light page and the clock, battery and Wi-Fi could not be seen (owner's report). Every screen's top is the page color and the tab bar `surfaceContainer`, light in light and dark in dark; a recipe without a photo has its letter's block under the status bar, a container color of the same lightness; a recipe's photo gets a band of the page color behind the status bar (19.12). `SystemBarsTest` checks the choice for Light, Dark and System on a light and a dark phone, a change while open, and that the icons are 4.5:1 on each of those colors for every fixed theme. Bottom sheets are their own window and Material sets their bars from the sheet's colors, which follow the app. Until the setting is read at start (a few frames), the bars follow the phone. The web app's `theme-color` already follows its Appearance setting (18.2).

Status colors are fixed and are not taken from the dynamic scheme or any theme, so they stay recognizable:

| Status | Light | Dark | Icon |
| --- | --- | --- | --- |
| Fresh | #28702C | #81C784 | check\_circle |
| Soon (2 to 3 days) | #8F5500 | #FFB74D | schedule |
| Today or tomorrow | #B03A0A | #FF8A65 | warning\_amber |
| Expired | #BA1A1A | #FFB4AB | delete\_outline |
| No date | on-surface-variant | on-surface-variant | remove |

Status MUST never rely on color alone: always icon plus text. Text contrast at least 4.5:1, measured on what the text really sits on: the status chip and Pantry's swipe backgrounds tint the surface with the status color at 12% (`STATUS_TINT_ALPHA`), and the text is checked on that blend. After v1 (2026-11-12) the light Fresh, Soon and Today/Tomorrow colors are about 10% darker than first designed (#2E7D32, #A05F00 and #C2410C), which were 3.9 to 4.2:1 on their chip in light mode; the swipe backgrounds went from 16% to 12% for the same reason (review A11Y-03, DECISIONS).

**Type.** Material 3 type scale, one bundled variable font (Manrope or Inter; no runtime font downloads; after v1 also Fredoka, a rounded display face, for the app's name on the welcome screen only; after v1, 2026-11-22, review EFF-07, both bundled as subsets that `scripts/subset-fonts.sh` writes from the full fonts in `tools/fonts`: Manrope with the Latin and Latin Extended characters the web's font files cover, every weight and OpenType feature, Fredoka as a static SemiBold with ASCII and Latin-1, since it draws only the app's name; any other character, such as a name typed in Greek or Cyrillic, is drawn in the phone's own font, as ⋮ and amounts like ⅓ always were; `FontSubsetTest` fails if a string, a character the code puts into text or an amount needs a character the subset dropped), compact top app bars on the main tabs (after v1; the large ones took a fifth of the screen before any content), body text at least 14 sp, honor the system font scale up to 200%. **Large text** (after v1, 2026-11-13, review A11Y-04): from font scale 1.5 (`LARGE_TEXT_FONT_SCALE`, `isLargeText()`) what sits beside a name goes under it, so names never break mid-word: status chips and Low or Out badges on Home and Pantry rows (Pantry's amount joins the chip's line), the join requests card's Review button, the recipe's servings stepper under "Ingredients", I cooked this amounts, cook mode's Ingredients button and Insights' legend; segmented buttons become radio buttons from the same scale. Tab labels are the one exception to the font scale (6.2).

**Shape and surface.** M3 defaults: 16 dp cards, fully rounded chips and buttons, 28 dp bottom sheets, tonal surface levels instead of heavy shadows.

**Motion.** Material motion, its durations and easing in one place (`Motion` in `core/designsystem/motion`; after v1, 2026-11-17, review PERF-10): a pushed or popped screen moves with Material's shared axis X, a short slide with a fade (250 ms, standard easing; the old screen fades out in 150 ms). A **tab switch** is one 150 ms fade of the screen drawn on top, with no slide (2026-11-17, review PERF-09, DECISIONS): the new tab fades in over the old one, and going back to Home fades the tab out; each tab keeps its place and its lists' scroll positions as before. Your kitchen's charts grow over 700 ms when first shown, read in the draw phase so nothing is laid out again while they grow, with the stripes and the ring's dashes made once per size (review PERF-03). The first loading skeleton pulses every 800 ms. Remote changes pulse the affected row with a tonal highlight for 1.5 s. A new search, filter, sort or grouping replaces Pantry's rows at once, without a fade or a slide (the list is composed afresh for it); its rows animate only when the food changes, and another phone's changes are told from every batch, so a row that a wider search or filter brings back isn't highlighted (after v1, 2026-11-17, DECISIONS; the web the same from 2026-11-18, where rows never faded or slid, 18.2). Groceries tells them one list at a time (after v1, 2026-11-18, both apps): the state says which list its items belong to, since right after a switch the old list's items still show under the new list's name, and the first items of another list are a first load, so switching lists highlights nothing and "Sam added Eggs" isn't said for what was already on it. There is no container transform from a row to its detail and no spring on check-off, which the first design listed: a Pantry row opens its Edit sheet, a recipe card a pushed screen, and a checked grocery row moves to In cart with the list's own placement animation and a light haptic tick (DECISIONS 2026-11-17). A remote change MUST NOT move the list under the user's finger during a scroll or drag; queue it until the gesture ends. Respect the system reduce-motion setting (Remove animations), followed while the app runs: the theme watches it once for the whole app (`LocalReduceMotion`, after v1, 2026-11-17; it used to be read once per screen). With it on, pushed screens only cross-fade (120 ms), tab switches and the charts' growth are instant, the skeleton doesn't pulse and the highlight shows without fading. After v1 (2026-11-09) holding the update is not enough on its own: the work a remote change causes (mapping the snapshot, building the screen's state) runs off the main thread, once per change for the whole phone, so it doesn't delay the frames of a scroll (9.1). From 2026-11-16 (review PERF-07, PERF-08, the Pantry half of B23) Pantry holds the update with `rememberHeldWhileScrolling`, which reads the scroll state outside composition so a fling starting and stopping doesn't redraw the list; its rows have content types, and `java.time` values count as stable (`app/compose-stability.conf`), so rows whose data didn't change skip when a snapshot arrives. Groceries took the same helper in its step (2026-11-16, review CODE-09, PERF-04), with content types, rows that get only their own facts (`backInStock`, `addedBy`, worked out in the view model) instead of the whole screen state, and the quick-add suggestions worked out in the view model, off the main thread.

**Icons and haptics.** Material Symbols (rounded). Light haptic on check-off, medium on delete.

**App icon.** "Fresh jar": a cream (#F5FBF5) jar with a leaf cut out of it on the brand green (#2E7D5B). The same shape is the monochrome (themed icon) layer, the notification icon and the welcome screen's mark.

**6.5 Component patterns.** After v1: content cards are outlined everywhere (Home, Insights, Settings, Household), filled cards are kept for recipe tiles, highlights such as join requests and errors; search and quick-add fields are pills; an empty screen offers its ways to start under its sentence. `SearchBar`, horizontally scrolling `FilterChip` rows, filled tonal `Card`s, list rows with a leading status icon (removed after v1, then back as the 2026-11 look's status tile, 19.6), `SwipeToDismissBox` rows with background actions, `ModalBottomSheet` with a drag handle (after v1 every sheet is `SpoilNotSheet`, whose handle has a 48 dp touch target instead of Material's 32 dp, review A11Y-06; after v1, 2026-12-05, a sheet that starts to close takes the focus out of its fields, so the keyboard slides away with it instead of after it), snackbars with Undo, `SingleChoiceSegmentedButtonRow` (after v1: a list of radio buttons at font scale 1.5 and above, so labels are never cut off; from 2026-11-17 the theme and units choices, its last users, are a connected button group, 19.9, which does the same), skeleton shimmer on first load only, and an `ExtendedFloatingActionButton` that stays extended (after v1: it used to collapse while scrolling, owner feedback). Amounts in pieces show as just the number ("× 2", "2"), and TalkBack reads "2 pieces"; other units keep their symbol ("500 g") (after v1). Use `Scaffold` with edge-to-edge insets, support predictive back, and provide an adaptive launcher icon with a monochrome layer (themed icons). *Redesign: 20.6 has the shared pieces, in both apps since R01.*

**Form sheets** (Add item, Edit, Add to pantry, Edit grocery item, Add to grocery list) close only when dragged past half their height; a quick flick never closes them, wherever on the sheet it starts, and Back or tapping outside still does. They stop below the status bar and pad only the bottom (navigation bar and keyboard), so their height never changes while they move.

**6.6 Wireframes.** In these sketches (SK) is the button that opens Settings, the line above each title is the screen's eyebrow, which only a wide window has since R02 (19.7), and the status tiles (19.6) are [!] urgent, [~] soon, [ok] fresh and [o] out of stock; rows are grouped, without dividers (19.5). After v1 (redrawn 2026-11-24): five tabs (5.9) and no *All* chip (5.2); v1's sketches had four tabs and an (All) chip. *Redesign: the pictures [pantry] and [shop] in `docs/redesign/screens/` replace these sketches.*

Pantry:

```
+------------------------------------+
| 8 items                            |
| Pantry                        (SK) |
| ( Search pantry                  ) |
| (Fridge)(Freezer)(Pantry)(Other) > |
| Use first                          |
| [!] Milk                       x 2 |
|     Tomorrow . Fridge              |
| [~] Yogurt                     x 4 |
|     In 3 days . Fridge . Opened    |
| Everything else                    |
| [ok] Rice                     1 kg |
|     Mar 2027 . Pantry              |
| [o] Olive oil                      |
|     Out                            |
|                       [+ Add item] |
| Home Pantry Plan Recipes Groceries |
+------------------------------------+
```

Groceries:

```
+------------------------------------+
| 4 to buy                           |
| Groceries v                   (SK) |
| ( Add an item...             (+) ) |
| Dairy and eggs                     |
| [ ] Milk  x 2  (Added autom.)      |
| [ ] Eggs  x 12        added by Sam |
| Produce                            |
| [ ] Spinach                        |
| In cart (2)  v         Clear cart  |
|         [ Add 2 to pantry ]        |
|                                    |
| Home Pantry Plan Recipes Groceries |
+------------------------------------+
```

**6.7 States.** Loading: skeleton on first load only. Empty: a one-line explanation and a primary action; after v1 (2026-11-12) also Plan's empty week (5.9) and a new household's Home (5.6), whose empty cards say how to start instead of showing an "all done" check. Error: inline message with Retry; after v1 (2026-11-11) a thin banner "Couldn't load." with a Retry button and an error icon, where the Offline banner goes (in place of the first load's spinner or skeleton), on Home, Pantry, Plan, Recipes and Groceries, shown while one of the screen's listeners has failed for a reason other than the quota or the network (the quota and Offline banners already say those). The screen keeps what it already showed, listens again by itself after 1, 2, 4 … 32 s (Retry listens at once), and the banner goes once a listen has stayed up for 2 s. Other screens and sheets retry the same way without the banner. Before, a failed listener ended for good and left its screen blank, spinning or stale until the app restarted (review REL-04, WEB-10). A change the server refuses after the action returned is reported once by the shell, as a snackbar above the navigation bar, whichever screen is open (after v1, 2026-11-11; before, only Pantry, Plan and Groceries reported it, while open, review REL-13). Offline: a thin banner “Offline. Changes will sync later” and a cloud-off icon on rows with pending writes; every tab shows it, Groceries included (after v1, 2026-11-09). Quota reached: banner “Spoil Not has reached its free daily limit and will work again tomorrow.” It sits above whichever top-level screen shows (sign-in, the gate, the loading screen or the app), takes the status bar's space, and holds until midnight Pacific time, when it turns itself off; meanwhile the app keeps working from the phone's copy (after v1, 2026-11-09, 7.5). Update required: full screen with a link.

**6.8 Accessibility.** Screen reader labels read status in words (“Milk, 2, expires tomorrow, fridge”); 48 dp touch targets; every swipe action also in a menu; logical focus order; contrast checked in both themes; layouts tested at 200% font scale. Every control has a name a screen reader can say: buttons carry their text or a content description, and icons inside a named control are decorative. The floating buttons (Add item, Add N to pantry, Add recipe; Cook until 2026-11-13, when Start cooking moved into a bar, 5.5) are `SpoilNotFab`, which gives the button its text, because Material's extended floating button names itself from its icon. A row that opens something carries its sentence on the clickable node itself (Pantry: "Milk, 2, expires tomorrow, fridge", then Edit), with its ⋮ menu a separate stop. `AccessibilityChecksTest` runs Google's Accessibility Test Framework and the app's own rule (every clickable or toggleable node has a name) on the 13 main screens (Home, Pantry, Plan, Recipes, recipe detail, Cook mode, recipe edit, Groceries, Settings, Household, Notifications, About, Insights) and on the sheets, menus and dialogs they open, with no result excused (until B19 the drag handle was); it also checks Pantry's and Groceries' group headings, Settings' section headings and the date tiles' radio role. It needs Android 14 and is skipped on older phones. The web app follows the same rules for VoiceOver (2026-11-13, review A11Y-12 and B19's port): rows read as one sentence (a visually hidden sentence with the visible parts hidden, or the sentence on the row's own control: Home's Needs attention, Running low and Today rows, grocery rows on their checkbox, Add to pantry rows, recipe cards with their time), date tiles and list chips are radio buttons, the star is one "Favorite" toggle (`aria-pressed`), cook mode's progress bar is named "Step 1 of 3" and its second Back says "Back to the previous step", Approve and Decline name the person, the In cart header is a heading with expanded or collapsed, and no heading is empty. Sheets and dialogs are modal `<dialog>`s, so the page behind is inert while one is open. From a keyboard every control shows a 2 px primary ring (`:focus-visible`), drawn inside rows that fill a clipped list. `a11y.spec.ts` checks these in WebKit, at 312% text too.

After v1 (2026-11-13, review A11Y-07 to A11Y-11), for screen readers and keyboards:
- **One sentence per row or card:** Home's Needs attention rows ("Milk, Expires tomorrow"), Running low rows and Today's meals ("Breakfast: Porridge, cooking: You, Cooked"); grocery rows ("Bananas, 6 pieces, from a recipe, added by Sam", with the checkbox state; Remove and ⋮ stay their own stops); Add to pantry rows ("Apples, 6 pieces, Fridge, expires Nov 23", expanded or collapsed). A recipe without a photo hides its placeholder letter, and Insights' legend isn't read after the ring that already says both counts. I cooked this names each amount ("Amount of Flour to use, in kg") and reads it after its ingredient.
- **Roles and states:** date tiles (Add item, Edit, Add to pantry) and the list chips (This week's ingredients, Add to grocery list) are radio buttons in a group; Take the app tour and About are plain buttons; the favorite star is one toggle named "Favorite" with its state, on cards and on recipe detail; cook mode's Back says "Back to the previous step" and its progress bar "Step 1 of 3"; the settings avatar's badge number isn't read twice; Approve and Decline name the person; the cart header says Expanded or Collapsed.
- **Headings:** Pantry's group headers, Groceries' aisle and In cart headers, the section titles in Settings, Household and Notifications.
- **The tour** (5.8) hides the screen and the tab bar behind it from TalkBack while a step shows, so swiping stays on the card; Next does what tapping the highlighted element does. Only while a screen reader that explores by touch is on: a finger still taps the highlighted element through the dimming.
- **Keyboard:** besides the order (6.2), the control with keyboard focus has a 2 dp ring in the theme's primary color (`FocusRing`, around the whole screen and tab bar), shown only in keyboard mode, never for touch; sheets, dialogs and menus keep Material's state layer. After v1 (2026-11-24, Compose 1.13) the ring asks where focus is when it draws (`getFocusedRect` of a never-focusable focus target around the shell): after each key event and each time focus enters or leaves the shell it redraws every frame for about 0.75 s (a list scrolling the focused control into view), then checks every 0.1 s for 2.5 s more whether focus moved without a key (a form focusing the field a server error belongs to). Focus that code moves later than that is ringed at the next key. `FocusRingTest` checks the ring beside the focused button, after a move by code and after Tab, and none for touch.
- **Lists clear the floating button:** a tab's list leaves room under its last row for the floating button as measured (`listBottomPadding()`, at least 96 dp), so at 2× text the last row's ⋮ can still scroll above Add item.

**6.9 Copy.** Short, friendly, plain, sentence case (headers too: aisles and In cart are not in capitals, after v1). Errors say what happened and what to do. After v1 (2026-11-13, review UX-18) one thing has one name (*Your kitchen* for Insights, *Clear cart*, *Use 1* and *Add 1*), amounts are digits in action names, a count goes in the sentence ("Copied 5 meals from last week", not "(5)"), a button never offers nothing ("Select items to add", not "Add 0 items"), and what the app did by itself says so ("Added automatically"). All strings live in Android string resources (strings.xml, English now) so translation is possible later.

## 7. Architecture

**7.1 System overview**

```
Android phones (Kotlin, Jetpack Compose)  <---- push notifications (FCM) ----+
   |  sign in, read and write (live listeners, offline cache)                |
   v                                                                         |
Firebase free Spark plan: Auth | Firestore | Cloud Messaging | Crashlytics   |
   ^                                                                         |
   |  Admin SDK (reads Firestore, asks FCM to send)                          |
   +------- Reminder job (Node.js, GitHub Actions, 3 times an hour) ---------+
```

No other servers exist. The only backend code is the reminder job.

**7.2 Client structure** (feature-first, layered)

```
app/src/main/
  AndroidManifest.xml
  kotlin/<package>/
    SpoilNotApp.kt        Application class: Firebase init, notification channel, Hilt entry point
    MainActivity.kt       single Activity: edge-to-edge (bars follow the app's theme, 6.4), share and notification intents
    core/                 clock, ids, error types, Firestore helpers and the household writer, shared composables, theme
    feature/<feature>/    auth, household, pantry, grocery, recipes, notifications, settings, home;
                          after v1 also insights (5.7), plan (5.9), tutorial (the app tour, 5.8), update (13.3)
      domain/             pure Kotlin: models, enums, business logic (no Android, no Firebase)
      data/               repositories and Firestore mapping
      ui/                 screens, composables, ViewModels (state exposed as StateFlow)
  res/                    strings.xml (English), themes, fonts, icons
app/src/test/             JVM unit tests
app/src/androidTest/      instrumented and Compose UI tests
```

**Layering rules (MUST).** Composables and ViewModels never use Firebase classes such as `FirebaseFirestore` or `FirebaseAuth`; they depend on repository interfaces declared in `domain/`. Only the implementations in `data/` touch Firestore. Business logic (status calculation, restock engine, shelf-life learning, recipe and ingredient parsing, invite-code generation) is pure Kotlin with unit tests and an injectable `java.time.Clock`. A future backend swap then stays inside `data/`.

**7.3 Libraries.** Use the latest stable versions through a Gradle version catalog and confirm each library is maintained at build time.

- Firebase: the Firebase Android BoM with `firebase-auth`, `firebase-firestore`, `firebase-messaging`, `firebase-crashlytics` and, later, `firebase-appcheck-playintegrity`. Use the main modules; the separate `-ktx` artifacts were removed from the BoM in version 34.
- App: Kotlin, Jetpack Compose through the Compose BOM with `androidx.compose.material3`, Navigation 3, Hilt, Kotlin coroutines and Flow, `androidx.datastore` (local settings such as theme), `androidx.core:core-splashscreen`, Coil (images), Timber (debug logging).
- Features: OkHttp and Jsoup (fetch and parse recipe pages), `kotlinx.serialization` (JSON-LD), `WebView` hosted in `AndroidView` (built-in browser), `androidx.browser` Custom Tabs (Open original), a manifest intent filter for the share sheet, and `WorkManager` only if the on-device reminder alternative in 10.6 is chosen.
- Testing: JUnit, MockK, Turbine, the Compose UI test library, a screenshot-testing library (Roborazzi or Paparazzi; confirm it is maintained), the Firebase Emulator Suite. After v1 (2026-11-22, review CODE-05): Turbine was never used and is removed; tests use hand-written fakes and collect Flows with `kotlinx-coroutines-test`, and MockK only stands in for Firestore's snapshot classes, which can't be built otherwise. The Compose tooling libraries (`ui-tooling`, `ui-tooling-preview`) are removed too: the app has no `@Preview`.

**Material 3 note.** Use the stable `androidx.compose.material3` through the Compose BOM (the 1.4 line was stable in August 2026; see Appendix C). Adopt Material 3 Expressive components and motion only where the APIs are stable, meaning not annotated as experimental, and use standard Material 3 otherwise.

**7.4 Environments.** Two Firebase projects: `spoilnot-dev` and `spoilnot-prod`. Gradle product flavors `dev` and `prod` with different application IDs (an `applicationIdSuffix` of `.dev`, so both install side by side: com.parcha.spoilnot for prod and com.parcha.spoilnot.dev for dev), each with its own `google-services.json` in `app/src/dev` and `app/src/prod`. Local development and all automated tests MUST use the Firebase Emulator Suite (Auth and Firestore; the Android emulator reaches the host at `10.0.2.2`) so they never touch real data.

**7.5 Errors and logging.** Repositories throw typed domain errors (`PermissionDenied`, `QuotaExceeded`, `Offline`, `NotFound`, `Conflict`); the UI maps them to messages. Map Firestore `resource-exhausted` to `QuotaExceeded` and show the banner from 6.7. A document that doesn't map never fails a listener (after v1, 2026-11-11, 8.6): each field is read on its own, another type reading as missing, and each document maps on its own. A listener error changes the screen only when it is a **permission refusal** (`permission-denied` or `unauthenticated`, `PermissionDenied`): after v1 (2026-11-09) `SessionManager` keeps the last session on screen while it listens again after 1, 2, 4 … 32 s for any other error (the quota, the network, a bad document), so an exhausted quota never signs anyone out, sends them to the gate or replaces the app with the loading screen; a permission refusal shows Loading while it retries, as before. Screens' own listeners retry with the same backoff and say "Couldn't load. Retry" meanwhile (6.7). The changes-only listeners (9.8) likewise keep the cached list on screen, marked offline, when their server listener is refused for the quota or can't reach the server, and listen again with the same backoff (a refused listen reads nothing). Uncaught errors go to Crashlytics when enabled, and only from builds on real Firebase: debug and dev benchmark builds, which use the emulators, never send (after v1; their failed uploads restarted the app between benchmark runs). Use `Timber`, planted only in debug builds. After v1 (2026-11-12) release builds also drop every `Log.v`, `Log.d` and `Log.i` call, the libraries' included (12.2, control 11).

**7.6 Platform floors.** `minSdk` 26 (Android 8.0), or higher if a library requires it (some Firebase libraries already need API level 23 or higher). `compileSdk` and `targetSdk` at the latest stable level. After v1 (2026-11-24) `compileSdk` is 37.2 (`compileSdk { version = release(37) { minorApiLevel = 2 } }`), which Compose 1.13 requires, while `targetSdk` stays 37: a minor SDK adds APIs to compile against and changes nothing on phones.

## 8. Data model (Firestore)

**8.1 Conventions**

- Firestore **Standard edition**, the `(default)` database (the free quota applies to one database per project), one region close to the users. The region cannot be changed later.
- Document IDs are Firestore auto IDs unless a deterministic ID is specified.
- `createdAt` and `updatedAt` are server timestamps. Every mutable document also has `createdBy` and `updatedBy` (uid).
- **Dates** (expiry and similar) are calendar dates stored as strings `YYYY-MM-DD` with no time zone, and compared as strings.
- **A food's name is saved with every word capitalized (owner, 2026-11-21):** "black beans" and "Black beans" are both saved as "Black Beans", and "super Pickled pickles of Doom" as "Super Pickled Pickles Of Doom". Each word's first letter becomes a capital and the rest stays as typed ("BBQ Sauce"); punctuation before a word's first letter keeps it open ("(Organic)"), a digit doesn't ("7up"). It applies to pantry items and grocery items however they are added (Add item, Edit, quick add, a recipe's or the plan's ingredients, renames), on both apps (`NameCase`); since 2026-12-23 also to recipe titles, typed or imported; not to meals, lists, households or people. Names saved before keep their case until the item is edited. The name fields start each word with a capital on the keyboard.
- `nameKey` is the name lowercased, trimmed, with whitespace collapsed and diacritics removed. It is used for matching and de-duplication. After v1 (2026-11-13, review WEB-06) whitespace has one definition on both apps, written out instead of each language's `\s`: Unicode's White_Space characters (tab to carriage return, space, U+0085, the no-break space U+00A0, U+1680, U+2000 to U+200A, U+2028, U+2029, U+202F, U+205F, the full-width space U+3000) and U+FEFF (`NameKey.WHITESPACE`). The quick-add field and the ingredient parser read text with these as plain spaces. Keys stored before are normalised when read, not migrated (DECISIONS 2026-11-13).
- **Limits** (the one place for them in the docs; `firebase/firestore.rules` enforces them, and after v1 (2026-11-24, review B27) `FieldLimitsTest` and the web's `field-limits.test.ts` fail when an app's constants disagree with the rules): food names 80 characters (products, purchases, grocery items, a product's remembered recipe names), people 40, households and lists 60, recipe titles 200, meal titles 120; notes 200 as both apps write them (the rules accept 500 on purchases and grocery items, and 200 on meals); recipe text 11.6's limits (also description 2,000, notes 5,000, source name 100, at most 8 tags of 40); recipe links and photos http or https up to 2,000 characters; servings 1 to 1,000 for recipes and meals (the rules accept up to 10,000 on a recipe); at most 20 cooks a meal, 30 remembered names a product and 30 aisles a list; other strings about 100, other lists up to 100 items; documents far below 1 MiB. **After v1 (2026-11-08) the rules enforce them:** each collection accepts only the fields the apps write (8.2), every string and list within its limit (lists of names, tags, cooks and aisles also in total characters), and finite numbers; recipe ingredients and steps are checked only by number, because rules cannot walk a list of maps. Both apps also cut names to these lengths when they read them, and Android drops recipe links and photos that are not http or https (the web app skips them when it shows a recipe), so data another client wrote cannot slow a list or open another app.
- **Who wrote it (after v1, 2026-11-08).** `createdBy` is the writer when a document is created or brought back from a tombstone (Undo), and never changes after (a missing one may be filled in by the writer). A grocery item's `checkedBy` is the writer, null, or left as it was. An activity event's `actorUid` is the writer, its `type` one of 8.2's, `actorName` 1 to 40 characters and `params` only 8.2's fields. The apps name an event's author from the member list by `actorUid`; the stored `actorName` is shown only for someone who has left.
- Write every field explicitly (use null, not a missing field) unless it is documented as optional. New fields MUST be optional on read with defaults, because phones will run different versions.
- **Tombstones (after v1, 9.8).** Products, stock batches, grocery items and recipes are deleted by merging `deletedAt` (the server time) and the update stamp into the document, not by deleting it, so other phones' change listeners see the deletion. Every reader skips documents with `deletedAt`, also while its time is still waiting for the server (an offline delete, 9.8); restoring (Undo) removes it with a field delete, never `deletedAt: null`. After v1 (2026-11-10) Undo merges only `deletedAt: deleteField()` and the update stamp into the tombstone, which kept every field, so the document comes back as the server has it (8.6). The reminder job deletes tombstones after 7 days. Deleting a whole list or household still deletes for real. After v1 (2026-11-08) members can only tombstone these and meals: an outright delete is the owner's (deleting the household), or a list's items going with their list (8.5).

**8.2 Collections**

```yaml
users/{uid}:                          # private to the user
  displayName: string (1-40)
  householdId: string | null
  timezone: string                    # IANA name, refreshed at app start
  locale: string                      # en
  units: metric | imperial            # default for new products
  pendingJoin: { householdId, householdName, code } | null   # optional: the household a waiting join request went to,
                                      # so any of the user's phones can show and finish it (DECISIONS 2026-10-16)
  notificationPrefs:
    enabled: bool
    digestMinutes: int                # minutes after local midnight; UI offers whole hours; default 960 (4 PM)
    stages: [int]                     # subset of [3, 2, 1, 0]; default all four
    expiredMode: once | daily | never # default once
    cooking: bool                     # after v1 (5.9): today's meals in the digest; default true
  createdAt, updatedAt
  lastDigestDate: string | null       # SERVER-WRITTEN: local date of the last digest
  lastExpiredThrough: string | null   # SERVER-WRITTEN: expired items up to this date were reported
  digestAttempts: { date, count }     # SERVER-WRITTEN (after v1): runs today whose digest reached no device
  nextDigestAt: timestamp             # SERVER-WRITTEN (after v1, B25): when the job next reads this user (10.3)
users/{uid}/devices/{installId}:
  token: string
  platform: android | web             # web: the web app for iPhone (after v1, 18.4)
  appVersion: string
  updatedAt

inviteCodes/{CODE}:                   # CODE: 10 characters from the safe alphabet
  householdId: string
  householdName: string
  active: bool
  createdBy: uid
  createdAt

households/{hid}:
  name: string (1-60)
  ownerUid: uid
  inviteCode: string                  # current code, for display
  customLocations: [string]           # after v1 (2026-12-18), optional: up to 6 custom storage locations (1-40 chars each)
  schemaVersion: 1
  createdAt, updatedAt
households/{hid}/members/{uid}:
  role: owner | member
  displayName: string
  joinedAt: timestamp
  atStore: { listId, since } | null   # after v1, optional: the list whose store they are at, since the server's time (20.16)
households/{hid}/joinRequests/{uid}:  # one per person (the ID is their uid); readable by that person and the owner
  displayName: string
  joinCode: string                    # the code they entered (checked by rules at creation)
  status: pending | approved | declined   # only the owner changes it
  requestedAt: timestamp
  emailMasked: string                 # after v1, optional: "ro***@example.com", checked against the sign-in's email
households/{hid}/products/{productId}:
  name, nameKey: string
  category: string
  defaultLocation: string (1-40)      # fridge | freezer | pantry | other, or a household custom location (after v1)
  unit: pcs | g | kg | oz | lb | ml | l | fl_oz
  minQuantity: number | null          # keep at least
  autoAddToGrocery: bool
  buyQuantity: number | null
  restockArmed: bool                  # restock engine state (9.6); true when created
  typicalShelfLifeDays: int | null
  recentShelfLifeDays: [int]          # the last 5 shelf lives (expiry minus date added) the median comes from (5.2)
  lastAddedQuantity: number | null      # after v1: the amount added last time, in unit (5.5 recipe grocery amounts)
  aliases: [string]                     # after v1: recipe names taught by Change (5.5), name keys, at most 30
  openedShelfLifeDays: int | null       # after v1: days it keeps once opened, last chosen in Mark opened (5.2)
  thrownOn: string[]                   # after v1: the days some was thrown away (5.3)
  alwaysHave: bool                     # after v1: recipes leave it unticked (5.2); missing is false
  rescuedCount: int                   # after v1 (2026-12-18): batches of this product used within 0-3 days of expiry (5.7)
  createdAt, createdBy, updatedAt, updatedBy
households/{hid}/stock/{stockId}:     # one batch
  productId: string
  productName, unit, category: string # denormalized copies from the product
  quantity: number                    # above 0 while the batch exists
  expiryDate: 'YYYY-MM-DD' | null
  dateType: use_by | best_before
  location: string (1-40)             # fridge | freezer | pantry | other, or a household custom location (after v1)
  note: string | null                # not used since R05: no app reads or writes it; R15 deletes it (20.20)
  openedOn: 'YYYY-MM-DD' | null       # after v1: when it was opened (5.2)
  dateEstimated: bool                 # after v1, optional: expiryDate is the app's estimate (5.2)
  createdAt, createdBy, updatedAt, updatedBy
households/{hid}/groceryLists/{listId}:
  name: string
  isDefault: bool
  aisleOrder: [category]              # after v1: the store's aisle order, learned from check-offs (5.3)
  storeLocation: { name, address, lat, lng, radiusMeters, autoInStore, exitUnpack } | null   # after v1, optional (20.15);
                                      # name up to 60 characters, absent on stores saved before 2026-12-23
  createdAt, updatedAt
households/{hid}/groceryLists/{listId}/items/{itemId}:   # low-stock items use itemId = low_ + productId
  name, nameKey: string
  quantity: number | null
  unit: string | null
  note: string | null
  category: string | null
  checked: bool                       # optional: absent means false
  checkedBy: uid | null
  checkedAt: timestamp | null
  source: manual | low_stock | recipe | meal_plan (after v1, 5.9; older apps show it as manual)
  productId: string | null
  recipeId: string | null
  aliasOf: string | null              # after v1: the recipe name a Change renamed it from, taught to its product (5.5)
  createdAt, createdBy, updatedAt, updatedBy
households/{hid}/recipes/{recipeId}:
  title: string
  sourceUrl, sourceName, imageUrl, description: string | null
  servings: number | null
  servingsText: string | null
  prepMinutes, cookMinutes, totalMinutes: int | null
  ingredients: [ { raw: string, qty: number|null, unit: string|null, name: string|null, group: string|null } ]
  steps: [ { text: string, group: string|null } ]
  notes: string | null
  tags: [string]
  favorite: bool
  rating: int | null
  importMethod: manual | web
  createdAt, createdBy, updatedAt, updatedBy
households/{hid}/activity/{eventId}:
  type: stock_added | grocery_added | grocery_checked | recipe_saved | member_joined | discarded | recipe_cooked, household_reset (after v1)
        # grocery_checked: no longer written after v1 (2026-11-12, R15); still read and allowed for older builds
  actorUid, actorName: string
  productId: string | null           # optional: the product of a pantry event (DECISIONS 2026-10-16)
  recipeId: string | null            # optional: the recipe of recipe_saved and recipe_cooked (DECISIONS 2026-10-17)
  params: { name, quantity, reason, listName, count }    # whatever applies to the type
  createdAt: timestamp
households/{hid}/meals/{mealId}:      # after v1: one planned meal (5.9)
  date: string (YYYY-MM-DD)
  slot: breakfast | lunch | dinner
  position: int                       # order within the slot
  recipeId: string | null             # null for "Leftovers" and other meals without a recipe
  title: string (1-120)               # the recipe's title when planned
  servings: int (1-100) | null
  cooks: [uid] (at most 20)
  note: string (1-200) | null
  cookedAt: timestamp | null, cookedBy: uid | null   # Cooked (5.9): set together by the cook at server time
  createdAt, createdBy, updatedAt, updatedBy, deletedAt (tombstone)
households/{hid}/mealTemplates/{templateId}:   # after v1 (2026-12-18): saved meal week templates (5.9)
  name: string (1-80)
  meals: [ { dayOffset: int (0-6), slot: breakfast | lunch | dinner, recipeId: string | null, title: string (1-120), servings: int | null, note: string | null } ]   # 1-40 entries
  createdAt, createdBy, updatedAt, updatedBy
households/{hid}/stats/{yyyy-MM}:     # after v1: Insights counts for one month (5.7), written with increments
  used: int                           # batches used up
  expired, spoiled, didnt_like, other: int   # batches thrown away, by reason
  thrownByDay: { "1".."31": int }     # batches thrown away per day of the month, for the streak
  updatedAt, updatedBy

config/app:                           # read-only for clients; edited in the console
  minSupportedBuild: int
  minWebBuild: int                    # after v1: the oldest web build (WEB_BUILD) the data supports (18.5)
  message: string
```

**8.3 Example documents**

```yaml
# households/h1/stock/s1
productId: p1
productName: Milk
unit: pcs
category: dairy
quantity: 2
expiryDate: '2026-10-12'
dateType: use_by
location: fridge
note: null
createdAt: 2026-10-06T14:02:11Z
createdBy: uidSam
updatedAt: 2026-10-06T14:02:11Z
updatedBy: uidSam

# households/h1/groceryLists/g1/items/low_p1   (written by the restock engine)
name: Milk
nameKey: milk
quantity: 2
unit: pcs
category: dairy
source: low_stock
productId: p1
createdAt: 2026-10-07T08:30:00Z
createdBy: uidAnna
updatedAt: 2026-10-07T08:30:00Z
updatedBy: uidAnna
```

**8.4 Indexes.** No composite indexes are needed in v1. Clients listen to whole household subcollections (small). The reminder job queries `stock` with a range on `expiryDate` and `users` with `notificationPrefs.enabled == true`; both use automatic single-field indexes. If a composite index is ever needed, commit it in `firestore.indexes.json`.

**8.5 Invariants (MUST)**

1. A stock batch with `quantity <= 0` is hidden by the UI and deleted (a tombstone after v1) by whichever client notices it first (idempotent). After v1 (2026-11-09) a phone notices while its Pantry tab is open, as the web app always did (9.1). After v1 (2026-11-10) −1 and a quantity typed in the Edit window are increments (9.4), so two phones taking the last of a batch can leave it below 0; the rules accept quantities down to −10⁹ and a batch below 0 is treated as one at 0. After v1 (2026-11-11) the clean-up is background work, so a refusal isn't shown, and a batch whose clean-up the server refused isn't tried again until the app restarts (or the page reloads); one waiting for the server's answer isn't written twice. Before, a batch the rules wouldn't let go was tried about 3.5 times a second, each with "You don't have permission to do that." (review REL-11).
2. `productName`, `unit` and `category` on a batch equal the product's values. Renaming or editing a product updates its batches in the same batched write (chunk at 400 operations).
3. A product's `unit` cannot change while it has batches.
4. `nameKey` is unique among a household's products. The client looks it up before creating and reuses the match.
5. Exactly one default grocery list exists per household, created with the household.
6. Deleting a household deletes all its subcollections client-side first, because Firestore does not cascade deletes.
7. (After v1, 2026-11-08) A household has exactly one owner: an ownership transfer sets the new owner's role to owner and the old owner's to member in the same batch, and the rules refuse a transfer that does not.
8. (After v1, 2026-11-08) Members delete products, batches, grocery items, recipes and meals only with a tombstone. Deleting a list (not the default one) deletes the list first and then its items for real: the rules accept a member's outright delete of an item only once its list is gone, which also holds for the later batches of a list with more than 400 items. Clear household data and deleting the household are the owner's.
9. (After v1, 2026-11-08) An Insights count (5.7) moves by at most one per field per write, and only one day of `thrownByDay` changes per write. The rules see a batch's writes to one document together, so both apps' writers send a larger count (throwing several batches away at once, I cooked this using up several, and their Undo) as one step in the batch it belongs to and further batches of one step each, at most one step per month document in a batch (`WriteBatches` in the app, `planBatches` on the web).
10. (After v1, 2026-11-09) When two phones finish the same thing, the rules pick the winner and refuse the other phone's whole batch (9.4): a grocery item is tombstoned once (a later write may keep or remove `deletedAt`, never write it again), so a second Add to pantry, Clear checked or delete of the same items fails with everything in its batch; a meal goes from not cooked to cooked once (`cookedAt` is set only where it is null), so a second Cooked takes nothing from the pantry; and an item is created only under a list that exists after the batch (`existsAfter`), so an add or Undo to a deleted list is refused rather than left where no screen shows it. The refused phone reads, from the server, why (the item's tombstone and its `updatedBy`, the meal's `cookedBy`, or the missing list) and names the winner.

**8.6 Versioning.** `config/app.minSupportedBuild` (Android) and, after v1, `config/app.minWebBuild` (the web app, 18.5) force upgrades (13.3, RUNBOOK). Both apps write `households.schemaVersion: 1` when they create a household, but nothing reads it yet; it is there for a change of shape that needs one. v1 planned migration scripts in `tools/migrations/`; none was ever needed, so there is no such folder: new fields are optional on read with defaults (8.1), values stored the old way are normalised when read (name keys, 8.1), and writes merge only the fields they set, so an older app keeps a newer app's fields (below). Never assume every phone runs the same version.

**What both apps accept on read (after v1, 2026-11-11).** A document another client wrote can hold a field of another type: a bug in another build, a console edit or a restore. Both apps read every field on its own with a safe cast (Android `core/firebase/Fields.kt`, web `data/fields.ts`): a value of another type reads as missing, so the field's default applies (a text quantity counts as 0, `checked: "yes"` as unchecked, a list field holding text as an empty list, a time of another type as none), and list entries of another type are left out. Each document is mapped on its own, and one that still fails is skipped and logged (debug builds only) while the rest of the list shows. Before, Android's typed getters threw on another type and the web's list fields threw on text, so one such document blanked Pantry, Groceries, Home, Plan or Recipes on every phone of the household until the app restarted, and kept the web spinning even after a reload (review REL-04, WEB-10). Values of the right type but outside what the app writes (an unknown category, a negative or infinite quantity, an impossible date) are handled as before.

**What an older app keeps (after v1, 2026-11-10).** Only creating a document writes it whole. Every later write of both apps is a merge or an update of the fields it sets, and since 2026-11-10 that includes Undo of a deletion (purchases, grocery items, recipes and meals): it removes `deletedAt` and stamps the write, nothing else. So a field a newer app added survives every write of an older app, and `createdBy` and `createdAt` stay the creator's. Before, Undo rewrote the document from the phone's copy: a newer field was lost, Undo of Used up made the person who pressed Undo the purchase's creator, and Android's Undo of a checked grocery item cleared `checkedAt` (review WEB-07). A document deleted for real (by the owner, or with its list) can't be brought back this way, and the rules refuse the Undo.

## 9. Real-time sync, offline and the restock engine

**9.1 Listeners.** This table is the one place that lists every listener and how long it lives. After sign-in and household resolution the app attaches these listeners as Kotlin `callbackFlow`s collected by ViewModels (`stateIn` with `SharingStarted.WhileSubscribed`), all cancelled on sign-out:

| Listener | Scope | Lifetime |
| --- | --- | --- |
| `users/{uid}` | own profile | session |
| `members/{uid}` | own membership (membership watcher): if it disappears the user was removed, so clear local data and return to the gate | session |
| `joinRequests/{uid}` | own join request; the waiting screen watches it for approval or decline | while waiting |
| `joinRequests` | all requests (owner only); drives the badge, the Home card and the Join requests list | session, owner only |
| household doc and `members` | name and member list; after v1 also the household's first day, for Your kitchen's streak (5.7), and which store each member is at (`atStore`, 20.16): one more read per phone each time someone's changes | session |
| `products`, `stock` | whole collections, changes-only after v1 (9.8) | session (after v1: while a screen or sheet shows them, plus 5 s) |
| `groceryLists`, items | list names always; items of the open list | while visible, plus 30 s; since R07 also the default list's items while a recipe is open (on the web also while cook mode's ingredients are), for 20.12's "On Groceries"; since R09 the other lists' items while the list picker's menu is open, for its counts; since R14 the items of a list someone is shopping, while Home shows, for what is left |
| `recipes` | whole collection, changes-only (9.8) | while Home (every open, for Use it up, 5.6), Recipes or a sheet that lists recipes shows them; v1: from the first visit to the Recipes tab |
| `activity` | newest 10 by `createdAt`, changes-only (`liveNewest`, 9.8) | while Home shows it; v1: newest 30, the whole session |
| `meals` (after v1) | the dates on screen, changes-only with a window (9.8) | while Plan or Home's Today card shows them |
| `stats` (after v1) | the month documents from a month on: this month on Home, the last six in Your kitchen (5.7) | while Home or Your kitchen shows them |
| `config/app` | one document (the update gate, 13.3) | while the activity lives |

Register the stock and grocery listeners with `MetadataChanges.INCLUDE` to read `hasPendingWrites` (pending-sync icon) and `isFromCache`.

After v1 (2026-11-09, review findings EFF-01, EFF-03, EFF-05 and PERF-02) nothing holds a household listener once its screens are gone. Each held one before: the restock engine from the moment the process started, and Pantry's and Groceries' ViewModels from their first visit (removing empty batches and "Sam added Eggs" were collectors started in `init`). In the background that read nothing, but Android kept the process, the SDK resumed every listener on the way back, and after more than 30 minutes away each was billed like a new query, usually the day's full read of products and stock (9.7). Now:

- **One shared pantry flow per household.** `PantryRepository.observe` gives every screen, sheet and the Plan tab the same flow (`SharedByKey` in `core/coroutines`: `shareIn` in the application scope, `WhileSubscribed(5_000)`, the latest value replayed to a screen that joins and dropped when the listeners stop). So a phone has one pair of `products` and `stock` listeners and one cursor per collection (9.8), not one per screen; before, a change reached up to three listeners on the same phone and each was billed. The open list's items are shared the same way, per list. A failure reaches every screen as before, and the next listen starts fresh.
- **Lifetimes.** The shared listeners stop 5 s after the last screen leaves. Screens collect with `collectAsStateWithLifecycle`, so in the background the screens stop after 5 s, and the listeners 5 s later. A return starts fresh changes-only listeners from the cursor (9.8). Removing batches that reached 0 (8.5 invariant 1) and "Sam added Eggs" (9.2) run inside their screen's state while it is collected: Pantry removes empty batches while it is open, and "Sam added Eggs" shows only for additions made while the list is on screen.
- **Off the main thread.** The shared flow maps each snapshot once, in the application scope (`Dispatchers.Default`). Pantry, Groceries, Home and Plan build their state with `flowOn(Dispatchers.Default)`, from the newest snapshot (`conflate()`, or a `StateFlow`). Pantry builds its items once for the groups and for "is the pantry empty" (`PantryItems.build(all, query)`). Before, every observer mapped every document again on the main thread, about 70 to 80 ms of main-thread work per remote change with 500 batches on the emulator (review 08).
- What is still held for the whole session: the profile and membership listeners (`SessionManager`) and, while the activity lives, `config/app`: three single documents, which every open reads anyway.
- **The web app (after v1, 2026-11-10)** does the same. `pantry.observe` and each list's `observeItems` are shared per key (`SharedByKey` in `web/src/domain/shared.ts`: RxJS `share` with a new `ReplaySubject(1)` per run, reset 5 s after the last subscriber, on error and on completion), as the recipe box already was (`RecipeStore`). The page's visibility stands in for the activity's lifecycle (`pageVisible$` in `web/src/core/visibility.ts`): `useObservable`, the web's `collectAsStateWithLifecycle`, lets go of its source while the page is hidden, keeping what the screen shows, and listens again when the page comes back. One difference: while the page is hidden the shared listeners (pantry, list items, recipes) stop at once instead of after 5 s, because iOS can suspend a Home Screen app before the timer fires and then resume its listeners before the late timer stops them (DECISIONS). Before, the web's restock engine kept its own products, stock and lists listeners from page load for as long as the page lived, the screen on display kept its listeners while iOS suspended the app, and each screen and sheet that showed the pantry made its own pair. Pantry's empty-batch clean-up already ran only while Pantry was open; "Sam added Eggs" on the web still announces, on return, items added in the last 2 minutes (as before), since its list of known items is the screen's own.

**9.2 Latency and behavior.** Target: median under 1 s and p95 under 3 s end to end with both phones online. No polling and no pull-to-refresh. Remote changes animate in with a row highlight (6.4). If a remote change arrives while the user is editing the same item, keep their draft and show “Sam changed this item. Review”. When someone else adds to the list being viewed, show a 3-second snackbar “Sam added Eggs”.

After v1 (2026-11-10, review findings SYNC-03 and WEB-03) the pantry Edit window does this on both apps. It keeps the purchase and product it opened with and compares them with the live pantry (`ItemEditWatch` in the app, `domain/pantry/edit-watch.ts` on the web). When what the window shows (quantity, date, location, name, unit, category, Keep at least) changed and the last writer isn't this person, a notice above the fields says “Sam changed this item.” with *Review*; the draft stays. Review shows the item as it is now and keeps what the person changed: untouched fields take the new values, and a changed quantity keeps its difference (3 changed to 2 while Sam used 2 shows 0). When the purchase is gone (deleted, or used up to 0 by someone else), the window closes with “Sam removed this item”; the remover comes from the tombstone in the local cache, so no read is billed. Names come from the member list, which the screen listens to only while the window is open; without one it says “Someone else changed this item.” or “This item was removed”. Saving without Review is safe too: only what the person changed is written (9.4).

**9.3 Write patterns (MUST)**

- Use batched writes and `FieldValue.increment` for the plus and minus buttons. Typed quantities use a plain field set. After v1 (2026-11-10) a quantity typed in the Edit window is also an increment, of the difference from what the window opened with (9.4); the grocery Edit sheet still sets its amount, only when it changed.
- Avoid `runTransaction` in common paths: transactions fail offline.
- Always write `updatedAt` as a server timestamp and `updatedBy`.
- The Firestore cache already provides optimistic UI. Do not keep a second copy of state.

**9.4 Conflicts.** Field-level last write wins, except quantity changes (increments commute) and the restock engine (idempotent). Edit versus delete: delete wins and the editor is told the item was removed. Rare duplicate grocery names are acceptable; the Already on the list check covers the normal case.

After v1 (2026-11-10, review findings SYNC-03, SYNC-04, WEB-03 and WEB-07) the apps keep that promise; before, edits wrote every field from the phone's copy and undid another member's change. Both apps now:

- **Write only what changed.** The pantry Edit window compares the form with the purchase and product it opened with: a changed quantity is an increment of the difference, the date and location are written only when changed, and of the product only the changed name (with its name key), unit, category, and Keep at least with Buy quantity and the switch (written together). Move writes the location only; the product detail and Add item write only the product fields whose values differ from the phone's copy; the grocery Edit sheet writes only the changed amount, unit, note or aisle. A stale `restockArmed` or Keep at least is never written back. Saving with nothing changed writes nothing.
- **−1 is always an increment.** Before, a −1 that took this phone's copy to 0 deleted the whole purchase, including what another member had added meanwhile (an offline phone, review 04's p04). Now it takes what the copy has left as an increment and counts the purchase as used for Insights with the press; the batch is removed by whichever phone sees it at 0 on the server (8.5 invariant 1). Undo adds it back and removes a tombstone in the same write, in case a phone already removed it. Typing 0 in the Edit window does the same with what the window opened with. Used up and Throw away still delete the purchase.
- **Undo of a deletion keeps the document as it is** (8.1, 8.6), so another member's change made between the delete and Undo stays.
- **The Edit window watches its item** (9.2).

Not covered: the grocery Edit sheet doesn't watch its item, and Undo of Mark opened and of Move puts back the values this phone saw.

After v1 (2026-11-09) finishing something is not last write wins: both phones planned their write from their own copy, so both would land and the work would happen twice (Add to pantry made two purchases and two products of each name; Cooked took the recipe's amounts twice). The rules decide instead (8.5 invariant 10): the first write to reach the server wins and the other phone's whole batch is refused. The refusal arrives after the write was applied locally, as any rejection does (`HouseholdWriter.errors`); the writer then asks the feature that wrote the batch why (`whyRefused` on its change mapper, which reads the item, the meal or the list from the server, so it costs reads only on a refusal) and the open screen shows the reason with the winner's name (`AppError.LostRace` on Android, `lostRace` on the web). A refusal that no feature explains keeps the plain "You don't have permission" message. Not covered: Used up on two phones still counts the purchase twice in Insights (accepted, DECISIONS 2026-11-09), and the extra count steps of a refused Cooked that used up two or more purchases, which go in later batches of their own (8.5 invariant 9), still land.

**9.5 Offline.** Firestore persistence is on by default on mobile; set the cache size to about 100 MB (PersistentCacheSettings). The app opens and works from cache with no connection. Pending writes show a cloud-off icon. A first launch while offline cannot sign in and says so. Detect connectivity from snapshot metadata and write errors, not from ConnectivityManager alone, because it cannot tell whether Firestore is reachable. After v1 (2026-11-21) the Offline banner shows only once a screen's data has come from the cache for 2 seconds without a break (`OFFLINE_BANNER_DELAY_MS`, the same on the web), and goes as soon as the server answers: a screen reads the cache first and the server a moment later when it opens or starts a new query (Plan's next or previous week), and the banner showed for that moment and moved everything under it twice.

**9.6 Restock engine** (a client service that runs on every phone while the app is open)

Per-product state: `restockArmed` (true when the product is created). The engine runs on every change of the combined `products` and `stock` snapshots, debounced 300 ms, including snapshots served from cache so it works offline. After v1 (2026-11-09):

- **Only after a server read.** It evaluates only once both products and stock have had a server snapshot in this listener, or a full read of each is on record on this phone (`SyncLog`, 9.8), so a warm cache still works offline (`PantryData.serverRead`). On a first sync the products can arrive before the stock, which made every staple look empty. After v1 (2026-11-09) the engine listens to the cache only, so this means a full read of each on record (`SyncLog.fullSyncs`, which tells the engine when one is recorded or the log is cleared).
- **Cache only (after v1, 2026-11-09).** The engine reads the local cache only (`PantryRepository.observeCached`, `GroceryRepository.observeCachedLists`; cache listeners are free) and holds no server listener: it reacts to what the screens' listeners (Home, Pantry, Groceries, Plan and the recipe sheets, 9.1) and this phone's own writes put in the cache. A phone that shows none of them doesn't hear another phone's change until it does; the phone that made the change, or one that shows the pantry, writes the item. Before, the engine kept its own pair of server listeners for as long as the process lived, which was billed again in full on most returns (9.1, 9.7). It starts when an activity starts (`SpoilNotApp`'s activity callbacks), not when the process does, so a process started in the background for a digest (10.2) starts no listener for it. The web app (after v1, 2026-11-10) does the same (`observeCached`, `observeCachedLists`, `SyncLog.fullSyncs$`); the signed-in shell (`AppShell`) starts the engine and stops it when the household leaves the screen, instead of `main.tsx` at page load.
- **Who writes.** The writer reports every plan this phone applies (`HouseholdWriter.localPlans`, `localPlans$` on the web). If this phone changed stock or a product (creating, editing, +1 or −1, Used up, Throw away, Undo, Add to pantry; not the engine's own writes) in the last 5 seconds, it writes at once. Otherwise it waits 5 seconds (`OTHER_PHONE_DELAY_MS`); a newer snapshot during the wait starts the evaluation over, so when the other phone's write arrives first the product is disarmed and nothing is left to write. Writing twice is still harmless, only wasteful.
- **Retries.** A failed listener (quota, a refused read) listens again after 1, 2, 4 … 32 seconds instead of stopping the engine until the app restarts.

```
for each product p with p.autoAddToGrocery and p.minQuantity != null:
  total = sum of quantity over p's batches where quantity > 0
  if total >= p.minQuantity:
      if not p.restockArmed: update p.restockArmed = true        # re-arm after recovery
  else:                                                          # total < minQuantity
      if p.restockArmed:
          one batched write:
            set groceryLists/{default}/items/low_{p.id} (merge) with
                name, nameKey, unit, category, source = low_stock, productId = p.id,
                quantity = p.buyQuantity ?? max(1, p.minQuantity - total),
                updatedAt, updatedBy, and removes deletedAt;
                if the item is not live in the local cache (new, or a tombstone coming back):
                    also createdAt, checked = false, checkedBy = null, checkedAt = null,
                    note = null, recipeId = null, aliasOf = null
                (a live item's checked is left alone: an item already in the cart stays checked;
                 never createdBy, see below)
            update p.restockArmed = false
```

Before v1's tombstones (9.8) "never write checked" was enough; a tombstone left by Add to pantry keeps `checked: true`, so bringing it back must clear it. The writes pass the rules of 2026-11-08 (8.5) from any number of phones at once: the engine never writes `createdBy` (a create may leave it out and a merge keeps the stored one, while a second phone naming itself would be refused and show an error), and `checkedBy` is null. A Low stock item therefore has no creator (one brought back from a tombstone keeps its old one); its source badge says where it came from.

Properties: idempotent (two phones doing it at once write identical data), respects deletion (it stays disarmed until stock recovers to the minimum), never un-checks an item that is on the list, no nagging. Editing `minQuantity` upward sets `restockArmed = true`. Unit tests MUST cover: crossing down, recovery then dropping again, the user deleting the item, two concurrent evaluations, a product without a minimum, a minimum raised while already low, batches with quantity 0, and after v1 a tombstone brought back, a first sync, which phone writes and a failed listener (`RestockEngineTest`, `RestockRunnerTest`, `GroceryChangeMapperTest`; `restock.test.ts` and `data/grocery.test.ts` on the web). `RestockFlowTest` runs two phones against the rules.

**9.7 Quota budget.** Spark allows 50,000 reads, 20,000 writes and 20,000 deletes per day. This section gives the budget and how it is worked out; **today's figure** (reads a household a day, and how many households fit under 70%) lives in one place, RUNBOOK's *Check quota usage*, measured with the quota simulation. The bullets below are v1's estimate and how each change after v1 moved it (with section 17's rows); a number in them is the figure of its day.

- A listener costs one read per document it returns. With persistence on, a listener disconnected for more than 30 minutes is billed like a brand-new query, so every return to the app after a long absence re-reads the collections. Security-rule lookups (`exists`, `get`) cost one extra read per dependent document.
- v1's estimate. Typical household: about 130 documents across listeners (30 products, 60 batches, 20 grocery items, 15 recipes, members). A phone that opens the app 8 times a day after long gaps reads about 1,000 documents; four phones, about 4,500 reads a day including rule lookups. Writes: about 40 a day.
- After v1, Home also listens to the current month's Insights document (one read per open plus its rule lookup); the Insights screen reads up to six month documents when opened. Finishing a batch writes the month document in the same batch. The quota simulation (`npm run quota-sim`, docs/RUNBOOK.md) puts a typical household at about 4,760 reads a day.
- After v1, the changes-only listeners (9.8) cut a typical household to about 1,890 reads a day: one full read per phone a day, then only changes. Home's Use it up reads recipes on every open (5.6), about 40 more, so about 1,930; reading only new activity events (9.8) brings it to about 1,790. The meal planner (5.9) adds about 150 (this week's meals, their changes, the nightly export and two housekeeping queries): about 1,940; the digest's meals query adds about 8: about 1,950. Checking that each due user is still a member (10.3) adds about 4, one read per member a day: about 1,960.
- So in v1 the free quota supported roughly 10 active households' worth of reads (about 18 after 9.8). The reminder job adds a few hundred reads a day. After v1 (2026-11-22) the on-time trigger starts the job about 96 more times a day (10.4), and each run reads every user with reminders on: the simulation puts the free plan at about 14 households under the 70% line, from about 17 (RUNBOOK, Check quota usage).
- After v1 (2026-11-08) the simulation also counts what it left out: each activity event as a write with its rule lookup, the documents the daily prune reads before deleting them, the prune's deletes (about 57 per household a day: a day's tombstones, activity events from 30 days ago and meals passing 28 days), and the job's state document (one read per run). It takes the number of job runs that start in a day (`RUNS`) and how many phones are the web app (`WEB`). With 24 runs a day a typical household costs about 2,040 reads, 94 writes and 57 deletes a day, so **about 17 households** fit under 70% of every limit (reads run out first). The job is scheduled 72 times a day (10.4); if every run started it would be about 2,240 reads, about 15.6 households, since each run reads every user with reminders on. GitHub has started far fewer (10.4).
- After v1 (2026-11-09) the rules look up the list for every batch that creates grocery items (8.5 invariant 10): one read per list per batch (Firestore bills a document a request looks up once, however many writes use it). With 10 item creates a household a day it adds about 10 reads; the simulation now makes 10 of its 40 daily writes item creates, and a typical household costs about 2,020 reads a day: still about 17 households. Explaining a refusal reads up to 11 documents, only when a phone loses a race.
- After v1 (2026-11-09) Android lets go of every household listener once its screens are gone (9.1). Before, the restock engine and Pantry's and Groceries' screens kept theirs for as long as the process lived; Android often keeps it between opens, and a return after more than 30 minutes paid for them again, usually the day's full read of products and stock (review 09, EFF-01). The simulation's `WARM` and `HELD=1` knobs replay that: with 3 of each phone's 7 later opens finding the process alive it was about 3,720 reads a household a day (about 9 households), with all 7 about 6,340 (about 5). Now an open costs the same whether the process was kept or not: about 2,020, about 17 households. The phone's own listeners on one change also went from up to three per collection to one (EFF-03), which the simulation doesn't model (it lists one query per collection).
- After v1 (2026-11-10) the web app lets go the same way (9.1, 18.3). Before, its restock engine kept the day's full read of products and stock, and the lists, from page load, and iOS resumed them whenever it brought a suspended Home Screen app back instead of reloading it. `HELD=1` now replays that for web phones too (only the engine's listeners; the screen on display also kept its own, so the web's "before" is a lower bound): with four web phones and 3 of 7 later opens resumed it was about 3,520 reads a household a day (about 10 households), with all 7 about 5,520 (about 6). Now about 2,020, about 17 households, as on Android.
- After v1 (2026-11-23, B25) the reminder job reads only the users who may be due (10.3): those whose `nextDigestAt` has come, those whose profile changed since its last run, and once a day everyone with reminders on. A run with nobody due costs three reads (two empty queries and the job's state), so the number of runs barely matters: about 1,940 reads a household a day at 24 runs, 1,970 at 120 and 1,980 at 168, so **about 18 households** at 120 runs (from about 14.5) and 17.6 at 168 (from 13.4). It writes the job's state once a run, about 120 writes a day across the project.
- If usage nears 70% of the daily quota: first, make sure recipes and non-active grocery lists are lazy-loaded (already specified); second, use a per-session read counter on a hidden debug screen to find regressions; third, move to the Blaze plan (extra reads cost a few cents per 100,000; check the current regional price; budget alerts notify but do not cap spending).

**9.8 Changes-only listeners (after v1).** Most reads were phones re-reading every document after more than 30 minutes away. Products, stock, grocery items and recipes are now each read with two listeners (`liveDocuments` in `core/firebase/DeltaSync.kt`):

- a **cache** listener on the whole collection (free; it shows the phone's copy, its own unsent writes and whatever the other listener brings in), and
- a **server** listener on `updatedAt` after the **cursor**, which costs one read per changed document (at least one per query). When the server refuses it for the quota or can't be reached (after v1, 2026-11-09), the list stays on screen from the cache listener with the Offline banner, and the server listener starts again after 1, 2, 4 … 32 s (7.5); a permission refusal still ends both, and the screen then says "Couldn't load. Retry" and listens again (6.7, after v1 2026-11-11; a document of another type no longer ends anything, 8.6). Both SDKs hand a server listener's refusal to every listener of the same query, the cache-only one included, and a first full read uses the same query for both: right after creating or joining a household, before the membership is on the server, the cache listener listens again after 250 ms × attempt, at most 10 times, instead of failing the list (web 2026-11-10, Android 2026-11-11).

The cursor (after v1, 2026-11-09) is the newest `updatedAt` that this phone's server listener received for that collection, less 5 minutes. `SyncLog` keeps it per collection and per meal window, next to the time of the last full read, from server snapshots only (`metadata.isFromCache` false), leaving out documents with unsent writes; it only moves forward. It never comes from the cache: the phone's own confirmed writes, and other queries, put fresh server times there while no listener on the collection is reading what the other members did before them, so a cursor taken from the cache skipped those changes until the next full read (review 04 SYNC-01, 10 WEB-16; the common case was the restock engine writing to the list from the Pantry tab). The 5 minutes cover a snapshot that shows the phone's own confirmed write before the server has sent another member's slightly older change. The first open of a collection, an empty cache, a collection whose server listener has brought no change yet, and any open more than 6 days after the last full read use a full server listener instead, recorded per phone (`SyncLog`). After the update each collection is read in full once, since the log has no cursor yet. That periodic full read also drops anything kept by mistake, so tombstones (8.1) only need to outlive it (7 days). A document is deleted when `deletedAt` holds a time, the phone's own estimate included (after v1, 2026-11-08: `ServerTimestampBehavior.ESTIMATE` in `Tombstones.isTombstone`, `serverTimestamps: 'estimate'` on the web), so a delete made offline leaves the screen at once instead of when the server confirms it; every reader goes through that one check (the cache listener, the restock engine's `isCached`, Clear household data, Export). `fromCache` and the offline banner come from the server listener; the pending-sync icon from the cache. The quota simulation puts a typical household at about 1,890 reads a day (from about 4,760), so about 18 households fit under the 70% line (about 17 once the simulation counted events, the prune and its deletes, 9.7). Older app builds would show tombstones as items, so the release that adds this raises `config/app.minSupportedBuild` (docs/RUNBOOK.md).

After v1 (2026-11-09; the web app 2026-11-10) each phone has one such pair for products, stock and each list's items, whichever screens show them (9.1, `SharedByKey`): before, every screen that attached computed its own cursor, and since the cursor moves with each change received, a screen opened after any change got a query of its own, which the SDK could not share. While the pair lives its cursor stays the one it started with; the next start takes the newest from `SyncLog`.

Recent activity (after v1) works the same way without tombstones, since events are only added (`liveNewest`): a cache listener on the newest 10 by `createdAt`, and a server listener on `createdAt` after the newest event it received before minus 5 minutes (its cursor in `SyncLog`, as above), or the newest 10 on the daily full read. A new event costs one read per phone instead of the newest ten on every open. Removing an event (Undo of a throw-away, the 30-day pruning) shows at once when the phone saw the event arrive and by the next daily full read otherwise. The quota simulation puts a typical household at about 1,790 reads a day.

The meal plan (after v1, 5.9) uses the same two listeners limited to a window of dates (`liveDocuments` with a scope): the cache listener and the full read cover only the dates on screen, while the changes listener reads changes anywhere in the collection (they are few, and land in the cache for other weeks). Each window has its own full-read record and cursor, so a week seen for the first time that day is read in full.

## 10. Notification system

**10.1 Flow**

```
Every quarter hour (an Apps Script trigger, after v1; GitHub's schedule three times an hour as the backup; hourly
in v1) -> reminder job (Node.js + firebase-admin)
  1. load users with notificationPrefs.enabled (after v1, B25: only those whose nextDigestAt has come and those
     whose profile changed since the last run; everyone with reminders on only in the first run of each UTC day)
  2. keep users who are due: local time is at or after their digest time, before 22:00, and not yet sent today
  3. per household: keep due users it still lists as members (after v1; clear a removed member's pointer), keep
     those with a device (after v1, read first), then query stock with expiryDate between (today - 14 days) and
     (today + 3 days); so the Expired reminder's daily mode names an item for two weeks, which the setting says
     after v1 ("Every day for two weeks", LOGIC-07)
  4. build each due user's digest from their own stages and local date: the Needs attention set (5.4, after v1 one
     set with the apps) narrowed by their stages and expired mode
  5. send through FCM to the user's device tokens; delete tokens FCM says are unregistered or invalid
  6. update users/{uid}: lastDigestDate, lastExpiredThrough (after v1 also nextDigestAt, tomorrow's time; every
     other user read gets a new nextDigestAt too)
  7. prune activity older than 30 days and join requests older than 7 days (after v1: in the first run of each
     UTC day, keyed on jobs/state.lastPruneDate; after v1, 2026-11-10: pending and declined ones, and approved ones
     only once the join is finished, that is when the sender's profile no longer waits on this household or is
     gone, one read of that profile per old approved request)
  after v1 a household or user whose step fails is counted (failures) and the run carries on; it exits non-zero at
  the end
```

**10.2 Client responsibilities**

- When a household opens with dated food on the phone, or reaches its third dated item (after v1, 2026-11-13; 5.4), or from Settings, show a short explanation, then request the notification permission (`POST_NOTIFICATIONS`, a runtime permission on Android 13 and later). After v1 Home and Settings say when the phone blocks them, and a Turn on that works shows the local "You're set" notification (5.4).
- Get the FCM token and write `users/{uid}/devices/{installId}` (token, platform, appVersion). Refresh in `FirebaseMessagingService.onNewToken` and at app start, writing only when it changed; when the token is newly written or changed, also stamp `users/{uid}.updatedAt` so the reminder job picks up the device on its next run (after v1, 2026-12-15). Delete the device document on sign-out. After v1, the phone also deletes its FCM token whenever nobody is signed in: after a sign-out or an account deletion, and at every app start without a signed-in user. A device document that a sign-out could not delete (for example offline) then holds a token FCM rejects, and the job deletes it (10.3). The web app (18.4, 2026-11-08) deletes its token when a user leaves the phone and keeps a "token to delete" flag in `localStorage` until FCM confirms it, so a phone signed out offline deletes it at its next start, before anyone registers.
- Write the IANA `timezone` (from `ZoneId.systemDefault()`) to `users/{uid}` at app start when it changes.
- Create the notification channel `expiry` (importance high, name Expiry reminders) at startup.
- Tapping the notification starts `MainActivity` with the message data as intent extras; read `route` (`/pantry?filter=expiring`) in `onCreate` and `onNewIntent`. In the foreground do not show a system notification; the Home card is already live.
- Notification settings: on or off, delivery hour (whole hours, 5:00 to 21:00, the hours before the job's 22:00 limit, `NotificationPrefs.LATEST_HOUR` and `NotificationRules.LATEST_HOUR` on the web), stages, expired mode. Real delivery is about a minute after the chosen hour: since 2026-11-23 an Apps Script trigger starts the job every quarter hour (10.4). Since 2026-11-24 the apps say so: Settings' row "Daily at 9:00 AM", the time's helper "It arrives within a few minutes of this time.", the explanation and You're set "at 9:00 AM" (5.4), and the battery hint "If reminders arrive late", since a late reminder now points at the phone. From 2026-11-22 to 2026-11-24, while GitHub started the job hours late, they said "after" the hour, "often a few hours later", and that nothing was sent after 22:00; before that, "shortly after" and "around".

**10.3 Reminder job** (`backend/reminder/`, TypeScript, Node.js LTS, `firebase-admin`)

```
now = current time
state = jobs/state                                    # after v1, B25: usersCursor, lastUsersReadDate, lastPruneDate
if no usersCursor or lastUsersReadDate before today (UTC):     # the first run of each UTC day, and the first ever
  read = users where notificationPrefs.enabled == true
else:
  read = users where nextDigestAt <= now               # automatic single-field indexes; no composite index
read += users where updatedAt > usersCursor            # profiles the apps changed since the last run
                                                       # (both apps stamp updatedAt with the server time)
due = []
for user in read:                                      # until B25: every user with reminders on, every run
  local = toLocal(now, user.timezone ?? 'UTC')        # Intl.DateTimeFormat; handles DST
  if local.minutesOfDay < prefs.digestMinutes: continue
  if local.minutesOfDay >= 22 * 60: continue          # too late; skip today
  if user.lastDigestDate == local.date: continue
  due.add(user, local)
group due by householdId
for each household:
  # after v1: only current members (12.2 control 5); one read per due user
  for each due user u whose households/{id}/members/{u} does not exist:     # removed, or the household was deleted
    skippedNotMember += 1
    unless dry run: update users/{u} { householdId: null, updatedAt: server time }    # as their app would
                    only if the profile is unchanged since it was read (else they may have joined again; skip)
  keep the others
  # after v1: devices first, so a user with none costs no stock read
  for each kept user u:
    tokens = users/{u}/devices, the 10 most recently updated              # at most 10 a user
    if tokens is empty: skippedNoDevices += 1; set nextDigestAt to tomorrow (keep lastDigestDate); drop u
      # after v1 (2026-12-15): avoids re-reading every 15 min; registering a device later today stamps updatedAt and delivers today's digest on the next run
  if none remain: continue
  lo = min(local.date of its due users) - 14 days
  hi = max(local.date of its due users) + 3 days
  batches = query stock where expiryDate >= lo and expiryDate <= hi,
            ordered by expiryDate, at most 500                              # tombstones skipped (after v1, 9.8)
  for each due user u:
    items = []
    for b in batches:
      d = calendarDaysBetween(u.local.date, b.expiryDate)       # negative when expired
      if d in u.stages: items.add(stage = d, batch = b)         # d is 0 to 3
      if d < 0 and u.expiredMode != 'never':
        if u.expiredMode == 'daily' or b.expiryDate > (u.lastExpiredThrough ?? ''):
          items.add(stage = expired, batch = b)
    cooking = meals today where u is a cook, not cooked     # after v1 (5.9), when u.cooking; one meals query per household
    if items and cooking are empty: update u.lastDigestDate = local.date; continue    # with nextDigestAt, below
    result = fcm.sendEach(tokens, buildDigest(items, cooking, u.locale))    # after v1 in chunks of 500
    delete tokens that returned registration-token-not-registered or invalid-registration-token
      # after v1 not invalid-argument: FCM also answers it for a message it refuses, and the token is fine
    if any send succeeded:
      update u { lastDigestDate: local.date, lastExpiredThrough: local.date minus 1 day }
    else:                                                       # after v1
      count the attempt (u.digestAttempts = { date: local.date, count }); at 3 in one local day
      update u.lastDigestDate = local.date                      # done for the day; expired items wait for tomorrow
  # after v1 (B25): each of these updates that ends the day also sets u.nextDigestAt = nextDigestAt(u), tomorrow
  # after v1: each household and each user in try/catch. A failure is counted (failures, no IDs) and logged as
  # "<step> failed: <code>"; the run carries on and exits non-zero at the end so GitHub emails. A profile deleted
  # during the run (NOT_FOUND) is an account deletion: skippedDeleted, not a failure.
# after v1 (B25): every other user read (not due, no devices, a failed send, a removed member) gets
for user u in read whose digest step didn't set it:
  next = nextDigestAt(u)   # the first instant at or after now when u is due, if the profile stays as it is;
                           # now while due; none when reminders are off or there is no household
  if next differs from u.nextDigestAt (two times at or before now count as the same): update u.nextDigestAt = next
  # a profile deleted since it was read (NOT_FOUND) is left alone; any other failure is counted and keeps the cursor
if every one of those updates succeeded: usersCursor = the earliest read's time minus 5 minutes
                                         (and lastUsersReadDate = today on a full read)
if the first run of this UTC day (jobs/state.lastPruneDate before today; after v1, 10.4):
  prune activity documents older than 30 days and join requests older than 7 days (after v1 also tombstones older than 7 days, 9.8, and planned meals more than 28 days past, 5.9)
  # after v1: a deletion that fails after BulkWriter's retries is counted (pruneFailures), never thrown or printed,
  # and so is a household whose queries fail; the run then exits non-zero so GitHub emails
  if nothing failed: set jobs/state.lastPruneDate = today (UTC)   # else the next run prunes again
  # after v1 (B25) one write of jobs/state carries the cursor and the prune's date; without the state (its read
  # failed) the run reads everyone, sends, and writes no state and prunes nothing
  # jobs/state is the job's own document; the rules match no such path, so clients can neither read nor write it
```

After v1 every entry point (reminders, nightly export, restore) prints a failure as one fixed line with the error's code (a gRPC status name such as `PERMISSION_DENIED`, a Firebase or Node code, or one of the jobs' own such as `wrong-project`), never the error object or its message, including errors nothing handled: a Firestore error can hold the client and, through it, the service account key, and its message can name a full document path (13.4).

*After v1 (2026-11-23, B25, review EFF-04): reading only the users who may be due.* Each run used to read every user with reminders on, to find the few who were due; with the on-time trigger that was 120 or more reads a user a day. Now the job keeps `nextDigestAt` on each profile itself: `nextDigestAt(user, now)` in `digest.ts` is the first instant at or after `now` at which `dueAt` would say due if the profile stays as it is (today at the chosen time if today's window is still ahead, otherwise the next day not already done; `zonedInstant` in `time.ts` finds it on daylight saving days, the first of a repeated time and the end of a skipped one), `now` while due, none with reminders off or no household. A digest, an empty digest and giving up store tomorrow's time in the same update as `lastDigestDate`; a due user left for the next run (no devices, a failed send, a household whose step failed) keeps a time at or before now; any other user read gets a fresh time. What can make a user due sooner is a change the apps make: the time, the time zone, reminders on, a household. Both apps write those with `updatedAt` set to the server's time (the released builds too: Android 1.0.0, web 744d251), so the next run reads them through the cursor, as it would have read everyone before, and the digest goes out at the same run as before. The cursor only moves on once every new time is stored, and it is taken from the server's read time less 5 minutes, so a profile changed while the run went on is read again. The job only ever stores a time earlier than the truth or equal to it, so a time computed from a profile that changed later costs a read, never a digest. The daily full read gives users without the field theirs (everyone at the first run after the merge, and any profile a write without `updatedAt` changed, such as an edit in the console). Only `notificationPrefs.enabled == true` counts, as the old query had it. The selection needs no app change, no rules change and no composite index, so it went live with the merge (RUNBOOK). `backend/reminder/test/job.test.ts` replays today's selection and this one side by side over every quarter-hour and scheduled start for four days around each 2026 daylight saving change, every offered hour in five time zones plus odd stored minutes and half-hour zones, with profiles changed between runs and phones that miss runs, and checks they send the same digests at the same runs.

*After v1 (2026-11-13, review UX-03).* A new member's first digest therefore comes with the first run after their hour (and before 22:00) that finds something in their stages: hours after setting up, the next morning after 22:00, or not at all while nothing expires within 3 days. The job is unchanged; the app covers the first minutes with its local "You're set" notification (5.4).

Message shape per device token:

```yaml
notification: { title: <text>, body: <text> }
data: { type: expiry_digest, route: '/pantry?filter=expiring' (after v1 '/plan' when only meals), date: <local date> }
android: { priority: high, notification: { channelId: expiry, tag: expiry_digest, visibility: private } }
```

*After v1 (2026-11-25, S5): private on the lock screen.* Android digests are sent with `visibility: private`, so a
locked phone set to hide sensitive notifications shows Android's own public version (the app's name and "Contents
hidden") instead of food and meal names. FCM's notification messages have no field for a public version of the app's
own; a custom public text would need the app to build the notification from a data message, and it would show in
exactly the same cases, so the owner chose Android's (DECISIONS 2026-11-25). Phones that show sensitive content on the
lock screen (Pixel's default) still show the digest in full: that is the person's setting. The change is the job's
alone and reaches every installed app version. The web app's push on a locked iPhone follows iOS's Show Previews
setting (18.4). `digestMessage` in `job.ts` builds each message; `job.test.ts` checks the visibility.

Digest text: one item gives the title “Milk expires tomorrow”; several give “N items need attention”. After v1 the title is decided by distinct names: one product with batches in several stages is one item, and its title is the sentence for its most urgent batch (the body's order), so it never reads “1 items”. Product names and meal titles are cut to 80 characters and the body to 1,000 bytes, ending with “…”, well inside FCM's 4,096-byte limit. The body has up to six lines in this order: Throw away, Check if still good (estimated dates that passed, 5.4), Past best before, Today, Tomorrow, In 2 to 3 days. Each line names up to three products, then “+K more”. Best-before items say “past best before” instead of “throw away”. After v1 the cook's meals are a last line, or the whole notification when nothing expires (5.4).

**10.4 Scheduler** (`.github/workflows/reminders.yml`). This section is the one place for when the reminder job starts and why; RUNBOOK's *Reminder job* says how to run and check it.

The workflow, as it is after v1 (the file itself, with its comments, is the reference; v1 sketched one job on one project, started hourly by a schedule, with `actions/checkout@v4`):

- **Started by** an Apps Script trigger in the owner's Google account through `workflow_dispatch`, every quarter hour (since 2026-11-22, below), and by three schedule entries an hour, at minutes 7, 27 and 47, as the backup (since 2026-11-08; hourly in v1).
- **One job per Firebase project**, a matrix of `spoilnot-prod` and `spoilnot-dev`, each signing in as its project's `reminder-job` service account (with workload identity when its repository variable is set, otherwise with the key in its repository secret, `FIREBASE_SERVICE_ACCOUNT_JSON` or `FIREBASE_SERVICE_ACCOUNT_JSON_DEV`; 12.2 control 8), and with `EXPECTED_PROJECT`, so a key or account for the wrong project fails the run; a project with neither logs "nothing to do".
- **`dry_run`**, the only input, true by default for a run started by hand: it logs what would be sent and changes nothing. Scheduled runs, and the trigger's (which passes false), are live.
- A concurrency group per project that never cancels a running job, a 5-minute timeout, `contents: read` permission, and actions pinned to full commit SHAs (below).

Pin the action versions to the current majors at build time. *After v1 (2026-11-10):* actions are pinned to commit SHAs (since 2026-11-22 a repository setting requires it, and only allowed actions run), the job declares `environment: production` (its keys are repository secrets since 2026-11-22), and `npm ci --ignore-scripts && npm run build` is a step of its own without secrets before the step that runs `node dist/main.js` (12.2 controls 8 and 9). *After v1 (2026-11-25, S6):* the workflow has `id-token: write` for workload identity, and the install step unsets GitHub's OIDC request variables, so only the step that runs the job can sign in.

**Reliability (verified, Appendix C).** GitHub scheduled runs are best-effort: they can start 15 to 60 minutes late at busy times and are occasionally skipped; the minimum interval is 5 minutes; in public repositories schedules are disabled after 60 days without repository activity. (After v1 the repository is public; `keepalive.yml` re-enables the scheduled workflows monthly.) The design tolerates this: reminders are stateless windows (an item inside the 3-day window appears in every daily digest), the job catches up at any time before 22:00, and `lastDigestDate` prevents duplicates. In v1, with a private repository, the hourly job used about 720 billed minutes a month of the 2,000 free, so CI was kept frugal (path filters, caching); the repository is public since 2026-10-20 (2), so minutes are free. Make sure Actions failure notifications are enabled in your GitHub notification settings.

*After v1 (2026-11-08), measured.* GitHub started 61 of about 290 hourly runs from 21 October to 2 November 2026, about 5 a day at any minute, with gaps of 5 hours on average and up to 8.5. Morning digests came about three hours late, and a digest chosen for 20:00 or 21:00 often had no run before 22:00 and was skipped for the day. So the workflow has three schedule entries an hour (minutes 7, 27 and 47): a dropped run then costs 20 minutes, not an hour. The job still sends at most one digest a day per user, however many runs start (`lastDigestDate`; `backend/reminder/test/job.test.ts` replays every scheduled start over six days and every offered hour in five time zones). The repository is public, so Actions minutes are free. After a week, compare the start times by hour (`gh run list --workflow reminders.yml`); if whole hours are still missing, the next options are a free external cron service calling `workflow_dispatch` (10.6) or Plan C. The daily prune no longer depends on a run starting in one UTC hour: it runs in the first run of each UTC day (10.3).

*After v1 (2026-11-22), measured again.* With three entries an hour, GitHub started 71 of about 500 scheduled runs from 15 to 22 November 2026. Runs fell in 6 to 11 hours of each day, with a median gap of 1.3 hours, 6.8 hours at the 90th percentile and up to 8.5. A 9:00 digest in New York came 0.4 to 7 hours late, about 3 hours on a typical day; none was missed, since the job catches up. More schedule entries were not enough, so the owner chose honest copy first: the apps no longer say "around" or "shortly after" the hour, and Settings names 22:00 (10.2). A free external cron service calling `workflow_dispatch` (10.6) or Plan C stays open, decided later (DECISIONS 2026-11-22).

*After v1 (2026-11-22), started on time.* The owner then chose an outside trigger (10.6): a Google Apps Script in the owner's own Google account (`backend/reminder/apps-script/trigger.gs`, tested in `backend/reminder/test/trigger.test.ts`) ticks every minute and starts the workflow through `workflow_dispatch` once per quarter hour (:00, :15, :30 and :45 UTC), on `main` with `dry_run` false. GitHub runs a dispatched workflow at once and the job takes about 20 seconds, so a digest arrives about a minute after its time; every quarter hour rather than hourly, so that time zones with half-hour offsets get theirs on time too. The script's GitHub token is fine-grained, for this repository only, with Actions: read and write, kept as a script property. It can start, re-run, cancel, enable and disable workflows and delete runs and artifacts, but not read secrets, change settings or environments, or approve deployments, so the restore waits for the owner's approval in its own `restore` environment (12.2 control 8). The three schedule entries stay as the backup, and the job still sends at most one digest a day per user. When GitHub refuses, the script tries again every minute. It emails the owner at once (at most once a day) when GitHub refuses the token or the request; for GitHub's own errors (a 5xx, rate limiting, no answer), which pass by themselves, only when a quarter hour's run still hasn't started 10 minutes in, saying it is GitHub's side (since 2026-11-25: two 500s that day set off the token warning although those runs started 2 and 3 minutes late). About 96 more runs a day, each reading every user with reminders on: the quota simulation's planning figure is now 120 runs a day, about 14 households under 70% of the free reads (9.7; RUNBOOK, Check quota usage). Since 2026-11-23 (B25, 10.3) a run reads only the users who may be due, so 120 runs a day cost about what 24 did: about 18 households. The apps keep the 2026-11-22 wording (10.2) until a day of runs shows the starts on time.

*After v1 (2026-11-24), measured on time.* In the 26 hours from 2026-11-23 18:07 UTC the trigger started 106 runs, one in every quarter hour, with none missed, doubled or failed; a run started a median of 22 seconds after its quarter hour, 90% within 23 seconds (the first, at install, 7 minutes after). The 9:00 New York digests went out in the 14:00:23 UTC run (3 users, 4 phones), and every other run read no one (10.3). GitHub's own schedule started 8 runs in the same span. So the apps say "at" the hour again (10.2).

**Service account.** Each job has a dedicated service account with least privilege (since 2026-11-25, S6; confirm the current role names in the Google Cloud console): the reminder job's `reminder-job` in each project (Firestore read and write, and permission to send FCM messages), the nightly export's `export-job` (Cloud Datastore Viewer: reads only) and the restore's `restore-job` (Firestore read and write). The jobs sign in with Workload Identity Federation, so no key exists: GitHub's OIDC token for the run, which a pool's provider in `spoilnot-prod` accepts only for this repository's `main`, is exchanged for a token of the job's own account that lasts an hour at most (12.2 control 8). Until the owner has set that up, or if Google turns out to require a billing account for it, each job uses a JSON key kept only in a repository secret, stored on one line, rotated yearly and never committed (RUNBOOK, How the jobs get their keys).

**10.5 Tests.** Pure functions with a fixed clock: time zones on both sides of UTC, DST start and end days, month and year boundaries, a missed run followed by a catch-up, once versus daily expired mode, stage subsets, best-before wording, an empty digest, a user with no devices. `DRY_RUN=true` logs messages instead of sending. One integration test against the Firestore emulator with seeded data. After v1 (2026-11-08) also: the schedule replay (one digest a day per user), the prune key, which FCM codes delete a token, chunks, the title by distinct names and the length limits as unit tests; and against the emulator a day of three runs an hour, a sender that throws, three failed attempts, the device cap, devices read before stock, the stock cap, a profile deleted during the run, and a prune with failures that the next run repeats. After v1 (2026-11-23, B25) also: `zonedInstant` and `nextDigestAt` on daylight saving days, skipped and repeated times, odd stored minutes and unknown zones; the side-by-side replay of the old and new selection (10.3); and against the emulator the stored times after a run, later runs reading only the due and the changed, a user whose time, time zone or reminders change between runs, a profile deleted before its time is stored, a dry run that stores nothing, and a run whose state can't be read.

**10.6 Alternatives.** *Plan B, a more reliable scheduler (closed after v1, 2026-11-08).* It was to deploy the same core module as a Cloud Function triggered by Cloud Scheduler, which needs the Blaze plan with a payment card. The project uses no Cloud Functions and no paid Google Cloud service, so Plan B is not an option; GitHub's timing is handled with more schedule entries (10.4). If that is not enough, a free external cron service can trigger the workflow through `workflow_dispatch`, with a fine-grained token limited to this repository and Actions: write, kept only in that service; the workflow's only input stays `dry_run`. Chosen on 2026-11-22 (10.4): the trigger is a Google Apps Script in the owner's own Google account, so the token stays in that account rather than with a cron service.

*Plan C, on-device reminders (possible because the app was Android only; since 2026-10-31 the web app for iPhone cannot schedule its own notifications, so Plan C would cover Android only).* No server, no service account, no GitHub job and no FCM tokens. A WorkManager task chained daily (each run schedules the next one at the user's chosen hour) queries the server, not the cache, for batches expiring inside the window, builds the same digest and posts it as a local notification; it falls back to the cache when offline. Trade-offs: timing is approximate, and aggressive battery management on some phone brands can delay or block background work, whereas FCM delivery is generally less affected, so add a Settings screen that explains how to exempt the app from battery optimization. Do not request exact-alarm permissions. The human chose the server-sent digest, so Plan C is not part of v1; it is kept here in case the reminder job proves too burdensome; the digest rules stay the same, and `users.timezone`, the `devices` subcollection and the server-written fields are then unused.

## 11. Recipe import

**11.1 Entry points.** The Android share sheet (a manifest intent filter for `ACTION_SEND` with `text/plain`), the built-in browser, and Paste link. All of them call `RecipeImportService.fromUrl(url)` or `fromHtml(url, html)`.

**11.2 Flow**

```
url -> fetch HTML (15 s timeout, 3 MB cap, browser-like User-Agent, follow redirects, http or https only)
    -> extract the recipe: JSON-LD, then microdata, then heuristics
    -> found: preview screen -> Save
    -> not found or blocked (403, challenge page, empty): load the page in the built-in browser and extract from the live DOM
    -> still nothing: 'No recipe found' with Create manually prefilled (title, image, source URL)
```

In the built-in browser the app runs this script after each page load and reads the result with evaluateJavascript and feeds it to the same extractor (after v1 the script also caps the JSON-LD it returns, 11.6, and sends the page's markup when no JSON-LD mentions a Recipe, DECISIONS):

```js
JSON.stringify({
  url: location.href,
  title: document.title,
  ld: [...document.scripts].filter(s => s.type === 'application/ld+json').map(s => s.textContent),
  ogImage: [...document.getElementsByTagName('meta')].find(m => m.getAttribute('property') === 'og:image')?.content ?? null
})
```

**11.3 JSON-LD extraction (primary).** Parse every `application/ld+json` script; tolerate bad JSON (BOM, trailing commas, HTML comments); handle a top-level object, an array and `@graph`; accept nodes whose `@type` is `Recipe` or a list containing it; if there are several, take the one with the most ingredients. Mapping:

| schema.org | Stored as | Notes |
| --- | --- | --- |
| name | title | Decode HTML entities, trim |
| image | imageUrl | String, ImageObject `url`, or array (first); resolve relative URLs |
| description | description | Strip tags |
| recipeYield | servings, servingsText | First number; keep the text |
| prepTime, cookTime, totalTime | minutes | ISO 8601 durations such as PT1H30M; total missing means prep plus cook. After v1 (2026-11-13, LOGIC-15) the plain-text forms also read "1h20m" (80; it was 20), "1 1/2 hours", "1½ hours" and "1,5 hours" (90) |
| recipeIngredient | ingredients | List of strings; after v1 (2026-11-13, LOGIC-15) one string with line breaks, which some sites send, is one ingredient per line |
| recipeInstructions | steps | String (split on line breaks), list of strings, `HowToStep.text`, or `HowToSection.itemListElement` (section name becomes `group`) |
| author, keywords, recipeCategory, recipeCuisine | sourceName, tags | Author name; up to 8 tags |
| page URL | sourceUrl | Canonicalize and drop tracking parameters (`utm_*`) |

**11.4 Fallbacks.** Microdata (`itemtype` containing `schema.org/Recipe`, with `itemprop` fields) through the same mapper. Last, heuristics: `og:title`, `og:image` and common recipe-plugin containers (class names starting `wprm-recipe-` or `tasty-recipes-`). Heuristic results are labeled “Check this recipe” in the preview.

**11.5 Ingredient parsing (best effort; `raw` is always kept).** Parse a leading quantity (integers, decimals, unicode fractions such as ½, mixed numbers like 1 1/2, and ranges like 2-3 using the lower value; after v1, 2026-11-13, LOGIC-15, a comma before one or two digits is a decimal, "1,5 kg Mehl", and before exactly three a thousands separator, "1,000 g flour"; any whitespace counts as a space, 8.1), then a known unit (cup, tbsp, tsp, g, kg, ml, l, oz, lb, pinch, clove, can, package, and plurals), then the name (drop text after the first comma and anything in parentheses). Lines that do not parse keep only `raw` and are not scaled. **In pantry** matching: a product matches an ingredient when every word of its `nameKey` (singularized; after v1 in the comparison form of 5.5) appears in the ingredient line. Show it only as “Probably in pantry” and let the user toggle it; never decide silently.

**11.6 Safety and quality**

- Sanitize imported text: strip tags; limits: title 200, ingredient 300, step 2,000, at most 100 ingredients and 100 steps.
- After v1 (2026-11-12): a page's JSON-LD is read only up to a limit (`JsonLdLimits`): at most 32 blocks, each at most 1 Mi characters, 3 Mi in all; a block over its limit, or one that would pass the total, is left out whole (a cut block would not parse). The built-in browser's script applies the limits (11.2), the app applies them again to the script's result, which the page's own scripts could change, and leaves a result over 16 Mi characters unread; parsing and extracting run off the main thread. A fetched page's JSON-LD gets the same limits.
- The web view MUST block non-http(s) schemes, disable file and content access, and not expose any addJavascriptInterface object (read the extraction result with evaluateJavascript instead).
- Recipes are saved for personal use with the source name and link shown; do not re-publish them.
- Images stay remote URLs cached on the device; a failed image shows a placeholder. Uploading photos needs file storage and is out of v1.
- Keep small synthetic HTML fixtures for every JSON-LD shape above, plus 10 trimmed structure snapshots of real pages (no copyrighted text) for regression tests. Keep the list of tested sites in `docs/import-test-sites.md`.

## 12. Security and privacy

**12.1 Assets and threats.** Assets: household data (low sensitivity but personal), emails and display names, device tokens, the jobs' service account keys (none since 2026-11-30: the jobs sign in with workload identity, 12.2 control 8). Threats: outsiders reading or changing household data; a guessed or leaked invite code; a removed member keeping access; a lost or shared phone; leaked secrets; abuse of the free quota; malicious recipe pages.

**12.2 Controls (MUST unless marked SHOULD)**

1. Firestore Security Rules enforce all authorization and deny by default (12.3). The client is never trusted. The jobs write with the Admin SDK, which skips the rules, so they make the rules' checks themselves: the reminder job sends only to members (control 5), and after v1 (2026-11-25, S5) a restore writes only documents whose shape the rules would accept (13.4).
2. Firebase Auth with email and password, minimum 8 characters; keep email enumeration protection enabled in the console. The sign-up limit per IP stays Firebase's default of 100 new accounts an hour: S6 (2026-11-25) planned 10, but the console only lowers it temporarily, for up to 7 days (DECISIONS 2026-11-26). After v1 (2026-11-25, S5) the Android app removes Firebase Auth's two exported activities from its merged manifest (`tools:node="remove"`): `RecaptchaActivity` is opened only by phone-number sign-in and `GenericIdpActivity` only by `OAuthProvider`, which the app doesn't use (checked in the firebase-auth 25.0.0 classes; DECISIONS 2026-11-25). `ExportedComponentsTest` checks that the merged manifest exports nothing without a permission but `MainActivity`; a Firebase update that brings a new exported component fails it.
3. Every household path checks membership in the rules; owner-only actions check the owner role.
4. Invite codes: 10 characters (50 bits) from a cryptographically secure generator, readable only by exact `get` (no listing). The owner can rotate instantly (after v1, 2026-11-13, there is no pause, R12). A leaked code only lets a stranger send a join request; nobody enters the household until the owner approves, and rotate and remove exist as further controls. After v1 (2026-11-25, S5) Remove member also rotates the code, in the same batch, since the removed person knows it (owner's choice; 5.1).
5. Removed or departed members lose access at once (rules re-check membership on every request) and the app clears the local cache. After v1 the reminder job, which reads with the Admin SDK and so skips the rules, also sends a household's digest only to users it lists as members, and clears a removed member's household pointer as their app would (10.3).
6. On sign-out or account switch call `terminate()` then `clearPersistence()` so another person on the same phone cannot see cached data. Sign-out and account deletion must finish even when the screen that started them closes (after v1: they run in the application scope, and instrumented tests sign out and delete an account through Settings, then check the cache and the server). After v1 (2026-11-08) clearing local data, on sign-out, account deletion and leaving or losing a household, also clears the sync log (9.8, whose keys name the household's collections) on both apps, and on Android the built-in browser's cookies, site storage, saved HTTP sign-ins and cache, and Coil's memory and disk caches of recipe photos (`DeviceCaches`). The web app also deletes its push token (10.2, 18.4). What stays on the phone is listed in PRIVACY.md. After v1 (2026-11-25, S5) a locked phone that hides sensitive notifications shows no food or meal names from a digest (10.3, 18.4).
7. TLS only. No cleartext traffic in the app (Android `usesCleartextTraffic=false` in the manifest).
8. No secrets in the app (Firebase configuration values are identifiers, not secrets). The service account keys existed only as GitHub Actions secrets, and after v1 not at all: since 2026-11-26 (S6) the jobs sign in with Workload Identity Federation, and the keys were deleted on 2026-11-30: each job (reminders in each project, the export, the restore) has its own service account, the export's read-only; a pool in `spoilnot-prod` trusts GitHub's OIDC tokens only for this repository (by its numeric ID and its owner's) and `main`, and each account only that workflow's runs. The workflows use workload identity when the job's repository variables are set and otherwise a key, kept on one line so GitHub masks it as one value, and never pass a key to a job set up for workload identity (RUNBOOK, How the jobs get their keys). gitleaks allows only the Google API key in the Firebase configuration files (both rules that match it, the generic one only when the secret is such a key), not the whole files, and runs a pinned version (DECISIONS 2026-11-25). `.gitignore` covers `*.jks`, `keystore.properties`, `local.properties`, `service-account*.json` and `.env*`. Enable GitHub secret scanning and push protection. After v1 (2026-11-10) the reminder, export and restore jobs declare a GitHub environment `production`, with no required reviewers so scheduled runs start on their own. Since 2026-11-22 their secrets (both service account keys and `EXPORT_ENCRYPTION_KEY`) are repository secrets and the environment holds none and has no branch rule (owner's choice, DECISIONS 2026-11-22): only the owner can push branches or start workflows, and workflows run for pull requests from forks get no secrets. In each job, `npm ci --ignore-scripts` and the build run in a step without secrets, and only the step that runs the job gets a key (RUNBOOK, How the jobs get their keys). Since 2026-11-22 a fine-grained GitHub token (this repository only, Actions: read and write) is kept outside GitHub, as a script property of the owner's Apps Script trigger that starts the reminder job on time (10.4). It can start any workflow but cannot approve deployments, so the restore declares a `restore` environment whose required reviewer is the owner, and every restore run waits for that approval.
9. Supply chain: Dependabot or Renovate for Gradle, npm and GitHub Actions; pin Actions to major versions or commit hashes. After v1 (2026-11-10): Actions are pinned to full commit SHAs with the version in a comment; Dependabot covers every npm project, `tools/themes` included; CI and the jobs install npm packages with `--ignore-scripts`; a transitive library with a known advisory is raised with a Gradle constraint until its parent brings the fixed version (Guava, through Firestore). Gradle dependency verification is not used (DECISIONS 2026-11-10). After v1 (2026-11-14): an npm package with an advisory that no parent release fixes is raised with an npm `overrides` entry, each one in DECISIONS with when to remove it: `@grpc/grpc-js` (pinned by the Firebase web SDK) in `web/` and `firebase/`, glob inside the Firebase CLI, and glob and minimatch inside the web build tools; all four npm projects pass `npm audit` (the web build since 2026-11-25, when the audit stopped listing its deepmerge; `firebase/` again since 2026-12-22, when Firebase CLI 16 brought `tar` 8; DECISIONS 2026-11-14, 2026-11-25, 2026-12-22). `error_prone_annotations` has a Gradle constraint too, so the instrumented tests resolve after Firestore 27.2 (DECISIONS 2026-11-14). After v1 (2026-11-22): CI's web job runs in Playwright's container image, pinned by tag and digest (`mcr.microsoft.com/playwright:v1.65.1-resolute@sha256:…`); Dependabot doesn't update images, so it is raised by hand with `@playwright/test` (RUNBOOK, Dependency updates), and the job warns when the two differ. The `changes` job that picks CI's jobs is plain shell, not a third-party action. After v1 (2026-11-22): the repository's Actions settings allow only GitHub's own actions plus `gradle/actions/setup-gradle` and `gitleaks/gitleaks-action` (not Marketplace "verified creators"), and require every action to be pinned to a full-length commit SHA; a new outside action is added to that list (RUNBOOK, Dependency updates). After v1 (2026-11-25, S6): workload identity needs no outside action, since the job writes Google's credential file itself; the jobs' install steps can't ask for an OIDC token; the repository's scripts install with `--ignore-scripts`, and so does npm on the owner's Mac, where the deploy and release scripts run (RUNBOOK, npm on the owner's Mac).
10. SHOULD (M7): Firebase App Check with the Play Integrity provider; start in monitor mode and enforce on Firestore only after all family devices pass. Distribution outside Google Play needs the matching Play Integrity settings (see the Firebase App Check Android docs). Use the debug provider for emulators and CI. Setting up the Play Integrity provider may require linking the project through a Google Play Console account, which has a one-time fee; check this at M7, and skip App Check if it would need a paid account, because it is optional.
11. Privacy: collect only email, display name, household data, device tokens and time zone. No analytics, no ads, no third-party SDKs besides Firebase. Provide in-app Delete account and Export data. Crashlytics is optional and carries no personal data. Add a one-page `docs/PRIVACY.md` listing exactly these data. After v1 (2026-11-12): crash reports stay on by default, with the opt-out in Settings, and prod builds turn Firebase Sessions off (`firebase_sessions_enabled=false` in `src/prod`), so nothing is sent at app start; release builds drop verbose, debug and info calls to the system log, the libraries' included (R8 `-assumenosideeffects` in `proguard-rules.pro`), keeping warnings and errors; the invite code goes to the clipboard marked sensitive, labeled "Invite code" (`sensitiveClip`); PRIVACY.md lists every kind of data both apps, the reminder job and the backups keep, the Firebase installation ID included, and what is left after Delete account.
12. Web view hardening as in 11.6.

**12.3 Firestore Security Rules: reference draft.** This is a starting point; the tests in 12.4 define correctness. After v1 the deployed rules also cover `meals` (5.9): members read and write; the date must be YYYY-MM-DD, the slot breakfast, lunch or dinner, the title, servings (or null), cooks and note within 8.1's limits; tombstones as elsewhere; `cookedAt` and `cookedBy` are both null, set together by the writer at server time, or left as they were (so another member can still change a meal someone cooked). Limits to respect: at most 10 `exists`, `get` and `getAfter` calls per request (20 for batched writes), and each lookup is billed as a read.

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    function signedIn() { return request.auth != null; }
    function me() { return request.auth.uid; }
    function hhPath(hid) { return /databases/$(database)/documents/households/$(hid); }
    function memberPath(hid, u) { return /databases/$(database)/documents/households/$(hid)/members/$(u); }
    function requestPath(hid, u) { return /databases/$(database)/documents/households/$(hid)/joinRequests/$(u); }
    function isMember(hid) { return signedIn() && exists(memberPath(hid, me())); }
    function isOwner(hid) {
      return isMember(hid) && get(memberPath(hid, me())).data.role == 'owner';
    }
    function s(v, lo, hi) { return v is string && v.size() >= lo && v.size() <= hi; }
    function onlyChanges(keys) {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly(keys);
    }
    function stamped() {
      return request.resource.data.updatedBy == me()
          && request.resource.data.updatedAt == request.time;
    }
    function codeOk(c) { return c.matches('^[A-HJ-NP-Z2-9]{10}$'); }

    match /config/{doc} {
      allow read: if signedIn();
      allow write: if false;
    }

    match /users/{uid} {
      allow read, delete: if signedIn() && me() == uid;
      allow create: if signedIn() && me() == uid
        && request.resource.data.keys().hasOnly(['displayName', 'householdId', 'timezone',
             'locale', 'units', 'notificationPrefs', 'createdAt', 'updatedAt'])
        && s(request.resource.data.displayName, 1, 40)
        && request.resource.data.householdId == null;
      allow update: if signedIn() && me() == uid
        && onlyChanges(['displayName', 'householdId', 'timezone', 'locale', 'units',
             'notificationPrefs', 'updatedAt'])
        && s(request.resource.data.displayName, 1, 40)
        && (request.resource.data.householdId == null
            || existsAfter(memberPath(request.resource.data.householdId, me())));
      match /devices/{id} {
        allow read, delete: if signedIn() && me() == uid;
        allow create, update: if signedIn() && me() == uid
          && s(request.resource.data.token, 20, 4096)
          && request.resource.data.platform in ['android', 'web'];
      }
    }

    match /inviteCodes/{code} {
      allow get: if signedIn() && codeOk(code);
      allow list: if false;
      allow create: if signedIn() && codeOk(code)
        && request.resource.data.keys().hasOnly(['householdId', 'householdName', 'active', 'createdBy', 'createdAt'])
        && request.resource.data.createdBy == me()
        && getAfter(hhPath(request.resource.data.householdId)).data.ownerUid == me();
      allow update: if isOwner(resource.data.householdId)
        && onlyChanges(['active', 'householdName']);
      allow delete: if isOwner(resource.data.householdId);
    }

    match /households/{hid} {
      allow read: if isMember(hid);
      allow create: if signedIn() && request.resource.data.ownerUid == me()
        && s(request.resource.data.name, 1, 60)
        && request.resource.data.keys().hasOnly(['name', 'ownerUid', 'inviteCode', 'schemaVersion', 'createdAt', 'updatedAt']);
      allow update: if isOwner(hid) && s(request.resource.data.name, 1, 60) && (
           onlyChanges(['name', 'inviteCode', 'updatedAt'])
        || (onlyChanges(['ownerUid', 'updatedAt'])                       // ownership transfer
            && getAfter(memberPath(hid, request.resource.data.ownerUid)).data.role == 'owner'));
      allow delete: if isOwner(hid);

      match /members/{uid} {
        allow read: if isMember(hid);
        allow create: if signedIn()
          && request.resource.data.keys().hasOnly(['role', 'displayName', 'joinedAt'])
          && s(request.resource.data.displayName, 1, 40)
          && (
            // the creator becomes the owner (same batch as the household)
            (me() == uid && request.resource.data.role == 'owner'
              && getAfter(hhPath(hid)).data.ownerUid == me())
            // the owner approves a join request (same batch that sets it to approved)
            || (isOwner(hid) && me() != uid && request.resource.data.role == 'member'
              && get(requestPath(hid, uid)).data.status == 'pending'
              && getAfter(requestPath(hid, uid)).data.status == 'approved'
              && get(requestPath(hid, uid)).data.displayName == request.resource.data.displayName));
        allow update: if signedIn() && (
             (me() == uid && onlyChanges(['displayName']) && s(request.resource.data.displayName, 1, 40))
          || (me() == uid && onlyChanges(['atStore']) && atStoreOk(request.resource.data))   // after v1, 20.16
          || (isOwner(hid) && onlyChanges(['role'])                        // ownership transfer only
              && (request.resource.data.role == 'owner') == (getAfter(hhPath(hid)).data.ownerUid == uid)));
        allow delete: if signedIn() && (
             (me() == uid && resource.data.role == 'member')
          || (isOwner(hid) && me() != uid)
          || (me() == uid && isOwner(hid) && !existsAfter(hhPath(hid))));   // owner deleting the household
      }

      match /joinRequests/{uid} {
        allow read: if signedIn() && (me() == uid || isOwner(hid));
        allow create: if signedIn() && me() == uid
          && !exists(memberPath(hid, me()))
          && request.resource.data.keys().hasOnly(['displayName', 'joinCode', 'status', 'requestedAt', 'emailMasked'])
          && emailMaskedOk(request.resource.data)   // after v1: absent, or the sign-in's email masked
          && s(request.resource.data.displayName, 1, 40)
          && request.resource.data.status == 'pending'
          && request.resource.data.requestedAt == request.time
          && get(/databases/$(database)/documents/inviteCodes/$(request.resource.data.joinCode)).data.householdId == hid
          && get(/databases/$(database)/documents/inviteCodes/$(request.resource.data.joinCode)).data.active == true;
        allow update: if isOwner(hid) && onlyChanges(['status'])
          && request.resource.data.status in ['approved', 'declined'];
        allow delete: if signedIn() && (me() == uid || isOwner(hid));
      }

      match /products/{id} {
        allow read, delete: if isMember(hid);
        allow create, update: if isMember(hid) && stamped()
          && s(request.resource.data.name, 1, 80)
          && (request.resource.data.minQuantity == null || request.resource.data.minQuantity is number);
      }
      match /stock/{id} {
        allow read, delete: if isMember(hid);
        allow create, update: if isMember(hid) && stamped()
          && request.resource.data.quantity is number && request.resource.data.quantity >= 0
          && (request.resource.data.expiryDate == null
              || request.resource.data.expiryDate.matches('^[0-9]{4}-[0-9]{2}-[0-9]{2}$'))
          && request.resource.data.location in ['fridge', 'freezer', 'pantry', 'other']
          && request.resource.data.dateType in ['use_by', 'best_before'];
      }
      match /groceryLists/{listId} {
        allow read, create, update, delete: if isMember(hid);
        match /items/{itemId} {
          allow read, delete: if isMember(hid);
          allow create, update: if isMember(hid) && stamped() && s(request.resource.data.name, 1, 80);
        }
      }
      match /recipes/{id} {
        allow read, delete: if isMember(hid);
        allow create, update: if isMember(hid) && stamped() && s(request.resource.data.title, 1, 200)
          && request.resource.data.ingredients.size() <= 100
          && request.resource.data.steps.size() <= 100;
      }
      match /activity/{id} {
        allow read: if isMember(hid);
        allow create: if isMember(hid) && request.resource.data.actorUid == me()
          && request.resource.data.createdAt == request.time;
        allow delete: if isOwner(hid);   // household deletion; routine pruning uses the Admin SDK
      }
      match /stats/{month} {             // after v1 (5.7); see firebase/firestore.rules for the full checks
        allow read: if isMember(hid);
        allow create, update: if isMember(hid) && stamped()      // yyyy-MM ids, known fields, whole counts >= 0
          && month.matches('^[0-9]{4}-(0[1-9]|1[0-2])$');
        allow delete: if isOwner(hid);   // household deletion only
      }
    }
  }
}
```

Notes on the draft: after v1 the deployed rules (`firebase/firestore.rules`) also check tombstones (`deletedAt`, 9.8) on products, stock, items and recipes, recipe names on products (`aliases`, at most 30) and on items (`aliasOf`), opened batches (`openedOn`, a date) and products (`openedShelfLifeDays`, 1 to 365), a list's `aisleOrder` (at most 30), and the Insights `stats` documents (5.7). The reminder job uses the Admin SDK, which bypasses rules. The household creation batch (household, owner member, invite code, user profile update) relies on `getAfter` and `existsAfter`. Always write `expiryDate` explicitly (null when there is none), because the stock rule reads it. To delete a household, the owner deletes every subcollection first, then the owner's own member document and the household document in the same batch. After v1 (2026-11-08) the rules also list each collection's allowed fields and sizes and check who wrote a document (8.1), let members delete only by tombstone, let Insights counts move by one per write and require an ownership transfer to demote the old owner (8.5); each needs one `getAfter` at most, and a stats write evaluates only the day that changed, to stay under the 1,000 expressions a request may evaluate. After v1 (2026-11-09) an item update may not write a second `deletedAt`, a meal's `cookedAt` is set only where it is null, and an item create needs `existsAfter` on its list (8.5 invariant 10). After v1 (2026-12-23) a store may have a `name` of up to 60 characters, and a member may write their own `atStore` and nothing else in that write: null, or a map of exactly `listId`, a list that exists in the household (one `exists`), and `since`, the time of the write.

Joining takes two steps: the person creates a join request with a valid code, then the owner approves it in one batch that sets the request to approved and creates the member document (the rules accept a member document for someone else only in that case). Declining sets the request to declined; the person's app shows the result and deletes the request.

**12.4 Rules test matrix (MUST).** Use the emulator and `@firebase/rules-unit-testing`; run it in CI.

| Actor | Action | Expected |
| --- | --- | --- |
| Signed out | Any read or write | Denied |
| Non-member | Read any household document | Denied |
| Non-member with an active code | Create own join request with that code | Allowed |
| Same user | Wrong or paused code, someone else's uid, or a status other than pending | Denied |
| Requester | Join request with `emailMasked` equal to their sign-in's email masked (after v1), or without it (older builds) | Allowed |
| Requester | Join request with someone else's masked email, a full email, another domain, or an email without one in the sign-in (after v1) | Denied |
| Non-member | Create own member document directly, skipping approval | Denied |
| Requester | Read own join request | Allowed |
| Another non-member | Read someone else's join request | Denied |
| Requester | Change own request to approved | Denied |
| Owner | Approve a request in one batch (request set to approved plus member created) | Allowed |
| Owner | Create a member without an approved request | Denied |
| Owner | Decline a request | Allowed |
| Member (not owner) | Approve or decline a request | Denied |
| Member | Read and write products, stock, lists, recipes | Allowed |
| Member | Invalid quantity, date format or location, or `updatedBy` not self | Denied |
| Member (not owner) | Delete own membership | Allowed |
| Member | Delete another member, or promote self | Denied |
| Member | Update the household or the invite code | Denied |
| Owner | Remove a member, rename, pause or rotate the code | Allowed |
| Owner | Change `ownerUid` in a plain update | Denied |
| Owner | Transfer ownership to a member in one batch | Allowed |
| Owner | Delete the household and all subcollections | Allowed |
| Anyone | List `inviteCodes`, or get a malformed code | Denied |
| User A | Read user B's profile or devices | Denied |
| Client | Write `lastDigestDate`, `lastExpiredThrough`, `digestAttempts` or (after v1) `nextDigestAt` | Denied |
| Removed member | Any household read | Denied immediately |
| New user | Create household batch (household, owner member, code, own profile update) | Allowed |
| Owner | Transfer ownership without demoting themselves in the same batch (after v1) | Denied |
| Member | Delete a product, batch, item, recipe or meal outright instead of by tombstone (after v1) | Denied |
| Member | Delete a list's items in the batch that deletes the list, or after it (after v1) | Allowed |
| Member | Set an Insights count to any value, or move it by more than one in a write (after v1) | Denied |
| Member | Write a field the apps do not write, or text, lists or numbers beyond 8.1's limits (after v1) | Denied |
| Member | Say they are at the store of one of the household's lists, renew it or clear it (after v1) | Allowed |
| Member or owner | Write or clear someone else's `atStore` (after v1) | Denied |
| Member | `atStore` with another field (a position, a name), a list that doesn't exist, or a `since` that isn't the server's time; or changed together with the name or role (after v1) | Denied |
| Requester or owner | Create a member who is already at a store (after v1) | Denied |
| Non-member, requester or removed member | Read who is at a store (after v1) | Denied |
| Member | Name a store with 60 characters (after v1) | Allowed; 61 denied |
| Member | Name someone else as `createdBy` or `checkedBy`, or log an event of an unknown type or with a name over 40 characters (after v1) | Denied |

**12.5 If you ever publish on Google Play.** Add a privacy policy URL, the Data safety form, a web link for account deletion, App Check enforcement, and a fresh review of the free-quota math.

## 13. Quality, CI and release

**13.1 Testing (MUST)**

- **Unit (pure Kotlin, JVM):** status calculation, restock engine, shelf-life learning, ingredient parser, JSON-LD extractor against fixtures, ISO duration parser, invite-code generator and formatter (JUnit, MockK, Turbine for Flows; after v1 hand-written fakes and `kotlinx-coroutines-test`, 7.3). Reminder job: digest builder and time logic (Node tests).
- **Rules tests (emulator):** the matrix in 12.4.
- **Compose UI and screenshot tests:** pantry row, status chip, add-item sheet, grocery list, recipe card; light and dark; font scale 1.0 and 2.0. After v1 (2026-11-13, review CODE-07) every screen and sheet has one at 1.0 and 2.0, light and dark, except the in-app browser's page (a WebView; its bars are covered), sheets and dialogs captured with their own window; the references are committed in `app/src/test/screenshots` at half the device's pixels and compared on the Mac with `./gradlew verifyRoborazziDevDebug` (CLAUDE.md's finishing checks), not in CI, as the web's are. Text that changes with a release or the calendar is fixed in the test, not taken from the build (2026-11-14: About's version line, "1.0.0-beta.9-dev (build 10)" as recorded), so a release leaves the references matching.
- **Instrumented tests (`androidTest` with the Compose test rule and the Firebase emulators):** sign up, create a household, a second user requests to join with the code and the owner approves, add a pantry item, low-stock auto-add, propagation between two clients, an offline write followed by reconnect. After v1: two-phone tests give each simulated phone its own FirebaseApp (`TestPhone`) and release it after each test (listeners stopped, Firestore terminated and its cache deleted; the app is kept, since deleting it breaks Auth's emulator setup for the next one), because every Firestore holds Android network callbacks until it is terminated and an app may hold only about 100; `TestPhoneTest` checks that closing phones gives them back. A test that reads on a phone right after it loses its household first waits for that phone's local data reset (`awaitLocalDataCleared`). Hilt tests leave no session behind either: the application scope is replaced in tests (`TestCoroutinesModule`) and `HiltTestRunner` adds a listener (`ReleaseAppScopes`) that cancels it after every test, since each test gets a new graph whose `SessionManager` otherwise keeps watching the shared default Auth and Firestore and can clear local data under a later test; `AppScopeReleaseTest` checks that a test finds the previous one's scope cancelled. Tests that need the internet or seed benchmark data run only when asked (`@LiveTest` with `live=true`, `@PerfTest` with `perf=true`): `HiltTestRunner` leaves them out of every other run (`notAnnotation`) instead of letting them skip, which the report counted as failures (2026-11-13, review BASE-02); `OptInTestsTest` checks it. After v1 (2026-11-21, review CODE-08) a third kind runs only when asked: a DESIGN acceptance time that only a quiet device can hold (`@TimingTest` with `timing=true`), so far `SharePreviewTimingTest`, M5's share to preview in under 5 s, activity start included (the median of three); the default run keeps `RecipeUiTest`'s 5 s from the activity resuming and 60 s for the whole share. The same review added `GroceryFlowTest` (two phones: quick add with its amount and aisle, Already on the list and Increase, checking off with who checked it, Delete and Clear checked with their Undo, the store order one phone learns sorting the other's aisles, and Add to pantry with its Undo) and `ClearHouseholdDataUiTest` (the owner's two steps from Settings, Cancel and a wrong password clearing nothing, the right one emptying a member's pantry; a member not offered it). A test that taps after typing first closes the keyboard and waits until the control it taps has stopped moving (`closeKeyboard` in `KeyboardSupport.kt`): the keyboard slides the screen while it opens (`imePadding`, resized dialogs), and a tap in that moment does nothing, which is how `JoinAndSignOutUiTest` lost its Continue tap under a full run's load.
- **Manual QA script per milestone:** physical devices (two different brands if possible), offline mode, time zone change, a DST day, notification permission denied, battery saver, 200% font.
- **Performance budgets:** cold start under 2.5 s on a mid-range Android phone, 60 fps scrolling with 500 batches, initial household sync under 2 s on 4G. After v1 (2026-11-13, review PERF-05): a cold start ends when Home shows its cards, not at its first frame (the loading skeleton). Home reports itself drawn then (`ReportDrawnWhen`), so Android records the time to full display and `StartupBenchmark`'s `timeToFullDisplayMs` measures the budget. The first-sync budget stays as it is until the owner measures it on a phone on 4G (QA.md 4); the emulator, with no network delay, can only give a lower bound.
- **Baseline profile:** release builds ship a baseline profile (`app/src/main/baselineProfiles/baseline-prof.txt`) so start-up and the first scroll run precompiled code; `androidx.profileinstaller` installs it on phones that get the APK outside Google Play, where Android compiles it during the next idle maintenance. The `benchmark` module generates it (`BaselineProfileGenerator`) and measures cold start and the first Pantry scroll with and without it (`StartupBenchmark`, `PantryScrollBenchmark`) against the dev benchmark build and the emulators. Regenerate it with `./scripts/baseline-profile.sh` after large UI changes and library updates (docs/RUNBOOK.md). After v1 (2026-11-13, reviews PERF-01, PERF-06, BASE-08): benchmarks and the profile run on one setup, a headless emulator on the Mac's GPU (RUNBOOK "Benchmark setup"); the script refuses software rendering and warns when macOS throttles the emulator. Every step of the profile journey checks that it opened what it should and fails the run otherwise (the benchmark build shows the screens' test tags to UI Automator as resource ids), so a renamed button can't drop a screen from the profile unnoticed. A hand-kept rules file next to the generated one (`crash-reports-prof.txt`) keeps the crash-report and Firebase Sessions code that builds on real Firebase run at every start but the emulator builds don't. After the new look (19.13; after v1, 2026-11-17) the profile was regenerated (17,651 rules after the Pantry search fix below, 17,691 with the stretch warm-up on 2026-11-23, 17,789 with Compose 1.13 on 2026-11-24, 17,652 after the December library updates on 2026-12-08; the app's own 1,913 → 2,236, with the new design system pieces, Your kitchen, Groceries, Recipes and the sign-in screens); its journey opens Your kitchen from Home's card by its test tag, since the card has had no "See your kitchen" label since step 2. Measured as before, medians of 10 cold starts: to Home's cards 757 ms with the profile and 881 ms without (2026-11-13: 710 ms), the first frame 359 and 388 ms (358 ms); the first Pantry scroll P50 4.8, P90 6.2, P99 8.0 ms with no janky frames and 96 frames an iteration, so the short flings and 21 ms P99 of 2026-11-13 are gone.
- **Frames on every screen** (after v1, 2026-11-17; RUNBOOK "Baseline profile", `--jank`): `JankBenchmark` keeps review 08's scenarios (review 08, B23, B24): the first and steady scrolls of every tab, Your kitchen opened while its charts grow, every tab twice, Add item and Plan's add sheet opened, dragged and closed, and typing "item 12" in Pantry's search and Groceries' quick add (which capitalizes words, DESIGN 8.1, so the check expects "Item 12" there), all with the profile, on the perf household that `PantryScrollPerfTest` seeds (500 batches, 150 grocery items, 40 recipes without photos, three weeks of meals, six months of counts). The emulator drifts between sessions: on 2026-11-17 the build from before the look (`98eb650`) was three to four times as janky with the keyboard up as review 08 measured on 2026-11-02, so a number that moves is checked against the previous build run the same day (an A/B), not against an older table. Frame CPU time P50 / P90 / P99 in ms, then the share of janky frames (`frameOverrunMs` above 0) over five iterations:

  | Scenario | Review 08 (`0334b6a`, 2026-11-02) | Before the look (`98eb650`), 2026-11-17 | New look, 2026-11-17 |
  | --- | --- | --- | --- |
  | Pantry, steady scroll | 4.0 / 5.4 / 7.4, 0.0% | — | 4.8 / 6.5 / 8.1, 0.0% |
  | Groceries, first scroll (150 items) | 4.1 / 5.7 / 7.5, 0.0% | — | 4.8 / 6.9 / 9.9, 0.0% |
  | Groceries, steady scroll | 4.0 / 5.5 / 7.5, 0.0% | — | 4.8 / 6.6 / 9.1, 0.0% |
  | Recipes, first scroll (review 08 with 20 photos, now none) | 3.9 / 6.2 / 9.6, 0.8% | — | 4.8 / 7.1 / 12.3, 0.8% |
  | Recipes, steady scroll | 3.8 / 5.7 / 9.7, 0.3% | — | 4.5 / 6.7 / 8.7, 0.0% |
  | Plan, first scroll | 3.6 / 5.4 / 7.5, 0.0% | 4.6 / 6.6 / 10.3, 1.0% | 4.4 / 6.7 / 21.9, 7.2% (20.3% in a second run); with the stretch warm-up (2026-11-23, below): 4.1 / 7.0 / 11.6, 7.1%, against 4.5–4.9 / 7.4–13.6 / 20.4–24.8, 6.3–17.4% for `main` the same day |
  | Home, first scroll | 3.6 / 6.2 / 25.7, 3.4% | — | 4.9 / 8.0 / 25.9, 2.6% |
  | Your kitchen: open, charts grow, fling, back | 11.6 / 19.4 / 26.3, 49.4% | — | 8.1 / 19.8 / 24.5, 46.8% |
  | Every tab twice | 3.6 / 15.6 / 20.2, 12.5% of 1,275 frames | 4.0 / 17.1 / 20.7, 15.0% of 1,331 | 4.5 / 17.8 / 22.2, 18.1% of 1,047 |
  | Add item: open, keyboard, drag, close | 4.0 / 8.4 / 21.4, 5.9% | 4.8 / 11.1 / 28.9, 12.1% | 5.1 / 15.2 / 23.1, 14.5% |
  | Plan's add sheet: open, drag, close | 3.5 / 16.7 / 20.3, 12.5% | — | 4.0 / 8.9 / 19.5, 6.1% |
  | Typing in Pantry's search | 3.9 / 16.2 / 19.7, 17.8% | 17.6 / 19.8 / 28.0, 64.9%, 36 frames an iteration | 18.7 / 32.6 / 34.8, 89.1%, 97 frames; with the fix below (two runs against two without it, alternating): 8.6–9.6 / 18.6–18.7 / 23–26, 23–31%, 54–56 frames, against 94–95% and 96 frames |
  | Typing in Groceries' quick add | 7.7 / 18.8 / 34.7, 26.9% | 10.9 / 20.3 / 33.0, 35.6% | 5.1 / 12.4 / 24.6, 13.0%; 2026-11-25, with the check expecting "Item 12" (failed every run from #142 until then): 5.9 / 16.2 / 22.2, 13.8%, 130 frames |

  What the A/B says. Scrolling stays smooth everywhere but Plan. **Groceries' quick add** is about three times less janky than before (B23's suggestions off the main thread), and Plan's add sheet half as janky. **Tab switches** have as many late frames as before (about 190 against 200: each tab is composed for the first time inside the fade), in a fade 100 ms shorter, so their share went up; the late frames come from that first composition (B24's single fade removed the slide, not them). **Your kitchen** draws its first frame faster (P50 11.6 → 8.1 ms, B24) but still misses the deadline on about half its frames while the charts grow. **Pantry's search** with the keyboard up is slow on this emulator for both builds (each frame waits for a buffer, `dequeueBuffer`, while the compositor draws the keyboard), and the new look drew on every vsync while typing. Composition tracing showed why: the rows on screen faded and slid at every letter (the first letter also leaves the default view, so every row got a new key), and rows that a wider search brought back were highlighted for 1.5 s as if another phone had changed them, a bug since the highlight came in. Fixed the same day (6.4): typing draws 54–56 frames an iteration instead of 96, 23–31% of them janky instead of 94–95%, under the 65% of the build before the look; Pantry's steady scroll is unchanged (P99 7.6 ms, no janky frames). **Plan's first scroll** compiled two GPU shaders on the RenderThread (8–11 ms each); Macrobenchmark clears the shader cache before every iteration, and a phone keeps compiled shaders on disk, so people saw it only on the first scroll after an install or update. Fixed on 2026-11-23, next paragraph.

  **Stretch overscroll warm-up** (after v1, 2026-11-23). The traces (RUNBOOK "What a late frame did") put both compiles in the first frame that draws `drawLayer [AndroidEdgeEffectOverscrollEffect]`: from Android 12 a list pulled past its end is drawn into an offscreen layer (the first program) and the layer onto the screen with the stretch shader (the second). Plan's week is short enough for the benchmark's first flings to reach its end, so most iterations stretched and compiled; the look itself draws nothing new there, and every list stretches the same way at its end. `StretchOverscrollWarmUp` (`core/designsystem/motion`) compiles both while nothing moves: ½ s after the start-up screen reports itself drawn it pulls a one-row `LazyColumn` (a group row with a tinted +) through Compose's own overscroll effect for two frames, then leaves the composition. It lies under the tab bar, which draws over it, so nothing shows (screenshots of the bar while it was held stretched for 300 frames match pixel for pixel), and it has no semantics. It must be under an opaque surface smaller than the screen and as wide as the lists: Skia drops whatever a frame drew before a full-screen opaque fill, and a narrower list draws its layer anti-aliased, with other programs (DECISIONS). Measured the same day, alternating with `main` (`c174648`), headless on the Mac's GPU, on battery, five iterations a run:

  | Scenario | `main` | With the warm-up |
  | --- | --- | --- |
  | Plan, first scroll, three runs each | 4.9 / 13.6 / 24.0, 16.3%; 4.7 / 9.8 / 24.8, 17.4%; 4.5 / 7.4 / 20.4, 6.3% | 4.9 / 7.3 / 18.4, 10.9%; 4.8 / 8.3 / 20.8, 7.9%; 5.1 / 8.2 / 20.7, 7.4%; with the new profile 4.1 / 7.0 / 11.6, 7.1% |
  | Plan, iterations that reached the end (stretched) | 12 of 15, each compiling 2 programs (12.8–20.1 ms together): 4.7 / 9.8 / 24.7, 14.6% | 9 of 20, none compiling: 4.3 / 7.0 / 11.5, 7.3% |
  | Plan, iterations that didn't | 4.7 / 8.0 / 19.9, 7.7% | 5.1 / 8.7 / 20.9, 9.4% |
  | Home, first scroll, with the new profile (before it) | 3.0%, 4.6% (4.1%, 5.1%, 5.1%) | 1.8%, 2.6% (5.2%, 6.7%, 6.2%) |
  | Every tab twice, with the new profile (before it) | 23.9%, 22.7%; P90 17.3, 15.2 ms (19.5%, 23.1%) | 22.4%, 18.9%; P90 12.0, 12.7 ms (26.1%, 22.9%) |
  | Cold start to Home's cards, median of 10, with the new profile (before it) | 916 ms (878, 888) | 890 ms (908, 885) |
  | First frame, median of 10, with the new profile (before it) | 430 ms (421, 397) | 426 ms (412, 417) |

  **After the redesign** (2026-12-23, Pixel_8 emulator, medians, with the new profile against none): cold start to Home's cards 746 ms (847), first frame 341 ms (398); the first Pantry scroll 3.8 / 4.7 / 6.0 ms, 0.2% late frames (4.1 / 5.6 / 7.6, 0.2%). `JankBenchmark` wasn't run again.

  How many iterations reach the end varies from run to run (the flings' length depends on the emulator), hence the split rows. The janky frames left in Plan's first scroll, as in the iterations that don't stretch, wait for a buffer (`dequeueBuffer`, `waitForBufferRelease`) while the emulator's compositor catches up; they are the same in both builds. Home's first scroll also stretches now and then (Home reaching its top); on `main` those iterations compiled one or two programs more, with the warm-up none. The baseline profile was regenerated for the warm-up and the changed tab bar (17,651 → 17,691 rules); before it, Home and tab switches ran that code unprofiled and were a little more janky (the numbers in brackets).

**13.2 CI** (GitHub Actions, `.github/workflows/ci.yml`). On pull requests and main, what is checked: the Android app's formatting, lint, unit and screenshot-rendering tests and builds (of the `dev` variants: with flavors there are no aggregate `lintDebug` or `testDebugUnitTest` tasks, DECISIONS 2026-10-15), the instrumented tests' and the `benchmark` module's compile; the rules tests against the emulator; the reminder job's type check, tests, build and its integration test against the emulator; and the web app's generated files, checks, unit tests and WebKit browser tests, also under the hosting headers. The commands are `ci.yml`'s and CLAUDE.md's finishing checks, which list the same; this section says what, not how. The benchmarks and the two-phone instrumented tests need an Android device and run on the Mac. Path filters, Gradle caching and a concurrency group keep the wait short (v1 also protected the 2,000 free private-repository minutes).

After v1 (2026-11-22, reviews EFF-08 and BASE-03; the repository is public, so minutes are free and the point is the wait):
- **Per-job path filters.** A first job, `changes`, compares the change with its base (the pull request's base, or the previous `main` for a push) and each job runs only when its files changed: Android on `app/`, `benchmark/`, `gradle/` and the Gradle files; the rules tests on `firebase/`; the reminder job on `backend/` and `firebase/` (its emulator); the web on `web/`, `firebase/` (hosting headers, emulator) and the Android strings, icons and theme its generated files come from. A change to `ci.yml`, a run started by hand, or a base that can't be fetched runs every job. A skipped job counts as passed; `main`'s ruleset requires no checks.
- **The web job** runs in Playwright's image, with WebKit and its system libraries already installed (12.2, control 9), instead of installing them on every run.
- **The Android job** also compiles the instrumented tests (`compileDevDebugAndroidTestKotlin`), which run only on the Mac; two broke unseen in B21.
- CLAUDE.md's finishing checks list everything CI runs (the reminder job's checks and integration test, `gen:check`, `e2e:preview`, the instrumented tests' compile), so a change can't pass the local list and fail CI.
- Job durations, the median of the last 15 successful pull request runs before the change, then this change's runs:

  | Job | Before (median, p90) | This change (its runs on `2a6f934` and `c3b217c`) |
  | --- | --- | --- |
  | `changes` | — | 4–6 s |
  | Android | 284 s, 362 s | 368 s and 524 s: it also compiles the instrumented tests, and this branch changed the dependency list, so its Gradle cache only partly matched main's (pull requests read the cache `main` writes) |
  | Web | 346 s, 416 s | 350 s and 348 s: pulling the image (29 s) costs what installing WebKit did (about 20 s plus setup) |
  | Rules tests | 46 s, 53 s | 50 s and 42 s |
  | Reminder job | 45 s, 53 s | 43 s and 55 s |
  | Waiting, first job to last | 374 s | 378 s and 535 s |

  So the image saves no time today. It stays because the browser and its system libraries no longer come from
  Ubuntu's mirrors on every run, and the job runs the browser Playwright tested with. The path filters are the gain:
  a web-only change runs about 360 job-seconds instead of 730 (no Android, rules or reminder job), an Android-only
  change skips the rules, reminder and web jobs, and a backend change skips Android and the web.

**13.3 Release and distribution**

- Version in `app/build.gradle.kts`: `versionName` (semantic version) and an incrementing `versionCode`; tag `v1.0.0`. After v1: betas 1.0.0-beta.1 to 1.0.0-beta.11, then 1.0.0 (build 13, 2026-11-21), the first release without a beta number, 1.1.0 (build 14, 2026-11-25), 1.1.1 (build 15, 2026-11-26) and 1.2.0 (build 16, 2026-12-05); later releases name their version (`--name`, RUNBOOK).
- **Signing:** create one upload keystore, keep it and `keystore.properties` out of the repository, and back the keystore up somewhere safe (if it is lost, testers must uninstall and reinstall).
- **Distribution:** Firebase App Distribution with tester emails (the human's choice; free). Collect each tester's email address for the invite; a Google account email is the safest choice.
- **Update gate:** on launch read `config/app.minSupportedBuild`; if the installed `versionCode` is lower, show a full-screen “Please update” with a link.
- **Runbook** (`docs/RUNBOOK.md`): rotate the service account key, regenerate an invite code by hand, check quota usage, re-enable the workflow, restore from an export.

**13.4 Backups.** Do not assume the free plan includes managed backups (verify in the Firebase console). v1 provides Settings > Export (JSON of products, stock, lists and recipes, without tombstones; after v1 also the Insights month documents, as an added `stats` array in format version 1, which the restore workflow also writes). In M7 the reminder job SHOULD also save a nightly JSON export per household as a private Actions artifact kept for 14 days. After v1 the repository is public, so the export is encrypted (AES-256 with a key-stretched passphrase in the `EXPORT_ENCRYPTION_KEY` secret) before it is uploaded, the restore workflow decrypts it, and workflow logs never contain user IDs, full household IDs or household contents (docs/RUNBOOK.md). Nor the service account key: the jobs count failed writes instead of throwing them and print errors as a fixed line with their code only (10.3). After v1 (2026-11-08) the reminder job also counts a failed household or user (`failures`) and logs it as `<step> failed: <code>`, without IDs, and the daily prune that keeps the retention in PRIVACY.md runs in the first run of each UTC day. After v1 both exports also include the planned meals (5.9) as an added `meals` array, which the restore workflow writes back. After v1 (2026-11-11) a restored document with a field of another type no longer blanks a screen: both apps read it with that field missing (8.6). After v1 (2026-11-25, S5) the restore checks every document before writing it, since the Admin SDK skips the rules and a Settings > Export file can be edited on a computer: its ID must be one path segment (a month for Insights counts), and its fields must be the ones the rules allow for that collection, with their types and sizes (`backend/reminder/src/shapes.ts`, which `shapes.test.ts` compares with `firestore.rules`). What the rules check against the writer or the stored document (who wrote it, when, how far a count moved) doesn't apply. A document that fails is skipped, as are the items of a list that fails; the others are written. The dry run and the apply print how many were skipped, by collection and field name, never a value, and an apply that skipped any ends with an error (RUNBOOK).

After v1 (2026-11-11):
- **Settings > Export reads from the server** (`Source.SERVER` on Android, `getDocsFromServer` on the web). Offline it says "You're offline" (a snackbar by the button) and saves nothing, instead of a file of whatever the phone had cached. On Android the system's Save dialog opens only once the data is read, so offline there is no empty file either.
- **Settings > Export also holds the person's own profile and the household's activity log** (the last 30 days, 10.3), as added `profile` and `activity` fields in format version 1. The nightly export leaves both out. The restore never writes them, nor the household or its members. Since 2026-12-23 all exports leave out which store a member is at (`atStore`, 20.16): it is a moment, not data to restore.
- **The restore stamps every document it writes** with `updatedAt` at the server's time of the restore and `updatedBy: 'restore'` (grocery lists take `updatedAt` only, the one stamp their rules allow). Every phone's changes-only listener (9.8) then shows the restore within a minute. Before, documents came back with their old `updatedAt`, older than a phone's cursor, and a phone could show the household empty until its next daily full read. Members edit restored documents as any other: every field the restore writes is in the rules' allow-lists, which a rules test checks.
- **The restore converts only the known timestamp fields** back to timestamps: `createdAt`, `updatedAt`, `deletedAt`, `checkedAt`, `cookedAt`, `joinedAt`, `requestedAt` and `exportedAt`. Other text stays text, even when it looks like a date-time (a note "2026-12-24T18:00:00Z"). Before, any such text became a timestamp, which the apps could not read.
- **The restore checks the target household first**, in the dry run too. It must exist, and its `ownerUid` must be the exported household's. A target with another owner, or an export without its household document, is refused (`different-owner`) unless the workflow's **different owner** input is ticked (`--different-owner`).
- **The export and restore workflows run their steps with `shell: bash`**, so a step fails when any command in a pipe fails (`pipefail`): an archive is never uploaded, or a restore started, from half a pipe.

## 14. Milestones for Claude Code

Each milestone ends with its acceptance checks passing and a short summary to the human before the next one starts.

**M0. Foundations**

- Android project (Kotlin, Jetpack Compose, Hilt) with `dev` and `prod` flavors, lint and formatting checks (Spotless with ktlint), theme tokens, a four-tab NavigationBar shell, string resources, Firebase projects and emulators wired, CI, a `docs/` folder with this document and `DECISIONS.md`, and `CLAUDE.md`.
- *Accept:* the app runs on an Android emulator in both flavors and shows four empty tabs in light and dark; CI is green; one command starts the emulators.

**M1. Accounts and households**

- Sign up, sign in, sign out, password reset, delete account; household gate; create, join request with the owner's approval (request, approve, decline, cancel), member list, invite card (copy, share, pause, rotate); leave, remove, transfer ownership, delete household; membership watcher; cache cleared on sign-out; Firestore rules and the full test matrix.
- *Accept:* two emulator users (A creates, B enters the code and waits, A approves, B is in); when A removes B, B is returned to the gate within 5 s; all rules tests pass.

**M2. Pantry**

- Products and stock batches, add and edit with merge, batch actions with Undo, status chips, filters, sort, search, grouping, product detail, shelf-life learning, offline behavior.
- *Accept:* 100 items added; statuses correct with a fixed clock; a second client sees edits in under 2 s; offline edits sync after reconnect; unit and Compose UI tests pass.

**M3. Grocery lists and restock**

- Lists and items, quick add, check-off, the In cart section, the Add to pantry flow, the restock engine, the Back in stock hint.
- *Accept:* all restock unit tests from 9.6 pass; integration test: dropping stock below the minimum on phone A creates exactly one item visible on phone B; deleting it does not recreate it; recovering and dropping again does.

**M4. Reminders**

- FCM setup, permission explanation, token registration, channel, deep link, notification settings, local test notification; the reminder job with tests and the GitHub workflow; written instructions for creating the service account.
- *Accept:* with a seeded household, the job (dry run, then live) delivers a correct digest to an Android phone with the app closed; time zone and DST tests pass; a second run on the same day sends nothing.

**M5. Recipes**

- Recipe box, manual create and edit, detail, servings scaling, cook mode, tags and favorites, the import service (JSON-LD, microdata, heuristics), paste link, the built-in browser with the detection bar, the Android share sheet, add ingredients to the grocery list with pantry hints.
- *Accept:* import works on 9 of the 10 sites listed in `docs/import-test-sites.md`; fixture tests pass; sharing a link from Chrome opens a preview in under 5 s.

**M6. Home, activity, polish and beta**

- Home dashboard, activity log, empty, error, offline and quota states, animations, an accessibility pass with TalkBack, dark-mode QA, a performance pass, icon and splash, complete settings, JSON export, `PRIVACY.md`, the Crashlytics toggle, a release build, and a beta to testers through Firebase App Distribution.
- *Accept:* the QA script passes on two physical Android devices and a small-screen emulator; the 13.1 budgets are met; testers can install and join the same household.

**M7. Hardening**

- App Check (monitor, then enforce), dependency automation, nightly export, the runbook, a security review against section 12, and a script that simulates 10 households against the emulator to check the quota math.
- *Accept:* enforcement is on without breaking family devices; rules tests are green; the section 12 checklist is signed off.

## 15. Risks and confirmed decisions

| Risk | Effect | Mitigation |
| --- | --- | --- |
| Free Firestore quota exceeded | Features stop for the day | Budget in 9.7, lazy listeners, usage checks, Blaze fallback with alerts |
| GitHub scheduled runs late or skipped | Late or missing digest | Stateless windows, catch-up until 22:00, failure notifications; after v1 an outside trigger starts the job on time, with the schedule as the backup (10.4; Plan B closed, Plan C kept, 10.6) |
| Recipe sites block fetches or lack structured data | Import fails | Web-view DOM extraction, manual fallback, regression list |
| Rules complexity | Security bugs | Emulator test matrix, review in M7 |
| Android battery management delays pushes | Late reminders | High-priority FCM, an in-app tip about battery settings; the digest repeats daily so a late one is still useful |
| Android toolchain and library churn (Gradle plugin, Kotlin, Compose, Firebase SDKs) | Build breaks | Version catalog with locked versions, Dependabot, deliberate upgrades |
| Wrong dates entered | False alarms | Easy edit, shelf-life prefill, Undo |
| No managed backups on the free plan | Data loss | JSON export, nightly artifact |
| Clock and time zone errors | Wrong stage shown | Date-only arithmetic, injected clock, DST tests |

**Decisions confirmed by the human**

1. Application ID: `com.parcha.spoilnot` (dev builds: `com.parcha.spoilnot.dev`).
2. Android distribution: Firebase App Distribution (free).
3. Joining a household needs the owner's approval; the code alone is not enough.
4. GitHub repository: private. The free plan includes private repositories and 2,000 Actions minutes per month. (After v1, public since 2026-10-20, section 2.)
5. Reminders: the server-sent daily digest from the small scheduled job (the default).

**Still to decide during setup (M0):** the Firestore region (choose the one closest to your household; it cannot be changed later) and whether new products default to metric or imperial units.

## 16. Roadmap after v1

- **Done after v1** (from the owner's order of October 18, 2026, and later requests; section 17 has each one's date): a baseline profile for a faster first start and scroll (13.1), waste statistics with charts on Home and an Insights screen (5.7), preset color themes (6.4), cheaper syncing that reads only what changed (9.8), "use it up" recipe suggestions (5.6), opened-package tracking (5.2), the app tour (5.8), the meal planner (5.9), the web app for iPhone (section 18; released October 31, 2026, at https://spoilnot-prod.web.app for testers after the owner's iPhone QA on https://spoilnot-dev.web.app), and the new look (section 19).
- **Dropped:** a push notification for the owner when someone asks to join (the owner decided it is not useful enough, October 18, 2026). After v1 (2026-11-10) the waiting screen tells the joiner so, and asks them to let the owner know. Also dropped after v1 (2026-11-13, review R12): Pause joining, since the owner approves every request and New code replaces a leaked code. Also permanently dropped (2026-12-15, owner's choice): all camera scanning (barcode scanning with Open Food Facts, on-device camera expiry-date reading, receipt scanning) and Android home-screen widgets (Jetpack Glance). Also permanently dropped (2026-12-18, owner's choice): import from Paprika export files, and email verification ("Verify your email" prompts/emails).
- **Later:** recipe photo upload (needs file storage).
- **Maybe:** Google sign-in (Credential Manager), multiple households, biometric app lock, push notifications for household activity (needs Cloud Functions on the Blaze plan), voice add.

## 17. Changes after v1

Every change after M7, newest last. Details and reasons are in `docs/DECISIONS.md`; the sections listed were updated.

| Date | Change | Sections |
| --- | --- | --- |
| 2026-10-18 | Beta feedback round 2 shipped in beta 2 (pantry rows per purchase, one Add and Edit form, Cooked category, half-drag form sheets) | 5.2, 6.5 (through DECISIONS) |
| 2026-10-18 | One-command beta releases (`scripts/release-beta.sh`) | 13.3, RUNBOOK |
| 2026-10-18 | New launcher icon "Fresh jar" (the owner's choice of three) | 6.4, DECISIONS |
| 2026-10-18 | Form sheets stop below the status bar (fixes endless shaking after a flick down) | 6.5, DECISIONS |
| 2026-10-18 | Beta 3 (1.0.0-beta.3, build 4) | 13.3 |
| 2026-10-18 | Insights: monthly counts of batches used up and thrown away, the Home card *Your kitchen this month* and the Insights screen with charts | 5.6, 5.7, 8.2, 9.7, 12.3, 13.4, RUNBOOK, QA, PRIVACY |
| 2026-10-18 | Preset color themes (Fiery Palette, Summer Fun, Enchanted Forest, Watermelon Sorbet, Contrast Pop) and the Colors picker, replacing the wallpaper switch | 5.6, 6.4, Appendix B, QA |
| 2026-10-18 | Changes-only listeners with tombstones: about 60% fewer reads (1,890 instead of 4,760 per household per day); the reminder job skips and purges tombstones; exports leave them out | 8.1, 8.5, 9.7, 9.8, 10.3, 12.3, 13.4, RUNBOOK, QA |
| 2026-10-18 | Baseline profile, macrobenchmarks and `scripts/baseline-profile.sh`. On the emulator: cold start median 457 → 419 ms; first Pantry scroll frame CPU time P90 8.2 → 6.5 ms, P99 13.3 → 10.4 ms | 13.1, 13.2, Appendix B, RUNBOOK |
| 2026-10-19 | Beta 4 (1.0.0-beta.4, build 5) with Insights, color themes, the baseline profile and changes-only listeners; rules deployed to both projects | 13.3, RUNBOOK |
| 2026-10-19 | Lint waits for Hilt code generation (fixes an intermittent local lint crash) | 13.2, DECISIONS |
| 2026-10-19 | Recipe ingredients go on the grocery list with shopping names, linked to the household's products, with shopping amounts and the recipe line as the note; products remember the amount last added | 5.5, 8.2, QA |
| 2026-10-19 | Change in the Add to grocery list sheet, and the household's app remembers each change as a recipe name for that product; an ingredient no longer links to a product with more words | 5.5, 8.2, 12.3, QA |
| 2026-10-19 | Store order: each grocery list learns its store's aisle order from check-offs | 5.3, 8.2, 12.3, QA |
| 2026-10-19 | Mark opened: a shorter date for opened food, the opened part of a batch in pieces on its own row, and each product remembers how long it keeps once opened | 5.2, 8.2, 12.3, QA |
| 2026-10-19 | I cooked this: a recipe takes what it used off the pantry, soonest-expiring first, with Undo and a "cooked" activity event | 5.5, 5.6, 8.2, QA |
| 2026-10-19 | Use it up on Home: saved recipes that use the most food expiring soon | 5.6, 9.7, QA, RUNBOOK |
| 2026-10-19 | README rewritten from the owner's point of view: the app's purpose and features, and how it was designed and built with Claude Code; the developer commands moved out (they are in CLAUDE.md and the RUNBOOK) | README |
| 2026-10-19 | Quick wins: aisle guess for typed grocery items, rename grocery items, Throw away all expired on Home, compact empty Home cards, the notification prompt after the third dated item, amounts without "pcs", stacked choices at large text sizes, and faster Use it up matching | 5.3, 5.4, 5.6, 6.5, QA |
| 2026-10-19 | Add to pantry is one summary line per item with Add all; tapping a line edits it | 5.3, QA |
| 2026-10-19 | Insights: tap a month for its counts, share used and reasons; TalkBack reads each month on its own | 5.7, QA |
| 2026-10-19 | Recent activity reads only new events (changes-only), about 1,790 reads per household per day instead of 1,930 | 9.7, 9.8, RUNBOOK |
| 2026-10-19 | App tour: a short follow-along tour for new users, replayable from Settings | 5.6, 5.8, QA, PRIVACY |
| 2026-10-19 | Baseline profile regenerated after the quick wins, compact Add to pantry, Insights months and the app tour (16,568 rules). On the emulator: cold start median 435 → 426 ms; first Pantry scroll frame CPU time P90 8.2 → 6.2 ms, P99 20.4 → 9.9 ms | 13.1, RUNBOOK |
| 2026-10-19 | UX polish 1: compact tab title bars, simpler pantry rows (one status, "× 3" amounts), expired backlog folded into a header, a tidier Add item form (stepper beside unit, wrapping date chips, location tiles), rounded tour highlight, number-aware name sorting | 5.2, 5.8, 6.4, QA |
| 2026-10-19 | UX polish 2: recipe cards with a tinted initial and equal heights, empty Recipes with its three ways to add, the grocery list name as the switcher, badge icons and a one-line Back in stock, outlined cards and pill fields everywhere, aligned recipe-to-list rows, a visible swatch check | 5.3, 5.5, 5.6, 6.5, QA |
| 2026-10-19 | Baseline profile regenerated after UX polish 1 and 2 (16,700 rules). On a freshly booted emulator: cold start median 468 → 392 ms; first Pantry scroll frame CPU time P90 10.3 → 5.9 ms, P99 30.3 → 9.9 ms | 13.1, RUNBOOK |
| 2026-10-19 | Feedback after beta 7: no Throw away all button (Home and Pantry), a readable welcome title in Fredoka, four equal date chips that toggle (no No expiry chip), Pantry filters without All that toggle, Add buttons that never shrink, bolder preset color themes | 5.2, 5.6, 6.4, 6.5, QA |
| 2026-10-19 | Clear household data: the owner wipes everything but the household and its members, after a confirmation and their password | 5.1, 5.6, 8.2, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-20 | Ready for a public repository: encrypted nightly exports, logs without user IDs, household IDs or digest contents, restore by ID prefix, a monthly keep-alive for scheduled workflows | 10, 13.4, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-28 | Meal planner, part 1: a Plan tab with the week, breakfast, lunch and dinner, recipes or typed meals, servings, several cooks, notes and Undo; changes-only listener for a window of dates | 5.1, 5.8, 5.9, 6.2, 8.2, 9.7, 9.8, 10.3, 12.3, 13.4, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-28 | Meal planner, part 2: the week's ingredients to a grocery list with the source Meal plan, Cooked (pantry, mark and activity in one Undo), Use it up in the recipe picker, and a Today card on Home | 5.6, 5.9, 8.2, 12.3, QA, SECURITY_REVIEW |
| 2026-10-28 | Meal planner, part 3: move a meal, copy last week, clear a week (with Undo), and the cook's meals in the daily reminder with a Meals I'm cooking setting; a digest with only meals opens the Plan tab; dry-run logs show counts only | 5.4, 5.9, 8.2, 9.7, 10.3, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-29 | Baseline profile regenerated after the meal planner, with the Plan tab and its add sheet in the journey (17,054 rules). On a freshly booted emulator, first Pantry scroll frame CPU time P50 5.3 → 4.9 ms, P90 8.0 → 7.1 ms, P99 19.0 → 28.3 ms (one slow frame; noisy on the emulator). The startup benchmark failed on this emulator ("must not be running prior to cold start"), so no startup numbers this time | 13.1, RUNBOOK |
| 2026-10-29 | Web app for iPhone planned (section 18), and W0: `web/` (Vite, React, TypeScript), colors, words and icons generated from the Android app, the Material 3 component kit, the app shell with five tabs and their back stacks, Firebase on the emulators, the manifest and service worker, unit and WebKit tests, a CI job | 16, 18, Appendix B, RUNBOOK, SECURITY_REVIEW |
| 2026-10-29 | Web app W1: welcome, create account, sign in, password reset, the household gate, Settings (account, household, sign out, delete account) and household settings, on the session state machine ported from the app with its tests; the writer and changes-only listeners move to W2 | 18.8, PRIVACY, SECURITY_REVIEW, QA, RUNBOOK |
| 2026-10-29 | Web app W2a: the pantry list (search, filters, sort and grouping, expired header) with swipe and menu actions, Mark opened and Undo, on the household writer and changes-only listeners ported from the app with their tests; W2 is split in two | 18.8, QA, RUNBOOK |
| 2026-10-29 | Web app W2b: Add item (quick dates, the date picker, shelf-life learning, known products, merging into the same purchase) and the Edit window with Undo; Home's Needs attention, Low stock, This month and Recent activity cards leading to the filtered Pantry and Insights; Insights with the ring, the six months, the streak and the reasons. Web text now scales non-linearly like Android 14. Home's grocery, Use it up and Today cards come with W3 to W5, the notification explainer with web push in W6 | 18.2, 18.8, QA, RUNBOOK |
| 2026-10-29 | Web app W3: the Groceries tab (lists, quick add, guessed aisles and the learned store order, check off, edit, swipe and Clear checked with Undo, Add to pantry) and the restock engine, ported from the app with their tests; Home's grocery card; the remote-change highlight on Pantry and Groceries. Web screens listen again 3 s after a failed load, and only recent additions by others are announced | 18.7, 18.8, QA, RUNBOOK |
| 2026-10-29 | Web app W4: recipes, view only (18.1): the box, detail and scaling, Add to grocery list, I cooked this, cook mode, Edit, Share, Delete with Undo and Home's Use it up card, ported from the app with their tests; no Add recipe on the web, and an empty box says recipes come from the Android app | 18.8, QA, PRIVACY, SECURITY_REVIEW |
| 2026-10-30 | Web app W5: the meal planner (5.9) with Home's Today card, ported from the app with its tests; weeks start on the phone region's first day; the recipe picker's empty message points to the Android app | 18.8, QA |
| 2026-10-30 | Web app W6a: Settings > Appearance (System, Light or Dark, the six themes, units), Export as a download, Clear household data for the owner, About with the open source licenses, and the app tour with coach marks, ported from the app with their tests; W6 is split in two (web push in W6b). The web session no longer flashes the gate right after creating a household | 18.1, 18.3, 18.8, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-30 | Web app W6b: Settings > Notifications, web push (the FCM web token as a `platform: web` device, the service worker showing digests and opening their route), the time zone written at start, and the notification explainer after the third dated item; the rules accept web devices and the reminder job adds a `webpush` part to every digest. The app tour is removed from the web app (owner's choice) | 8.2, 12.3, 18.1, 18.3, 18.4, 18.8, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-30 | Web app W7 (code): Firebase Hosting with a strict Content Security Policy and cache headers, `scripts/deploy-web.sh`, Add to Home Screen help on the welcome screen and Home, the Update snackbar, a test of the built app under the hosting headers in CI, and a Lighthouse check (performance 93, accessibility 100). Deploying is the owner's step | 18.5, 18.6, 18.7, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-10-31 | Web browser tests: the two-phone Pantry flow gets 90 s like the other long flows; under a full local run (the deploy script's) it timed out three times in a row while its first phone used most of 60 s. Hosting serves a copy of the build inside `firebase/`, which the Firebase CLI requires | 18.6, 18.7 |
| 2026-10-31 | Web app released: rules allowing web devices and the app deployed to spoilnot-dev, the owner's iPhone QA (flows 28–36) passed there, then both deployed to spoilnot-prod (build 3f09a54) | 16, 18.8, QA, RUNBOOK |
| 2026-10-31 | Dependencies: Firebase BoM 35.1.0, datastore 1.3.0, OkHttp 5.5.1, Roborazzi 1.77.0, Gradle 9.8.2, and the Firebase SDK and CLI for the rules tests; AGP stays at 9.4.1 because 9.5.0 cannot configure release variants | 12.2 |
| 2026-10-31 | The web app's PNG icons are lossless palette PNGs (33 KB to 12 KB) from ImgBot, which now leaves generated SVGs and test screenshots alone | 18.2, RUNBOOK |
| 2026-10-31 | The web deploy script retries a failed browser test once, as CI does | 18.6, RUNBOOK |
| 2026-10-31 | App tour: each step opens its tab at its root, so the tour taken from Settings on the Home tab closes Settings instead of highlighting nothing (an instrumented test covers it) | 5.8, QA |
| 2026-10-31 | Crash reports only from builds on real Firebase, and Firebase Sessions off in the emulator builds: their failed uploads to the demo project restarted the app after each benchmark kill, which made `StartupBenchmark` fail. The benchmark helpers retry a tap that a fling swallowed and press Back only when something opened. Measured on a headless software-rendered emulator: cold start median 691 ms without the profile, 623 ms with it | 7.5, 13.1, RUNBOOK |
| 2026-10-31 | Two-phone instrumented tests terminate each simulated phone's Firestore after the test, so the full `connectedDevDebugAndroidTest` run no longer stops after about 50 phones (Android allows about 100 network callbacks per app); `TestPhoneTest` guards it. The household-deletion test waits for the member's local reset before its last read, which could hang the run, the share test allows 60 s from the share to the preview on a busy emulator (the app's own 5 s is unchanged), and the tour test waits for Skip to be saved | 13.1, DECISIONS |
| 2026-11-01 | Reminder digests go only to the household's current members: the job checks each due user's member document (one read per due user) and clears a removed member's household pointer as their app would. The prune and the restore count failed writes instead of throwing them, and every job prints an error as one fixed line with its code | 9.7, 10.1, 10.3, 12.2, 13.4, RUNBOOK, QA, SECURITY_REVIEW |
| 2026-11-01 | Sign-out and account deletion finish even when Settings closes: they run in the session's application scope, their cleanup steps no longer treat cancellation as a failure, and the phone deletes its push token whenever nobody is signed in (after a sign-out or an account deletion, and at a start without a signed-in user). Instrumented tests sign out and delete an account through Settings and check the phone's cache and the server | 10.2, 12.2, 18.4, QA, PRIVACY, SECURITY_REVIEW |
| 2026-11-08 | Reminder job: three schedule entries an hour (minutes 7, 27, 47), still one digest a day per user; the daily prune runs in the first run of each UTC day, keyed on `jobs/state.lastPruneDate`, which the summary prints; a failed household or user is counted and the run carries on, then exits non-zero. The job reads devices first (at most the 10 newest), caps the stock query at 500, sends in chunks of 500, marks a user done for the day after 3 runs without a delivery, deletes a token only when FCM says it is unregistered or invalid, cuts names to 80 characters and the body to 1,000 bytes, and decides the title by distinct names. quota-sim counts events, housekeeping reads and deletes and has `RUNS` and `WEB` knobs: about 17 households. Plan B (Cloud Functions) closed | 9.7, 9.8, 10.1, 10.2, 10.3, 10.4, 10.5, 10.6, 13.4, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-11-08 | Instrumented tests cancel each Hilt test's application scope after it (`TestCoroutinesModule`, `ReleaseAppScopes` added by `HiltTestRunner`), so no earlier test's `SessionManager` clears local data and terminates the shared Firestore under a later one; this made `SettingsAccountUiTest.deleteAccountRemovesProfileDevicesMembershipAndSignIn` time out in the full run. `AppScopeReleaseTest` guards it | 13.1, DECISIONS |
| 2026-11-08 | What stays on a phone after sign-out: both apps clear the sync log with the local data, and Android also clears the built-in browser's cookies, site storage and cache and the cached recipe photos. The web app deletes its push token when a user leaves the phone, keeping a flag until FCM confirms so a phone signed out offline deletes it at its next start. Notification links stay on this site (`safeRoute` resolves the route on the app's origin). Both household gates offer Delete account, and a deletion that fails after the gate gave way to Loading shows its error when the gate comes back | 5.1, 6, 10.2, 12.2, 18.4, QA, PRIVACY, SECURITY_REVIEW |
| 2026-11-08 | Firestore rules: each collection accepts only the fields the apps write, with DESIGN 8.1's sizes (names 80, people 40, notes 500, recipe text 11.6's, links http or https up to 2,000, lists bounded), finite numbers, a known event type and a 1 to 40 character author name; `createdBy` is the writer on create and fixed after, `checkedBy` the writer or nobody; members delete only by tombstone (outright: the owner, or a list's items with their list); Insights counts move by one per write; an ownership transfer demotes the old owner in the same batch. Both apps: counts go one step per write, Delete list deletes the list before its items, names are cut to 8.1's lengths on read, Home names authors from the member list, and Android drops non-web recipe links and photos on read. 116 rules tests. The rules deploy after the Android and web releases (RUNBOOK) | 4, 8.1, 8.5, 12.3, 12.4, 18.5, RUNBOOK, SECURITY_REVIEW |
| 2026-11-08 | Deleted things disappear offline: a tombstone counts as deleted while its `deletedAt` is still the phone's estimate, so removed grocery items, Clear checked, Add to pantry, Used up, Throw away and deleted recipes and meals leave the screen at once without a signal, and Add to pantry can no longer be pressed twice. An instrumented test and a WebKit test (`offline.spec.ts`) delete and add to the pantry with the network off; QA flow 40 checks it on the phones | 8.1, 9.8, QA, DECISIONS |
| 2026-11-08 | Web updates: the web app asks for a new version whenever it becomes visible, at most once an hour, and reads `config/app.minWebBuild`; when its build number (`WEB_BUILD`, shown in About) is older, it looks at once and the Update snackbar stays until Update. The owner raises `minWebBuild` after a web deploy that older builds must not keep running. quota-sim counts the web's `config/app` listener | 8.2, 18.5, 18.7, RUNBOOK, QA |
| 2026-11-08 | The floating buttons have names for screen readers: Add item, Add N to pantry, Add recipe and Cook are `SpoilNotFab`, which TalkBack reads as "Add item, button" instead of "Button". A pantry row's spoken sentence now names the row TalkBack activates (Edit), as on Out rows. `AccessibilityChecksTest` covers the 13 main screens and their sheets, menus and dialogs, adds its own rule that every clickable or toggleable node has a name, and with its canary test is skipped below Android 14 | 6.8, QA, DECISIONS |
| 2026-11-09 | Sync cursor from what the server sent: a changes-only listener starts from the newest change its server listener received for that collection (or meal window), kept in the sync log next to the full-read record, less 5 minutes, instead of the newest change in the cache. A phone that wrote to the list, the week or Recent activity while not showing them (the restock engine from the Pantry tab, Plan this recipe) no longer skips the other members' earlier changes until the next daily full read. Each collection is read in full once after the update. An instrumented test (`SyncCursorFlowTest`), a WebKit test (`sync.spec.ts`) and unit tests use a 2-second margin; QA flow 41 is the mixed-household check. Web build 2 (`minWebBuild`) | 9.8, 18.3, 18.7, QA, PRIVACY, RUNBOOK, DECISIONS |
| 2026-11-09 | Restock engine, both apps: an item it adds, or brings back from a tombstone, starts unchecked (Add to pantry's tombstone kept `checked`, so the next dip put the staple in the cart) and is written without `createdBy`, so two phones writing it at once both pass the rules; it evaluates only after both products and stock have been read from the server (or in full before), so a first sync no longer adds every staple; the phone whose change caused a dip writes at once and other phones after 5 s if still needed; a failed listener retries with a backoff. Editing an older staple (Keep at least without automatic add) keeps its Keep at least, on the web too. Undo of Used up keeps the item with Back in stock (accepted) | 5.2, 5.3, 9.6, QA, DECISIONS |
| 2026-11-09 | One phone wins when two finish the same thing (both apps; review findings SYNC-02, WEB-01, SYNC-05, SYNC-07): the rules tombstone a grocery item once, mark a meal cooked once and create items only under a list that exists, so a second Add to pantry (at the same moment, or from a phone that was offline), a second Cooked and an add to a just-deleted list are refused whole instead of adding everything twice, taking the recipe twice or leaving an item no screen shows. The refused phone reads why from the server and says so with the winner's name ("Sam already took these off the list. Nothing was added to the pantry."). Not covered and accepted: Used up on two phones counts twice in Insights. 6 rules tests (122), `OnePhoneWinsFlowTest` (review 04's p02, p03, p07, p09), `race.spec.ts` in WebKit, unit tests for the messages; QA flow 43. Web build 3 (`minWebBuild`). The rules deploy together with 2026-11-08's, after the releases (RUNBOOK) | 5.3, 5.9, 8.5, 9.4, 9.7, 12.3, QA, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-11-09 | `AccessibilityChecksTest` opens the Plan tab's Add meal sheet from today's button, scrolled into view, instead of the first day's: Plan opens scrolled to today, so on every day but the first day of the week the first day's card was laid out above the visible list and the tap missed (it timed out on Mondays to Saturdays with a Sunday-first locale). Test only; 6.8 unchanged | — |
| 2026-11-09 | Stay usable when the quota runs out, both apps: the session keeps the last household or gate on screen while it listens again after any error but a permission refusal, instead of the loading screen (which also hid the quota banner and lost half-filled forms); the quota banner moved above the root, so it shows on every top-level screen, takes the status bar and turns itself off at midnight Pacific; changes-only listeners keep the cached list, marked Offline, while their server listener is refused for the quota or offline, and retry with a backoff; Android's Groceries shows the Offline banner like the web's, and the web's Groceries keeps its lists when their listener fails instead of loading forever. The web gets `QuotaSignal` (`domain/quota.ts`) and a development-only hook that refuses listeners for the browser tests | 6.7, 7.5, 9.8, 18.1, QA, RUNBOOK |
| 2026-11-09 | Listeners that let go (Android; review findings EFF-01, PERF-02, EFF-03, EFF-05): one shared pantry flow per household (and one per grocery list's items) for every screen, which stops 5 s after the last screen leaves (`SharedByKey`); snapshots mapped and screen state built off the main thread; Pantry's empty-batch clean-up and Groceries' "Sam added Eggs" run only while their screen is collected; the restock engine reads the cache only and starts when an activity starts, so a process kept between opens, or started for a digest, holds no household listener. quota-sim (new `WARM` and `HELD` knobs): with 3 of 7 later opens finding the process alive a household cost about 3,720 reads a day before (9.4 households) and 2,020 now (17.3); with all 7, 6,340 (5.5) and 2,020. Pantry first scroll with 500 batches, Pixel_8 headless with `-gpu host`, median of 3 alternating runs against main 951f0af: quiet, frame CPU P50 / P90 / P99 3.9 / 5.5 / 18.8 ms (main 4.0 / 5.4 / 18.7), unchanged; while another member changes a batch every second, frames late by up to 4.4 ms at P99 (main 66.3 ms) and 3.4% janky (main 4.7%). Unit tests `SharedByKeyTest`, `RestockRunnerTest` (cache only), `SyncLogTest`; QA flow 45. The web port is the next change | 6.4, 8.5, 9.1, 9.6, 9.7, 9.8, QA, RUNBOOK, DECISIONS |
| 2026-11-10 | Listeners that let go on the iPhone web app (review findings EFF-01, EFF-03, EFF-05): `pantry.observe` and each list's items are shared per key (`SharedByKey` in `web/src/domain/shared.ts`), one pair of listeners per phone for every screen, let go 5 s after the last screen leaves; screens listen only while the page is visible (`useObservable` with `pageVisible$`), and while it is hidden the shared listeners and the recipe box stop at once, since iOS may suspend the app before a timer fires; the restock engine reads the cache only (`observeCached`, `observeCachedLists`, `SyncLog.fullSyncs$`) and is started by the signed-in shell instead of at page load. quota-sim's `HELD=1` now covers web phones: four web phones with 3 of 7 later opens resumed cost 35,224 reads a day for 10 households before (9.9 households) and 20,224 now (17.3); with all 7, 55,224 (6.3) and 20,224. Unit tests `shared.test.ts`, the cache-only runner, `SyncLog.fullSyncs$`, `useObservable` while hidden; `listeners.spec.ts` in WebKit; `sync.spec.ts` waits for the list's listeners to stop; QA flow 46. No Android change | 9.1, 9.6, 9.7, 9.8, 18.3, QA, RUNBOOK, DECISIONS |
| 2026-11-10 | CI and the scheduled jobs: npm installs run without lifecycle scripts (`--ignore-scripts`), and in the jobs in a step that has no secrets; the reminder, export and restore jobs use a `production` environment limited to `main` that holds their keys; every action is pinned to a commit SHA with its version in a comment; Dependabot covers `tools/themes`; a Gradle constraint raises Guava (through Firestore) to 33.8.0 | 10.4, 12.2, RUNBOOK, SECURITY_REVIEW |
| 2026-11-10 | Joining and sign-out edges, both apps and the job (review findings SYNC-06, WEB-05, SYNC-09, SYNC-08, UX-13): a missing join request is Expired only when no membership exists (an approved request removed before the joiner opened the app finishes the join); the job prunes pending and declined requests, and approved ones only once the join is finished; the waiting screen says the owner gets no notification, and the gate, confirm and expired texts are clearer; Sign out asks first when changes haven't synced; Clear household data queues the rest after a timed-out chunk and says it finishes online. Also: a deleted account's profile isn't recreated by another phone still signed in to it (that phone signs out), and join requests show a masked email and the time sent (new optional `emailMasked` field in the rules, deployed with the others in the RUNBOOK's order) | 4, 5.1, 8.2, 10.1, 12.3, 12.4, 16, QA, RUNBOOK, PRIVACY, DECISIONS |
| 2026-11-10 | Edits don't undo someone else's change (both apps; review findings SYNC-03, SYNC-04, WEB-03, WEB-07): the pantry Edit window writes only what the person changed, a changed quantity as an increment, and watches its item ("Sam changed this item." with Review, which keeps the draft; it closes with "Sam removed this item"); Move, product edits and the grocery Edit sheet write only changed fields; −1 is always an increment, so an offline phone's last −1 no longer deletes what another member added; Undo of a deletion removes only the tombstone, keeping fields a newer app added, the creator, a check-off and another member's change. Rules: a batch's quantity may go below 0 (two phones taking the last of it). Web: a cache listener sharing its query with a refused server listener listens again (`retryCacheRefusals`), so a new household's pantry no longer stays offline on Groceries when the first listen is refused | 8.1, 8.5, 8.6, 9.2, 9.3, 9.4, DECISIONS, QA, RUNBOOK, SECURITY_REVIEW |
| 2026-11-11 | Restore and Export tell the truth (both apps, the restore and the export workflows; review findings REL-07, REL-12, REL-14, WEB-12): the restore stamps every document with the server's time and `updatedBy: 'restore'`, so phones show it within a minute; it turns only the known timestamp fields back into timestamps, so text that looks like a date-time stays text; it refuses a target household with a different owner unless the new **different owner** input is ticked, and checks that in the dry run; the export and restore steps fail on any pipe error. Settings > Export reads from the server and says "You're offline" instead of saving the phone's copy, and also holds the person's own profile and the activity log | 13.4, DECISIONS, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW |
| 2026-11-11 | Forms keep what you typed, and Add to pantry gets Undo (review findings REL-08, REL-09, LOGIC-03, LOGIC-04, LOGIC-08, LOGIC-10). Android: Add to pantry keeps its rows' edits by item id in the screen's saved state (`AddToPantryDrafts` over `SavedStateHandle`), so rotation, process death and others' check-offs no longer reset them; Plan's Add meal sheet, a meal's cooks, cook mode's ticks, Add to grocery list and I cooked this use saved state (`rememberSaveableList`, `rememberSaveableMap`). Both apps: Add to pantry adds to the item's linked product (`planAdd(…, productId)`), locks the unit to a product with stock and uses the item's amount only in that unit (`AddToPantryRules`); quick add reads the recipe parser's unit words and glued units and ignores a zero amount, and Increase quantity only adds in the same unit; Add to pantry returns an Undo built by `PantryService.undoAdditions` (new `PantryChange.DeleteProduct`, a product tombstone) plus the items' restores, all merges and increments the rules on main accept. Delete list keeps its confirmation. The web's own form-state fixes (its sheet still takes its rows when it opens) are the next change | 5.2, 5.3, 6.1, QA, DECISIONS |
| 2026-11-11 | Bad data skips one document, not the screen (both apps; review findings REL-04, WEB-10, REL-13, REL-11): every field is read on its own with a safe cast, a value of another type reading as missing, and each document maps on its own, so a document with a wrong-typed field is skipped or shown with that field missing instead of blanking the list on every phone; a failed listener listens again after 1, 2, 4 … 32 s instead of ending, and Home, Pantry, Plan, Recipes and Groceries say "Couldn't load." with Retry meanwhile; a change the server refuses later is reported once, by the shell, whichever screen is open, including queued household and notification-setting writes; the pantry's clean-up of empty batches is quiet and isn't retried once refused; Android's cache listeners listen again after a server refusal of the same query, as the web's do since 2026-11-10. Unit tests with wrong types on both apps (`WrongTypeReadTest`, `wrong-types.test.ts`), `LoadRetryTest` and `load.test.ts`, `EmptyBatchCleanupsTest`; instrumented `BadDataFlowTest` (review 05's bad-data documents) and `WriteRefusalUiTest`; `bad-data.spec.ts` in WebKit; QA flow 51. quota-sim unchanged | 6.7, 7.5, 8.5, 8.6, 9.8, 13.4, QA, RUNBOOK, DECISIONS |
| 2026-11-12 | Contrast and time to act (Android, colors on the web; review findings A11Y-02, A11Y-03, UX-17, CODE-11): Android's Undo snackbar stays for the accessibility manager's recommended timeout (`undoWindowMillis`, never under 8 s), which follows "Time to take action" and screen readers, wherever the app offers Undo; the light Fresh, Soon and Today/Tomorrow colors are darker (#28702C, #8F5500, #B03A0A) and the chip and swipe tints are both 12%, so status text is 4.5:1 on its own tint in every theme; Fiery Palette's buttons are teal and Watermelon Sorbet's mint, away from the status hues; `StatusColorsContrastTest` folded into `ColorThemesContrastTest`, which checks every fixed theme light and dark on the blended chip background and the buttons' hue distance; unit test `UndoWindowTest`; QA flow 52. The web takes the new colors and the 12% swipe tint (`npm run gen`); its snackbar timer comes later | 5.2, 6.1, 6.4, QA, DECISIONS |
| 2026-11-12 | Privacy details (Android, docs and npm packages): the invite code is copied marked sensitive, labeled "Invite code"; release builds drop verbose, debug and info calls to the system log, the libraries' included; Firebase Sessions is off in prod, while crash reports stay on by default with the opt-out in Settings; PRIVACY.md rewritten from an inventory of every kind of data both apps, the reminder job and the backups keep, with the installation ID and what is left after Delete account, matching what Export saves; recipe import reads a page's JSON-LD only up to 32 blocks, 1 Mi characters each and 3 Mi in all, in the browser's script and again in the app, and parses the browser's result off the main thread; `npm audit fix` (no `--force`) in `firebase/` and the reminder job | 7.5, 11.2, 11.6, 12.2, QA, RUNBOOK, PRIVACY, SECURITY_REVIEW, import-test-sites |
| 2026-11-12 | iPhone polish and the web's own form state (web only; review findings REL-08 and REL-09 on the web, WEB-14, WEB-15, WEB-08): Add to pantry keeps its rows' edits by item id, so another phone's check-off adds a row and keeps the edited ones, and the open sheet with its edits, like Plan's Add meal sheet (cooks, typed meal) and meal sheet (servings, cooks, note), comes back after iOS reloads a page it discarded (`sessionStorage`); sheets stay above the on-screen keyboard (`visualViewport`) and scroll the focused field into view, and a form sheet taller than the screen keeps its button pinned instead of scrolling it away; a row swipe starting at Safari's left edge is left to Safari's Back; Settings > Appearance has *Week starts on* (Automatic, Sunday, Monday, Saturday) for Plan's week, and browsers without week information know the Saturday regions | 5.9, 6.1, 18.1, 18.2, 18.3, DECISIONS, QA |
| 2026-11-12 | Home tells the truth (Android; the shared data on the web too, the web's Home and Plan screens next): one Needs attention set for Home, Pantry's filter (renamed from Expiring soon) and the digest, usable food first with the expired folded; Low stock merged into the Grocery list card; Use it up leaves out planned recipes; Keep some in stock and how to start; Plan's empty week; check-offs no longer logged | 5.2, 5.4, 5.6, 5.9, 6.7, 8.2, 10.3, 18, QA, DECISIONS |
| 2026-11-12 | Home tells the truth on the iPhone web app (B15's web port): Home lists Needs attention's usable purchases first with the expired folded into one line, and *See all N* counts the whole set and opens Pantry's Needs attention filter; Low stock is part of the Grocery list card (Running low, "and N more"); a new household gets the two "how to start" texts with a kitchen icon instead of checks; Use it up leaves out recipes planned this week, and Home listens to Plan's week with *Week starts on* instead of the region's; Plan's empty week has its sentence and *Copy last week*, and opens there; the picker's Use it up leaves out the recipes the shown week plans; Add item's Keep some in stock says what it does while off. `home_low_stock` and `home_low_stock_none` leave `strings.xml`. Unit tests in `home/models.test.ts`; `home.spec.ts` and `plan.spec.ts` in WebKit; new screenshots `plan_empty_week_*`; QA flows 30 and 56 | 5.6, 5.9, 18.1, QA, DECISIONS |
| 2026-11-13 | Reminders people can count on (Android; review findings UX-02, UX-03, CODE-10; the web port is next): the notification explanation moves from Pantry's Add item to the app shell, under one rule in `feature/notifications/domain` (`NotificationPrompt`): a household that opens with dated food asks at once, so a member who joins or a new phone is asked without adding anything, and a new household asks at its third dated item, whoever adds it; it names the reminder time. While the phone blocks reminders the member wants, Home's Needs attention says "Reminders are off on this phone · Turn on" and Settings says "Off on this phone"; Turn on asks, or opens the system settings once Android no longer asks. Right after a Turn on that works, a local "You're set" notification gives the time and tomorrow's items (`YoureSet`); DESIGN 1's criterion stays. Unit tests `NotificationPromptTest`, `YoureSetTest`, `YoureSetNotificationTest`; Home and Settings screenshots for the blocked state; instrumented `RemindersUiTest` (a fake `NotificationAccess` in every instrumented test, allowed by default); `JoinAndSignOutUiTest` waits up to 10 s for the join dialog; QA flow 57. No new reads: the shell listens to the pantry only until the explanation is answered (Home's listener is the same shared one) and to the member's own profile, which the session already listens to; quota-sim unchanged (20,224) | 1, 5.4, 5.6, 10.2, 10.3, 18.4, QA, DECISIONS |
| 2026-11-13 | Clear words and one rule for confirmations (Android; the copy and Pause joining's removal on the web too, the web's screens next; review findings UX-18, UX-08, UX-09, UX-10, UX-11, UX-12, UX-04, LOGIC-07, R9, R10, R12, R13, R16): review 06's flagged strings (one name for Your kitchen and the cart, digits in Use 1 and Add 1, how much in Already on the list, "Select items to add", "Copied 5 meals from last week", sentence-case aisle headers, and more); the app's own grocery additions say Added automatically, with the reason in Edit, and one Back in stock · Remove line; a one-time hint that aisles follow the store; Add item focuses Name and takes the aisle guess as its category; on Groceries a swipe right checks off and a swipe left deletes, both shown under the row and in the tour; Delete recipe and Clear this week have Undo and no dialog; Start cooking in a bar that covers nothing, one servings control and one source line on a recipe; no All chip in Recipes; "Every day for two weeks" for the expired reminder; Pause joining removed on both apps, with the rules no longer checking a code's `active` (a code an older build paused takes requests again; deploy in the RUNBOOK's order); Best before left as it is (UX-04, accepted). New unit tests for the restock reason, the category guess, the source line and the swipes; instrumented tests for Undo without a dialog and an older build's paused code; rules tests; QA flow 58 | 2, 5.1, 5.2, 5.3, 5.4, 5.5, 5.6, 5.7, 5.8, 5.9, 6.1, 6.6, 6.8, 6.9, 10.1, 16, QA, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-11-13 | Reminders, clear words and one rule for confirmations on the iPhone web app (B16 and B17's web port, and B18's web Undo timer; review findings UX-02, UX-03, CODE-10, UX-18, UX-08, UX-09, UX-10, UX-11, UX-12, A11Y-02, R9, R10, R13, R16): the notification explanation asks from the signed-in shell under the app's rule (`NotificationPrompt`, ported to `web/src/domain/notifications.ts`): a household that opens with dated food asks at once, a new one at its third dated item, whoever adds it, only while iOS can still ask (the installed app, not answered yet), naming the time; Home's Needs attention ends with "Reminders are off on this phone · Turn on" and Settings says "Off on this phone"; a Turn on that works shows "You're set" through the service worker (`YoureSet`). Groceries: a swipe right checks off (or puts back), left deletes, each labelled under the row; Added automatically with the reason in Edit (`RestockEngine.reason`); one "Back in stock · Remove" line; the one-time aisle hint (`aisleHintDone` on the phone); sentence-case aisle and cart headers; "Add 1 more to the 2 on the list…". Add item focuses Name and takes the aisle guess as its category (`guessCategoryForNewProduct`). Recipes: Delete without a dialog, with Undo; Start cooking in a bar under the content (`DetailScaffold`'s `bottomBar`); one servings control and one source line (`SourceUrl.namesSite`); no All chip; "Select items to add" in Recipe's and Plan's add sheets. Plan: Clear this week without a dialog, with Undo, and "Copied 5 meals from last week". Home: Open in Pantry when everything is on the card. The Undo snackbar's timer waits while it has focus or the pointer. Six keys kept for the web leave `strings.xml` (`recipe_delete_title` and `plan_clear_title` stay for `RecipeUiTest`). Unit tests for the prompt rule, You're set, the restock reason, the category guess, the source line and the snackbar timer; WebKit tests for the swipes, Undo without a dialog, Home's line, the Settings row, the aisle hint and the timer; screenshots for Groceries, Settings, Recipes, Recipe detail and Add item; QA flow 59 | 5.2, 5.4, 18.4, QA, DECISIONS |
| 2026-11-13 | Large text, screen readers and keyboard (Android; the web's A11Y-12 and parity next; review findings A11Y-04, UX-14, A11Y-06 to A11Y-11, CODE-07): from 1.5× text chips, badges, steppers and buttons go under names; tab labels stay on one line; lists leave room for the floating button; 48 dp drag handles on every sheet; rows and cards read as one sentence with fixed roles and states; list and settings headers are headings; the tour hides the screen from TalkBack; content before the tab bar for the keyboard, with a focus ring; screenshots for every screen at 2×, with committed references verified on the Mac | 6.2, 6.4, 6.5, 6.8, 13.1, QA, CLAUDE.md, DECISIONS |
| 2026-11-13 | Large text, VoiceOver and the keyboard on the iPhone (B19's web port; review findings A11Y-12, A11Y-04, UX-14, A11Y-06 to A11Y-11): no empty heading on recipe detail and a named cook-mode progress bar; from 1.5× text chips, badges, the stepper, amounts and buttons go under names; tab labels whole on one line; lists leave room for the measured floating button; rows read as one sentence for VoiceOver, single choices are radio buttons, one Favorite toggle, Approve and Decline name the person, the cart header is a heading; one 2 px primary focus ring; `recipe_favorite` and `recipe_unfavorite` leave `strings.xml`; browser tests at 312%, for names and roles, sheets keeping focus and Tab order | 6.2, 6.8, 18.2, 18.7, QA, DECISIONS |
| 2026-11-13 | Recipes, plan and names (both apps; review findings LOGIC-11 to LOGIC-17, WEB-06): servings steppers reach the recipe's own servings (meals keep 1 to 1,000, also in the rules), scaled pieces in I cooked this round up, and a scaled amount under 1/16 reads "a pinch of salt" (`recipe_scaled_pinch`, passed in as `RecipeWords`); Copy last week counts meals of the same name; ingredient lines read comma decimals and thousands, and import reads "1h20m", "1 1/2 hours" and one-string ingredient lists (Android, which imports); ingredient linking compares both singulars, "-ves" with "-f" and drops "extra-virgin"; aisle guesses let "frozen", "canned" and "broth", "sauce", "paste", "dressing", "juice" decide; one written-out whitespace class for name keys, the quick-add field and the ingredient parser on both apps, with stored keys normalised when read; Android's clock reads the phone's current time zone (`CurrentZoneClock`); amounts are written in ASCII digits and typed ones read in the phone's own digits (`Amounts`). Neither the rules nor the reminder job compare name keys. One shared case table, `web/src/domain/parity-cases.json`, read by `ParityCasesTest` and `parity.test.ts`; unit tests for each rule on both apps; rules tests; `LiveImportTest` 10 of 10; QA flow 62 | 5.3, 5.5, 5.9, 8.1, 11.3, 11.5, QA, DECISIONS, RUNBOOK, import-test-sites |
| 2026-11-13 | Benchmark setup and a current profile (Android; review findings PERF-01, BASE-08, PERF-05, PERF-06, BASE-02): benchmarks and the profile run on one setup, Pixel_8 headless on the Mac's GPU (RUNBOOK "Benchmark setup"), and `baseline-profile.sh` refuses SwiftShader and warns about a throttled emulator, a busy guest, low memory or Low Power Mode (`--check` runs only the checks). Home reports itself drawn when its cards show (`ReportDrawnWhen`), and `StartupBenchmark` measures that (`timeToFullDisplayMs`) with every iteration signed in; the first-sync budget is unchanged until the owner measures it on 4G. Every profile journey step checks it opened what it should (the benchmark build exposes test tags as resource ids); this found that Insights had dropped out of the profile when "See insights" became "See your kitchen" (InsightsScreen 2 → 7 rules). A hand-kept `crash-reports-prof.txt` keeps the crash-report and Sessions code that emulator builds don't run. `LiveImportTest` and `PantryScrollPerfTest` leave the default instrumented run (`@LiveTest`, `@PerfTest`). Profile regenerated (17,346 rules). Measured headless on the Mac's GPU, dev benchmark build, medians of 10 cold starts and 5 scroll iterations, committed profile → regenerated: cold start to Home's cards 718 → 710 ms (first frame 350 → 358 ms; without a profile 820–899 ms and 436–444 ms); first Pantry scroll frame CPU time P50 4.9 → 4.7, P90 7.1 → 6.8, P99 20.7 → 20.8 ms (without a profile P50 4.9–5.2, P99 20–45 ms). An alternating A/B against main (`4d182a1`, two runs each, with the profile) gives the same first scroll, P50 4.8 against 4.7–4.8 ms and P99 20.8–21.5 against 21.6–22.1 ms, so exposing test tags costs nothing. Both draw 62–63 frames in most iterations where review 08 had about 95, and P99 is about 21 ms where it had 7.3: something since review 08 makes the benchmark's flings shorter and its slowest frames slower, left for B23 (lists). | 13.1, RUNBOOK, QA, DECISIONS, CLAUDE.md |
| 2026-11-14 | The web's Insights months screenshot no longer fails outside October (review finding BASE-01): `screens.spec.ts` gives the month labels fixed names (May to October, as recorded) before the 200% shots, as it already fixes the invite code, so the label widths stop moving the columns from month to month; the references are unchanged. The deploy script's browser tests pass again without `--skip-tests` | 18.2, DECISIONS |
| 2026-11-14 | Android's About screenshot no longer changes with each release: `AboutHeader` takes the version as parameters (the build's by default) and `NotificationSettingsScreenshotTest` passes the recorded one, 1.0.0-beta.9-dev (build 10), so a release's version bump no longer fails `verifyRoborazziDevDebug` on the four `settings_about` images, as beta.10's did; the references are unchanged | 13.1, DECISIONS |
| 2026-11-14 | Dependencies (replacing Dependabot's open updates): Firebase BoM 35.2.0 (Firestore 27.2.0, Crashlytics 21.1.0, Messaging 26.0.2), Navigation 3 1.2.1, kotlinx-serialization 1.13.0, jsoup 1.24.1, concurrent-futures 1.3.0, KSP 2.3.14, Spotless 8.11.0, Google Services plugin 4.6.0, Gradle 9.9.1, MockK 1.14.12, Robolectric 4.18, Roborazzi 1.79.0, UI Automator 2.4.1, `actions/setup-java` 6.3.0; the Firebase web SDK 13.3.0 and the web tools (Vite 8.3.8, Vitest 5.1.0, Playwright 1.65.1, jsdom 31, ESLint 10.15, Prettier 3.10), firebase-tools 15.36.0 and firebase-admin 14.5.1. npm `overrides` clear the advisories no parent release fixes (`@grpc/grpc-js`, glob, minimatch, uuid, OpenTelemetry core), so every npm project passes `npm audit` but the web build's deepmerge, which has no fix (the audit stopped listing it on 2026-11-25); a Gradle constraint keeps `error_prone_annotations` at 2.52.0 for the instrumented tests. AGP stays at 9.4.1: 9.5.1 still cannot configure release variants | 12.2, RUNBOOK |
| 2026-11-15 | A new look for the whole app, step 1 (Android; the owner's choice of 2026-11-14 from mockups, "Look A"): section 19 specifies it, with its surfaces, shapes, text styles, list groups, status tile, header, cards, buttons, chips, the two additions (Pantry's *Use first* and *Everything else* groups, Plan's row of days) and the order of work; the shared pieces are in `core/designsystem` (`AppSurfaces`, `SpoilNotCorners`, `LeafShape`, `SpoilNotText`, `ListSegment`, `GroupHeading`, `StatusTile`, `ScreenHeader`, `HighlightCard`, `AccentCard`, `LeafBadge`, `ConnectedButtonGroup`, `LabelChip`, `TonalButton`) with their tests. No screen uses them yet, so nothing changes on a phone and the existing screenshots are unchanged | 6, 19, DECISIONS |
| 2026-11-15 | A new look, step 2 (Android; the web's port is next): the shell and Home. Every tab sits on the tinted page under `ScreenHeader` (64 dp, pinned, a round tonal Settings button whose badge number stops at 1.2× text), and pushed screens' bars take the page color; the tab bar's indicator is `primaryContainer`; the floating button is `primary`, 64 dp with 22 dp corners; the main button (`PrimaryButton`) is 56 dp in `ButtonLarge`; "Couldn't load." and Offline are rounded banners first in the content, and the daily-limit banner has rounded bottom corners; every snackbar is `SpoilNotSnackbarHost` with 18 dp corners. Home: today's date above the title; Needs attention as the highlight card (its count badge isn't read, rows have status tiles and the full status for TalkBack, a compact card when empty); Today as tiles; Your kitchen as the `primary` card that opens with a tap anywhere and is read once (no *See your kitchen* button, the friendly sentence only while the month is empty); Use it up as an accent card; the grocery list and Recent activity as plain cards. `UsageRing` takes its colors; `SpoilNotText.SectionTitle` is new. Tests: `ShellScreenshotTest` and `HomeDateTest` (new); Home's screenshot test on the page color, with checks for the badge, the rows' sentences and the card's single reading; the theme gallery on the page color; `ColorThemesContrastTest` for the navigation bar, the Offline banner, the count badge and the ring on its card; `AccessibilityChecksTest` opens Your kitchen from the card. 108 references re-recorded, 4 added. QA flow 63 | 5.6, 19, DECISIONS, QA |
| 2026-11-16 | A new look, steps 1 and 2 on the iPhone web app (the Android steps' port): the surfaces of 19.2 as `--sn-surface-*` from `theme.ts`, 19.4's text styles in `base.css` (sizes 13, 18, 30, 48 and 54 added to the scaled `--sp-*`), and `kit/Look.tsx` with the pieces the shell and Home use; every tab on the tinted page under the new header (the line above the title, the tonal Settings button, the badge number stopping at 1.2× text) and pushed screens' bars on the page color, the tab bar's `primaryContainer` indicator, the `primary` 64 px floating button, `Button`'s `primary` (56 px) where the app has `PrimaryButton`, rounded banners and snackbars; Home as in the app, with the install card as a plain card. The header no longer tints on scroll, so `useOnInnerScroll` is gone. Tests: `theme.test.ts` (the surfaces, rows lighter than the page in every theme), `labels.test.ts` (`homeDate`), `home.spec.ts` and `screens.spec.ts` open Your kitchen from the card, `a11y.spec.ts` checks the status words go under the name at the largest text, and Home's screenshots mask the date line; all 93 references of `screens.spec.ts`, `a11y.spec.ts` and `quota.spec.ts` are re-recorded, since the page color and header change every one (a run that updates only failing ones left some under the 1% threshold showing the old look). `edit-conflict.spec.ts` picks a date other than the item's expiry; its fixed 21st was the expiry itself on the 16th of every month. QA flow 64 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-16 | A new look, step 3 (Android; the web's port is next): Pantry. The header says how many rows the list has ("8 items"); the search field is round on the row color and the filter chips are 44 dp, the location ones with their icon; rows are grouped, each with its status tile and the status in words, then the location and Opened, in its second line ("Tomorrow · Fridge"), an Out staple's "Out" in the Expired color; in the default view the list splits into *Use first* and *Everything else* (`PantryBlocks`), the folded expired line being Use first's first row; headings stay pinned; swipes fill the row's shape; the empty pantry shows a kitchen in a leaf. Add item, Edit and Mark opened: labels above the fields (`SpoilNotTextField`, which `FormTextField` and `EnumDropdown` now use, so every form's one-line fields change), a stepper joining − and + to the amount, the quick dates as a connected group, filled location tiles, `SheetTitle`; Throw away and Move: `DialogTitle` and their choices as rows on the new `dialogRow`. New: `SearchField`, `SpoilNotFilterChip`, `FieldBox`, `FieldMessage`, `SpoilNotText.SheetTitle`, `DialogTitle`, `FieldLabel` and `FieldText`; `ListSegment` takes `onClickLabel`; `remoteHighlight` follows a row's shape; `StatusChip` is removed. The Pantry half of review batch B23 (PERF-07, PERF-08): `java.time` is stable for the Compose compiler, the list has content types, and the remote-change hold reads the scroll state outside composition (`rememberHeldWhileScrolling`). Tests: `PantryBlocksTest`, `FieldsAndFiltersTest`, `HoldWhileScrollingTest` and `PantryTabScreenshotTest` (new); the row tests check the status words and the full wording; `ColorThemesContrastTest` for fields, the stepper, the chosen tile and chip, and a dialog's choices. 69 references re-recorded (only those whose pixels changed: Pantry's, and the forms of Sign in, Sign up, the gate, Groceries' Edit and Add to pantry, Plan's sheets, the recipe editor and the notification settings; the components sheet's rows by their corners' antialiasing), 8 added, 4 removed. QA flow 65 | 5.2, 6.4, 19, DECISIONS, QA |
| 2026-11-16 | A new look, step 3 on the iPhone web app (the Android step's port): Pantry as in the app, with the header's count, the round search field, the filter chips, grouped rows with status tiles and the status in words, *Use first* and *Everything else* (`domain/pantry/blocks.ts`, ported from `PantryBlocks` with its tests), the folded expired line as a row, pinned headings and the empty pantry's leaf; Add item, Edit and Mark opened with labels above the fields, the joined stepper, the quick dates as a connected group and the filled location tiles; Throw away and Move with their choices as rows. `TextField` and `SelectField` take the label-above look everywhere the app's `FormTextField` and `EnumDropdown` have it (`outlined` keeps the rest); new `SearchField`, `SpoilNotFilterChip`, `ConnectedButtonGroup`, the `--sn-surface-dialog-row` surface, four text styles and the `remove_circle_outline` icon; `StatusChip` and the old date tiles are removed. The web half of review batch B23 for Pantry (WEB-11, WEB-13): the list holds another phone's change while it scrolls (`useHeldWhileScrolling`), and rows are memoized with handlers and item objects that keep their identity across snapshots (`keepUnchanged`, `PantryItems.group`). Tests: `blocks.test.ts`, `identity.test.ts` and `holdWhileScrolling.test.tsx` (new); `theme.test.ts` for the dialog rows and fields; `pantry.spec.ts` for the status words, the header's count and the two groups; `a11y.spec.ts` for the amount joining the second line at the largest text; `race.spec.ts` moves the pointer off Cooked's Undo snackbar after the tap (the taller meal sheet put the button under it, and that snackbar waits while the pointer is over it). Screenshot references re-recorded where their pixels changed. QA flow 66 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-16 | A new look, step 4 (Android; the web's port is next): Groceries. The line above the list's name says what is left to buy ("4 to buy") and the name is the screen's title; the quick-add field is the page's round field (`PillField`, which `SearchField` now uses too) with a filled + button; aisles are groups of 64 dp checkbox rows under pinned headings, the amount beside the name, the source a `LabelChip` (Back in stock in the person chip's colors); In cart has its heading in `onSurfaceVariant` with Clear cart beside it and rows on `surfaceContainerHigh`, struck through; swipes fill the row's shape; the aisle hint is a rounded note; the dialogs' titles are `DialogTitle`. Add to pantry: `SheetTitle`, its lines a group of rows on the field color that open in place with Add item's stepper (`QuantityStepper`, now shared, with each line's tag), unit, the field label over the date and the quick dates; Edit: `SheetTitle` and the sheet spacing of 19.11. The Groceries half of review batch B23 (PERF-04, CODE-09): another phone's change waits while the list scrolls (`rememberHeldWhileScrolling`), the list has content types, each row gets only its own facts (`backInStock`, `addedBy`, worked out in the view model) instead of the whole screen state, and the quick-add text and suggestions live in the view model (`quickAddText`, `suggestions`). Tests: `GroceriesTabScreenshotTest` and `GroceryRowFactsTest` (new); `GroceryRowTest` draws its rows as a group with the facts the view model gives them. Screenshot references re-recorded where their pixels changed. QA flow 67 | 5.3, 6.4, 19, DECISIONS, QA |
| 2026-11-16 | A new look, step 4 on the iPhone web app (the Android step's port): Groceries as in the app: what is left to buy above the list's name, the round quick-add field with a filled + (`PillField`, which `SearchField` now uses), aisles as groups of 64 px checkbox rows under pinned headings with the amount beside the name and the source as a `LabelChip` (Back in stock in the person chip's colors), In cart in `onSurfaceVariant` with Clear cart, its rows a step darker and struck through, swipes in the row's shape, the rounded aisle hint and the dialog titles; Add to pantry's lines as a group of rows on the field color with Add item's stepper (`QuantityStepper`, now exported with a test id), the unit, the date's label and the quick dates; Edit with the sheet title. The web half of review batch B23 for Groceries (WEB-11, WEB-13): the list holds another phone's change while it scrolls, rows are memoized with handlers that keep their identity and items kept across snapshots (`useKeepUnchanged`, now shared and keyed), and the quick-add suggestions are memoized. Pinned headings move below the screen header: the list switcher's menu opened under Dairy and eggs' heading, which took its taps. Pantry's old `.sn-group-header` is removed. Tests: `identity.test.ts` (moved, and by any key); the Groceries browser tests that switch lists now pick from the menu over the pinned heading (they caught it). Screenshot references re-recorded where their pixels changed. QA flow 68 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-16 | A new look, step 5 (Android; the web's port is next): Plan. "This week" above the title while this week shows; the week on a round bar of the row color and under it the row of days (19.12): seven buttons, today's filled, each named in full with "Show this day", a tap scrolling to that day (a jump with Remove animations on), sideways scrolling from 1.5× text; the bar and the row stay above the days. Today is the highlight card with a Today badge (under the title from 1.5× text); other days a `SectionTitle` heading over a group of rows, an empty slot a one-line row with its + and a slot with meals a row per meal, the slot's name over the meal's, the first carrying the slot's +. A meal row is one control with its sentence; cooks are person `LabelChip`s. *Go to this week* is a text button between the bar and the row; the empty week's sentence and Copy last week are a plain card with a tonal button. Add meal: `SheetTitle`, chips, *Something else* with its label above, a placeholder and a filled + at its end, Use it up and the recipes as groups on the `field` color, the round search field. The meal's sheet: `SheetTitle`, the servings as `CountStepper`, chips, Note, Save, and Cooked, Move and Open recipe as tonal buttons. Move: `DialogTitle`, `FieldLabel`s and filter chips on `dialogRow` (`SpoilNotFilterChip` takes a `color`). `StepButton` and the new `CountStepper` move to the design system; Mark opened uses `CountStepper` (its screenshots unchanged). *This week's ingredients* and *What did you use?* change with Recipes (step 6). Tests: `PlanWeekTest` (new); `PlanScreenshotTest` draws the whole tab with its header and bar; `ColorThemesContrastTest` for Cooked on nested rows and Move's chips. Screenshot references re-recorded where their pixels changed. QA flow 69 | 5.9, 19, DECISIONS, QA |
| 2026-11-16 | A new look, step 5 on the iPhone web app (the Android step's port): Plan as in the app: "This week" above the title, the week on a round bar and the row of days under it (today's filled, each named in full with "Show this day" as its description, a tap scrolling to that day, sideways from 1.5× text), both above the scrolling days; today as the highlight card with its badge (under the title from 1.5× text), other days a heading over a group of rows, one + per slot on its first meal, each meal one button read as one sentence with person `LabelChip`s; *Go to this week* a text button between the bar and the row; the empty week on a plain card with a tonal button. Add meal: the sheet title, filter chips, *Something else* with its label above, a placeholder and a filled + at its end, Use it up and the recipes as groups on the field color under the round search field. The meal's sheet: `CountStepper` for the servings, tonal Cooked, Move and Open recipe. Move: the dialog title and chips on the dialog row color. `StepButton` and the new `CountStepper` move into the kit (Mark opened uses it, its screenshots pixel-identical); `CookChip` gives way to `LabelChip`. *This week's ingredients* changes with step 6. Tests: `plan.spec.ts` gains the row of days (names, today, a tap bringing a day to the top, another week); its and `screens.spec.ts`'s day pickers look only in the list, since the day buttons share the `plan_day_` test ids' prefix; Plan's screenshots mask the day buttons' numbers and the days' headings, which move every week. Screenshot references re-recorded where their pixels changed. QA flow 70 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-16 | A new look, step 6 (Android; the web's port is next): Recipes, the recipe, cook mode and import (19.12). The box says how many recipes it holds above its title, has the round search field and the chips (Favorites with its star), and shows plain cards with the photo or the letter in a leaf and the star in a round button. A recipe: the hero (the letter in a leaf without a photo) overlapped by the page, round Back, star, Edit and ⋮ over it, the facts as pills, the 48 dp servings stepper beside Ingredients, the checklist and the numbered steps as groups of rows, tonal Add to grocery list and I cooked this, Start cooking in a bar. Cook mode: Back, the name and "Step 1 of 2" as a chip, a bar per step, the step on a card with its number in a leaf, and Back, Ingredients and Next joined. Sheets and dialogs: the add sheet's ways as rows, Paste a link and Change in the dialog style, Add to grocery list (and Plan's week's ingredients) with its lines as groups of rows and label chips, I cooked this with fields of the new look. The editor and the import preview as pushed screens; the browser's round Close, Back and address field, and its bars with rounded tops. New shared pieces: `PushedScaffold`, `BackButton`, `RoundIconButton`, `BottomActionBar`; `PrimaryButton` takes an icon, `StepButton` and `CountStepper` a size (and the stepper a value style and live announcing), `SpoilNotTextField` a `minLines` for multi-line fields. `RecipesTab` is split from `RecipesScreen` for its test; `RecipesViewModel.UiState.total` counts the box. Tests: `RecipeLookTest`, `RecipesTabScreenshotTest` (new); `RecipePagesScreenshotTest` adds the preview and the editor's header. 36 references re-recorded (Recipes' and Plan's week's ingredients), 8 added. QA flow 71 | 5.5, 19, DECISIONS, QA |
| 2026-11-17 | A new look, step 6 on the iPhone web app (the Android step's port): the box with how many recipes above its title, the round search field, Favorites with its star, and plain cards with the photo or the letter in a leaf and a round star; a recipe with its hero (the letter in a leaf without a photo) overlapped by the page, the round Back, star, Edit and ⋮ pinned over it, the facts as pills, the 48 px servings stepper beside Ingredients, the checklist and the numbered steps as groups of rows, tonal Add to grocery list and I cooked this, and Start cooking in the look's bar; cook mode with Back, the name and the step chip at the top, a bar per step (still a named progress bar, A11Y-12), the step on a card with its number in a leaf, and Back, Ingredients and Next joined; Add to grocery list (and Plan's week's ingredients) with its lines as groups of rows on the field color and label chips; I cooked this with fields of the look; Change in the dialog style with the pantry's products as chips; the editor as a pushed screen with multi-line fields of the look. New: `RoundIconButton`, `DetailScaffold`'s `header` ('pushed', 'overlay'), `ListChips` and `SelectAllRow` shared with Plan; the old `.sn-stepper`, `.sn-info-chip` and `.sn-cook__bar` classes are gone. Recipes stays view-only on the web (18.1). Tests: `recipes.spec.ts` checks the count above the title, cook mode's name and step chip, and the step's Back; its Start-cooking check scrolls to I cooked this first (the hero puts it below the fold); `a11y.spec.ts` follows the stepper's and cook mode's new classes. Screenshot references re-recorded where their pixels changed (the household ones' only change was a date mask 2 px wider, so they keep their bytes). QA flow 72 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-17 | A new look, step 7 (Android; the web's port is next): Your kitchen, Settings, Household, Notifications and About (19.12), with review batch B24 (PERF-03, PERF-09, PERF-10). Your kitchen: this month's name above the title, the month as Home's `primary` card with the percentage in `HeroNumber`, the 112 dp ring and the friendly line; the last six months and the reasons on plain cards (the chosen month on `secondaryContainer`, its details in a box of the page's color, thrown away striped and outlined on `tertiaryContainer`); the streak as an accent card with the days large. Settings: the account as the highlight card with the initial in a leaf and Resend email in a nested row; Household and Notifications, Data (Export is the row itself; crash reports moved here as a switch row) and the tour with About as groups of rows with icon tiles; Appearance on a plain card with Theme and Units as connected groups and the colors in a grid of up to four; Sign out a full-width tonal button, Delete account and Clear household data kept as error text buttons. Household, Notifications and About are pushed screens of the look (join requests as the highlight card, members as rows with initials, the invite on a plain card; switch, check and radio rows; the version row and privacy card); Settings' dialogs take `DialogTitle`. B24: the charts grow in the draw phase, with the stripes and the ring's dashes made once per size; a tab switch is one 150 ms fade of the screen on top (shared axis stays for pushed screens), told apart by each entry's tab in its metadata (pushed routes are `PushedRoute`s, which carry their tab); `Motion` holds the durations, easing and transitions; Remove animations is followed while the app runs (`LocalReduceMotion`, watched once by the theme). 6.4 no longer lists a container transform and a spring on check-off. New shared pieces: `PlainCard`, `ActionRow`, `SwitchRow`, `IconTile`, `RowLines`, `OnPrimaryLegend`, `UsageRingColors.onPrimary`, `PushedScaffold`'s `eyebrow`, `HeroNumber` and `AccentNumber`; `Segmented` is removed. Tests: `SettingsScreenshotTest` and `ConnectedButtonGroupTest` (replacing `SegmentedTest`) new; Your kitchen's, Household's, Notifications' and About's screenshots draw the whole page. Screenshot references re-recorded where their pixels changed (Home's and the theme gallery's are byte for byte the same). The Insights and tab-switch benchmarks wait for the run after step 8 (19.13). QA flow 73 | 5.6, 5.7, 6.4, 6.5, 19, DECISIONS, QA |
| 2026-11-17 | A new look, step 7 on the iPhone web app (the Android step's port): Your kitchen with this month above its title, the month as Home's primary card (the percentage large, the counts, the 112 px ring and the friendly line), the months and the reasons on plain cards with the chosen month's details in a box of the page's color, and the streak as an accent card with the days large; Settings with the account as the highlight card (the initial in a leaf, Resend email in a nested row), Household and Notifications, Data and About as groups of rows with icon tiles, Appearance on a plain card with Theme and Units as connected groups and the colors in a grid of up to four, and a tonal Sign out; Household, Notifications and About as pushed screens of the look (join requests as the highlight card, members as rows with initials, switch, check and radio rows, the version row and privacy card); Settings' dialogs take the dialog title. Your kitchen's charts grow with CSS animations, not React state per frame (review WEB-13, the web's part of B24). New in the kit: `ActionRow`, `SwitchRow`, `ChoiceRow`, `IconTile`, `GroupHeading`, `DetailScaffold`'s `eyebrow`, `.t-hero-number` and `.t-accent-number`; `Segmented` removed. The old streak plurals (`insights_streak_days`, `insights_streak_never`) are removed from the shared strings now both apps use the new ones. Tests: `home.spec.ts` checks Your kitchen's month line, the ring's name and the headings, `settings.spec.ts` the account card, a row read as one button and the page's headings, and the kit test covers `ConnectedButtonGroup` in place of `Segmented`. Screenshot references re-recorded where their pixels changed (Home's are byte for byte the same). QA flow 74 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-17 | A new look, step 8 (Android; the web's port is next): Welcome, Sign in, Create account, Reset password, the household gate, the tour and Update required (19.12). Welcome: the jar in a 208 dp leaf, the name in Fredoka (`Wordmark`), the tagline, and Create account and Sign in as 60 dp buttons at the bottom, on the page's color. The signed-out forms are pushed screens with fields 18 dp apart; a wrong email or password shows on the password field (outlined, with its icon and message) and moves the focus there, an email in use or a weak password on its field, anything else under the form; `ErrorText` has the error icon everywhere. The gate: the page's header with "Welcome, Sam" and a round ⋮, Create and Join on plain cards, the join request in flight as the highlight card, the join dialog's title in `DialogTitle`. The tour's card: the dialogs' surface, 28 dp corners, `DialogTitle` and a filled round Next. Update required: its icon in a leaf, the title in `SheetTitle`. `PlainCard` gives fields on it the page's color. Tests: `AuthErrorsTest` (new). Screenshot references re-recorded where their pixels changed (Welcome's also under the quota banner). QA flow 75 | 5.1, 19, DECISIONS, QA |
| 2026-11-17 | A new look, step 8 on the iPhone web app (the Android step's port), the last: Welcome with the jar in a large leaf, the name in Fredoka, the tagline and Create account and Sign in as 60 px buttons, then the line about the Home Screen; Sign in, Create account and Reset password as pushed screens, a field's server error on that field with the focus moved there; the gate with the page's header and round ⋮, Create and Join on plain cards and a request in flight as the highlight card, the join dialog's title in the dialog style. `ErrorText` has the error icon, a field on a plain card takes the page's color (Week starts on's box shows on the Appearance card), and a button's `.t-button-medium` or `.t-button-large` now wins over the button's own weight, so the labels of steps 6 and 7 (Plan, Recipes' sheets, Settings, Household) are as bold as in the app. Tests: `household.spec.ts` checks a wrong password on the password field, focused, after a real failed sign-in. Screenshot references re-recorded where their pixels changed. QA flow 76 | 18.2, 19.13, DECISIONS, QA |
| 2026-11-17 | The new look's baseline profile and benchmarks (Android; 19.13, review 08's B23 and B24 deferred to this run): the profile regenerated (17,346 → 17,651 rules, with the next row's fix), its journey opening Your kitchen by the card's test tag (the "See your kitchen" button it looked for went in step 2); `JankBenchmark` (new) keeps review 08's scenarios for every tab, the sheets and typing; `PantryScrollPerfTest` also seeds 150 grocery items, 40 recipes, three weeks of meals and six months of counts, each only where missing; `baseline-profile.sh --jank` runs it a test at a time and `benchmark-summary.py` prints the janky-frame share. Measured headless on the Mac's GPU, with an A/B against the build before the look (`98eb650`) on the same day: cold start to Home's cards 757 ms (710 ms on 2026-11-13); the first Pantry scroll P99 8.0 ms with 96 frames an iteration (2026-11-13: 21 ms, 62 frames); Groceries' quick add 13% janky against 36% before the look, Plan's add sheet 6% (review 08: 12.5%), tab switches and Add item as before; Your kitchen still about half its frames late while the charts grow. Found: Pantry's search drew on every vsync while typing (fixed the same day, next row), and Plan's first scroll compiles two shaders the old look didn't need (left open). The table is in 13.1 | 13.1, 19.13, RUNBOOK, QA, DECISIONS |
| 2026-11-17 | Pantry's search stops animating the list (Android; found by `JankBenchmark`, 13.1): a new search, filter, sort or grouping replaces the rows at once, the list composed afresh for it (`key` on the query, held with the rows while the list scrolls, `ShownRows`), so no row fades or slides; rows still animate when the food changes. Another phone's changes are told from every batch instead of the rows shown, so a row that a wider search or filter brings back is no longer highlighted for 1.5 s as if another phone had added it (a bug since the highlight came in). Measured the same day, alternating with the build before it: typing "item 12" draws 54–56 frames an iteration instead of 96, 23–31% janky instead of 94–95%; Pantry's steady scroll unchanged. Baseline profile regenerated for the renamed list code. Tests: `PantryListMotionTest` (new) times how long the tab takes to settle: at once after a search, clearing it and a new sort (368, 1,568 and 464 ms before the fix), still animating for a row used up and highlighting another phone's new batch. The web's Pantry has the same highlight tracking and gets it in its port. QA flow 77 | 6.4, 13.1, DECISIONS, QA |
| 2026-11-18 | Pantry's search fix on the iPhone web app (the Android row's port), and Groceries' list switch on both: the web's Pantry tells another phone's changes from every batch, held with the rows and their query while the list scrolls, so a row that a wider search, filter or sort brings back is no longer highlighted (web rows never faded or slid; the highlight was the only animation, three of them on clearing a search in the test). Groceries tracked the open list's rows without knowing the list, and right after a switch the old list's items still show under the new list, so switching lists highlighted every row of the new list for 1.5 s (Android and web; checked by tests first): the tracker now takes a scope, the state says which list its items belong to (`itemsListId` on Android, the items listener's list id on the web), and a new list's first items are a first load. "Sam added Eggs" follows the same list id, so a switch can't announce what was already on the other list (found by reading the code, not by a test: Android, with no time limit on it, would announce every such item someone else made; the web only those made in the last minutes). Tests: `pantry.spec.ts` (a search, a filter and a sort highlight nothing and leave no animation running; another member's new purchase is highlighted with the search empty and while searching), `groceries.spec.ts` and `GroceryListSwitchTest` (switching both ways highlights nothing; another phone's new item still is; both failed before the fix, 1,600 ms to settle on Android), and the trackers' scope in `RemoteChangeTrackerTest` and `remoteChanges.test.ts`. QA flow 78 | 6.4, 18.2, DECISIONS, QA |
| 2026-11-18 | Web test fix: Home's screenshot at the largest text size (`a11y.spec.ts`, `home_font3`) failed on some days. At AX5 the date above the title takes one line on "Monday, Nov 16", the day the reference was recorded, and two on "Wednesday, Nov 18", so the whole page moved about 50 px under the mask. The test now sets the line to "Wednesday, Nov 18", the longest weekday, before the shot and no longer masks it, so the picture also shows the date wrapping whole; the reference is re-recorded with it (the rest of the page is unchanged). The app is unchanged | 18.2, DECISIONS |
| 2026-11-21 | Two flaky browser tests and a third found while checking them (web only). A row swipe let go before React drew its last move was judged on an earlier, shorter distance and sprang back: `useSwipe` now decides on the last move's distance, kept with the drag (`swipeDirection`, unit tested), so a quick swipe on a busy phone acts as far as it went; this failed `iphone.spec.ts`' edge-swipe check-off under a full run's load, and a new `iphone.spec.ts` test sends a whole swipe in one task (it fails on the old code). `notifications.spec.ts` tapped Turn on just after a reload while Home was still on the cache, and the Offline banner going moved the line up under the tap: the test now waits for the server's answer after each reload (`reloadHome`); `pantry.spec.ts`' swipe waits the same way before measuring the row. Its other failure, a run into the 90 s timeout, didn't come back in 8 full runs; the browser tests now stop a click or fill after 30 s (`actionTimeout`), so a hang names its step. The Offline banner showing on every start until the server answers is unchanged in both apps | 18.2, 18.7, DECISIONS |
| 2026-11-21 | The Offline banner waits 2 seconds (both apps): it shows once a screen's data has come from the cache for 2 s without a break and goes as soon as the server answers. Opening a screen and Plan's next and previous week read the cache first and the server a moment later, and the banner showed for that moment, moving everything under it down and back up (a tap could land on the wrong row). Android: `OfflineBanner(offline)` in `core/designsystem` waits (`OFFLINE_BANNER_DELAY_MS`) and Home, Pantry, Plan, Groceries and Recipes pass their flag to it; `OfflineBanner()` still draws it, so the screenshots are unchanged. Web: `OfflineBanner({ offline })` with `useTrueAfter` in `core/hooks.ts`, and a hidden `offline_waiting` mark while it waits. Tests: `OfflineBannerTest` (Robolectric, the test clock) and `useTrueAfter`'s cases in `hooks.test.tsx`; the browser tests wait for the server with `expectFromServer` (support.ts) instead of the banner's absence, and `quota.spec.ts` gives the banner 10 s to show. Checked by hand in the browser: paging Plan's weeks back and forth flashed the banner 4 times in 8 changes before and none after. QA flow 79 | 9.5, 18.7, DECISIONS, QA |
| 2026-11-21 | Four fixes the owner asked for, on both apps where they apply. **Pantry's search field** shows what was typed at once (`PantryViewModel.searchText`); it showed the list's state, rebuilt off the main thread and so a little late, and lost or doubled letters with the cursor behind them ("tem 12i" after typing "item 12" on the emulator; the web's field was fine). **A new search, filter, sort or grouping starts the list at its top** on both apps; with nothing in Use first, taking a filter off left the list on the filtered list's first row. **Food names are saved with every word capitalized** (`NameCase` on both apps, 8.1) for pantry and grocery items however they are added, and the name fields capitalize words on the keyboard. **Groceries' title and profile button** sit where the other tabs have them (19.7): the 48 dp list switcher now takes only the title's line in the header, on both apps. Tests: `NameCaseTest` and `nameCase.test.ts` (new), `PantrySearchAndFiltersTest` and `TabHeaderAlignmentTest` (new; each fails on the old code), the service tests expect capitalized names, `JankBenchmark`'s typing tests check the field shows exactly what was typed, and browser tests for the list's top and Groceries' header. Screenshot references re-recorded where their pixels changed. QA flow 80 | 5.2, 8.1, 19.7, DECISIONS, QA |
| 2026-11-21 | Release 1.0.0 (build 13, commit `744d251`), the first without a beta number, through App Distribution; the iPhone web app from the same commit to spoilnot-prod (its first prod deploy since 2026-10-31, with the review's fixes and the new look); `minSupportedBuild` 13 and `minWebBuild` 3; then the rules held back since 2026-11-08 (8.1, 8.5, 5.1, 5.9) to spoilnot-dev, checked, and spoilnot-prod | 13.3, RUNBOOK, QA |
| 2026-11-22 | Tests and dead code (review batch B28; findings CODE-01 and CODE-08; BASE-01 was fixed by #118). Android: v1's per-product pantry list and product detail save are deleted (`PantryList.build`, `PantryGroup`, `updateProduct`, `ProductEdit`, `PantryLimits.BATCH_LIMIT`); Home's Running low keeps `PantryList.rows`; the cases that still apply move to `PantryItemsTest` and `planEdit`'s tests, and the two-phone rename goes through the Edit window. `TabNavigator.visible` now builds `AppShell`'s visible entries. New tests: a two-phone `GroceryFlowTest`, `ClearHouseholdDataUiTest`, and the opt-in `SharePreviewTimingTest` (`@TimingTest`, `timing=true`). `JoinAndSignOutUiTest` no longer loses its Continue tap to the keyboard sliding in (`closeKeyboard`); the web screens test taps Plan's Next week once the week has come from the server and names a lost tap. Six unused string keys go (`recipe_delete_title`, `plan_clear_title`, `settings_account`, `insights_counts`, `action_export`, the web's `web_not_configured`). No change on screen | 5.2, 13.1, RUNBOOK, DECISIONS |
| 2026-11-22 | Smaller downloads and faster CI (review batch B26: EFF-06, EFF-07, EFF-08, BASE-03, BASE-05, CODE-05). **Android:** the release APK leaves out the libraries' `.proto` sources, Kotlin's reflection metadata and the coroutines debug probes, ships only the ARM native libraries (release only; the benchmark build keeps every ABI), and bundles Manrope and Fredoka as subsets (`scripts/subset-fonts.sh`, the full fonts in `tools/fonts`; `FontSubsetTest` checks every string, code literal and amount against them). The prod release APK went from 5,048,996 to 4,621,214 bytes (−8.5%) and its download from 4,334,885 to 3,967,285 bytes (−8.5%): fonts 170 → 59 KB compressed, `.proto` files 222 KB, x86 libraries 34 KB, metadata 13 KB. Turbine, `ui-tooling` and `ui-tooling-preview` and the instrumented tests' unused `kotlinx-coroutines-test` are removed (MockK is used since the review). **Web:** Firebase, React and the other libraries in chunks of their own, so an app-only release downloads about 113 kB gzipped of code instead of 387 kB; `licenses.json` and the non-Latin font subsets are cached when first used, not precached (21 → 18 entries, 1,615 → 1,445 KiB, 550 → 490 kB gzipped); the size warning at 750 kB no longer shows. Lighthouse (same day, alternating with main's build): performance 90 against 91, accessibility 100, largest contentful paint 3.7 against 3.5 s simulated, 183 against 205 ms observed (18.6). **CI:** each job runs only when its files changed, the web job runs in Playwright's image, and the Android job compiles the instrumented tests; CLAUDE.md's finishing checks list every check CI runs. CI on this change's own runs (every job, since `ci.yml` changed): Android 368–524 s against a 284 s median (the instrumented tests' compile, and a cache that only partly matched), web 348–350 s against 346 s; the saving is in the jobs a single-area change no longer runs (13.2). Tests: `FontSubsetTest`, `runtimeCache.test.ts`, `runtime-cache.spec.ts`. Welcome's screenshots (also under the quota banner) re-recorded: the static Fredoka's glyph edges anti-alias a little differently; every other screenshot matches pixel for pixel. QA flow 81 | 6.4, 7.3, 12.2, 13.1, 13.2, 18.5, 18.6, DECISIONS, QA, RUNBOOK, CLAUDE.md |
| 2026-11-22 | Cooked offline shows at once (both apps): a meal's `cookedAt` is read with the server time estimated, so a meal marked Cooked without a signal shows *Cooked* and *Not cooked yet* at once instead of when the server confirms it, and Cooked can't be pressed again meanwhile (the rules refuse a second one since 2026-11-09, 8.5 invariant 10). New tests also show that removing a cooked meal and Undo keep it cooked, online and offline: unit tests of each app's meal read, two offline tests in `PlanFlowTest`, an offline step in `race.spec.ts` and a Remove-and-Undo test in `offline.spec.ts` in WebKit; QA flow 82 | 5.9, QA, DECISIONS |
| 2026-11-22 | Honest reminder times (both apps): GitHub started 71 of about 500 scheduled reminder runs in a week, so a 9:00 digest came about 3 hours late (0.4 to 7, 10.4). The apps stop promising the hour: Settings' row says "Daily, after 9:00 AM" (was "shortly after"), the time's helper says it comes after the time, often a few hours later, and that nothing is sent after 10:00 PM, so an evening time can be skipped (was "It arrives shortly after this time."), the explanation and You're set say "after" the hour (were "around"), and the battery hint no longer blames the phone for late reminders. The job and the hours offered are unchanged. `NotificationPrefs.LATEST_HOUR` and `NotificationRules.LATEST_HOUR` (22) name the job's limit, with tests; the Notifications page's screenshots (both apps, 1.0× text) and Android's Settings row re-recorded; QA flows 35, 57 and 59 updated and flow 83 | 5.4, 10.2, 10.4, QA, DECISIONS |
| 2026-11-22 | Actions settings: only GitHub's own actions plus `gradle/actions/setup-gradle` and `gitleaks/gitleaks-action` may run, and every action must be pinned to a full-length commit SHA (a repository setting; all 28 references were already pinned; checked by re-running main's CI and secret-scan). The jobs' three keys stay repository secrets, and the docs no longer say the `production` environment holds them (owner's choice) | 10.4, 12.2, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-11-22 | On-time reminders: a Google Apps Script in the owner's Google account starts the reminder job through `workflow_dispatch` every quarter hour (`backend/reminder/apps-script/trigger.gs`, six tests in `test/trigger.test.ts`), with a fine-grained token (this repository, Actions: read and write) kept as a script property, so a digest arrives about a minute after its time instead of hours later; GitHub's schedule stays as the backup. The restore moves to a `restore` environment whose required reviewer is the owner. The quota simulation's planning figure becomes 120 runs a day (about 14 households, from 17). The apps' wording changes once a day of runs shows the starts on time | 9.7, 10.4, 10.6, 12.2, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-11-23 | The reminder job reads only the users who may be due (B25, review EFF-04): it keeps `nextDigestAt` on each profile itself and reads those whose time has come, those whose profile changed since its last run (`updatedAt`, which both apps stamp) and once a day everyone with reminders on. Same digests at the same runs; no app, rules or index change. About 18 households fit at 120 runs a day, from about 14.5 | 8.2, 9.7, 10.1, 10.3, 10.4, 10.5, 12.4, RUNBOOK, PRIVACY |
| 2026-11-23 | Plan's first scroll is smooth again (Android; DESIGN 13.1's open item): the two GPU programs it compiled are Android's stretch overscroll, drawn when a list is pulled past its end, which Plan's short week reaches in the benchmark's first flings. `StretchOverscrollWarmUp` compiles them ½ s after the start-up screen reports itself drawn, by stretching a one-row list for two frames under the tab bar, where nothing of it shows. Measured the same day against `main`: no programs compiled on Plan's first scroll in 20 iterations (`main`: 2 in every iteration that reached the end, 12 of 15), P99 11.5 against 24.7 ms and 7.3% against 14.6% janky in those iterations; Home's first scroll, tab switches and cold start unchanged or better. Baseline profile regenerated (17,691 rules). `tapUntil` in the benchmark driver retries a row that went stale while a list settled. RUNBOOK says how to find what a late frame did in the benchmark's traces. Tests: `StretchWarmUpTest` (new). No change on screen | 13.1, 19.11, RUNBOOK, DECISIONS |
| 2026-11-24 | Build updates (Dependabot's open Android updates but Compose): AGP 9.5.2, which configures the release variants again (9.4.1 since 2026-10-15, DECISIONS 2026-10-31 and 2026-11-14), Gradle 9.9.2, Robolectric 4.18.1 and error-prone annotations 2.53.0 (the Gradle constraint). Dependabot no longer skips AGP 9.5.0 and 9.5.1. Compose BOM 2026.11.01 follows in its own change: it needs `compileSdk` 37.1 or later and replaces two APIs the app uses | 12.2, RUNBOOK, DECISIONS |
| 2026-11-24 | Compose BOM 2026.11.01 (Compose 1.13, Material 3 1.5; Dependabot #152): `compileSdk` 37.2, which Compose 1.13 requires (`targetSdk` stays 37); `ExposedDropdownMenu` imported as Material 3 1.5's extension in Groceries' quick add and Pantry's forms; the keyboard focus ring rebuilt on `getFocusedRect`, since Compose 1.13 made `onFocusedBoundsChanged` a no-op, with its first test (`FocusRingTest`: the ring beside the focused button, after a move by code and after Tab, none for touch); the accessibility canary now checks only the app's sheet, since Material 3 1.5's own sheet passes the touch-target check too. Screenshots unchanged; baseline profile regenerated (17,789 rules) | 6.8, 7.6, 13.1, RUNBOOK, DECISIONS |
| 2026-11-24 | Reminder times on time (both apps): after a day of the Apps Script trigger (106 runs, one every quarter hour, a median of 22 s after it, none missed; 10.4) the apps name the hour again: Settings' row "Daily at 9:00 AM" (was "Daily, after"), the time's helper "It arrives within a few minutes of this time." (was "often a few hours later" and the 22:00 limit), the explanation and You're set "at 9:00 AM" (were "after"), and the battery hint "If reminders arrive late" again. Tests, screenshots of Settings' Notifications page (both apps) and Android's row re-recorded; QA flows 35, 57, 59 and 83 updated | 5.4, 10.2, 10.4, QA, DECISIONS |
| 2026-11-24 | Docs catch-up (review batch B27: CODE-02, CODE-03, CODE-04, CODE-06, BASE-04, BASE-07). DESIGN's lines that still described v1 now describe the app as it is: both platforms (header, summary, 1, 2), the public repository (2, 3, 15), the pantry's rows per purchase and no product detail (5.2, 6.3), Home's cards (6.3), the wireframes with five tabs and no All chip (6.6), the feature packages (7.2), the field limits (8.1), `pendingJoin`, `recentShelfLifeDays` and the activity's `productId` and `recipeId` (8.2), versioning without migration scripts (8.6), every listener (9.1), the reminder workflow (10.4), what CI checks (13.2), the roadmap (16) and the layout (Appendix B); section 17's one out-of-order row (the 2026-10-18 baseline profile) moved to its date, unchanged. Each repeated fact has one home that the other docs link to: platforms DESIGN 1, repository visibility DESIGN 2, today's quota figure RUNBOOK's *Check quota usage* (9.7 the method), field limits 8.1 with the rules, listeners 9.1, reminder timing 10.4, the restore's contents RUNBOOK once, the layout Appendix B, held library versions the version catalog. README and QA.md cover the planner, the tour, the web app, the new look and on-time reminders; QA.md is for both apps, with an iPhone column and flow 84. CLAUDE.md names `HouseholdWriter.apply`, the meal plan's and activity's listeners, what `core/firebase` holds and the `adb` path; RUNBOOK the `adb` path. About's licence list (Android) adds the two bundled fonts, Manrope and Fredoka, with their SIL Open Font License from AboutLibraries definitions in `app/aboutlibraries` (`AboutLicensesTest`); the unread copies in `assets/licenses` are gone. `FieldLimitsTest` and the web's `field-limits.test.ts` check each app's limits against `firestore.rules` | Header, summary, 1, 2, 3, 5.2, 5.6, 6.3, 6.5, 6.6, 7.2, 8.1, 8.2, 8.6, 9.1, 9.7, 10.4, 12.3, 13.2, 15, 16, 17, 18.3, Appendix A, Appendix B, README, QA, RUNBOOK, CLAUDE.md, DECISIONS |
| 2026-11-25 | The remeasure's three small findings (review 13: REM-01, REM-02, REM-03). **Warnings:** Kotlin 127 → 16 and lint 18 → 6, with no change anyone sees: the tests' `v2` rules and opt-ins, Material 3 1.5's sheet state for form sheets and `SpoilNotSheet`, the needless `!!`, `SyncLog`'s preference writes, the unused `notif_explainer_body` (both apps); what is left and why is in DECISIONS. **Benchmarks:** `JankBenchmark`'s quick-add test expects "Item 12", since the field capitalizes words (#142), so `baseline-profile.sh --jank` passes again (all 13 tests; quick add 5.9 / 16.2 / 22.2 ms, 13.8% janky, against 13.0% on 2026-11-17, 13.1); `--jank` keeps a failed test's report, and only a run that wrote the profile asks to commit it. **Docs:** `web/` passes `npm audit` (deepmerge no longer listed); the web precache is 18 entries. Unit tests and screenshots unchanged | 12.2, 13.1, 18.6, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-11-25 | The on-time trigger's emails say what went wrong: a refused token (401), lost access (403, 404) or a refused request emails the owner at once, as before, with what to fix; GitHub's own errors (a 5xx, 429, or no answer, which the script now catches) email only when a quarter hour's run still hasn't started 10 minutes in, saying it is GitHub's side and needs nothing. Each kind is limited to once a day on its own, so a GitHub warning never hides a token that stops working later that day. Prompted by two 500s on 2026-11-25 (the 15:45 and 16:15 UTC runs started 3 and 2 minutes late) that sent the token warning. Five new tests in `test/trigger.test.ts`; the owner pastes the new script into Apps Script (no new `install`) | 10.4, RUNBOOK, DECISIONS |
| 2026-11-25 | The in-depth review of November 2026 is in the repository (`docs/reviews/`: reports 00 to 11, PLAN, ROADMAP as report 12, and the remeasure as report 13). Its two security reports, 01 (data access, backend and supply chain) and 02 (Android and web clients), and the other sections' security items were kept out of the repository until every fix had shipped; they are published cleaned up, with each finding's severity, fix, pull request and the date it went live, and without reproductions. ROADMAP names the security batches S1 to S4 and adds S5 and S6 from the security reports' Ideas | 17, DECISIONS |
| 2026-11-25 | Release 1.1.0 (build 14, commit `49f992a`, tag `v1.1.0`) through App Distribution, with the owner's notes; the iPhone web app from the same commit to spoilnot-dev, then spoilnot-prod, each after the full test gate (493 unit, 62 browser and 3 preview tests). It carries everything merged since 1.0.0: the on-time reminder wording (#149, #162), Cooked offline at once (#148), smaller downloads (B26, #144), tests and dead code (B28, #145), Plan's smooth first scroll (#158), the build and Compose updates (#159 to #161), the fonts in About (B27, #163) and the remeasure's fixes (#164). The rules are unchanged since 1.0.0, so none were deployed; `minSupportedBuild` stays 13 and `minWebBuild` 3, since nothing in 1.1.0 needs older builds to update | 13, DECISIONS |
| 2026-11-25 | Keys, workflows and the owner's machine (review batch S6). **Workload identity:** the reminder job, the nightly export and the restore sign in with Workload Identity Federation once the owner has set up a pool in `spoilnot-prod` (this repository and `main` only) and the repository variables: GitHub's OIDC token for the run becomes an hour's token of the job's own service account, so no key exists. The job writes Google's credential file itself, so no outside action is added. **One service account per job:** `export-job` only reads; `restore-job` and each project's `reminder-job` write. **Safe before the owner's steps:** each job uses a key until its variables are set, its own key on one line when stored, else today's prod key, and gets no key once they are. Install steps can't ask for an OIDC token. Each run logs how it signed in and as which account. **gitleaks** allows only the Google API key in `google-services.json`, not the whole files (a planted private key, token and client secret in one are caught now), and runs a pinned 8.30.1. **The owner's machine:** npm runs no install scripts there, and the repository's scripts install with `--ignore-scripts`. **Sign-up limit:** 10 an hour per IP where the console allows it. The console steps, dry runs and key removal are the owner's (RUNBOOK) | 10.4, 12.1, 12.2 (controls 2, 8, 9), RUNBOOK, SECURITY_REVIEW, ROADMAP |
| 2026-11-25 | Less on the lock screen, fewer ways in (review roadmap S5, from the Ideas of reports 01 and 02). **Lock screen:** the reminder job sends Android digests with `visibility: private`, so a locked phone that hides sensitive notifications shows Android's "Contents hidden" instead of food and meal names (owner's choice: Android's own public version, since FCM can't send one of the app's); a locked iPhone already shows only "Notification" by default (Show Previews). **Web CSP:** `connect-src` names Firestore, Identity Toolkit, Secure Token, Firebase Installations and FCM registrations instead of `*.googleapis.com`. **Android manifest:** Firebase Auth's exported `GenericIdpActivity` and `RecaptchaActivity` are removed; email and password never open them. **Remove member** also replaces the invite code in the same batch, on both apps (owner's choice), and the confirmation says so. **Restore** writes only documents whose ID and fields have a shape the rules accept, skipping and counting the rest. Tests: `job.test.ts` (visibility), `shapes.test.ts` and `backup.test.ts` (shapes, against the rules file), the restore integration test with a wrong-shaped file, `ExportedComponentsTest`, `HouseholdViewModelTest`, `HouseholdFlowTest` and the web's `household.spec.ts` (the old code stops working), `tests/preview/csp.spec.ts`. Ships with the job on merge, the next Android release and the next web deploy | 5.1, 10.3, 12.2, 13.4, 18.4, 18.6, RUNBOOK, QA, SECURITY_REVIEW, DECISIONS |
| 2026-11-26 | Release 1.1.1 (build 15, commit `d7b389b`, tag `v1.1.1`) through App Distribution, with the owner's notes; the iPhone web app from the same commit to spoilnot-dev, then spoilnot-prod, each after the full test gate (493 unit, 62 browser and 7 hosting-header tests). It ships S5's app parts (#169): Remove member also changes the invite code on both apps, the web's narrower `connect-src` (checked live on prod), and Android without Firebase Auth's two unused activities. S6 (#170) needs no release. No rules deploy (unchanged since 1.0.0); `minSupportedBuild` stays 13 and `minWebBuild` 3, as for 1.1.0 (DECISIONS 2026-11-25): an older build that removes a member just leaves the code as it was. The owner's iPhone check is QA flow 85 | 13, QA |
| 2026-11-26 | S6's owner steps: `ignore-scripts` is on on the owner's Mac; the sign-up limit per IP stays at Firebase's 100 an hour, because the console lowers it only for up to 7 days (12.2 control 2 rewritten). Workload identity stays optional, and the jobs keep today's keys until the owner sets it up | 12.2, RUNBOOK, SECURITY_REVIEW, ROADMAP, DECISIONS |
| 2026-11-30 | S6 done: the owner set up workload identity on 2026-11-26 (the pool and provider in spoilnot-prod, `export-job` and `restore-job`, the grants, the five repository variables). A dry run of each job and every live run since signed in with it ("Signed in with workload identity as …"). On 2026-11-30 the owner deleted the reminder job's JSON keys in both projects and the secrets `FIREBASE_SERVICE_ACCOUNT_JSON` and `…_DEV`; `EXPORT_ENCRYPTION_KEY` stays. The workflows keep the key fallback, unused | 12.1, 12.2, RUNBOOK, SECURITY_REVIEW, ROADMAP, DECISIONS |
| 2026-12-04 | Dependencies: `npm audit fix` in `firebase/` (Firebase CLI 15.38.1, `tar` 7.5.24, `ws` 8.23.1), `web/` and `backend/reminder` (`websocket-driver` 0.8.3 and the rest within range), and Dependabot's `fast-xml-parser` 5.12.1 for the reminder job (#177). `tar` 8 in `firebase/` waits for a Firebase CLI release that allows it (owner's choice). Nothing anyone sees changes. | 12.2, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-12-04 | The web app's layout for wide windows (840 px and up, a computer's browser): a navigation rail, headers aligned with the content, sheets as centered dialogs, Home in two columns, Pantry's Edit item beside the list, Plan's whole week, Recipes beside the open recipe, Groceries' aisles in two columns. Phones are unchanged. New `desktop` Playwright project with `wide.spec.ts`; QA flow 87 | 18.1, 18.2, 18.7, 18.9, RUNBOOK, QA, DECISIONS |
| 2026-12-04 | Web test fix: `pantry.spec.ts`' "a search, filter or sort changes the rows at once and highlights none" failed now and then, on `main` and in CI on #187, from two causes in the test, none in the app. Its own setup's rows sometimes reach the phone in two snapshots, and the app rightly highlights the later ones as another phone's for 1.5 s (6.4); the test cleared its search within that time, so it counted those fades (1 to 4, named in a trace as `sn-remote-fade` on the setup's rows, restarted on the rows the search had hidden) as if the search had started them. The Pantry tests now wait for the setup's highlights to end before they start. Run as copies on two workers (`--repeat-each`), two copies started in the same millisecond named their households alike, and one seeded the other's, which then stayed empty: browser tests name households with `uniqueHouseholdName` (Pantry's so far), and `householdId` fails when two households share a name instead of picking one. The test passed 60 of 60 runs afterwards (before, 3 or 4 of every 30). The app is unchanged | 18.7, DECISIONS |
| 2026-12-05 | The keyboard leaves with a closing sheet (owner's report: after Back closed Add item, the keyboard stayed about a second). On Android `SpoilNotSheet` takes the focus out of its fields as soon as the sheet starts to close (Back, a tap outside, a drag past the threshold, `hide()`), so every sheet with a text field is covered; on the web a drag down that dismisses blurs the field at once. Tests: `SpoilNotSheetTest` (Back and `hide()`) and the web's kit test (drag). | 6.5, 18 |
| 2026-12-04 | The status bar's and navigation bar's icons follow the app's Appearance setting, not the phone's dark mode (owner's report: on a light theme the clock, battery and Wi-Fi could not be seen). `MainActivity` sets the theme through `SpoilNotAppTheme`, which applies edge-to-edge again with dark icons for a light app and light icons for a dark one whenever Appearance or the phone changes; a recipe's photo gets a band of the page color behind the status bar. New `SystemBarsTest`; QA flow 88. The web app's `theme-color` already followed Appearance; nothing changes there | 6.4, 18.2, 19.12, QA, DECISIONS |
| 2026-12-05 | Release 1.2.0 (build 16, commit `2e1c2c6`, tag `v1.2.0`) through App Distribution, with the owner's notes; the web app from the same commit to spoilnot-dev, then spoilnot-prod, each after the full test gate (499 unit, 69 browser and 7 hosting-header tests; on the prod run `csp.spec.ts`'s sign-up flow passed on its retry). It ships the wide-window web layout (#188), the keyboard leaving with a closing sheet (#187), status bar icons that follow Appearance (#190) and the dependency updates (#186). No rules changed since 1.1.1, so none were deployed; `minSupportedBuild` stays 13 and `minWebBuild` 3. | 13 |
| 2026-12-05 | Web fix: Groceries' quick add dropped an add made before the list had loaded, which is why `csp.spec.ts`' sign-up-to-reset flow under the hosting headers failed now and then (2026-12-04 locally, 2026-12-05 in the prod web deploy, both passing on retry): the test adds Eggs about 100 ms after the household is created, while the lists listener waits for the creation to reach the server and listens again 250 ms after (9.1's `retryAfterOwnWrites`); a trace showed the Add tap during that wait, no write, no error, and the list arriving about 300 ms after the creation's ack, with "Eggs" still in the field. Reproduced with `--repeat-each=20 --retries=0`: 2 of the first 16 runs failed this way (the run's other failures came from the Mac sleeping mid-run). An add is now kept until the list and its own items have loaded, then made and checked for Already on the list against that list (right after a switch it was checked against the old list's items). New browser test in `groceries.spec.ts` (the listen channel blocked: the text stays and nothing is written, then it is added once); it fails without the fix. Afterwards the CSP test passed 20 of 20 runs (`--repeat-each=20 --retries=0`), with 499 unit, 70 browser and 7 hosting-header tests green. Android drops the add the same way (follow-up). QA flow 89 | 5.3, 18.7, DECISIONS, QA |
| 2026-12-05 | The web app's wide layout, polished (round 1 of the owner's desktop review, approved from before and after screenshots at 1440 by 900): Settings moves from every tab's header to the foot of the navigation rail, labelled; every tab uses one column up to 1440 px, so the titles no longer move between tabs (Recipes' list and open recipe included); filter chips wrap instead of running off the edge; the Pantry row being edited is outlined and marked current, like the open recipe's card; Pantry's Add item and Groceries' Add N to pantry move from floating buttons to the header and In cart's header; the open recipe's pane closes with × in its corner, like Pantry's Edit pane. Phones and windows under 840 px are unchanged (the iPhone screenshots are). Tests: four new cases in `wide.spec.ts` and new screenshots, a `navigation.test.ts` case for `openSettings`; QA flow 87 updated | 18.9, QA, DECISIONS |
| 2026-12-05 | The web app's wide layout, polished, round 2 (the rest of the owner's desktop review, approved from before and after screenshots at 1440 by 900 and 2560 by 1440): Plan's empty slots are dashed outlines, a meal's name has the card's width, the week's arrows sit by its dates; Recipes' cards fill the column until one opens; Pantry's Edit pane shows only while an item is open; with a mouse a row's swipe actions show on hover and focus (Used up and Throw away, Delete); "/" goes to search or Groceries' quick add and N opens Add item, listed in tooltips and Settings > About; secondary text a step larger and darker. Recipes on a very wide monitor was already in the 1440 px column (no change). Phones and windows under 840 px are unchanged (the iPhone screenshots are). Tests: five new or rewritten cases in `wide.spec.ts`, new screenshots (all references re-recorded: the comparison's color threshold had let pale-on-pale changes through), `shortcuts.test.tsx`, `wide.test.ts`; QA flow 87 extended | 18.9, QA, DECISIONS |
| 2026-12-05 | The web app's wide layout: the side cards are back on Pantry and Recipes (the owner's request after round 2, approved from before and after screenshots at 1440 by 900). In a wide window Pantry's Edit pane and Recipes' recipe pane are always beside the list; with nothing open each is the dashed card with the tab's icon ("Choose an item to edit it here.", "Choose a recipe to see it here."), as after round 1, so Recipes' cards no longer spread across the column. The rest of round 2 stays (Plan, the hover actions, "/" and N, the larger secondary text, the panes' × and the outlined open row or card). Phones and windows under 840 px are unchanged (the iPhone screenshots are). Tests: the Recipes and Pantry cases of `wide.spec.ts` (the side card, dashed, beside the list; the list kept when a pane opens), eight wide screenshots re-recorded (Pantry, its hover, Add item over it, Recipes; light and dark), `wide.test.ts`; QA flow 87 updated | 18.9, QA, DECISIONS |
| 2026-12-08 | Dependencies (Dependabot #197–#200, #202, #203): Compose BOM 2026.12.00, Hilt 2.61, MockK 1.14.13, Roborazzi 1.81.0, Gradle 9.9.3, `actions/setup-node` 7.2.0 and the web tools (Vite 8.4.1, Playwright 1.65.2, ESLint, Prettier); the screenshots match the references unchanged. The baseline profile was regenerated for the new Compose and Hilt (17,789 → 17,652 rules). Kotlin 2.5.0 (#201) waits for a Hilt that reads Kotlin 2.5 (DECISIONS 2026-12-08) | 13.1 |
| 2026-12-10 | README brought up to date: the web app on computers (18.9), opened packages, recipe suggestions, the November review with a link to `docs/reviews`, and the scheduled jobs' sign-in without stored keys. It no longer names a version, so a release can't make it stale | README |
| 2026-12-15 | Critical bug fixes across Web, Android and Reminder job, and roadmap cleanup: permanently dropped all camera scanning (barcode, expiry OCR, receipt scanning) and Android home-screen widgets (16). **Web:** `Menu` renders via a fixed portal (into the nearest `<dialog>` or `document.body`) with viewport-edge clamping and keyboard navigation so `⋮` menus are no longer clipped inside `overflow: hidden` rows; `BottomSheet` and `useSwipe` abort on `pointercancel`, and mouse-drag swipes are disabled on wide desktop viewports; `Add to grocery list` scales ingredient quantities by chosen servings; `CookedSheet` disables Done when nothing is selected; `isStandalone()` guards missing `matchMedia`. **Android:** `RecipeDetailViewModel` unifies grocery sheet visibility with `groceryFactor` (fixing the infinite spinner after adding and passing scaled servings); `CookedSheet` disables Done when nothing is selected; `GroceriesViewModel` queues quick-adds until list/items load (parity with web #192), caps quick-add input to `MAX_NAME_LENGTH`, and targets `activeItemsListId()` right after switching lists; `EditItemSheet`, `OpenedSheet`, `EmptyPantry` and `ChoiceDialog` scroll vertically for landscape and 2× text; `RecipeBrowserScreen`/`ViewModel` guard HTTPS upgrades to main-frame navigations, ignore stale script results across navigations with a generation id, honour Remove animations, match `@type: Recipe` in `BrowserScript` instead of substring `Recipe`, read `meta[name="og:image"]`, parse HTML bytes with Jsoup `<meta charset>` detection, and map `NoRouteToHostException` to `Offline`. **Reminder job:** `skippedNoDevices` advances `nextDigestAt` to tomorrow (leaving `lastDigestDate` untouched) instead of polling every 15 minutes, while registering a new/changed device stamps `users/{uid}.updatedAt` on both apps so today's digest still delivers on the next run | Summary, 1, 10.2, 10.3, 16, 17, DECISIONS |
| 2026-12-15 | Web URL sub-routes, browser Forward/Back history, and wide desktop polish: `navigation.ts`/`NavProvider` encode sub-routes (`/recipes/:id`, `/edit`, `/cook`, `/settings/*`, `/insights`) for reloads/links and store `NavState` in `history.state` so Browser Back and Forward both restore the exact screen; Recipes split view uses `<section>`/`<h2>`/`<h3>` in the detail pane (no duplicate `<main>` or `<h1>`), closes on `Escape` restoring focus, and hides its side card when the box is empty; Pantry's Edit pane portals into its aside host so unsaved edits survive window resizes across 840 px and restores focus on close; `shortcuts.ts` ignores open `[role="menu"]` and focused `.m3-sheet-pane`, wires `N` onto empty Pantry's first-item CTA, adds a wide-only Settings toggle for single-key shortcuts (WCAG 2.1.4), and adds `ArrowLeft`/`ArrowRight` step navigation in Cook mode; hover row actions overlay without 96 px layout shift; Today's empty Plan slots use `onPrimaryContainer` dashed borders; GateScreen header and Cook mode align/cap at 640 px; `.sn-cart-header` wraps; `RailSettingsButton` sets `aria-current="page"`; `DatePickerDialog` follows `weekStart` and browser locale with valid ARIA grid roles and dialog name; `MonthBars` wires ARIA `tabpanel` + arrow keys; `RecipeImage` resets failure on URL change; `CookedSheetFor` adds `retryLoading`; `useRemoteChanges` fixes rapid-snapshot timer cancellation; `NotificationExplainer` uses `t-dialog-title`; desktop browsers show non-iOS copy, unlock PWA orientation, use `rem` text scale at 1× so browser text zoom works, and avoid dark-mode FOUC | 17, 18.2, 18.9, DECISIONS |
| 2026-12-15 | Web manual and paste recipes (zero backend): Recipes on the web now supports creating recipes manually (`/recipes/new`) and pasting plain recipe text or schema.org `Recipe` JSON-LD (raw JSON, `@graph`, or HTML `<script type="application/ld+json">` blocks) via `parsePastedRecipe`, prefilling the editor with duplicate canonical link detection (`Already saved` → Open or Save a copy), wide `+ Add recipe` header action (`N` shortcut), narrow FAB, and empty-state Create/Paste actions; URL fetching, the built-in browser and share target remain Android-only | 17, 18.1, DECISIONS |
| 2026-12-15 | Entry and unpacking ergonomics across Android and Web: added the full calendar DatePicker (`ExpiryField`) inside `Add to pantry` rows; added category-smart default locations (`Frozen` → `Freezer`, `PantryStaples`/`Bakery`/`Snacks` → `Pantry`, others → `Fridge`) when creating products in Add item and Add to pantry (until the user picks a location manually); made quick-date chips context-aware (`Freezer`: +1/+3/+6 mo/+1 yr; `Pantry`: +2 wk/+1/+3/+6 mo; `Cooked`: +2/+4 d/+1/+2 wk; default Fridge unchanged); added a "Save & add another" secondary action in `AddItemSheet` that saves, resets and refocuses Name; remembered previously skipped non-food grocery item `nameKey`s locally per device (`AppPreferences` DataStore on Android, `localStorage` on Web, max 200) so Add to pantry pre-skips them next time; pinned Save in `RecipeEditScreen`'s bottom bar with an unsaved-changes Back confirmation dialog on both apps; and fixed Android rotation state durability (`rememberSaveable`) across `PantryScreen`, `GroceriesScreen`, `PlanGrocerySheet` and `RecipeDetailScreen` | 5.2, 5.3, 5.5, 17, DECISIONS |
| 2026-12-18 | Round 2 improvements across Android, Web, Firestore rules and Reminder backend (Spark $0, Kotlin 2.4.21): merged safe non-Kotlin Dependabot updates (`firebase-bom` 35.3.0, `coil` 3.7.0, Gradle 9.9.4, web `firebase` 13.5.0, `vite` 8.4.2, `@playwright/test` 1.66.0, `firebase-tools` 15.39.0, `firebase-admin` 14.6.0) + `npm audit fix`; permanently removed Paprika import from the roadmap and removed "Verify your email" completely across Android & Web; **Pantry & Kitchen UX:** multi-select bulk actions (Used up, Throw away, Move to Freezer with one Undo), "Still good (+3 days)" quick snooze in ⋮, tappable quantity pill expanding an inline `-`/`+` stepper, and up to 6 custom storage locations synced on `households/{hid}.customLocations`; **Recipes, Cook Mode & Meal Plan:** auto-detected step timers in Cook Mode (duration pills, persistent bar, Pause/Reset/Dismiss, chime, screen awake), lazy `"Ready to cook"` / `"Uses expiring"` stock-coverage filters sorted by % in stock (`Missing N items`), Recipe Detail tap-to-check strikethrough + 1-tap add single missing ingredient, day-chooser chips in *This week's ingredients*, Home `"Thaw for tomorrow"` card with 1-tap `Move to Fridge` + Undo, copy any previous week (1–4 weeks back), and saved `mealTemplates` week templates (observed only while open); **Groceries & Insights:** Quick Add inline notes (`- note` / `(note)`), store/list switcher chips, on-demand cross-list `"Already on another list"` check (`Move here` with Undo), `"Added X · Y skipped"` summary snackbar with `View in Pantry` + `Undo`, Insights month-over-month waste comparison and `"Top rescued items"` card from cached `products.rescuedCount` | 5.1, 5.2, 5.3, 5.5, 5.6, 5.7, 5.9, 8.2, 12.3, 16, 17, DECISIONS, QA, SECURITY_REVIEW, PRIVACY |
| 2026-12-18 | Fixed a fast-typing character-drop race in Android's `rememberSyncedTextFieldState` (`TextFields.kt`, caught by `BaselineProfileGenerator` sign-in) using a pending-input queue + `withFrameNanos` frame settle; regenerated Android baseline profile on headless `Pixel_8` with host GPU (`17,652 → 18,071 rules`) | 13.1, 17 |
| 2026-12-20 | Tactile Expressive redesign & `$0` Smart Automations suite across Android, Web, and Firestore rules: replaced all leaf shapes (`LeafShape` / `.sn-leaf-badge`) and squircle `StatusTile` badges with crisp circles (`CircleShape` / `50%`); promoted `"Your kitchen · Used before expiring (%)"` hero metric card (with month-over-month waste delta) to the top of Home; unified compact mobile rounded-top bottom card (`BottomCardHost` / `BottomCardDock`) housing contextual Search / Quick-Add + circular `+` directly above the 5 navigation tabs (desktop `>= 840 dp/px` keeps the left rail, `⌘K` Quick Jump, and top toolbars); added Store-Linked Grocery Lists (`groceryLists/{listId}.storeLocation`, validated in `firestore.rules`) with `$0` on-device geofencing and automatic **In-Store Mode** (`WavyProgressBar` / `WavyProgress`, larger rows, exit-store unpack prompt); added Keep-Stocked `Auto` badges & `Auto-restock` filter, Smart Store Routing (`preferredListId`), Add-to-Pantry `Remembered` chip, automatic Freeze (`+90d`) ↔ Thaw (`+3d`) expiry on move & Home thaw hint, one-tap `Auto-fill` Rescue Week on Plan, 1-tap direct Save Leftovers (`+3d` Fridge) in `CookedSheet` + wavy Cook Mode timers, Quiet Best-Before Staples, Android notification quick actions (`Used up`, `+3 days`, `Move to Fridge`), OS Share-Sheet grocery capture (`ACTION_SEND` + PWA `share_target`), and Settings → Smart automations toggles | 5.2, 5.3, 5.5, 5.6, 5.9, 12.3, 17, 18.9, 19.3, 19.6, 19.12, DECISIONS, PRIVACY |
| 2026-12-21 | The instrumented tests pass again (85 of 85 on the Pixel_8). Seven had failed since changes made from 2026-12-15 to 12-21 that the tests didn't follow. `AppShellTest` looks for the phone's *Shop* tab, and checks that each tab keeps its back stack and that leaving a tab closes Settings in a wide window, through the rail: a phone shows its tab bar only at a tab's root. `RecipeUiTest` starts a recipe from the empty box's *Create manually*, taps Save in its bar, and finds cook mode's step chip by its name ("Step 1 of 3"). `AccessibilityChecksTest` finds each main button by its name, from its text or its description (the phone's bottom card +, Groceries' unpack bar). Its walk then found that Household's *Add location* button had no name for screen readers (TalkBack read "Button"); its icon now names it "Add location" | 6.8, DECISIONS, QA |
| 2026-12-21 | UI review 15 fixes, Android and web: a date within six months keeps its day and the date field shows the full date (UI-01); the exit-store prompt's buttons are readable in every color theme and its count agrees in number (UI-02); streaks count from the household's first day (UI-03); a Pantry row that changes group slides there instead of showing twice (UI-04, Android) | 5.2, 5.7, 9.1, 19.12, DECISIONS |
| 2026-12-21 | Three of the web's browser tests follow the redesign they were left out of: `csp.spec.ts` opens the *Shop* tab, `hosting.spec.ts` goes back from About and Settings before it uses the tab bar, which a phone shows only at a tab's root, and `plan.spec.ts` checks that another week has no line above the title. They had failed on `main` since that change, whose web job CI skipped | 18.7 |
| 2026-12-22 | The flaky unit test behind CI's occasional `QuotaSignalTest` failure: `RecipeDetailViewModelTest` left work running after it ended, and now waits for it (tests only) | DECISIONS |
| 2026-12-22 | The redesign the owner chose ("By the book") is specified in section 20, with its pictures in `docs/redesign/screens/` and its build plan in `docs/redesign/PLAN.md`. The sentences it replaces have a note that names the part of section 20. Documents only: no screen has changed yet | 5.2, 5.3, 5.5 to 5.9, 6, 8.2, 18.2, 18.9, 19, 20, Appendix B, DECISIONS |
| 2026-12-22 | Redesign R01 on Android (the web half is next): the shared pieces of 20.2 to 20.6. New text sizes; 16 dp groups and 28 dp cards; no outlines on rows, cards, chips and dialogs; fields and pickers with their label inside, fully round; chosen filters without a check mark or an icon, choices on sheets with one; steppers that share one style; a 56 dp floating button; snackbars with a close button; 16 dp menus; a 64 dp bar with a large title under it on pushed screens; Material's expressive springs. Screens keep their layout until their batch | 6.4, 6.5, 19, 20.2, 20.3, 20.5, 20.6, DECISIONS |
| 2026-12-22 | From R02 the redesign's batches share ten pull requests, each with both apps, and run a shorter list of checks (docs/redesign/PLAN.md, "Order" and "Checks"). Every other change still runs CLAUDE.md's whole list. Nothing anyone sees changes | DECISIONS, CLAUDE.md, the plan |
| 2026-12-22 | Firebase CLI 16.0.1, replacing Dependabot's #207. Its emulators need Java 25, which CI's three jobs with emulators and the scripts that start the emulators now use; Gradle stays on 21. It brings `tar` 8, so `npm audit` is clean in `firebase/` again, and two npm overrides it no longer needs are gone. Nothing anyone sees changes | 12.2, RUNBOOK, SECURITY_REVIEW, DECISIONS |
| 2026-12-22 | A quick flick down no longer closes a form sheet and loses what was typed (Android, in every release since 1.1.0): Material 3 1.5 stopped reading the setting that prevented it. Form sheets now use the `SpoilNotSheet` that takes a `FormSheet`, which drops a drag's speed itself. `SpoilNotSheetTest` covers flicks, drags past half and taps outside | 6.5, QA, DECISIONS |
| 2026-12-22 | Redesign R01 on the iPhone web app: the same shared pieces, typed by hand in `base.css` and the kit (the generator carries colors, strings and icons only). Filter and choice chips, fields with their label inside, the date field, steppers, cards and rows without outlines, the floating button, snackbar with a close button, menus, dialogs, sheets, the wavy bar, the pushed screen's bar and large title, and the springs. Inside a white row or card a field or chip takes a step off its color; a wide window's selected item is on `secondaryContainer`; Home's *See all* goes under its heading at large text | 6.4, 6.5, 18.2, 18.9, 19, 20.6, DECISIONS, QA |
| 2026-12-22 | Redesign group 1 (R02) on both apps: a 64 dp navigation bar, each tab's name at its top, a person button for Settings, search and quick add at the top of their tab with a microphone, and floating buttons. The phones' bottom card is gone, with Home's search and Plan's. Home and Recipes open a menu of ways to add something. The fifth tab is *Shop* on the rail too. Selecting items hides the bar; the keyboard covers it | 5.8, 6.2, 6.6, 19.7, 19.11, 19.12, QA, DECISIONS |
| 2026-12-22 | Redesign group 2 (R03 and R04) on both apps: Home and the Pantry list in the new look. Home keeps its cards but shows less in each (20.8, 20.20): one check button on a Needs attention row, tonight's dinner instead of all the day's meals on a phone, one Groceries row, three lines of activity. Pantry has one row of filters, the sort button in the first heading, plain amounts, icons in the ⋮ menu and a floating toolbar while items are selected, which can now also say Still good | 5.2, 5.6, 5.7, 18.9, 19.8, 19.12, QA, DECISIONS |
| 2026-12-22 | Redesign group 3 (R05 and R06) on both apps: Add item, Edit item, Mark opened and Plan in the new look. The item form pairs its short fields, always offers the grocery list, and has no note; the apps no longer read or write pantry notes, and the saved ones stay until R15. Plan shows one day at a time on phones and opens on today; adding or moving a meal shows its day; Auto-fill sits on a card that counts the open dinners from today on; Add meal can change its day and meal | 5.2, 5.9, 8.2, 18.9, 19.12, 20.10, 20.11, QA, DECISIONS |
| 2026-12-22 | Redesign group 4 (R07 and R08) on both apps: Recipes and Cook mode in the new look. Cards say what they would use up instead of what is missing; the *All* chip is gone. Each ingredient says whether it is in the pantry, on Groceries or neither. The recipe's bar has Add to grocery list, I cooked this, Plan this recipe and Start cooking, and planning asks who cooks. Cook mode puts the step on the page with its timers under it and a round toolbar | 5.5, 9.1, 19.12, 20.12, 20.13, QA, DECISIONS |
| 2026-12-22 | Redesign group 5 (R09 and R10) on both apps: Shop, Your kitchen, Settings, Household and About in the new look. Shop's list picker has every list's count and replaces the chips; the pin, *Test arrival* and the In-Store button are gone (In-Store Mode is in the picker's menu until R13), and *Unpack N to pantry* opens the sheet. Settings opens Your kitchen, loses its Storage locations row, and asks before signing out | 5.3, 5.6, 5.7, 6.3, 9.1, 18.9, 19.12, 20.14, 20.17, QA, DECISIONS |
| 2026-12-22 | Redesign group 6 (R11), the last before release 1: Welcome, sign-in, the household gate, Update required (Android) and the tour (Android) in the new look, on both apps. The tour's texts name today's buttons, and its Add recipe step points at the empty recipe box's buttons, where it pointed at nothing in a new household | 5.8, 18.9, 19.9, 19.12, 20.18, QA, DECISIONS |
| 2026-12-22 | The last places that called the *Shop* tab "Groceries" now say *Shop*: *Start here* on both apps, and the web's quick jump (which still finds it by "groceries") and its list of keyboard shortcuts. Seven web screenshots that had fallen behind within the comparison's 1% tolerance are current again | 5.6, 18.9, 20.7 |
| 2026-12-23 | Redesign group 7 (R12), the data for store mode, on both apps: a grocery list's store has a name (required in the store sheet, where new stores now start at 150 m), and a member's document can say which list's store they are at. Only that member writes it, it never holds a position, sign-out clears it and no export has it. Nothing shows or writes a visit before store mode (R13, R14). The new rules go out before any build that has this | 8.2, 9.1, 12.3, 12.4, 13.4, 20.15, 20.16, RUNBOOK, QA, PRIVACY, SECURITY_REVIEW, DECISIONS |
| 2026-12-23 | Redesign group 8 (R13 and R14), store mode, on both apps. The phone's location starts and ends it; every button for it is gone (the menu's item, *Leave* and the exit prompt's banner). Shop opens at a saved store, the other tabs keep working, and the Shop tab shows the store and what is left. The household sees who is at which store on Home, on Shop and in the list menu, unless *Show when I'm in store* is off. While someone else shops a list, only they can clear or unpack its cart. The web's hosting header lets the site ask for the location; it refused before, so *Use my current location* couldn't work there | 5.3, 9.1, 18, 20.14, 20.15, 20.16, RUNBOOK, QA, PRIVACY, SECURITY_REVIEW, DECISIONS |
| 2026-12-23 | Redesign group 10 (R16): a new startup profile of the redesigned screens; every button on the web's tabs and in Settings takes a finger 44 px tall (the star on a recipe card and the edges of a select field didn't); strings, an icon and the leaf shape's name that nothing used are gone; section 19 keeps only what still holds, with its history in one paragraph | 13.1, 19, QA, DECISIONS |
| 2026-12-23 | Redesign group 9 (R15), the tool only: a workflow started by hand that counts, and with `apply` deletes, the saved pantry notes. It hasn't run; the rules keep the field until it has | RUNBOOK, DECISIONS |
| 2026-12-23 | Recipe ingredients are added as something you can buy (both apps): counts are always whole, portion and container words leave the name, "juice of 1/2 lemon" is a lemon, spices and oils get no amount, and water starts unchecked | 5.5, DECISIONS |
| 2026-12-23 | Unpack adds the cart in one tap and only asks about items it doesn't know; food without a date of its own gets an estimated one, marked "~" (both apps) | 5.2, 5.3, 8.2, DECISIONS |
| 2026-12-23 | "Add several items" by voice, typing or pasting, for the list and the pantry, with a list to check first (both apps); the web may use the microphone | 5.2, 5.3, 18.6, PRIVACY, DECISIONS |
| 2026-12-23 | Helpful prompts (both apps): Home asks if the planned dinner was cooked, Shop says when food is at home or often thrown away, and *Always have this* keeps food off recipe lists. The rules take two new product fields | 5.2, 5.3, 5.5, 5.9, 8.2, DECISIONS |
| 2026-12-23 | Store alerts removed: In-Store Mode starts only with the app open (both apps' *Automatic In-Store Mode*). Android's Cook mode timers go on without the screen and notify when done. Recipe titles start every word with a capital (both apps) | 5.3, 5.5, 8.1, 18, 20.15, DECISIONS |
| 2026-12-30 | Reminders for estimated dates ask to check the food (“Spinach may have expired. Check it”) instead of throwing it away, a new account's reminder comes at 4 PM instead of 9 AM, and the meals you're cooking leave out breakfast from 11 AM and lunch from 3 PM | 5.4, 8.2, 10.3, QA, DECISIONS |

## 18. Web app for iPhone (after v1)

The owner asked (October 29, 2026) for a version that iPhone users install from the web, with the same look and feel
as the Android app. It is a second front end, a Progressive Web App in `web/`, on the same Firebase project, data
model (section 8) and security rules: an iPhone and an Android phone share one household and see each other's changes
live. The Android app does not change.

**18.1 Scope.** Everything the Android app does, with these exceptions:

- **Recipe importing stays Android-only** (no URL fetching, built-in browser, or OS share target, since browsers block cross-origin fetches and iOS does not let web apps receive shares). The web app **does** support creating recipes manually (`/recipes/new`) and pasting recipe text or schema.org `Recipe` JSON-LD directly into the browser (zero backend), plus all saved-recipe actions: Favorite, Edit, Delete, servings stepper, Add to grocery list, I cooked this, Cook mode, and meal planning.
- **No wallpaper colors**: Settings > Appearance offers the Spoil Not green and the five preset themes (6.4); Material
  You exists only on Android.
- **No crash reports**: there is no Crashlytics on the web, so Settings has no crash reports switch and About no test
  crash; About's privacy summary says so.
- **No app tour** (owner's choice, October 30, 2026): the web app has no tour (5.8) and Settings no Take the app tour
  row. W6a shipped one; W6b removed it.
- **No battery tip** in Settings > Notifications: iPhones have no battery restrictions to lift for web push.
- **The same failure handling** (after v1, 2026-11-09): the session port and the changes-only listeners keep what is
  on screen through any error but a permission refusal (7.5), and `domain/quota.ts` ports `QuotaSignal`, so the quota
  banner of 6.7 shows above the web app's root too. Only `src/data` raises it (`toAppError`). Development builds let
  the browser tests refuse every server listener with a Firestore code (`window.spoilnotTest.refuseListens`), since
  the emulator has no quota; release builds don't have it.
- **Week starts on** (after v1, 2026-11-12): Android takes the first day of Plan's week from the phone, including
  Android 14's own First day of week setting; a web app can't read the iPhone's, and the browser's language only
  gives the region's day. So the web's Settings > Appearance has *Week starts on*: Automatic (the region's day, named:
  "Automatic (Sunday)"), Sunday, Monday or Saturday, kept on the phone like the theme. Browsers without week
  information use CLDR's lists of Sunday and Saturday regions. Since B15's web port (2026-11-12) Home listens to the
  same week as Plan, so Use it up leaves out exactly the recipes Plan shows from today to the end of that week.
- **Installed from Safari** with Share > Add to Home Screen (iOS 16.4 or later, needed for notifications). It opens
  full screen with the Spoil Not icon. It also works in any current browser, but it is designed and tested for iPhone;
  in a window 840 px or wider (a computer's browser) it has the layout of 18.9.

**18.2 Look and feel.** The web app copies the Android app, not iOS conventions:

- **Colors**: CSS custom properties generated from `Color.kt`, `PresetColors.kt` and `StatusColors.kt`
  (`web/scripts/gen-theme.mjs`), with the same Material 3 role names, light and dark following the phone, and
  Settings > Appearance like 5.6. `applyTheme` also sets `color-scheme` and the `theme-color` meta (the status bar
  and Safari's bars take the surface color) from the app's resolved light or dark, so they follow Appearance like
  Android's bar icons (6.4); `apple-mobile-web-app-status-bar-style` stays `default` (QA flow 88 checks the Home
  Screen app on a dark iPhone set to Light).
- **Type**: Manrope for everything and Fredoka for the welcome title, self-hosted (no font requests at run time), with
  the Material 3 type scale Compose uses (`headlineSmall` 24/32, `titleMedium` 16/24 at weight 500, `bodyLarge`
  16/24 and so on). Text follows the iPhone's text size setting (`-apple-system-body`) the way Android's font scale
  works since Android 14: non-linearly, with the tables of `FontScaleConverterFactory` (`web/src/theme/textScale.ts`),
  so at 200% body text nearly doubles and headlines grow by about a third. Each size is a CSS variable (`--sp-16`);
  past Android's 200% (iPhone accessibility sizes) the 200% table grows with the scale. From 1.5× (`LARGE_TEXT_SCALE`, as `LARGE_TEXT_FONT_SCALE` in the app) `applyTextScale` marks the page `data-large-text`, and what sits beside a name goes under it (after v1, 2026-11-13, review A11Y-04): status chips and Low/Out badges on Home and Pantry, the join card's Review button, the recipe's servings stepper, I cooked this amounts, cook mode's Ingredients button and Insights' legend; a status chip may take two lines rather than run past its card. Tab lists leave room under the last row for the floating button as measured (`--sn-fab-space`, at least 96 px), and the button grows with the text instead of cutting it.
- **Shapes and spacing**: 20.3's corners (28 px cards and sheets, groups of rows 16 and 4 px, fields fully round), the 640 dp content width
  (6.2; wider in a wide window, 18.9) and 48 dp touch targets; 1 dp is 1 CSS pixel. *Redesign: 20.2 to
  20.5 have the type, shapes, color roles and motion of both apps.*
- **The new look (section 19, after v1, 2026-11-16)** follows the app step by step. `theme.ts` sets the surfaces of
  19.2 as `--sn-surface-page`, `-row`, `-nested-row`, `-field` and `-tile` from the same roles in light and dark, and
  `-inset`, a step off the row's color: nothing has an outline (20.3), so inside a row, a card or a side pane a field or
  a chip takes that step, and in a dialog the choices' color. A search field on a sheet or dialog, and the one in
  the bottom bar, are on `-field`. `base.css` has 20.2's styles as `.t-screen-title`,
  `.t-row-title` and so on, and 20.5's springs as `--sn-spring-fast`, `-default` and `-effects`, which Reduce Motion
  stops; a size new to the scale gets an entry in `textScale.ts`. `kit/Look.tsx` has the shared pieces (`ListGroup`, `StatusTile`,
  `HighlightCard`, `AccentCard`, `PlainCard`, `LeafBadge`, `LabelChip`), each added with the first screen that uses
  it. A group's corners come from CSS (`:first-child`, `:last-child`). `Button`'s `primary` is `PrimaryButton`, used
  where the app uses it; Start cooking stays a 48 px bar button, as in the app. Step 3 (2026-11-16) adds
  `--sn-surface-dialog-row`, the sheet, dialog and field text styles, and to `Look.tsx` `SearchField` and
  `ConnectedButtonGroup`. `TextField`, `SelectField` and the date field are one round box on the field color with the
  label inside, above the value, and are read with both (20.6). `kit/Chip.tsx` has `SpoilNotFilterChip` and
  `SpoilNotChoiceChip`, as in the app. `FormSheetColumn`'s `look` gives a form sheet its title.
  Pantry's list holds remote changes while it scrolls (`useHeldWhileScrolling`, review WEB-11) and its rows are
  memoized and keep their item objects across snapshots (`keepUnchanged`, WEB-13). Step 4 (2026-11-16) adds
  `PillField`, the round field `SearchField` and Groceries' quick add share, with a filled + (`.sn-pill-add`); the
  Groceries list uses Pantry's groups, pinned headings and list padding, its rows are memoized too, and
  `keepUnchanged` and `useKeepUnchanged` (`domain/identity.ts`, `core/keepUnchanged.ts`) take the item's key. Pinned
  headings sit below the screen header, so a menu opened from it stays on top. Step 5 (2026-11-16) moves `StepButton`
  into the kit with a new `CountStepper` (Mark opened and a meal's servings), as the app moved them into its design
  system; Plan's week bar and row of days stay above the scrolling days (`.sn-plan-controls`), and from 1.5× text the
  row scrolls sideways (`:root[data-large-text]`). A day button scrolls the list to its day's `data-day` (smoothly,
  or at once with Reduce Motion). Step 6
  (2026-11-17) adds `RoundIconButton` and `DetailScaffold`'s `header`: 'pushed' (20.6: a 64 px bar with Back and the
  actions, the title large under it, and the same words in the bar once it has scrolled away) and 'overlay' (the round
  Back and the actions pinned over a recipe's hero, with no height of their own), both with the look's bar for the
  main button (80 px). `TextArea` takes the field look (at least four lines), and `CountStepper` can announce its
  value (`aria-live`). Cook mode keeps its bars a named progress
  bar (`role="progressbar"`, A11Y-12), as the web had it; the chip is announced as the page turns. Recipes is
  view-only on the web (18.1), so the add sheet, Paste a link, the import preview and the browser have no port.
  Step 7 (2026-11-17) moves Your kitchen, Settings, Household, Notifications and About to `header="pushed"`, with
  `DetailScaffold`'s `eyebrow` for Your kitchen's month; adds to the kit `ActionRow`, `SwitchRow`, `ChoiceRow`,
  `IconTile` and `GroupHeading`, and `LeafBadge` takes a size, a letter and the highlight card's colors; adds
  `.t-accent-number`. Your kitchen's charts grow with CSS animations (the
  ring revealed by a mask that sweeps round, the bars scaled from their base) instead of React state on every frame
  (review WEB-13); the stripes are a CSS gradient. `Segmented` is removed (Theme and Units are connected button
  groups). The web has no crash reports switch and no tour (18.1), so Data has only Export and About is a group of
  its own; Week starts on stays on the Appearance card. Step 8 (2026-11-17) brings Welcome (the jar in a 208 px
  leaf, `.t-wordmark`, the two buttons, then the line about the Home Screen), the signed-out forms as `header="pushed"`
  screens with a field's server error on the field and the focus moved there (`TextField`'s and `PasswordField`'s
  `inputRef`), and the gate with the page's header, plain cards and the highlight card for a request in flight.
  `ErrorText` has the error icon; a field on a plain card takes `--sn-surface-inset`, which also shows Week starts
  on's box on the Appearance card; and a button's `.t-button-medium` or `.t-button-large` now
  wins over the button's own 500 weight, which it hadn't since step 6. The web has no tour and shows Update required
  as a prompt (18.1), so neither has a port. Android's Pantry search fix (6.4, 2026-11-17) came to the web on
  2026-11-18: `useRemoteChanges` is given every batch, held with the rows and the query that picked them while the
  list scrolls (`useHeldWhileScrolling`, as Android's `ShownRows`), not the batches of the rows shown. Web rows have
  no fade or slide (only a swipe moves them), so a search, filter or sort already replaced them at once; the
  highlight was the one animation it set off. `useRemoteChanges` takes a scope, and Groceries passes the list its
  items belong to (6.4).
- **Icons**: the Material Icons Rounded set (`@material-design-icons/svg`), the same glyphs as `Icons.Rounded` in the
  app, as inline SVG.
- **Components**: a small kit in `web/src/ui/kit/` built to the Material 3 specs the Compose components follow, with
  20.6's sizes and shapes: pushed screens' bars, the 80 dp navigation bar with a pill indicator and filled or outlined
  icons, cards, buttons, icon buttons, the extended FAB, round text fields and pickers, filter and choice chips,
  checkboxes, radio buttons, switches, menus, dialogs, modal bottom sheets with a drag handle, snackbars with Undo and
  a close button, and state layers on press. *Redesign: the tab header, the person button and the FAB menu of 20.6
  and the navigation bar of 20.7 come with R02.*
  After v1 (2026-11-12, WEB-14) sheets stay above the on-screen keyboard like `imePadding` in the app: an iPhone
  doesn't resize the page for the keyboard, it shrinks the visual viewport, so `BottomSheet` follows
  `window.visualViewport` (`resize` and `scroll`), lifts the sheet by the part of the page the keyboard covers
  (`--sn-keyboard`), caps its height at what is left, and scrolls the focused field into view (`block: 'nearest'`),
  so Save, pinned below the fields, stays visible while typing. Nothing changes while pinch-zoomed. After v1
  (2026-12-05) a drag down that dismisses a sheet blurs its focused field as the sheet starts sliding away, so the
  keyboard leaves with it (a tap outside, the handle or Escape already closed it at once). A form sheet's
  fields now scroll above its pinned button also when they are taller than the sheet; before, the whole sheet scrolled
  and the button sat below the screen (Add to pantry with every row open, Add item and Add to grocery list at 200%).
- **Swipes**: rows swipe like `SwipeToDismissBox`. In a Safari tab a swipe from the screen's left edge is Safari's
  Back, so after v1 (2026-11-12, WEB-15) a row swipe that starts within 24 px of the left edge is left to Safari;
  the Home Screen app has no edge gesture and keeps every swipe. Letting go is judged on the last move's distance
  (after v1, 2026-11-21), not on the distance last drawn, so a quick swipe on a busy phone acts as far as it went.
  They use native elements (`button`, `input`, `dialog`) so VoiceOver reads them like TalkBack reads the app.
- **Words**: `web/src/strings.generated.ts` is generated from `app/src/main/res/values/strings.xml`
  (`web/scripts/gen-strings.mjs`, plurals with `Intl.PluralRules`), so both apps say the same thing. Web-only text
  (Add to Home Screen help) lives in `web/strings-web.xml` in the same format.
- **Never color alone, Undo for every destructive action, empty states and skeletons**: as section 6.
- **Checked by screenshots**: Playwright screenshots of each screen in light and dark at 100% and 200% text size,
  compared side by side with the Roborazzi images of the same screen when a milestone adds it; after v1
  (2026-11-13) Home, Pantry and Groceries also at the iPhone's largest size, AX5 (312%, `a11y.spec.ts`). Text that
  changes per run or with the calendar is masked; where its width moves the layout, the test first gives it fixed
  text (after v1, 2026-11-14: Insights' month labels, whose widths place the columns at 200%; 2026-11-18: Home's
  date at AX5, which takes one line or two with the weekday, shown as "Wednesday, Nov 18"). CI skips the
  screenshots (Linux WebKit draws fonts differently); they are compared on the Mac.

**18.3 Architecture** (mirrors section 7):

- Vite, React and TypeScript (strict). `web/src/domain/` is the business logic ported from `feature/*/domain` as pure
  TypeScript with an injectable clock, its tests ported case by case from the Kotlin unit tests. `web/src/data/` is
  the only code that imports Firestore (repositories, change mappers, the changes-only listeners of 9.8 with their
  full-read records and cursors in `localStorage`). Components never import Firebase. Session states come from a port of
  `SessionManager`; writes are change plans applied by a `HouseholdWriter` port, and destructive actions return Undo.
  One difference: when the profile loses its household pointer the web session waits 1 s before the gate
  (`POINTER_SETTLE_MS`), because the web SDK can raise the server's older copy of the profile, without the pointer,
  between the acknowledgement of the phone's own write and the newer version; acting on it showed the gate and
  cleared the cache right after creating a household.
- Settings > Appearance (with *Week starts on*, 18.1) and whether the notification explainer was shown live in `localStorage` (`AppPreferences` in
  `web/src/core/preferences.ts`), like the app's DataStore: per phone, not household data. Export downloads the JSON file (Safari asks, then keeps it in
  Files > Downloads), in the app's format with `appVersion` "web <commit>". About lists the open source licenses of
  every run-time package in `package-lock.json` with the text each ships (`public/licenses.json`, written by
  `npm run gen`, like the app's AboutLibraries data). The two fonts, Manrope and Fredoka, are among them, from their
  `@fontsource-variable` packages; the app lists its own copies from `app/aboutlibraries` (5.6, after v1).
- Sheet drafts (after v1, 2026-11-12): iOS discards a page left in the background and loads it again when the person
  comes back, which on Android is process death. Add to pantry and Plan's Add meal and meal sheets keep their open
  state and what was picked in `sessionStorage` (`spoilnot.draft.*`, `useSessionDraft` in `web/src/core/drafts.ts`),
  like the app's saved state: written on each change, read when the screen mounts, removed when the sheet closes, the
  screen leaves (a tab switch closes its sheets, as before) or nobody is signed in. Add to pantry keeps edits by item
  id apart from the cart (`ui/grocery/addToPantryDrafts.ts`, as `AddToPantryDrafts` in the app), so another phone's
  check-off adds a row and keeps the edited ones; a restored sheet brings back its list and Plan its week. The other
  sheets already keep their picks by key when data changes under them and are not kept through a reload: the pantry's
  Add item and Edit window, the grocery Edit sheet, quick add's text, a recipe's Add to grocery list, I cooked this,
  cook mode's ticks, the week's ingredients and the dialogs.
- Firestore's persistent cache (IndexedDB) keeps the household on the phone, so the app opens and edits offline and
  syncs later, like 9.5. Safari may clear a web app's storage if it is not opened for weeks; the next open reads it
  again (the daily full read).
- No rules change except accepting `platform: web` devices. Reads count against the same free quota (9.7): a web
  phone costs about the same as an Android phone.
- Listener lifetimes (after v1, 2026-11-10, 9.1): screens listen only while the page is visible (`useObservable` with
  `pageVisible$`); the pantry and each list's items have one pair of listeners per phone, shared by every screen
  (`SharedByKey`), let go 5 s after the last screen leaves, or at once while the page is hidden; the restock engine
  reads the cache only and runs while the signed-in shell is shown (9.6). Only the session's profile and membership
  listeners stay while the page is hidden; the update gate's `config/app` is the shell's, like a screen's.

**18.4 Notifications.** iPhones show web push from Home Screen web apps (iOS 16.4 and later). The permission is asked
from a tap (iOS requires one): the explanation under 5.4's rule, Home's Turn on and Settings > Notifications. The FCM
web token goes to `users/{uid}/devices/{installId}` with `platform: web`; the reminder job adds a `webpush` part with
the same title, body and tag (the route stays in `data`). A VAPID key pair from the Firebase console (Cloud Messaging >
Web Push certificates) is a human step; its public key goes in the web build's config (`VITE_FIREBASE_VAPID_KEY`).
After v1 (2026-11-25, S5): web push has no public version of a notification. A locked iPhone follows the app's Show
Previews setting (Settings > Notifications), which defaults to "When Unlocked": the lock screen shows "Spoil Not" and
"Notification" until the phone is unlocked, so no change was needed here (Android: 10.3).

- **Registration** (`FcmDeviceRegistry`, `DeviceSync`): at each start for the signed-in user, and right after the user
  allows notifications, the phone writes its time zone when it changed and, when it has a token, its device document
  (`installId` is a random id kept in `localStorage`). A token needs the permission, the Push API (a Home Screen web
  app), the service worker (not in development) and the VAPID key; `firebase/messaging` loads only then. Sign-out
  deletes the device document, as in the app. The token comes from `FcmPushIdentity` (PushIdentity in the app; a
  fake in `session.test.ts`). When a user leaves the phone (sign-out, account deletion, or Firebase signing them out)
  `DeviceSync` deletes the token (2026-11-08): it sets `spoilnot.push.tokenToDelete` in `localStorage` first and
  clears it once FCM confirms, within 5 s; while it is set, every start deletes the token before registering anyone,
  so a phone signed out offline stops getting digests at its next start online. A start with nobody signed in and no
  flag loads nothing. `deleteToken` is called after `getToken` with the app's service worker, because without one
  FCM's SDK would register its own worker in place of the app's.
- **The service worker shows every push itself** (`web/src/sw.ts`, `core/pushMessages.ts`), without FCM's own
  service worker: iOS ends the subscription of an app that receives a push without showing a notification. A tap
  sends an open window to the route (a message, no reload) or opens the app there; only same-site paths are used, and
  the app acts only on the digest's two routes (`DeepLinks`: the Pantry on Needs attention, Expiring soon before 2026-11-12, or Plan). After v1
  (2026-11-08) `safeRoute` reads the route as a URL on the app's origin, as the browser will, and keeps only its path
  and query when it stays on that origin; anything else opens `/`.
- **When it asks** (after v1, 2026-11-13, review UX-02, UX-03 and CODE-10 on the web): the same rule as 5.4,
  `NotificationPrompt` in `web/src/domain/notifications.ts` with the app's test cases, asked from the signed-in shell
  on whichever tab is open (`ui/notifications/reminders.tsx`), no longer from Pantry's Add item. A household that
  opens with dated food on this phone asks at once; a new one asks at its third dated item, whoever adds it; "opens
  with" is the first pantry read from the server in this run of the app. Where iOS differs, the web keeps its limits:
  it asks only while the system can still ask (`Notification.permission` is `default`), so Safari outside the Home
  Screen waits for the installed app, and a phone whose answer is already in (allowed, or refused: a web app can't
  show the question again) is marked explained without asking. There is no tour to wait for (18.1). The shell listens
  to the household's shared pantry listener only while the question may still come (not answered, the system can
  ask, the daily reminder on). The explanation names the time.
- **When this phone blocks reminders** (2026-11-13): once the explanation was answered, Needs attention ends with
  "Reminders are off on this phone · Turn on" while the permission is not given yet or refused and the daily reminder
  is on, in its full and compact forms; Safari outside the Home Screen has Home's Add to Home Screen card instead.
  Settings' Notifications row says **Off on this phone** (with a crossed-out bell) whenever this phone can't show
  reminders the member wants, Safari included. Turn on asks iOS while it still asks; otherwise it opens Settings >
  Notifications, whose banner says where to turn them on, since a web app can't open the iPhone's Settings.
- **You're set** (2026-11-13): right after a Turn on that works (the explanation, Home's line or Settings' banner),
  the phone shows the local "You're set" notification of 5.4 through the service worker
  (`registration.showNotification`, like Send test notification), with the time and tomorrow's items (`YoureSet`,
  ported with its tests). It opens Pantry on Needs attention, like a digest, and shows nothing while the daily reminder
  is off.
- **Settings > Notifications** has the app's settings and a banner when reminders cannot appear: not allowed yet
  (Turn on), turned off in the iPhone's Settings (where to turn them on; a web app cannot open them), or Safari
  outside the Home Screen (how to add it). Send test notification shows a local notification through the service
  worker.
- **Tests**: Playwright's WebKit has neither the Notification nor the Push API (like Safari outside the Home Screen),
  so the browser tests give the page both to play an installed app; the service worker's handling, the registration
  logic and the job's `webpush` part have unit and integration tests, and a real push to an iPhone is a QA flow.

**18.5 Offline, install and updates.** A service worker caches the app shell so it opens offline; a web manifest
gives the name, the launcher icon (rendered from the adaptive icon) and theme colors. A new version is fetched in the
background and offered with a snackbar for 10 s (Update, which reloads; otherwise it starts with the next launch).
The browser looks for one only when the app is loaded, and a Home Screen app can stay in memory for days, so the app
also asks (`workbox.update()`) whenever it becomes visible, at most once an hour (`UpdateChecks` in
`web/src/domain/updates.ts`). `minSupportedBuild` does not apply to the web app; its counterpart is
`config/app.minWebBuild` (8.2), compared with the build number `WEB_BUILD` in `web/src/core/version.ts`, which a change
raises by one when older web builds must not keep running (one that changes what the app writes or what stored data
means). Settings > About shows it with the commit ("build 1 (3f09a54)"). While the app is open in a household it
listens to `config/app`; when `WEB_BUILD` is older than `minWebBuild` it looks for the new version at once and at every
visit until one waits, and the Update snackbar then stays until Update is tapped (another message, such as an Undo,
shows first and the prompt comes back after it). A missing or unreadable document, or a field that is not a whole
number, never asks for an update. The owner sets `minWebBuild` after the web deploy (docs/RUNBOOK.md). Until then, or for
a build that did not raise `WEB_BUILD`, an app left open keeps running its version until it restarts or its hourly
check finds the new one, so a rules change that refuses what an older web build writes is deployed only after the
new web build has been out for a while (RUNBOOK). In Safari on an iPhone, the
welcome screen says how to install (Share, then Add to Home Screen) and Home shows a card about it until Not now; the
app opened from the Home Screen shows neither.

After v1 (2026-11-22, review EFF-06): the service worker precaches the app's code, styles, icons and the Latin and
Latin Extended font files, not `licenses.json` (read only by Settings > About) or the font subsets for Cyrillic,
Greek, Vietnamese and Hebrew, which the browser fetches only when a name needs them. It caches those when they are
first used instead (`web/src/core/runtimeCache.ts`): the licenses network first, so About shows them offline once read
under the service worker, and the font subsets cache first, since their names are hashed. The precache went from 21
entries, 1,615 KiB (550 kB gzipped) to 18 entries, 1,445 KiB (490 kB gzipped); `runtime-cache.spec.ts` (preview tests)
checks both halves.

**18.6 Hosting and release.** Firebase Hosting (free on the Spark plan): `spoilnot-dev.web.app` for testing and
`spoilnot-prod.web.app` for testers, whose sign-in domains Firebase authorizes by default. Each project needs a
registered Web app for its config (a human approves creating them). `scripts/deploy-web.sh dev|prod` reads that config
from Firebase and the VAPID key from the git-ignored `web/.env.<dev|prod>.local`, runs the checks and the browser
tests (with one retry, as CI), builds for the project, offers to deploy the rules, and deploys; prod only from a main
that matches GitHub and after asking, like the beta script.

- `firebase/firebase.json` serves the build from `firebase/hosting-dist` (a git-ignored copy of `web/dist` that the
  deploy script makes, because Firebase deploys only folders inside `firebase/`; without source maps) with every path falling back to `index.html`, and
  sends on every response: `Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self';
  img-src 'self' data: blob: https:; font-src 'self'; connect-src 'self' https://firestore.googleapis.com
  https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://firebaseinstallations.googleapis.com
  https://fcmregistrations.googleapis.com; worker-src 'self'; manifest-src 'self'; frame-src 'none'; object-src 'none'; base-uri 'self'; form-action 'self';
  frame-ancestors 'none'; upgrade-insecure-requests`, `X-Content-Type-Options: nosniff`, `Referrer-Policy:
  same-origin`, a `Permissions-Policy` that turns off camera, payment and USB and keeps the microphone and location to the app itself, and
  `Cross-Origin-Opener-Policy: same-origin` (HSTS is Firebase Hosting's own). Pages, the service worker and
  `licenses.json` are `no-cache`; the hashed files in `/assets` are cached for a year.
- To fit the policy, Auth starts without the pop-up and redirect sign-in (no hidden iframe; email and password need
  neither) and fonts stay files instead of `data:` URLs. `img-src https:` is for recipe photos from their sites.
- After v1 (2026-11-25, S5) `connect-src` names the five Firebase hosts the app calls (Firestore, Identity Toolkit and
  Secure Token for Auth, Firebase Installations and FCM registrations for push) instead of all of `*.googleapis.com`,
  so injected code could not reach another Google API with the page's origin. `tests/preview/csp.spec.ts` checks the
  header, that the build names no other Google API host (two Auth test-environment hosts it never calls are listed),
  that WebKit lets the five through and blocks other hosts, and sign-up, a household, a synced write, sign-out,
  sign-in, a wrong password and the reset link under the policy; push needs a real iPhone (QA). A Firebase update that
  calls a new host fails the build check, and the host is added here and in `firebase.json`.
- Performance (W7, Lighthouse 13.6, mobile preset, the welcome screen of the build served by `vite preview` without
  compression, five runs): performance 92–93, accessibility 100, best practices 100; first contentful paint 0.8 s,
  largest contentful paint 3.2 s (the title, when its font arrives), total blocking time 0 ms, layout shift 0. The
  Firebase SDK is most of the first download; an installed app loads it from the service worker's cache.
- After v1 (2026-11-22, reviews EFF-06 and BASE-05): the code comes in chunks, so a release that changes only the
  app's code leaves the libraries cached. Firebase (Auth and Firestore with its re2js, 660 kB, 196 kB gzipped), React
  (219 kB, 68 kB), the other libraries (rxjs and the rest, 33 kB, 10 kB) and the app's own code (377 kB, 113 kB) each
  have one; Firebase Messaging still loads only when reminders are turned on. Before, one 1,289 kB chunk (387 kB
  gzipped) changed its name with every release, so every iPhone downloaded all of it again; now an app-only release
  downloads about 113 kB of code. The total is the same (the welcome screen still loads every chunk, since Firebase
  Auth decides what it shows); `chunkSizeWarningLimit` is 750 kB, just above the Firebase chunk, so a library update
  that grows it shows up in every build (DECISIONS 2026-11-22). Lighthouse on the same day, same Mac, the build from
  main and this one alternating, five runs each: performance 91 for main's build and 90 for this one, accessibility 100 for both; first contentful paint 0.8 s for both; largest contentful paint 3.5 and 3.7 s (the tagline, when the fonts arrive). Those are Lighthouse's simulated slow 4G, which charges each extra request; the load it watched was faster with the chunks (median first contentful paint 151 → 130 ms, largest contentful paint 205 → 183 ms, the fonts requested at 161 instead of 260 ms), since the browser fetches the four chunks side by side. The fonts' `@font-face` rules stay in the app's one stylesheet, as before: in a stylesheet of their own the first paint was 0.1 s later.

**18.7 Testing.** Vitest for the domain (ported cases) and the generators; React Testing Library for components;
Playwright with WebKit and an iPhone profile against the Firebase emulators, two browser contexts as two phones (like
`TestPhone`), two test files at a time (one emulator serves every browser), 60 s per test and 90 s for the long
flows (two phones in Pantry, recipes, the plan), and after v1 (2026-11-21) 30 s per click or fill, so a hung step
fails by name instead of running into the test's timeout; a tap right after a reload first waits for the Offline
banner (9.5) to go, since its going moves the screen (from 2026-11-21 `expectFromServer`, which also waits out the
banner's 2 s wait, marked by a hidden `offline_waiting`); Pantry's tests wait for the rows they seeded to stop being
highlighted (6.4) before they start, and households are named with `uniqueHouseholdName`, which `householdId` needs
unique (after v1, 2026-12-04; Pantry's tests so far); a test blocks Firestore's listen channel (`page.route`) to hold the server's answer, as Groceries' add before the list has loaded does (after v1, 2026-12-05); the screenshots of 18.2; `a11y.spec.ts` (after v1, 2026-11-13) for 312% text, names, roles and headings (role
queries and ARIA snapshots), a sheet keeping focus, and Tab order with the focus ring, using Option-Tab, which reaches
every control as an iPhone keyboard's Full Keyboard Access does (Safari's plain Tab reaches only text fields). After v1
(2026-12-04) a second Playwright project, `desktop` (Safari on a Mac at 1440 by 900, 1x), runs only `wide.spec.ts`:
the layout of 18.9 with its own screenshots in light and dark, and the iPhone project skips that file. Development builds take a shorter cursor
margin for 9.8 from `localStorage` (`spoilnot.test.cursorMarginMs`, after v1), so `sync.spec.ts` waits seconds, not
5 minutes; production builds ignore it. CI runs format, lint, type check, unit tests, the build, a check that the
generated files are current, the Playwright tests, and the built app under the hosting headers
(`playwright.preview.config.ts`: `vite preview` with the headers of `firebase.json`, the service worker installed,
no policy violations, the pantry offline; and after v1 a changed service worker with `minWebBuild` above the build,
whose Update prompt must outlast 10 s and reload into it). The owner runs the web QA flows on a real iPhone before the first web
release.

**18.8 Milestones** (one PR each, merged when CI passes):

| | Milestone | Done when |
| --- | --- | --- |
| W0 | Foundation: `web/` scaffold, tooling and CI, generated colors and strings, fonts, icons, the component kit, the app shell with five tabs, Firebase setup (emulators in development), manifest and service worker | The shell matches the Android one in screenshots (light, dark, 200%) and runs in WebKit |
| W1 | Sign in and household: welcome, create account, sign in, password reset, the household gate (create, join, waiting, approve), Settings (account, household, sign out, delete account), household settings (members, invite code, join requests, remove, transfer, rename, new code, pause joining, leave, delete) | Two contexts form a household against the emulators |
| W2a | Pantry list: the writer, change plans and changes-only listeners (9.8); the pantry list with search, filters, sort and grouping, the expired header, swipe and menu actions (used up, throw away with a reason, one less, one more, move, mark opened), Undo | The pantry list flows pass on WebKit; a second phone follows |
| W2b | Add and edit, Home and Insights: Add item with quick dates and shelf-life learning, the Edit window, Out staples; Home with Needs attention, Low stock, This month and Recent activity (each card leads to the filtered Pantry or Insights), the join-request card; Insights | The add, edit and Home flows of docs/QA.md pass on WebKit |
| W3 | Groceries: lists (switch, new, rename, delete), quick add with suggestions and Already on the list, guessed aisles and the learned store order, check off and In cart, edit, swipe delete and Clear checked with Undo, Add to pantry, the restock engine with Back in stock; Home's grocery card; rows another phone changed are highlighted (6.4, on Pantry too) | The grocery flows pass on WebKit; a second phone's addition is highlighted |
| W4 | Recipes (view only, 18.1): the box (search, Favorites and tag chips, sort, favorite stars), detail with the servings stepper and checklist, Add to grocery list (shopping names, product links, Change), I cooked this, cook mode (screen kept awake), Edit, Share (the iOS share sheet), Delete with Undo, Home's Use it up card; the recipe picker's Use it up comes with Plan | The recipe flows that do not add recipes pass; a stored link opens only when it is http(s) |
| W5 | Plan: everything in 5.9 (the week from the phone region's first day, adding recipes or something else with cooks, servings and notes, Cooked with the pantry, Move, Copy last week, Clear this week, the week's ingredients to a grocery list, Use it up in the picker, Undo throughout), with Home's Today card | The plan flows pass on WebKit |
| W6a | Settings and extras: appearance (System, Light or Dark, the six themes), units, export, clear household data, About and licences, the app tour (removed in W6b, 18.1) | The settings and tour flows pass on WebKit |
| W6b | Notifications: Settings > Notifications, web push (the FCM web token as a `platform: web` device, the job's `webpush`) and the notification explainer of 5.4; the app tour removed | The notification flows pass on WebKit with the push APIs played by the test, the service worker's push handling and the job's `webpush` part are tested, and a push reaches an iPhone in QA (WebKit in Playwright has no Push API) |
| W7 | Release: hosting config, `scripts/deploy-web.sh`, install help, performance check (Lighthouse), docs | The owner's iPhone QA passes; deployed to prod with the owner's OK |

**18.9 Wide windows** (after v1, 2026-12-04; the owner's choices from real screenshots and mockups at 1440 by 900;
polished 2026-12-05 in two rounds of the owner's desktop review, each approved from before and after screenshots).
On a computer the phone layout stretched across the window: the title at the far left, the content in a 640 px
column in the middle and the five tabs spread along the bottom. From a window width of **840 px** (Material 3's
*expanded* size class; `WIDE_MIN_PX` in `web/src/ui/wide.ts`) the web app lays itself out for a wide window instead.
It goes by the window's width, not the device: a narrow browser window on a computer gets the phone layout, and
below 840 px, every iPhone included, nothing changes, not a pixel (every rule is inside one media query in
`web/src/ui/wide.css`, with only the hover-or-touch queries of the row actions inside it, checked by `wide.test.ts`;
`useWide()` gives components the same answer and follows resizes).

*Redesign: 20.19 says what stays as described here and what changes.*

- **Navigation rail**: the bottom bar's five tabs, in the same order with the same icons and labels, down the left
  edge (96 px, the bar's color, the tabs from 44 px down). It comes before the screen in the page, so Tab and
  VoiceOver reach it first, as drawn. Hover and the focus ring are the kit's state layer.
- **Secondary text a step up**, read from further away than a phone: a row's second line (status and location),
  "added by", meal details and recipe times 14 px, as on a phone since R01 (20.2), and darker than there; the eyebrow
  over a title ("5 items", "This week") 16 px instead of 14; the rail's labels 13 px instead of 12 (all still follow the text size setting). Their color
  is a third of the way from onSurfaceVariant toward onSurface (`--sn-secondary-text`, a mix of the two theme
  tokens), so their contrast only goes up; the status keeps its own color.
- **Settings at the rail's foot**: the headers' Settings button (the tonal circle with a person, the owner's join
  request badge, "Open settings" to VoiceOver) moves to the bottom of the rail with "Settings" under it, after the
  five tabs in the page, and leaves every tab's header: one place on every tab instead of a different spot on each.
  It opens Settings on the current tab; pressed while Settings or one of its screens is open, it goes back to
  Settings instead of opening it twice (`openSettings` in `navigation.ts`).
- **One column for every tab**, up to 1440 px (the width Plan's week needs): Home, Pantry with its pane, Plan,
  Recipes with its pane and Groceries all use it, so each tab's title starts at the same place and doesn't move when
  switching tabs. **Headers** line up with that column instead of the window's edges: the title at its left, the
  actions at its right, with 24 px more air above. Pushed screens' Back and actions, a recipe's buttons over its hero
  and Start cooking keep to the 640 px column.
- **Main actions next to what they act on**, not floating: Pantry's Add item is a button at the end of its header,
  after Select; Groceries' Unpack N to pantry is a button in In cart's header, after Clear cart. Each comes
  where it is drawn in the page, so Tab and VoiceOver reach it there. (On a phone both stay floating buttons.)
- **Filter chips wrap** onto more rows (Pantry's filters, Recipes' tags) instead of running off the edge: a mouse
  wheel can't scroll a row sideways.
- **Sheets are centered dialogs** (560 px wide, 28 px corners, faded in): the drag handle becomes a Close (×) button
  in the corner; Escape and a click outside close them as before. Dialogs are centered in the window.
- **A side card beside Pantry's and Recipes' lists**, always there in a wide window: while nothing is open in it, a
  dashed card with the tab's icon says what goes there ("Choose an item to edit it here.", "Choose a recipe to see it
  here."), so the list keeps one width whether or not something is open (the owner brought it back, 2026-12-05,
  after round 2 had dropped it). The list stays the same one when an item or recipe opens or closes (its scroll, its
  search and the keyboard's place stay). Panes close with Close (×) at their top-right corner, as the dialogs do,
  and the side card comes back; neither has Back. The item or recipe open in a pane is on `secondaryContainer` in the
  list, as a selected row is (20.3), and is "current" to VoiceOver (`aria-current`).
- **Row actions on hover**: with a mouse there is no swipe, so a row's swipe actions show as icon buttons between
  the row and its ⋮ while the pointer is on the row or the keyboard's focus is in it: Pantry's Used up and Throw
  away, Groceries' Delete (checking off is the row's own click). Folded away otherwise, they still come after the
  row in the page, so Option-Tab reaches them; each is named for its row ("Used up: Milk", "Delete Eggs") and does
  what the swipe does (Used up and Delete with Undo, Throw away asks the reason). The whole row takes the hover tint.
  A touch screen (`hover: none`, an iPad) keeps swiping and doesn't show them; the ⋮ menu has them everywhere.
- **Keyboard shortcuts**: "/" puts the cursor in the screen's search field (Pantry, Recipes) or Groceries' Add an
  item, without typing a "/"; N opens Add item on Pantry or Add recipe on Recipes; `1`–`5` switch between the five
  tabs (`web/src/ui/shortcuts.ts`), and `Cmd+K` / `Ctrl+K` opens the global Quick jump command palette
  (`web/src/ui/CommandPalette.tsx`, which observes pantry, recipes, and grocery lists lazily only while open). Single-key
  shortcuts never fire while typing in a field, with Command/Control/Option held, while a dialog or side-pane is focused,
  or when disabled in Settings. Settings > About lists them in a Keyboard shortcuts card (wide windows only).
- **Home**: two columns of the phone's cards (20.8) in the phone's order: Needs attention, Tonight (with the
  day's other meals) and Rescue recipes on the left; Used before expiring, Groceries and Recent activity on the right; the
  install and join request cards across both.
- **Pantry**: both Edit item and Add item open in the right-hand pane beside the list (up to 440 px), keeping the list
  visible and usable; Close (×) or Escape closes the pane. In wide windows, a toolbar pairs Search with an inline Quick
  add parser (`2 milk fridge +7d`, `web/src/domain/pantry/quickAdd.ts`), and the header has a `Select` button (plus
  `Shift+Click` range select); selecting then looks and works as on a phone (20.9). A row's amount opens its − and +.
  On mobile the Add item FAB shrinks to a compact icon button while scrolling.
- **Plan**: the whole week side by side, each day a column with its slots; the row of day buttons is hidden (every
  day is on screen). Days wrap onto a second row where a column would be narrower than about 148 px (9.25 rem, so
  larger text wraps sooner). Empty slots are quieter than planned meals: a dashed outline on the page instead of a
  row, the slot's name lighter, its + grey. A meal's + sits beside its slot's name, above the meal's name, which has
  the card's whole width and up to three lines. The week's ‹ › are either side of its dates at the start of the row
  (the dates keep one width, so the arrows stay put from week to week), with This week after them and the open dinners card at
  the end of the row. Today is the highlight card with its Today badge, as on a phone. In wide windows, meals drag-and-drop between days and slots
  with Undo, and a collapsible `Recipes` side drawer lets users search and drag saved recipes straight onto any slot.
- **Recipes**: the box on the left (44% of the column, 400 to 600 px) and the open recipe on the right, with a header
  Grid / Compact list view toggle (`localStorage`). Opening another recipe replaces it (`openInPane`), so Close (or the
  browser's Back) closes the pane; with none open the pane is the side card. Edit and Cook mode take the whole window,
  with Back, as do recipes opened from Home or Plan. Cook Mode timers persist in `CookTimersProvider` at the shell level,
  showing a floating pill across other tabs and `+1 min` snooze on finished timers.
- **Groceries**: in wide windows, a compact toolbar puts Quick Add (capped at 560 px) beside store/list switcher chips,
  the aisles flow into two columns on the left, and `In cart` stays pinned in a right-hand pane with Clear cart and
  Unpack N to pantry in its header (or a calm hint when empty). On mobile (`< 840 px`) it is a floating button. Grocery additions from Recipes, Plan, and Pantry show
  `View list` in their confirmation snackbar.
- Settings and its screens, Insights and sign-in keep the phone's column, with the rail and aligned headers.

`wide.spec.ts` checks the switch at 839 and 840 px (bar, sheet, rail first in the page), the rail's names, order,
current tab, Option-Tab and Settings last, Settings at the rail's foot and every tab's title at the same x, each
screen's layout and behaviour (the side cards, the panes' ×, opening and closing, and the list kept through them;
the marked row and card; the chips wrapping at 1024 px; the actions in the headers and their order; Plan's
slots, names, arrows and today), the row actions (hidden until hover or focus, names, Option-Tab order, Undo), the
shortcuts (each screen's, not while typing, with Command or under a dialog, the tooltips and About's card), the
secondary text's sizes and colors against 839 px, and screenshots at 1440 by 900 in light and dark.
`shortcuts.test.tsx` checks the keys' rules. The iPhone screenshots of `screens.spec.ts` and `a11y.spec.ts` are
unchanged, which shows the phone layout is. Close, the side cards' words, the shortcuts' words and the row actions'
names are web-only strings (`strings-web.xml`).

**Location on the web (after v1, 2026-12-23).** The same rules as Android's (20.15; `ParityCasesTest`'s shared cases). The page reads the location only while it is visible, and the browser's question comes only from a tap on *Turn on* or *Use my current location*. Like Android, it notices a store only while it is open. The hosting headers allow the location for the site itself (`geolocation=(self)`).

## 19. Visual overhaul (after v1)

**Section 20 replaces this section where the two differ**, on every screen of both apps since 2026-12-23. This section
keeps what the shared pieces are for and how they behave; sizes, corners, text styles and each screen's layout are in
section 20. Notes that start with *Redesign:*, here and in the sections before, name the part of section 20 that
replaces the text they stand with.

**History.** "Look A" was built from 2026-11-15 to 11-17, one pull request per step, Android first and the web after it: the
shared pieces and the app shell with Home, then Pantry, Groceries, Plan, Recipes with cook mode, Your kitchen with
Settings, and Welcome with sign-in and the gate. It joined groups of rows, one filled card per screen, a line above each
title and a leaf shape from the app icon. The leaf became a circle on 2026-12-20, when phones also got a bottom card for
search and quick add. The redesign (2026-12-22 and 12-23) removed that card, the line above the title on phones and the
last uses of the leaf's name.

**19.1 What it is.** A new look for every screen, chosen by the owner on 2026-11-14 from mockups ("Look A"): a tinted page, rows grouped into rounded blocks instead of outlined cards and dividers, one filled card per screen for what matters most, heavier titles, joined button groups, and a leaf shape taken from the app icon. The mockups, with every screen in light and dark, the states and a components sheet, are on the owner's design canvas (https://claude.ai/artifact/BtRJVW4ojnhaUNNkG3vfp9); where they and this section differ, this section wins.

It replaces 6.4's *Shape and surface* and 6.5's component patterns. Everything else in section 6 holds: the principles (6.1), five tabs and Settings behind the person button (6.2), the fixed status colors and "never color alone" (6.4), Manrope, the color themes, motion, the states (6.7), the accessibility rules (6.8) and the copy rules (6.9). Features and data do not change, except the two additions in 19.12.

Colors are always Material 3 roles from the active theme, or the app's `StatusColors`, never fixed values, so the seven color themes and dark mode follow without extra work.

**19.2 Surfaces.** The page is tinted and rows sit one step lighter than it, so a group reads as one block without an outline. The Material roles differ in light and dark, because dark's `surfaceContainerLowest` is darker than the page. `AppSurfaces` (`SpoilNotSurfaces.current`, provided by `SpoilNotTheme`) names them:

| Surface | Used for | Light | Dark |
| --- | --- | --- | --- |
| `page` | Behind a screen's content | `surfaceContainerLow` | `surface` |
| `row` | List rows, plain cards, search and quick-add fields | `surfaceContainerLowest` | `surfaceContainer` |
| `nestedRow` | Rows inside a highlight card | `surfaceContainerLowest` | `surfaceContainerLow` |
| `field` | Text fields and pickers on a sheet | `surfaceContainerLowest` | `surfaceContainerHigh` |
| `tile` | The leading tile of a row without a status | `surfaceContainer` | `surfaceContainerHighest` |
| `dialogRow` | A dialog's choices (step 3) | `surfaceContainerLowest` | `surfaceContainerHighest` |

The navigation bar is `surfaceContainer`; sheets are `surfaceContainerLow` and dialogs `surfaceContainerHigh`, as Material has them. `ColorThemesContrastTest` checks text (4.5:1) on every one of these in every fixed theme, and that rows are lighter than the page, fields than a sheet and a dialog's choices than the dialog (in dark `field` is the dialog's own color, hence `dialogRow`).

**19.3 Shape.** The corners are 20.3's (`SpoilNotCorners` on Android; `look.css` and `kit.css` on the web). **Circular emblem badges** (updated 2026-12-20, replacing the former leaf shape everywhere): circles (`CircleShape`; `border-radius: 50%` on the web) for recipe letters, step numbers, account initials, accent card icons, and sign-in emblems.

**19.4 Type.** Manrope, with ExtraBold added to the bundled weights. `SpoilNotText` (Android) and `base.css`'s `.t-*` classes (web) hold the styles Material's scale lacks; body text and labels keep Material's styles. All are sp and follow the phone's text size (18.2 for the web). 20.2 has the styles and their sizes.

**19.5 List groups.** Rows that belong together are one group (`ListSegment`, `segmentPosition`, `segmentShape`): each row is a `row` surface at 20.3's row heights, 2 dp from the next (`ListGroupGap`), with 20.3's corners by its place in the group; a single row is rounded all round. No dividers and no outlines. A group may have a heading (`GroupHeading`: `primary`, sentence case, a heading for screen readers). A row that opens something is one control with its sentence (6.8); its ⋮ stays a separate 48 dp stop. From step 7 Settings' kind of row has its own pieces: `ActionRow` (an icon on a 40 dp `secondaryContainer` tile, `IconTile`, the name over its second line, a chevron when it opens a page; one button) and `SwitchRow` (the same with a switch at the end; one switch). Notifications' stages and expired mode are one-line rows with a checkbox or a radio button at the start, the whole row the control.

**19.6 Status.** A row starts with a circular **status tile** (`StatusTile`, updated 2026-12-20 to `CircleShape` / `border-radius: 50%`): 40 dp (20.6), the status icon of 6.4 in the status color, on that color at 12% over the row (`STATUS_TINT_ALPHA`). A row without a date gets a neutral circle (`tile`). The row says the status **in words** in its second line, in the status color (`RowStatus`), before the location. So status is still icon plus text and never color alone; the tile is decoration for screen readers, which get the row's sentence. This replaces the status chip on rows and brings back the leading icon that 2026-10-19 removed (DECISIONS). Swipe backgrounds keep their tint, icon and words.

**19.7 Screen header.** `ScreenHeader` replaces the top app bar: the title (`ScreenTitle`), actions at the end level with it, 20 dp from the start and 16 dp from the end. At 1.0× text it is 64 dp, the height of the compact bar it replaces (DECISIONS 2026-10-19 holds), it stays pinned, and it grows with the text. On a phone, since R02, the header is the tab's name with nothing above it, and it turns `surfaceContainer` once content is under it (20.6). Plan has "This week" under its title while the current week shows. Shop has the list switcher and "4 to buy" in a line under the header. A wide window keeps a small line (`ScreenEyebrow`, `onSurfaceVariant`) above the title (20.19), and Shop's title there is its list switcher, a 48 dp button that takes only the title's line, so its title sits where every other tab has it. The line says: Home, today's date ("Saturday, Nov 14"); Pantry, how many rows the unfiltered list has ("6 items"); Groceries, how many are left to buy ("4 to buy"); Recipes, how many recipes ("4 recipes"); Plan, "This week" while the current week shows.  Pushed screens are `PushedScaffold` (Android) and `DetailScaffold` (web), as 20.6 has them: a 64 dp bar with Back and the screen's actions, the title large under it, and the same words in the bar once it has scrolled away. Your kitchen has a line under its title, this month's name, until R10, as Settings has its own. A recipe and cook mode draw their own tops. The Settings button is a 48 dp `secondaryContainer` circle with a person; the owner's join-request badge keeps its number to 1.2× text, as tab labels do, because Material's badge doesn't grow. *Redesign: 20.6 has the tab header.*

**19.8 Cards.** Three kinds. A **highlight card** (`HighlightCard`: `primaryContainer`, 28 dp corners, title in `CardTitle`) holds the one thing a screen wants read first: Home's Needs attention, Plan's today, the account in Settings. Its rows are nested rows. When it has nothing to list it is a compact plain card with one line instead. An **accent card** (`AccentCard`: `tertiaryContainer`) suggests something, with a `LeafBadge` in the swapped colors: Use it up, the streak. Home's **Used before expiring** is 20.8's card since R03; the whole card is the control that opens Your kitchen, and TalkBack reads its title and the counts once. Your kitchen's own screen starts with the month on a `primary` card (step 7) with `onPrimary` text, as the title there is too, since `primaryContainer` text is under 4.5:1 on four light themes' `primary`: the percentage in `HeroNumber`, the counts as a legend, the 112 dp ring (the used arc in `primaryContainer`, the thrown-away arc in `onPrimary` dashes, so the two are told apart without color), and the friendly sentence always under them; it isn't a control. Other content sits on plain cards (`PlainCard` from step 7: `row`; a text field on one takes a step off the card's color, as nothing has an outline) or directly on the page: Your kitchen's months and reasons, Settings' Appearance, Household's invite. On Household the owner's waiting join requests are the highlight card, Approve filled and Decline tonal on each nested row. *Redesign: 20.3 has the corners (28 dp for every card, in both apps since R01), 20.4 the containers.*

**19.9 Buttons.** A screen's or sheet's main button is filled `primary`, `ButtonLarge` (56 dp, on Welcome and Sign in too since R11). A second action is `TonalButton`: `secondaryContainer`. A small button on the web is 44 px tall on a touch screen, Apple's smallest target, and 40 px with a mouse; Android's is 40 dp with a 48 dp touch target. Text buttons are `primary`. Icon buttons are 48 dp and round, on the `row` color when they float over a header. **The floating button** is `primary` with `onPrimary` (it was `primaryContainer`), `ButtonLarge`, always extended. **A connected group** (`ConnectedButtonGroup`) is a single choice shown as joined buttons; the chosen button is fully round, `primary` with `onPrimary`, the others `surfaceContainerHigh` with `onSurfaceVariant`. It serves the theme and units choices, the quick dates and cook mode's Back, Ingredients, Next. Steppers join − and + to their value the same way. From 1.5× text a group is a list of radio buttons, as segmented buttons were (6.5; step 7 replaced their last users, Settings' theme and units, and removed `Segmented`); each button is a radio button for screen readers either way. 20.6 has the sizes; 20.6 has the FAB menu.

**19.10 Chips, fields and controls.** The chips, search fields, text fields and pickers are 20.6's. With no filter chosen none is filled; Pantry has no All chip (DECISIONS 2026-10-19). Label chips (`LabelChip`) are `tertiaryContainer` for where an item came from, `secondaryContainer` for a person. Focus draws a 2 dp `primary` border on a field, an error a 2 dp `error` border with the message and an icon under it. Switches, checkboxes and radio buttons are Material's.

`SpoilNotTextField` is a `BasicTextField` whose decoration holds the box with the label in it (`FieldBox`) and the message under it (`FieldMessage`); the web's `TextField` is a `label` and an `input` in one box. The label and the message are read with the field, and tapping the label focuses it. `FormTextField` and `EnumDropdown` (a read-only field with a menu) use it on Android, `SelectField` on the web. `SearchField` is the round search field, with the fields' focus border. `SpoilNotFilterChip` and `SpoilNotChoiceChip` are the filter and choice chips; a choice chip takes the `field` color on a sheet and the `dialogRow` color in a dialog. A stepper is two `secondaryContainer` buttons joined to its value (`StepButton`, and `CountStepper` for a value that isn't typed; 48 dp beside a recipe's Ingredients).

**19.11 Bars, banners and overlays.** The navigation bar is 20.7's. After v1 (2026-11-23) the bar also covers the stretch overscroll warm-up for two frames after the start (13.1); nothing of it shows. "Couldn't load." is a rounded banner (`errorContainer`; 20 dp on Android, 16 px on the web) and Offline a rounded banner (16 dp, `surfaceContainerHighest`), first in the screen's content; the daily-limit banner stays full width at the very top with 24 dp bottom corners. The snackbar (`SpoilNotSnackbarHost`, on every screen and the shell) is `inverseSurface` with Undo in `inversePrimary` (20.6 has its corners and close button); it shows above the floating button. Sheets and dialogs keep their behavior (6.5); a dialog's choices are a list group. From step 3 a form sheet's title is `SheetTitle`, with 18 dp between fields; a dialog's title is `DialogTitle` and its choices are radio rows on `dialogRow`, at least 56 dp. *Redesign: 20.6 has the snackbar, sheet, dialog and menu, and 20.4 the Offline banner's colors.*

**19.12 What changes besides the look.**

- **Pantry, two groups.** In the default view (Sort: Soonest expiry, Group by: None, no search, no filter) the list has two groups: *Use first*, the Needs attention set of 5.4 (every purchase that has expired or expires within 3 days), and *Everything else*. The line that folds three or more expired purchases (5.2) is the first row of Use first. When nothing needs attention there are no headings. Any other sort, a Group by, a search or a filter shows the list as that choice orders it, without the two groups (built in step 3, `PantryBlocks`). Headings stay pinned while their rows scroll; outside the default view a folded expired line is a group of its own at the top.
- **Plan, a row of days** (built in step 5). Under the week switcher, seven buttons in the week's order (Week starts on): the weekday's short name over the day of the month, today's filled. A tap scrolls to that day's card (the last days of the week, which can't reach the top, as far as the list goes); with Remove animations on it jumps. Each is named in full for screen readers ("Saturday, Nov 14, today") and says what a tap does ("Show this day"). From 1.5× text the row scrolls sideways instead of shrinking. The switcher and the row stay above the days while they scroll, so any day is one tap away; *Go to this week* is a text button between them on other weeks, which have no line above the title. Today's card is the highlight card, its *Today* badge under the title from 1.5× text. A meal row is one control read as one sentence ("Dinner: Tacos, 4 servings, cooking: Sam, Cooked"), with **+** its own stop. The sheets follow 19.11: Add meal's *Something else* field has its label above, "Leftovers, eat out…" inside and a filled **+** at its end; its Use it up and recipe rows are groups on the `field` color under the round search field; the meal's servings are a stepper (`CountStepper`, which Mark opened now uses too); Cooked, Move and Open recipe are tonal buttons; Move's chips are on the dialog's row color. *This week's ingredients* and *What did you use?* are built from Recipes' pieces and change with step 6. Since R06 (2026-12-22) 20.11 has Plan: the row chooses the one day shown instead of scrolling to it.
- **Smart automations (2026-12-20).** Settings > *Smart automations* switches *Automatic In-Store Mode*, *Show when I'm in store* (20.16), the exit-store unpack prompt, smart store routing, Freeze (+90 days) and Thaw (+3 days) expiry dates, quiet best-before staples and, on Android, notification quick actions. A list can save its store (`storeLocation`); 20.15 has store mode.
- **Recipe** (built in step 6). Without a photo the header is a block with the recipe's letter in a leaf. **Cook mode** gets a back button and the recipe's name at the top, "Step 1 of 2" as a chip beside it, and the step's number in a leaf. Also in step 6: the box says how many recipes it holds above its title; its cards are plain cards with the photo or the letter in a leaf (120 dp, the leaf in the strong color of the block's container color, chosen by the title), the star in a round button over it; Favorites keeps its star. The recipe's hero (220 dp under the status bar; a photo gets a band of the page's color, 88% opaque, behind the status bar that fades out 24 dp below it, so the bar's icons stay readable, after v1, 2026-12-04, 6.4) is overlapped by the page with 28 dp corners; Back, the star, Edit and ⋮ are round buttons that stay over it while the page scrolls. The facts are pills (`InfoPill`; the site opens the original), the servings stepper (48 dp) sits beside Ingredients, the checklist and the steps are groups of rows (the step numbers in leaves), Add to grocery list and I cooked this are tonal buttons side by side (one under the other from 1.5× text), and Start cooking is the main button in a bar under the content (`BottomActionBar`). Cook mode's step text is `headlineLarge` bold on a card, a bar per step stands for the progress bar (the chip says it), and Back, Ingredients and Next are joined, 60 dp, Next filled. The add sheet's three ways are a group of rows; Paste a link, Change and Already saved have the dialog style; Add to grocery list (and Plan's week's ingredients) shows its lines as a group of rows on the field color with Probably in pantry and On the list as label chips; I cooked this has its amounts in fields of the new look. The editor and the import preview are pushed screens (`PushedScaffold`: the round Back over the title); the preview shows its facts, ingredients and steps as the recipe will, with Save in a bar. The in-app browser has the round Close and Back around the page's round address field, and its found and not-found bars have rounded tops. Since R07 and R08 (2026-12-22) 20.12 has the box, the recipe and the editor, and 20.13 cook mode.
- **Settings** (built in step 7). The account is a highlight card with the name's initial in a leaf, the name and the email (the nested *Resend email* row was removed on 2026-12-18 when email verification was dropped). Household and Notifications are a group of `ActionRow`s with chevrons; Appearance is a plain card under its heading, Theme and Units as connected groups and the colors in a grid of up to four swatches (fewer as the text grows, so names wrap between words), the choice with a ring and a check on a dot of the page's text color; Data is a group under its heading, *Export household data* now the row itself (there was an Export button under it) and *Send crash reports* (it was with About) a `SwitchRow`; the tour and About are a group. Sign out is a full-width tonal button at the end, 56 dp; *Delete account* and the owner's *Clear household data*, which the mockup leaves out, stay under it as error-colored text buttons. Household, Notifications and About are pushed screens of the look: Household's members are a group of rows with their initials on tiles and its invite a plain card with the code large and Copy and Share tonal; Notifications' switches, stages and expired mode are groups of rows, *Send test notification* tonal and the blocked banner rounded; About's version is a row, privacy a plain card and the licenses on the page's color. Settings' dialogs (and the gate's, which share them) take `DialogTitle`. *Redesign: 20.17 has these screens.*
- **Your kitchen** (built in step 7, with review batch B24). This month's name above the title; the month as Home's card, larger; the last six months with the chosen month on a `secondaryContainer` block and its details in a box of the page's color; the streak as an accent card with the days large; the reasons as striped, outlined bars on `tertiaryContainer`. Since R10 20.17 has the month, the streak and Top rescued items.
- **Sign in** (built in step 8). An error outlines its field and shows an icon beside the message: a wrong email or password on the password field, an email the server refuses on Email (on Create account also an email already in use, a weak password on Password), and the focus moves to that field so TalkBack reads it with its error. Any other failure (offline, too many tries) shows under the fields, and every form-level message (`ErrorText`) now has the error icon beside it. Welcome has the jar in a 208 dp leaf, the name in Fredoka (`Wordmark`, 52 sp), the tagline, and Create account and Sign in at the bottom; Sign in, Create account and Reset password are pushed screens (`PushedScaffold`) with fields 18 dp apart. The household gate has the page's header ("Welcome, Sam", a round ⋮), Create and Join on plain cards (a field on a plain card takes the page's color, so it stands out in light) and the join request in flight as the highlight card; the tour's card takes the dialogs' surface and corners; Update required has its icon in a leaf, as Welcome has the jar. Since R11 20.18 has these screens.

**19.13 Order of work.** Done; the *History* above has it.

**19.14 Tests for the shared pieces.** `ListGroupTest` (a row's corners by its place), `ColorThemesContrastTest` (19.2's surfaces, status words and tiles on rows, the snackbar and banners, in every fixed theme), and `LookComponentsScreenshotTest` (all the pieces on one page, light and dark, text at 1.0 and 2.0; headings, a row as one control and the connected group's single choice). Step 3 adds `FieldsAndFiltersTest` (a field read with its label and message, tapping the label focuses it, its error, the search field's name and Clear, the filter chip's selected state) and the field, sheet and dialog pairs to `ColorThemesContrastTest`. Step 5 adds `PlanWeekTest` (a day button's full name and what a tap does, a tap scrolling to the day, the row scrolling sideways only from 1.5× text, "This week" and *Go to this week*, a meal read as one sentence with one + per slot, days as headings) and Plan's Cooked and Move's chips to `ColorThemesContrastTest`. Step 6 adds `RecipeLookTest` (cook mode's Back, the recipe's name as a heading and the step chip as the page turns, the step's Back named for what it does and greyed on the first step, Next greyed on the last; a recipe's step read with its number) and `RecipesTabScreenshotTest`; `RecipePagesScreenshotTest` draws the editor under `PushedScaffold` and adds the import preview. Step 8 adds `AuthErrorsTest` (a wrong password on the password field, focused, and said once; offline under the form; an email in use on Email). Step 7 adds `SettingsScreenshotTest` (the owner's page at its top and its end; its rows read as one button each, crash reports as one switch, the tour not as a checkbox) and `ConnectedButtonGroupTest` (joined buttons at 1.0× text, radio buttons at 2.0×, picking in both; it replaces `SegmentedTest`); Your kitchen's, Household's, Notifications' and About's screenshots draw the whole page with its header, and `ColorThemeScreenshotTest` checks the theme and units choices. R01 adds `PushedScaffoldTest` (the large title scrolling into the bar and back, one heading at any time, Back), `SpoilNotSnackbarHostTest` (Undo, Dismiss, the buttons under the message at large text), `MotionTest` (each spring, and none with Remove animations), 20.4's containers and a selected row to `ColorThemesContrastTest`, a chosen filter without a check, a choice chip with one and the typed stepper to `FieldsAndFiltersTest`, and a second page to `LookComponentsScreenshotTest` with the controls.

## 20. Redesign (after v1, 2026-12)

**20.1 What it is.** The owner chose direction A, "By the book", on 2026-12-22: the app's own colors and features in
the sizes, shapes and patterns of Material 3 Expressive. The clickable prototype is on the owner's design canvas
(https://claude.ai/artifact/ENkcaWSUBzM7rRDfEWpqT1). Where the prototype, the pictures and this section differ, this
section wins. It replaces the parts of section 19 and of 6.2 that say something else. What section 19 says and this
section doesn't mention still holds: surfaces (19.2), status colors and "never color alone" (19.6), the color themes,
and the accessibility and copy rules (6.8, 6.9).

**(owner)** marks what the owner decided in words. **(default)** marks what was filled in while planning because the
prototype doesn't show it; the owner can overrule it. Everything else is in the prototype the owner approved. Names in
brackets, such as [home], are pictures in `docs/redesign/screens/`; they show structure, sizes and colors with sample
data (412 × 892, 1 px = 1 dp).

What the owner asked for, in short:

- Every tab shows its own name at the top. Shop shows the grocery list's name on the row below.
- No search bar on Home. No "All" filter on Pantry or Recipes: tapping a chosen filter clears it. No check mark on
  chosen filters.
- No sparkle icons anywhere.
- Plan shows one day at a time, picked from the days at the top.
- Settings opens from a person icon, not initials.
- Add item: *Keep at least* and *Buy* are centered over two equal steppers; *Add a note* is gone; *Default grocery
  list* sits beside *Category*.
- Store mode starts and ends by the phone's location only. It names the store, and the other tabs stay usable.
- The household sees who is at which store, at the top of Home. On by default, with a switch.
- Notes saved on pantry items are deleted.

**20.2 Type.** Manrope as now. `SpoilNotText` keeps its names where it can, so most screens change by changing the
values:

| Style | Before | New (size/line, weight) | Used for |
| --- | --- | --- | --- |
| `ScreenTitle` | 30/40 | 22/28 ExtraBold | A tab's title; a pushed screen's title once it has scrolled into the bar |
| `PushedTitle` (new) | | 28/36 ExtraBold | A pushed screen's large title, a recipe's name, the invite code |
| `ScreenEyebrow` | 14/20 above the title | 14/20 Medium, under the title | Only Plan ("This week") and cook mode ("Step 1 of 4 · screen stays on") |
| `GroupHeading` | 14/20 | 16/24 Bold, `primary` | A group of rows. 48 dp tall with an action, 40 dp without; 8 dp from the group's left edge |
| `RowTitle` | 16/22 | 16/24 Bold | A row's name |
| `RowSupporting` | 13/18 | 14/20 Medium, `onSurfaceVariant` | A row's second line |
| `RowStatus` | 13/18 | 14/20 ExtraBold, status color | The status words in that line |
| `SectionTitle` | 18/24 | 22/28 ExtraBold | Ingredients, Steps, a plain card's title |
| `CardTitle` | 22/28 | 24/32 ExtraBold | *Needs attention*, *Waiting for the owner to approve*. Tonight's meal uses 22/28 |
| `AccentNumber` | 26/32 | 36/44 ExtraBold | Home's percentage |
| `BigNumber`, `HeroNumber` | 48/54, 64/70 | one style, 57/64 ExtraBold | Your kitchen's percentage, cook mode's timer |
| `StepText` (new) | | 32/40 ExtraBold | Cook mode's step |
| `ButtonLarge` | 16/24 | 16/24 Bold | 56 dp buttons |
| `ButtonMedium` | 14/20 | 14/20 Bold | 40 and 48 dp buttons, filter chips, connected buttons, menu items |
| `ChipLabel` | 12/16 | 12/16 Bold | Label chips, navigation labels, badges |
| `SheetTitle`, `DialogTitle` | 26/34, 24/32 | 24/32 ExtraBold | Sheets and dialogs |
| `FieldLabel` | 13/18 above the field | 12/16 Bold, inside the field | Fields and pickers |
| `FieldText` | 17/24 | 16/24 SemiBold | What is typed or picked |
| `Wordmark` | 52/60 | 57/64 | Welcome |

**20.3 Shape and size.** `SpoilNotCorners`:

| Token | Before | New |
| --- | --- | --- |
| `GroupOuter` / `GroupInner` | 20 / 6 | 16 / 4, with 2 dp between rows (`ListGroupGap`, unchanged) |
| `NestedOuter` | 18 | 16 |
| `Card`, `Highlight` | 24, 28 | 28, one token |
| `Field` | 16 | fully round (28 on a 56 dp field); a taller text area keeps 28 |
| `FilterChip` | 12 | 12, fully round when chosen (unchanged) |
| `Chip`, `Connected` | 8 | 8 (unchanged) |
| `RecipeCard` (new) | | 12 |
| `Banner`, `Fab`, `Menu` (new) | | 16; a menu's items 12; a snackbar 4 |

- Row heights: 56 dp (one line), 72 dp (two lines; `ListSegmentMinHeight`, 68 before), 88 dp in store mode. A selected
  row is 16 dp round on all corners on `secondaryContainer`, and its status words take the line's own color, as in
  [select]: the status colors are under 4.5:1 on that container in most themes.
- **No outlines** on rows, cards, chips, the navigation bar or dialogs. An outline stays only where it means
  something: a focused field (2 dp `primary`), a field with an error (2 dp `error`), today in Plan's days, the chosen
  color theme, an empty checkbox or radio.
- Page margins 16 dp, 12 dp between cards, 48 dp smallest touch target.

**20.4 Color.** Only roles, as 19.1 says. `AppSurfaces` (19.2) doesn't change. New uses:

| Where | Container / content |
| --- | --- |
| *Needs attention*, today's day card, store mode's header, the FAB menu's items, a join request | `primaryContainer` / `onPrimaryContainer` |
| *Tonight*, "Jordan is at Costco" rows and card, the running timer, the streak | `tertiaryContainer` / `onTertiaryContainer` |
| Navigation indicator, person button, steppers' − and +, tonal buttons | `secondaryContainer` / `onSecondaryContainer` |
| Offline, "Location is off" | `surfaceContainerHighest` / `onSurface` |
| A person on a store row | `tertiary` / `onTertiary` with their initial; you are `primary` / `onPrimary` with the person icon |

A text button on a container uses the container's text color (DECISIONS 2026-12-21).

**20.5 Motion.** `Motion.kt` has Material's expressive springs, and `SpoilNotTheme` gives Material's own pieces the same
ones (`MotionScheme.expressive()`). Every one follows Remove animations.

| Name | Spring (damping, stiffness) | Web curve | For |
| --- | --- | --- | --- |
| `FastSpatial` | 0.6, 800 | `cubic-bezier(.42,1.67,.21,.9)` 350 ms | Corners of chips, connected buttons, days and the FAB; a switch's thumb |
| `DefaultSpatial` | 0.8, 380 | `cubic-bezier(.38,1.21,.22,1)` 500 ms | Sheets, the FAB menu, the tour's highlight |
| `FastEffects` | 1.0, 3800 | `cubic-bezier(.31,.94,.34,1)` 150 ms | Colors, fades |

Screen changes keep today's `sharedAxis` and `tabSwitch` (review PERF-09 and PERF-10 tuned them).

**20.6 Shared pieces.** Sizes in dp.

| Piece | Spec |
| --- | --- |
| Tab header | 64 tall under the status bar, title 4 in from the margin, no line above it. Page color; `surfaceContainer` once content scrolls under it |
| Pushed screen | 64 bar with Back and the screen's actions as plain icon buttons, then `PushedTitle` in the page, 20 in. When it scrolls away the same words show in the bar at `ScreenTitle`, on `surfaceContainer`. One heading for TalkBack at any time |
| Person button | 48 round, `secondaryContainer`, `Icons.Rounded.Person`. Red join-request badge as now. "Settings" to TalkBack |
| Search field | 56, fully round, on `row` (on a sheet or dialog, `field`), icon at the left, Clear at the right while there is text |
| Text field, picker | 56, fully round, on `field`; label inside at the top, value under it, 24 from the left. Help and errors under the field, 24 in. A stepper's, a chip row's or a group's label stands above it, `ButtonMedium`, 8 in |
| Filter chip | 32 tall in a 48 target, 12 corners, no icon, **no check mark**. Chosen: `primary` / `onPrimary`, fully round. It says "selected" to TalkBack |
| Choice chip in a sheet | The same, and keeps its check mark, because several can be chosen |
| Connected group | 48 tall, 2 apart, 8 inner corners, the chosen one fully round and `primary` |
| Stepper | − and + 56 × 56, 28 outer and 8 inner corners, `secondaryContainer`; the value between them on `field`, 8 corners, and it can be typed. Its name is centered above it, or only read by TalkBack where the picture shows none |
| Buttons | 56 (main action), 48, 40 in a 48 target; fully round. Filled, tonal, text; destructive ones are text in `error` |
| Status tile | 40 round, status color on that color at 12% (19.6) |
| Label chip | 24 tall, 8 corners, `tertiaryContainer` |
| Extended FAB | 56 tall, 16 corners, `primary`, icon and label |
| FAB menu | 56 button, 16 corners that go fully round with an X when open; items 56 tall, fully round, 4 apart, right-aligned above it, `primaryContainer` |
| Snackbar | 4 corners, 16 from the sides, above the FAB, with a close button ("Dismiss"), which does what waiting does. Timing and Undo as now. From 1.5× text its buttons go under the message |
| Sheet | 28 top corners, drag handle, `SheetTitle` with an optional line right under it, both 4 further in than the 16 margins, main button pinned at the bottom |
| Dialog | 28 corners, 24 padding, text buttons at the end |
| Menu | 16 corners, items 48 tall with 12 corners and an icon |
| Wavy progress | 4 stroke, 40 wavelength, 3 high, 4 gap, stop dot |
| Large text | From 1.5× the layouts stack as they do now (`isLargeText`) |

**20.7 Navigation.** [home]

- A 64 dp bar with five items: Home, Pantry, Plan, Recipes, Shop. Icon in a 56 × 32 indicator on `secondaryContainer`,
  label always shown, filled icon when chosen. Color `surfaceContainer`, no outline, no shadow.
- The bottom card of 2026-12-20 goes away on phones. Search and quick add move to the top of their tab, and the main
  action is a floating button again.
- In store mode Shop's icon is the storefront with a count of what is left to get. TalkBack: "Shop, in store, 4 left".
- Selecting items hides the bar and shows the selection toolbar.

**20.8 Home.** [home] [home-scrolled-1] [homeAdd] [homeMany] [homeStore] [home-dark]

In this order, 12 dp apart:

1. *At the store now*, only while someone is (20.16).
2. Join requests card (owner only) and *Start here* (new household), as now. **(default)**
3. *Needs attention*: `primaryContainer`, title and *See all 5*, then a group on `nestedRow`: the two most urgent
   items and "2 expired items · Review". A row has the status tile, name, "Tomorrow · Fridge · × 2" and one check
   button (Used up, with Undo). A tap on the row edits it. Calm state: "Nothing expires in the next 3 days."
4. *Tonight · Dinner*: `tertiaryContainer`, the cooks as chips, the meal's name, *Cook now* and *View recipe*. Cooked:
   "Tonight's dinner is cooked". Nothing planned: "Nothing planned tonight. Plan dinner around what's expiring" and
   *Plan*. The thaw hint keeps its place in this card. **(default)**
5. *Used before expiring*: the percentage, "Used 11 · Thrown away 1", a wavy bar. Opens Your kitchen.
6. *Rescue recipes*: up to two rows, "Uses Milk (Tomorrow)". Opens the recipe.
7. One row for the default list: "Groceries · 4 to buy" and "Running low: Olive oil". Opens Shop.
8. *Recent activity*: three lines.

The FAB opens *Pantry item*, *Grocery item*, *Meal*, *Recipe*. *Grocery item* opens Shop with the cursor in Add an
item.

**20.9 Pantry.** [pantry] [pantry-filtered] [select] [itemMenu] [sortMenu] [throwAway] [empty] [offline]

- Search field, then one row of filters that scrolls sideways: Needs attention, Auto-restock, Fridge, Freezer, Pantry,
  Other, then the household's own places, then Expired and Low stock, which the pictures leave out (DECISIONS
  2026-12-22). Nothing chosen means everything. Tapping the chosen filter clears it.
- *Use first* and *Everything else* as in 19.12. The first heading has the sort button at its right.
- A row: tile, name, status and place, the amount at the right, ⋮. The amount keeps its tap-to-adjust stepper, drawn
  as plain text with a 48 dp target. **(default)**
- Swipes, multi-select by long press and ⋮ > Select, custom places and every ⋮ action stay. The *Select* button in the
  header goes away on phones; a wide window keeps it (20.19).
- Extended FAB *Add item*. Item notes are not shown anywhere.

**20.10 Add item and Edit item.** [addItem] [addItem-keep-in-stock] [editItem] [datePick] [opened]

From top to bottom:

1. Name, with suggestions as now.
2. Quantity stepper and *Unit*, two equal halves, 8 dp apart.
3. Expiration date, then the quick dates as a connected group.
4. Location as a connected group; with custom places it wraps as it does now.
5. *Category* and *Default grocery list*, two equal halves. The list picker always shows, whatever *Keep some in
   stock* says, and is filled in with the household's default list. It saves to `products.preferredListId`, which
   exists; choosing the default list saves null, as now.
6. *Keep some in stock*, a switch row: "Puts it on the grocery list when it runs low". When on, two equal halves 8 dp
   apart: **Keep at least** and **Buy**, each label centered over its stepper. The amounts can still be typed, so
   decimals (0.5 kg) work. The sheet scrolls so both are in view. − stops Keep at least at its last amount above 0,
   and empties Buy, which is optional.
7. *Add item* / *Save*, and *Save and add another* on Add. *Add item* is always enabled; pressed too early, it shows
   what is missing (DECISIONS 2026-12-22).

There is no note field. From 1.5× text, and on very narrow windows, the halves stack. The date picker has *No date*.

**20.11 Plan.** [plan] [plan-other-day] [planMenu] [addMeal] [meal] [moveMeal] [weekIng] [templates]

- Title *Plan* with "This week", "Next week", "Last week", "In 2 weeks" or "2 weeks ago" under it. At the right: the
  cart (*This week's ingredients*), ⋮ and the person button.
- ‹ Oct 26 – Nov 1 ›, with *This week* when another week is open. Under it seven days, 64 dp tall. Chosen: `primary`,
  fully round. Today when another day is chosen: a 2 dp `primary` outline. A dot marks days with meals.
- **One day at a time** **(owner)**: the page shows only the chosen day. Opening Plan shows today. ‹ and › keep the
  weekday. Leaving the tab and coming back shows today again. Adding or moving a meal goes to the day it landed on.
- "4 open dinners this week · Filled with what's expiring" with *Auto-fill*. No sparkle icon. It counts dinners from
  today on, as Auto-fill fills them, and hides at zero. Other weeks say "7 open dinners".
- The day's card: meals as rows (slot, name, servings and cooks, *Cooked*), empty meals as 56 dp rows with +. Today's
  card is `primaryContainer` with a *Today* badge.
- Extended FAB *Add meal*, which starts on the chosen day. The sheet has the week's days as chips and the three meals
  as a connected group, so both can still be changed.
- The cart shows only when the week has ingredients to add.
- ⋮: Copy last week, Copy another week, Week templates, Save week as template, Clear this week.

**20.12 Recipes.** [recipes] [recipeFab] [recipe] [recipe-scrolled-1] [cooked] [addToList] [editRecipe] [paste]
[preview] [browser]

- Search field; filters Ready to cook, Uses expiring, Favorites, then the household's tags. Same rules as Pantry's. "6
  recipes" with the sort button. Two columns of cards, 12 dp corners, 8 dp apart: picture or tinted block (112 dp),
  name, time, "Uses Milk" (`Urgent`: what expires within 3 days, the most urgent first). The star sits in a 40 dp round
  button on the picture. The sort button is beside the count; a wide web window has its list or grid button there too.
- FAB menu: *Paste a link*, *Browse the web*, *Create manually*.
- A recipe: picture or tinted block 224 dp, the page over it with 28 dp corners, round Back, star, Edit and ⋮ that
  stay on top. Facts as chips. *Ingredients* with the servings stepper beside it, a checklist that says "In your
  pantry", "On Groceries" or "Not in your pantry" (with a cart button). *Steps* as numbered rows. A bottom bar with
  Add to grocery list, I cooked this, Plan this recipe and *Start cooking*; on two lines from 1.5× text.
- "In your pantry" is any usable amount, by the match of the filters. "On Groceries" looks at the default list and says
  its name; an ingredient just sent to another list (Smart store routing) says that list's name until the page closes.
- *Plan this recipe* is a sheet: 14 days from today as chips, the meal, who cooks.
- The editor has *Save* in its top bar, and Servings with Total, then Prep with Cook, as halves of a line.

**20.13 Cook mode.** [cook] [cookTimer] [cookIng]

- Back, the recipe's name, "Step 1 of 4 · screen stays on", a wavy bar, the step at `StepText`. Under it the timers
  its text has, as tonal buttons. A running timer is a `tertiaryContainer` card with *Pause*, *+1 min* and reset.
  Several timers stack, as now. The step and its timers scroll together, and a timer just started scrolls into view.
- A floating toolbar, 64 dp, fully round: Back, Ingredients, Next (*Finish* on the last step). It has its own space, so
  it never covers a line. From 1.5× text Back and Next are icons. The ingredients say where each one is, as in 20.12.

**20.14 Shop.** [shop] [shop-no-store-saved] [costco] [listMenu] [already] [grocEdit] [unpack] [locOff]

- Title *Shop*. A list with no saved store shows *Set store* beside the person button; from 1.5× text it is the pin
  alone, named *Set store*.
- Under it the list picker, "Groceries ▾", and at the right "4 to buy" or "All caught up".
- The picker's menu: every list with its count, tagged "Jordan is there" or "2 people there"; then New list, Rename
  list, Store location, Reset aisle order, Delete list. The row of list chips goes away. The counts of the lists that
  aren't open are read only while the menu is (9.1).
- *Add an item* field with suggestions, as now. Aisle headings, 72 dp rows with a round check, name and amount, "Added
  by Jordan", and label chips (Meal plan, Recipe, Added automatically, Remembered).
- An amount of pieces is "× 12", also for one; any other unit is "1 kg".
- *In cart (1)* with *Clear cart*, 56 dp done rows on `surfaceContainerHigh`. A row someone else checked off says
  "Jordan got it"; your own say nothing.
- Extended FAB *Unpack 1 to pantry* when something is in the cart.
- While someone else is shopping this list and you are not there, *Clear cart* and *Unpack* are hidden, so nobody
  empties their cart from home. When you leave a store where someone else still shops the list, the message doesn't
  offer *Unpack*.

**20.15 Store mode.** [store] [openStore] [both] [pantry-while-in-store] [leftStore] [storeLoc]

**Only the phone's location turns it on or off (owner).** There is no button to enter, leave or test it.

On screen:

- A `primaryContainer` header with 28 dp bottom corners: the storefront icon, "In store · Corner Market", the person
  button; "1 of 5 in cart" and, when the store's name differs from the list's, "Groceries list"; a wavy bar; the add
  field. **No list picker.** Rows are 88 dp with names at 22/28 and 32 dp checks.
- The other tabs work as always, and Shop's icon shows the store and what is left (20.7).
- Unpacking doesn't end store mode.

When it starts and ends:

| Situation | What happens |
| --- | --- |
| The app opens at a saved store (cold start, or back after 5 minutes or more) | Shop opens on that store's list in store mode, with "You're at Corner Market" |
| The app opens there from a notification, a share or an invite, during the tour, or the person already tapped something | The screen stays. Store mode starts, and the snackbar has *Open list* |
| You arrive while the app is open | The tab stays. "You're at Corner Market" with *Open list*. On Shop the list switches by itself |
| The first time others can see it | The message adds "Your household can see that." |
| You leave | "You left Corner Market" and *Unpack 1* when the cart has something and *Exit-store unpack prompt* is on. If the app was closed by then, the message shows once at the next open within 12 hours **(default)** |
| *Automatic In-Store Mode* is off, or the store's own switch is off | It never starts; switching off ends it at once |
| Location permission or the phone's location is off | Shop shows "Location is off, so store mode can't start" and *Turn on*, only for a list with a store whose switch is on |
| Only approximate location is allowed | The same notice: "Store mode needs your precise location" **(default)**. A browser doesn't say so, so the web has only the first notice; its fixes are too inaccurate to start store mode |

The rules (pure code, tested with a fixed clock):

| Rule | Value |
| --- | --- |
| A last known fix counts if it is at most | 2 minutes old |
| A fix is ignored if its accuracy is worse than | the larger of 100 m and the store's radius |
| Enter on open | the first good fix inside the radius |
| Enter while the app is already open | two good fixes inside, at least 30 s apart (so driving past doesn't start it) |
| Leave | two good fixes in a row farther than the radius + 50 m |
| Two stores in range | the nearest; at the same place the list with things to buy, then the list open now, then the default list |
| Checking for a fix | every 30 s, only while the app is on screen and a store with its switch on exists |
| Things left to buy | not needed; store mode also starts with an empty list |

The store sheet, "Store for Groceries": "Your household shares this store. While you shop, they see its name, never
your location." Then *Store name* (new), *Address*, *Use my current location*, *Radius* (100, 150 or 250 m as now; the
picture says 300; new stores start at 150, because today's default of 120 is none of the choices), *Start in-store
mode here*, *Prompt to unpack on exit*, and *Remove store location* when one is saved. Save needs a name and a place.
A store saved before names existed shows its list's name.

**20.16 Who is shopping.** [homeMany] [homeStore] [costco] [both] [listMenu]

- **Home**, first thing on the page: one `tertiaryContainer` row per store, yours first, 72 dp, 2 dp apart. Up to
  three overlapping 40 dp circles (initials; a person icon for you).

| Who | Title | Second line |
| --- | --- | --- |
| One | "Jordan is at Costco" | "2 left to get. Need anything?" |
| Two or three | "Jordan and Taylor are at Costco", "Alex, Jordan and Taylor are at Costco" | the same |
| More | "Alex, Jordan and 2 more are at Costco" | the same |
| You | "You're at Corner Market" | "4 left to get" |
| You and others | "You and Jordan are at Costco" | "2 left to get" |
| Nothing left | | "Everything is in the cart" |

  A tap opens that list. While you are in a store yourself, the other stores' rows are information only, without an
  arrow.
- **Shop**, on a list someone else is shopping: a card "Jordan is at Costco" and "Got 1 of 3 so far. Add what you
  need." In store mode: "Jordan is here too" and "You both see what gets checked off."
- **The data:** `members/{uid}.atStore = { listId, since }` or null, written only by that member's own phone, only
  while store mode is on and *Show when I'm in store* is on. It holds the list, never a position. `since` is the
  server's time (a visit written offline counts from when it reaches the server), written on entering and once an hour while still there. Phones hide one older than 2 hours. It is
  cleared on leaving, on switching either setting off, and on sign-out.
- **Settings > Smart automations > Show when I'm in store**: "Your household sees the store's name, never your
  location". On by default **(owner)**.
- **A limit to know:** the app looks at the location only while it is on screen. If you pocket the phone, drive home
  and don't open the app, the household sees you at the store until the 2 hours are over. The owner chose this over
  letting the app read the location while it is closed.

**20.17 Your kitchen, Settings, Household, Notifications, About.** [kitchen] [kitchen-scrolled-1] [settings]
[settings-scrolled-1] [settings-scrolled-2] [household] [qr] [notifs] [about] [signOut]

The same content in the new pieces. Changes:

- **Your kitchen:** *This month* shows the goal, a 57/64 percentage and a wavy bar of that share. The streak is one
  line of days over "with nothing thrown away · Best streak: 49 days". *Top rescued items* are rows under a heading.
- **Settings:** the account card has the initials, because there they stand for the person, and *Owner* or *Member*.
  Then Household, Notifications and *Your kitchen*; Appearance; *Smart automations*; Data; the tour and About. The
  *Storage locations* row goes away, since Household has the card that edits them **(owner)**. *Smart automations*
  gets *Show when I'm in store* as its second row with store mode (R14).
- **Sign out** asks "Sign out?" first. Changes that haven't synced still get their own question after it.
- **About** has the version and the build on two lines.

**20.18 Welcome, sign-in, household gate, tour, update.** [welcome] [signin] [signup] [reset] [gate] [waiting] [tour]
[tourStep] [update]

The same content in the new pieces. The tour keeps its steps and points at the new places: the FABs, Shop's *Add an
item* field and the person button. Home's step says "Home starts with what needs you: food to use soon, today's meals
and recipes that use it up." The welcome card says "A one-minute tour of the app."

The main buttons are 56. The invite code's field shows "e.g. RVRSK-7M4PQ" while it is empty. While a request waits, the
card has a wavy circle (a plain one on the web) and *Cancel request* as a white button. *Create account* and *Create*
stay enabled and say what is missing, as *Add item* does.

**20.19 Wide windows (840 dp and up).** **(default)** The rail, the two columns, the side panes, the whole week on
Plan, the toolbars, the hover actions and the shortcuts of 18.9 and DECISIONS 2026-12-16 stay as they are. They take
the new type, shapes and pieces, and the rules that aren't about width: no "All", no check mark on filters, no
sparkle, the person icon, store mode by location only, who is shopping, no notes. Plan's "one day at a time" is for
phones; a wide window has room for the week without scrolling. What 20.20 removes from Home and Shop goes in a wide
window too **(owner)**: *Still good* and *Throw away* on a Home row, Home's grocery preview with its check-off and
quick add, and Shop's list chips. Pantry's *Select* button stays in a wide window **(owner)**.

**20.20 Keep, move, remove.** What the app has today and the prototype changes or doesn't show:

| Today | From now on |
| --- | --- |
| Phones' bottom card with search or quick add and + | Removed; field at the top of the tab, FAB at the bottom |
| Home's search, on phones and on the web's narrow layout | Removed **(owner)**. ⌘K quick jump on wide web stays |
| Home's bell and morning digest preview | Removed **(owner)**; Notifications has *Send test notification* |
| Home's *Still good* and *Throw away* on a row | Removed from Home **(owner)**; both are in Pantry's ⋮ |
| Home's kitchen card with the ring, first on the page | *Used before expiring* card, after Tonight. Its month-over-month line stays in Your kitchen |
| Home's grocery preview and *Start shopping* | One row that opens Shop |
| Plan on a rescue recipe's row | Removed from Home **(owner)**; the recipe's own bar has *Plan this recipe* |
| Voice input (mic) | Stays, at the end of the search and add fields while they are empty **(default)** |
| Suggestions while typing in Add an item | Stay |
| Pantry's *Select* button | Removed on phones; a wide window keeps it **(owner)**. Long press and ⋮ > Select stay |
| Plan's "Search planned meals" | Removed **(owner)** |
| Plan's *Browse* templates card | Removed; ⋮ > Week templates |
| Lines above titles ("5 items", "Share URL to auto-import") | Removed; counts move to headings and rows |
| Shop's chips per list | Removed; the picker lists them all |
| In-Store switch, *Leave*, *Test arrival*, the pin and the "Geofence armed" pill | Removed **(owner)** |
| *Exit-store* banner on Shop | The "You left …" snackbar |
| "Added by", pending-sync icon, "changed by" highlight, swipes, aisle hint, reset aisle order, move to another list, skeletons, offline and quota banners, "Couldn't load" | Stay |
| Notes on grocery items, recipes and meals | Stay |
| Notes on pantry items | Removed and deleted **(owner)** |

## Appendix A. Kickoff prompt and CLAUDE.md

**Prompt to give Claude Code**

```
You are building Spoil Not, a native Android app (Kotlin, Jetpack Compose, Material 3) with a Firebase Spark backend.
The full design is in docs/DESIGN.md. Read it completely before doing anything.
Start with milestone M0 only. Before coding, list every step you need from me (accounts, keys, IDs)
with exact instructions. Follow the layering rules in section 7.2: keep Firestore access inside data/
repositories and business logic in pure Kotlin. Write tests as you go, use the Firebase emulators for all
tests, and record any deviation in docs/DECISIONS.md. After each milestone run its acceptance checks and
summarize the results to me before starting the next one.
```

**Suggested `CLAUDE.md`** (v1's starting point, kept as it was; the repository's `CLAUDE.md` is the current one, with the web app, the dev-variant tasks and the full finishing checks)

```
# Spoil Not
- Source of truth: docs/DESIGN.md. Deviations go in docs/DECISIONS.md.
- Android only. Stack: Kotlin, Jetpack Compose with Material 3, Navigation 3, Hilt, Coroutines and Flow, Firebase (Auth, Firestore, FCM) on the free Spark plan. Latest stable versions through the Gradle version catalog.
- Never add Cloud Functions, Cloud Storage or any paid Google Cloud service. Never commit secrets.
- Composables and ViewModels never use Firebase classes. Only data/ repositories touch Firestore.
- Business logic is pure Kotlin with an injectable java.time.Clock and unit tests.
- Dates are 'YYYY-MM-DD' strings; timestamps are server timestamps.
- Every destructive action has Undo. Status is never conveyed by color alone.
- Before finishing a task run: ./gradlew spotlessCheck lintDebug testDebugUnitTest, and the rules tests.
- Use the Firebase emulators for development and tests (the host is 10.0.2.2 from the Android emulator).
```

## Appendix B. Repository layout

The one place for the repository's layout. After v1 (2026-11-24):

```
spoilnot/
  app/                    Android app module (src/main, src/test with the screenshot references, src/androidTest)
  app/aboutlibraries/     the bundled fonts' entries for About's licence list (5.6)
  gradle/libs.versions.toml   version catalog
  backend/reminder/       Node.js reminder job, nightly export and restore (src/, test/, apps-script/ the on-time trigger)
  firebase/               firestore.rules, firestore.indexes.json, firebase.json, rules tests (test/), tools/ (quota-sim)
  docs/                   DESIGN.md, DECISIONS.md, RUNBOOK.md, QA.md, PRIVACY.md, SECURITY_REVIEW.md,
                          import-test-sites.md
  docs/redesign/          the redesign's build plan (PLAN.md) and the prototype's pictures (screens/), for section 20
  benchmark/              macrobenchmarks and the baseline profile generator (never shipped)
  scripts/                emulators.sh, release-beta.sh, deploy-web.sh, baseline-profile.sh, benchmark-summary.py,
                          subset-fonts.sh, recipe-snapshot.js
  tools/themes/           preset color theme definitions and their generator (not part of the app build)
  tools/fonts/            the full fonts that scripts/subset-fonts.sh subsets into app/src/main/res/font
  web/                    the web app for iPhone (after v1, section 18): src/, scripts/ (generators), tests/e2e/ and
                          tests/preview/ (browser tests)
  .github/workflows/      ci.yml, reminders.yml, nightly-export.yml, restore.yml, keepalive.yml, secret-scan.yml
  .github/dependabot.yml  dependency updates (RUNBOOK)
  CLAUDE.md
```

## Appendix C. Facts verified on October 7, 2026

Re-check anything that affects cost or security before relying on it.

- **Firebase Spark plan:** no payment method needed; Authentication (most sign-in methods), Cloud Messaging, Crashlytics, App Check and App Distribution are no-cost products; Cloud Functions need the Blaze plan; exceeding a no-cost quota shuts that product off until it resets; linking a Cloud Billing account upgrades the project to Blaze; budget alerts do not cap spending. https://firebase.google.com/docs/projects/billing/firebase-pricing-plans
- **Firestore quotas:** free quota of 50,000 reads, 20,000 writes and 20,000 deletes per day and 10 GiB per month of outbound data on the `(default)` database, one database per project; rules limit of 10 access calls per request (20 for batched writes and transactions). https://cloud.google.com/firestore/quotas
- **Firestore billing:** a listener disconnected for more than 30 minutes is billed as a new query (with persistence on); rules lookups are billed as reads. https://firebase.google.com/docs/firestore/pricing
- **Jetpack Compose:** as of August 2026 the stable Compose libraries are at 1.12.0 and `androidx.compose.material3` is stable at 1.4.0 (1.5 is in alpha). https://developer.android.com/jetpack/androidx/releases/compose
- **Navigation 3:** stable since early 2026; version 1.2.0 was released on September 23, 2026. https://developer.android.com/jetpack/androidx/releases/navigation3
- **Firebase Android SDK:** the Kotlin extension (`-ktx`) modules were removed from the BoM in version 34.0.0, so use the main modules; some Firebase libraries require API level 23 or higher. https://firebase.google.com/docs/android/kotlin-migration
- **Google Play:** $25 one-time registration; internal testing allows up to 100 testers; new personal accounts need a closed test (12 testers, 14 days) only to apply for production access; apps that let users create an account must offer account deletion in the app and through a web link, and permanently private apps are exempt. https://support.google.com/googleplay/android-developer/answer/13327111
- **GitHub:** the Free plan includes 2,000 Actions minutes per month for private repositories and unlimited minutes on public ones (standard runners); scheduled workflows are best-effort and can be delayed, the minimum interval is 5 minutes, and in public repositories they are disabled after 60 days without activity. https://github.com/pricing and https://docs.github.com/actions/using-workflows/events-that-trigger-workflows#schedule
- **App Check (Android):** the Play Integrity provider supports apps distributed on Google Play, outside it, or both, with different settings per channel. https://firebase.google.com/docs/app-check
