# Redesign build plan for Claude Code

Rebuilds Spoil Not's screens to the approved prototype and adds automatic store mode. Written on 2026-12-22 against
commit `440a174` (1.6.2, build 23). What to build is in DESIGN section 20. This file says in which order, in which
files, and when a step is done.

## Start here

From R02 the batches come in ten groups ("Order" below). Each group is one new Claude Code session, started with one
line:

```
Read CLAUDE.md and docs/redesign/PLAN.md, then do group 1.
```

A group starts when the one before it is merged.

## Rules for every batch

1. **One group, one branch, one pull request**, with both apps in it. Take its batches in order, and in each one do
   Android first, then the web. Commit each batch's Android and web parts separately, so the pull request can be read
   screen by screen.
2. **Read only** CLAUDE.md, the batch's DESIGN 20 parts and pictures, and the files it lists. Paths are under
   `app/src/main/kotlin/com/parcha/spoilnot/` unless they start elsewhere.
3. **Tests first, then code.** Business rules are pure Kotlin or TypeScript with a fixed clock.
4. **Smallest change that gets there.** Don't change data, wording or behavior the batch doesn't name. If something
   you meet isn't in the pictures, look in 20.20; if it isn't there either, keep it in the new style and list it in
   the pull request.
5. **If the code contradicts this plan, stop and say so** before working around it. Record what was decided in
   DECISIONS.
6. **Pictures show structure, sizes and colors.** Don't copy their names, food or stores into the app.
7. **Strings:** new text goes in `strings.xml`. The web's strings are generated from it, so delete a string only when
   `web/src` no longer uses it either (search for its name first).
8. **Test tags** stay when the piece stays. When a piece goes away, delete its tests and its strings with it.
9. **Docs in the same pull request**, as CLAUDE.md says: the DESIGN parts it affects, a row in DESIGN 17, DECISIONS,
   and QA, RUNBOOK, PRIVACY and SECURITY_REVIEW where named.
10. **Finish** with the list in "Checks" below. Say what you ran and what it printed. Never say a check passed that
    you couldn't run.
11. **Show the owner** each changed Roborazzi image next to its picture, and list every difference you left in.

**Never without the owner's yes in that session:** deploy Firestore rules, release or distribute a build, deploy the
web app, raise `minSupportedBuild` or `minWebBuild`, run anything against `spoilnot-prod`, delete stored data. Beta
builds go only to the address in CLAUDE.md.

**Releases wait.** R01 changes the shared pieces, so between R01 and R11 `main` mixes old and new screens. Don't
release from it. An urgent fix goes on a branch from tag `v1.6.2`.

**1.7.0 after group 7 is merged: rules first.** From R12 on, builds from `main` write a store `name`, which the rules
deployed before R12 refuse, so saving a store would fail. `release-beta.sh` and `deploy-web.sh prod` run only from
`main`, so 1.7.0 can't be released from a branch at `b1c11ea7` (the last commit before R12) unless both scripts change.
Release it from `main`, and answer **yes** when `release-beta.sh` asks to deploy the rules. It asks before it uploads,
because the rules changed since `v1.7.0-beta.1`; a "no" doesn't stop the upload. Deploy the web app after that. Older
builds keep working under the new rules (R12's rules tests). 1.7.0 then has everything merged by that day, so release it
before group 8 is merged if store mode should come later (O3).

## Checks

A group runs this list instead of all of CLAUDE.md's "Before finishing a task" (DECISIONS 2026-12-22). The commands are
there; this says which ones, and when.

| When | Run |
| --- | --- |
| While working | Only the tests of the screens you are changing, for example `./gradlew testDevDebugUnitTest --tests '*Pantry*'` and `npx playwright test e2e/pantry` |
| At the end, once: Android | The `./gradlew` line (format, lint, unit tests, builds) and `verifyRoborazziDevDebug` |
| At the end, once: web | `gen:check`, `check`, all of `e2e`, then `e2e:preview` |
| At the end, once: device tests | The group's, from the table below |
| `firebase/` changed | The rules tests |
| The reminder job, recipe import, listeners or fonts changed | What CLAUDE.md lists for them |

| Group | Device tests: packages after `com.parcha.spoilnot.` |
| --- | --- |
| 2 | `a11y`, `core.navigation`, `feature.pantry` |
| 4 | `a11y`, `feature.recipes` |
| 5 | `a11y`, `feature.grocery`, `feature.settings`, `feature.household`, `feature.notifications`, `feature.insights` |
| 1, 3, 6, 7, 8 | All of them: `connectedDevDebugAndroidTest` with no filter |
| 9 | None |
| 10 | All of them, and the rest of CLAUDE.md's list |

Pass packages in one run, with full names and commas:

```bash
./gradlew connectedDevDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=com.parcha.spoilnot.a11y,com.parcha.spoilnot.feature.pantry
```

- **After a late fix, rerun only the tests of what it touched.** CI runs the unit and browser tests again on every push.
- A group that also changes another feature's screen adds that feature's package. One that changes a `data/` folder,
  `core/firebase` or `core/navigation` runs all device tests.
- A failing test is fixed in the group that broke it.
- One session at a time uses the emulators (ports 8080, 9099 and 5173, and the Android emulator).

## Decisions

Already made by the owner (R00 records them in DECISIONS):

| # | Decision |
| --- | --- |
| D1 | Direction A for the whole app; DESIGN 20 replaces what section 19 and 6.2 say differently |
| D2 | Titles on every tab, no Home search, no "All" and no check marks on filters, no sparkle icons, person icon for Settings |
| D3 | Plan shows one day on phones |
| D4 | Add item: centered steppers for Keep at least and Buy; Default grocery list beside Category; no note |
| D5 | Store mode starts and ends by location only, names the store, has no list picker, and leaves the other tabs usable |
| D6 | The household sees who is at which store, on by default, with a switch |
| D7 | Notes saved on pantry items are deleted (pantry items only; notes on grocery items, recipes and meals stay) |
| D8 | The app never reads the location while it is closed: no `ACCESS_BACKGROUND_LOCATION`. Store mode starts when the app is opened at the store or is already open there. Others see you there until you open the app somewhere else, or for 2 hours |
| D9 | Every row of 20.20 that says *Removed* is removed: among them Home's bell and digest preview, *Still good* and *Throw away* on Home, Search planned meals, and the Storage locations row in Settings |

Still open, with a default, so nothing waits for an answer:

| # | Question | Default, and what it means | Needed by |
| --- | --- | --- | --- |
| O3 | Does store mode ship with the new look, or after it? | **After it**, as a second release, so a problem in one doesn't hold up the other. Together means one bigger release later | R11 |

## Order

| Group | # | Batch | Size | Ships in |
| --- | --- | --- | --- | --- |
| – | R00 | Preflight: section 20, decisions, versions, baseline | S | Done |
| – | R01 | Type, shapes, shared pieces | L | Release 1; Android and web in two pull requests |
| 1 | R02 | Navigation bar, tab headers, floating buttons; no bottom card | L | Release 1 |
| 2 | R03 | Home | M | Release 1 |
| 2 | R04 | Pantry list, filters, selection, menus | M | Release 1 |
| 3 | R05 | Add item, Edit item, Mark opened; notes leave both apps | M | Release 1 |
| 3 | R06 | Plan | M | Release 1 |
| 4 | R07 | Recipes, a recipe, its sheets, edit and import | L | Release 1 |
| 4 | R08 | Cook mode | S | Release 1 |
| 5 | R09 | Shop and its sheets | M | Release 1 |
| 5 | R10 | Your kitchen, Settings, Household, Notifications, About | M | Release 1 |
| 6 | R11 | Welcome, sign-in, gate, tour, update; **release 1** | M | Release 1 |
| 7 | R12 | Store names and "who is at a store" in the data | M | Rules first, then release 2 |
| 8 | R13 | Store mode by location | L | Release 2 |
| 8 | R14 | Who is shopping, on Home and Shop; **release 2** | M | Release 2 |
| 9 | R15 | Delete the saved pantry notes | S | Owner runs it |
| 10 | R16 | Speed, accessibility, docs clean-up | M | Release 3 |

---

## R00 Preflight

**Goal.** The spec is in the repo's own docs and the starting state is known.

**Do.**

1. Paste `docs/redesign/SPEC.md` from "## 20." on into `docs/DESIGN.md` after section 19, and delete `SPEC.md`. At the
   top of 19 and in 6.2 and 6.4, add one line that says section 20 replaces them where they differ. Point the
   sentences 20 contradicts at 20 instead of leaving two answers.
2. Add D1 to D9 to `docs/DECISIONS.md`, and a row to DESIGN 17. Add one line to CLAUDE.md, which R16 takes out again:
   "Redesign in progress: docs/redesign/PLAN.md. Don't release from main between R01 and R11."
3. Check the Material version:

   ```
   ./gradlew :app:dependencyInsight --dependency androidx.compose.material3:material3 --configuration devDebugRuntimeClasspath
   ```

   Compose BOM 2026.12.00 should give material3 1.5.0, the first stable version with the Expressive components (other
   projects report this; it was not run here). In a scratch file, try `ShortNavigationBar`, `FloatingActionButtonMenu`
   and `ToggleFloatingActionButton` **without** any `@OptIn`. Write in DECISIONS which ones compile.
   - Compiles without opt-in: use it in R02.
   - Needs opt-in: build it from the sizes in 20.6. The rule of 2026-11-15 stands: no experimental APIs.
   - Keep the app's own `ConnectedButtonGroup`, `ListSegment` and `WavyProgressBar` either way.
4. Run every check in CLAUDE.md's list once. All must pass before R01. Fix nothing here; report what fails.

**Owner, on a real phone (10 minutes).** Save a store at home with the app's current version, close the app, walk 300
m away and come back. Does the arrival notification show? The manifest has no background location permission, so I
expect it doesn't. Write the result in DECISIONS; R13 needs it.

**Done when.** DESIGN has section 20, `SPEC.md` is gone, DECISIONS lists the usable Material components, checks are
green.

---

## R01 Type, shapes, shared pieces

**Goal.** Every shared piece matches 20.2 to 20.6. Screens keep their layout for now.

**Read.** 20.2 to 20.6. Pictures: [home], [addItem], [sortMenu], [throwAway], [home-dark].

**Files.**

- `core/designsystem/theme/Type.kt`, `Shape.kt`; `core/designsystem/motion/Motion.kt`
- `core/designsystem/component/`: `SearchAndFilters.kt`, `TextFields.kt`, `FormFields.kt`, `FormSheet.kt`,
  `Stepper.kt`, `ConnectedButtonGroup.kt`, `Cards.kt`, `ListGroup.kt`, `StatusTile.kt`, `LabelChip.kt`,
  `SpoilNotFab.kt`, `SpoilNotSnackbarHost.kt`, `PushedScaffold.kt`, `OfflineBanner.kt`, `WavyProgressBar.kt`

**Do.**

1. Change the values of `SpoilNotText` and `SpoilNotCorners`. Add `PushedTitle`, `StepText`, `RecipeCard`, `Banner`,
   `Fab`, `Menu`. Merge `BigNumber` with `HeroNumber`, and `Card` with `Highlight`.
2. Fields and pickers: the label moves inside, 56 dp, fully round. Keep `rememberSyncedTextFieldState`,
   `errorSemantics` and the 2× text behavior.
3. `SpoilNotFilterChip`: no check mark, no icon; "selected" for TalkBack. Add a variant that keeps the check mark for
   choices inside sheets.
4. `QuantityStepper` moves out of `feature/pantry/ui/PantryForms.kt` into `Stepper.kt`, with an optional centered
   label above it. `CountStepper` takes the same sizes.
5. Remove the 1 dp outlines from rows, cards, chips and dialogs (`BorderStroke(1.dp` and `.border(1.dp`). Keep those
   20.3 names.
6. FAB 56 dp with 16 dp corners, snackbar 4 dp corners with a close button, menus 16 dp.
7. Add the springs of 20.5, each with its Remove animations version.

**Tests.** `ColorThemesContrastTest` gets the new pairs of 20.4: rows on their containers, the person button, the
chosen filter, store rows, in every fixed theme, light and dark. `FieldsAndFiltersTest`: a chosen filter says
"selected" and draws no check mark; a field's label is read with its value. `ListGroupTest`: the new corners.
`LookComponentsScreenshotTest` re-recorded: compare with 20.6 piece by piece.

**Docs.** DESIGN 19.3, 19.4, 19.9, 19.10 point to section 20.

**Web half.** `web/src/theme/base.css` (`.t-*` classes, `--sp-*` sizes), `web/src/ui/kit/look.css`, `kit.css`,
`Look.tsx`, `TextField.tsx`, `SelectField.tsx`, `Chip.tsx`, `Fab.tsx`, `Snackbar.tsx`, `Menu.tsx`, `BottomSheet.tsx`,
`Dialog.tsx`. The generator carries colors only, so type and shapes are typed by hand here. New text sizes need an
entry in `web/src/theme/textScale.ts`.

**Done when.** Every image in `LookComponentsScreenshotTest` matches 20.6, contrast passes in all themes, and no
screen is broken at 2× text.

---

## R02 Navigation bar, headers, floating buttons

**Goal.** The frame of 20.7: 64 dp bar, name at the top of each tab, person icon, search and quick add at the top of
the tab, main action as a floating button.

**Read.** 20.6, 20.7, the first five rows of 20.20. Pictures: [home], [homeAdd], [pantry], [plan], [recipeFab],
[shop].

**Files.** `core/navigation/AppShell.kt` (`TabBar`; leave `TabRail`), `core/navigation/BottomCardHost.kt`,
`core/designsystem/component/TabScaffold.kt`, `ScreenHeader.kt`, `CoachMarks.kt`, and the five callers of
`rememberUsingBottomCard`: `HomeScreen.kt`, `PantryScreen.kt`, `PlanScreen.kt`, `RecipesScreen.kt`,
`GroceriesScreen.kt`.

**Do.**

1. Delete `BottomCardHost.kt` and `LocalBottomCardHost`. Each screen already has the other branch (`!usingBottomCard`)
   for wide windows: phones use it now. Move the microphone from `BottomCardSearchRow` into `PillField` as an optional
   trailing button that shows while the field is empty.
2. `replaceDock` had two uses. Pantry's `SelectionPillBar` floats over the list and hides the bar. In-store mode's
   `InStoreFloatingDock` is drawn by `GroceriesScreen.kt` itself until R13 removes it.
3. `TabBar` as in 20.7. Take the label from the destination, and give `TopLevelDestination.Groceries` the name Shop
   instead of the special case. The rail then says Shop too.
4. `SettingsButton` always shows `Icons.Rounded.Person`. `userInitials` stays for Settings, activity and members.
5. `ScreenHeader`: title only, 64 dp, no line above it. It turns `surfaceContainer` once content is under it.
6. FAB menu on Home and Recipes. *Grocery item* opens Shop with the cursor in Add an item.
7. The keyboard must not cover a field or a list's last row now that the bar isn't there to lift it.

**Tests.** `AppShellTest`, `TabNavigatorTest`, `ShellLayoutTest` and `ShellScreenshotTest` follow the new bar.
`TabHeaderAlignmentTest`: every title starts at the same x and baseline. New: the FAB menu opens, closes with Back, a
tap outside and X, and each item goes where it says; every tab has a node with its name as a heading.
`AccessibilityChecksTest` passes.

**Docs.** DESIGN 6.2, 6.6, 19.7, 19.11, 19.12's bottom card paragraph; QA flows that mention the bottom card.

**Web half.** `web/src/ui/BottomCard.tsx` goes away; `AppShell.tsx`, `Scaffold.tsx`, `shell.css`, `scaffold.css`,
`kit/AppBars.tsx`, `kit/Fab.tsx`. Check `web/tests/e2e/shell.spec.ts` and `home.spec.ts`. Nothing at 840 px and up
moves (`wide.spec.ts` must pass without new screenshots for layout).

**Done when.** No code mentions the bottom card, and every action that was in it is still one tap away.

---

## R03 Home

**Read.** 20.8, 20.20. Pictures: [home], [home-scrolled-1], [homeAdd], [home-dark].

**Files.** `feature/home/ui/HomeScreen.kt`, `HomeViewModel.kt`. HomeScreen has 2,101 lines: move each card you rebuild
into its own file in `feature/home/ui/`, in the same pull request, without other changes to it.

**Do.**

1. Put the phone's cards in 20.8's order. Leave room for *At the store now* (R14) but add nothing for it yet.
2. Remove the search (`setSearch`, `searchMatches`, `HomeSearchResultsCard`), `BellButton`,
   `MorningDigestPreviewCard`, the *Still good* and *Throw away* buttons on a row, the grocery preview with *Start
   shopping*, and what only they used.
3. `KitchenCard` becomes the *Used before expiring* card: percentage, counts, `WavyProgressBar`.
4. Keep join requests, Start here, thaw hints, reminders off, skeletons and "Couldn't load", in the new pieces.
5. In a wide window keep the two columns. The pieces change, and what item 2 removes goes there too, with the web's
   check-off and quick add on the grocery card (20.19).

**Tests.** `HomeScreenshotTest` re-recorded (cards, calm, new household, reminders off, 2×, dark). `HomeDashboardTest`
stays as is: the numbers don't change. New: at most two items plus the expired row; *Used up* on a row has Undo.

**Web half.** `web/src/ui/home/HomeScreen.tsx`, `home.css`. ⌘K (`CommandPalette.tsx`) stays.

**Done when.** Home matches [home] in structure in light and dark, and no search code is left in `HomeViewModel`.

---

## R04 Pantry list

**Read.** 20.9. Pictures: [pantry], [pantry-dark], [pantry-filtered], [select], [itemMenu], [sortMenu], [throwAway],
[empty], [offline].

**Files.** `feature/pantry/ui/PantryScreen.kt`, `PantryComponents.kt`, `PantryLabels.kt`.

**Do.**

1. `FilterRow`: no "All", no icons, no check mark. Tapping the chosen filter calls the handler with
   `PantryFilter.All`, which stays in the code as "nothing chosen" because deep links use it.
2. The sort button moves from the header to the first group's heading. The *Select* button goes
   on phones and stays in a wide window (20.19).
3. Rows as in 20.6. The amount is plain text with a 48 dp target; its tap-to-adjust stepper stays.
4. The ⋮ menu gets icons. Keep every action it has today and their order.
5. Selection toolbar: Still good, Freezer, Throw away, *Used up*, floating at the bottom.
6. Stop showing notes on rows. The data stays until R15.

**Tests.** `PantrySearchAndFiltersTest`: tapping a chosen filter shows everything again; no "All" chip exists; the
choice is spoken. `PantryComponentsTest`, `PantryTabScreenshotTest`, `PantryScreenshotTest`, `PantryListMotionTest`.
`PantryListTest` and `PantryBlocksTest` stay unchanged and pass.

**Web half.** `web/src/ui/pantry/PantryScreen.tsx`, `PantryRow.tsx`, `pantry.css`.

**Done when.** The list matches [pantry], and swipes, undo, multi-select and deep links to a filter work as before.

---

## R05 Add item, Edit item, Mark opened

**Read.** 20.10. Pictures: [addItem], [addItem-keep-in-stock], [editItem], [datePick], [opened], [addItem-dark].

**Files.** `feature/pantry/ui/PantryForms.kt`, `OpenedSheet.kt`, `UnitMenu.kt`,
`feature/pantry/domain/PantryModels.kt`, `PantryService.kt`, `ItemEditWatch.kt`,
`feature/pantry/data/PantryChangeMapper.kt`, `FirestorePantryRepository.kt`. Web: `ui/pantry/ItemForm.tsx`,
`OpenedSheet.tsx`, `form.css`, `domain/pantry/models.ts`, `service.ts`, `edit-watch.ts`, `quickAdd.ts`,
`data/pantry.ts`.

**Do.**

1. Quantity and Unit as two equal halves (`Modifier.weight(1f)` each, 8 dp apart).
2. Category and *Default grocery list* as two equal halves. Take the list dropdown out of `AutoAddFields` and show it
   always, also with one list. `null` still means the default list. No new field: `products.preferredListId` exists,
   with its rules and mappers.
3. Keep at least and Buy become two `QuantityStepper`s with centered labels. They accept typed decimals, step like the
   quantity does (`stepDelta`), and an empty Buy still means "not set".
4. Turning *Keep some in stock* on scrolls both steppers into view above the pinned button.
5. Remove the note: field, `ItemFormState.note`, `noteOk`, `button_add_note`, `field_note`, `StockBatch.note` and its
   mappers in both apps. **The apps stop reading and writing the field; stored notes stay untouched until R15.** Keep
   `note` optional in `firebase/firestore.rules` and in `backend/reminder/src/shapes.ts`. The web's pantry quick add
   (`domain/pantry/quickAdd.ts`) reads notes after a dash: `milk - organic` must not turn into a longer name by
   accident; drop the note and keep the name.
6. Raise `WEB_BUILD` by one, because older web builds still write notes. Don't raise `minWebBuild` yet.
7. Saved drafts: `ItemFormState`'s saver is a list read by position. Give it a new shape and check that a draft from
   before the update doesn't crash the sheet.

**Tests.** `PantryServiceTest`, `ItemEditWatchTest`, `PantryChangeMapperTest`, `PantryReadTest`: a document **with** a
note still loads, an edit doesn't write `note`, and Undo doesn't either. The web's `service.test.ts`,
`edit-watch.test.ts`, `quickAdd.test.ts` the same. `PantryComponentsTest` (`field_keep_at_least`, `switch_auto_add`),
`PantrySheetsScreenshotTest` (`add_item_form`, `add_item_form_staple`), new: both halves have the same width and each
label's center is its stepper's center, within 1 dp. `web/tests/e2e/pantry-forms.spec.ts`. `cd firebase && npm test`
unchanged and green.

**Docs.** DESIGN 5.2 and 8.2 (the field is no longer used, deleted in R15).

**Done when.** The sheet matches [addItem-keep-in-stock], and searching both apps for a pantry note finds nothing.

---

## R06 Plan

**Read.** 20.11. Pictures: [plan], [plan-dark], [plan-other-day], [planMenu], [addMeal], [meal], [moveMeal], [weekIng],
[templates].

**Files.** `feature/plan/ui/PlanScreen.kt`, `PlanSheets.kt`, `PlanGrocerySheet.kt`, `PlanViewModel.kt`.

**Do.**

1. Phones already show one day (`selectedDateIso`). What changes: ‹ and › keep the weekday; leaving the tab and coming
   back shows today; adding or moving a meal shows its day.
2. Header as in 20.11: "This week" under the title; cart, ⋮ and the person button. The *Shop* pill becomes the cart.
3. The seven days as in the picture (`DayRow`, `DayButton`), with today's outline when another day is chosen.
4. Auto-fill is a tonal button on the "open dinners" card. **Fix with it:** the card counts every open dinner of the
   week (`openDinnerCount`, and the same line in the web's `PlanScreen.tsx`), but Auto-fill only fills from today on
   (`RescueWeekPlanner`). Count from today on in both.
5. Remove `Icons.Rounded.AutoAwesome` in all four places: three in `PlanScreen.kt` and one in
   `feature/grocery/ui/GroceryForms.kt` (the *Remembered* chip loses its icon).
6. Remove "Search planned meals" and `TemplatesCard`; templates stay in ⋮. *Copy last week* stays on an empty week.
7. Wide windows keep the whole week.

**Tests.** `PlanWeekTest`: opens on today; next week keeps the weekday; back on the tab shows today; adding to
Thursday shows Thursday. New domain test for the count, including a Wednesday and the last day of the week.
`PlanScreenshotTest`, `PlanSheetsScreenshotTest`, `PlanFlowTest`.

**Web half.** `web/src/ui/plan/PlanScreen.tsx`, `PlanSheets.tsx`, `components.tsx`, `plan.css`, and
`ui/grocery/GroceryForms.tsx` for its *Remembered* chip; then remove `round/auto_awesome` from `web/icons.txt` and run
`npm run gen`.

**Done when.** `grep -ri "autoawesome\|auto_awesome" app/src/main web/src web/icons.txt` prints nothing.

---

## R07 Recipes

**Read.** 20.12. Pictures: [recipes], [recipeFab], [recipe], [recipe-scrolled-1], [recipe-dark], [cooked],
[addToList], [editRecipe], [paste], [preview], [browser].

**Files.** `feature/recipes/ui/`: `RecipesScreen.kt`, `RecipeComponents.kt`, `RecipeDetailScreen.kt`,
`AddToGrocerySheet.kt`, `CookedSheet.kt`, `RecipeEditScreen.kt`, `RecipeImportScreen.kt`, `RecipeBrowserScreen.kt`.

**Do.**

1. Filters by Pantry's rules (R04): no "All", tag chips after Favorites.
2. The FAB menu of R02 replaces `AddRecipeSheet`.
3. Cards, recipe page and bottom bar as in 20.12. *Plan this recipe* is in the bar and opens the add-meal sheet with
   this recipe.
4. Sheets, edit, preview and browser in the new pieces. Importing doesn't change.

**Tests.** `RecipesTabScreenshotTest`, `RecipePagesScreenshotTest`, `RecipeScreenshotTest`, `RecipeLookTest`,
`RecipeComponentsTest`, `RecipeUiTest`, `RecipeFlowTest`. The parser and extractor tests must pass unchanged. The
parity cases (`ParityCasesTest`) too.

**Web half.** `web/src/ui/recipes/`: `RecipesScreen.tsx`, `components.tsx`, `RecipeDetailScreen.tsx`,
`RecipeSheets.tsx`, `RecipeEditScreen.tsx`, `AddRecipeSheets.tsx`, `recipes.css`. The web creates and pastes recipes
but doesn't fetch links (18.1), so its FAB menu has those two.

**Done when.** The pages match, and each action of the old add sheet is in the FAB menu.

---

## R08 Cook mode

**Read.** 20.13. Pictures: [cook], [cookTimer], [cookIng].

**Files.** `feature/recipes/ui/CookModeScreen.kt`.

**Do.** Header with the step under the name, wavy bar, `StepText`, timer buttons under the step, running timers as
cards, floating toolbar. Keep several timers at once, the chime, the time highlighting in the step and "screen stays
on".

**Tests.** `StepTimersTest` unchanged. Cook mode's screenshots with no timer, one running and two running, at 1× and
2×. At 2× a long step scrolls and the toolbar never covers its last line.

**Web half.** `web/src/ui/recipes/CookModeScreen.tsx`, `cookTimers.tsx`.

**Done when.** A long step with two running timers is readable at 2× on a small phone (360 × 640 dp).

---

## R09 Shop

**Read.** 20.14, 20.20. Pictures: [shop], [shop-no-store-saved], [listMenu], [already], [grocEdit], [unpack],
[shop-dark].

**Files.** `feature/grocery/ui/GroceriesScreen.kt`, `GroceriesViewModel.kt`, `GroceryForms.kt`,
`StoreLocationSheet.kt`. GroceriesScreen has 1,672 lines: move the rows, the list menu and the store pieces into their
own files first, as a separate commit that changes nothing else.

**Do.**

1. Title *Shop*; `ListMenu` moves to the row under it, with counts in the menu and "4 to buy" at the right. The chips
   row goes, in a wide window too (20.19).
2. *Set store* beside the person button for a list without `storeLocation`; *Store location* in the menu for all.
3. Rows, aisle headings, cart and the *Unpack* FAB as in 20.14. The compact unpack bar goes.
4. Keep suggestions, swipes, move to another list, reset aisle order, the aisle hint and *View in Pantry*.
5. **Leave today's in-store switch working** until R13 replaces it: make it an item of the list menu and change
   nothing else about it.

**Tests.** `GroceriesTabScreenshotTest`, `GroceryRowTest`, `GrocerySheetsScreenshotTest`, `TabHeaderAlignmentTest`
(its list switcher moved), `GroceryListSwitchTest`, `GroceryFlowTest`. New: a list without a store shows *Set store*;
the menu shows each list's count.

**Web half.** `web/src/ui/grocery/`: `GroceriesScreen.tsx`, `GroceryRow.tsx`, `GroceryForms.tsx`, `grocery.css`.

**Done when.** Shop matches [shop], and every row of 20.20 that names Shop is true.

---

## R10 Your kitchen, Settings, Household, Notifications, About

**Read.** 20.17. Pictures: [kitchen], [kitchen-scrolled-1], [settings], [settings-scrolled-1], [settings-scrolled-2],
[settings-dark], [household], [household-scrolled-1], [qr], [notifs], [notifs-scrolled-1], [about], [signOut].

**Files.** `feature/insights/ui/InsightsScreen.kt`, `InsightsCharts.kt`; `feature/settings/ui/SettingsScreen.kt`,
`SettingsSections.kt`, `ColorThemePicker.kt`, `AboutScreen.kt`; `feature/household/ui/HouseholdSettingsScreen.kt`;
`feature/notifications/ui/NotificationSettingsScreen.kt`.

**Do.** New pieces, same content. Remove `StorageLocationsRow` from Settings (Household's `StorageLocationsCard` edits
the same places). Don't add *Show when I'm in store* yet: R14 does, together with what it switches.

**Tests.** `InsightsScreenshotTest`, `SettingsScreenshotTest`, `ColorThemeScreenshotTest`, `HouseholdScreenshotTest`,
`NotificationSettingsScreenshotTest`, `NotificationsRowScreenshotTest`; `SettingsAccountUiTest`,
`ClearHouseholdDataUiTest`, `JoinAndSignOutUiTest`.

**Web half.** `web/src/ui/insights/`, `settings/`, `household/`, `notifications/`.

**Done when.** The pages match, and deleting an account, clearing data and leaving a household still ask first.

---

## R11 Welcome, sign-in, gate, tour, update; release 1

**Read.** 20.18. Pictures: [welcome], [signin], [signup], [reset], [gate], [waiting], [tour], [tourStep], [update].

**Files.** `feature/auth/ui/AuthScreens.kt`, `feature/household/ui/HouseholdGateScreen.kt`,
`feature/tutorial/domain/Tutorial.kt`, `feature/tutorial/ui/TourOverlay.kt`,
`feature/update/ui/UpdateRequiredScreen.kt`, `core/designsystem/component/CoachMarks.kt`.

**Do.** New pieces, same content. The tour's targets are the new places; its state machine (`Tour`) and step order
stay. Rewrite the steps' texts that name something that moved.

**Tests.** `AuthScreenshotTest`, `WelcomeScreenshotTest`, `TourTest`, `TourScreenshotTest`, `CoachMarkOverlayTest`,
`TourUiTest`, `SignUpToHouseholdUiTest`, `UpdateGateTest`. New: every tour step's target exists on its tab.

**Web half.** `web/src/ui/auth/`, `web/src/ui/household/GateScreen.tsx`, `web/src/ui/install/`.

**Release 1, with the owner.** Read every Roborazzi and Playwright image once more, run QA section 2 on a phone and an
iPhone, then `./scripts/release-beta.sh --name 1.7.0 "…"` and `./scripts/deploy-web.sh prod`. No rules change up to
here; once R12 is merged, the new rules go first ("Releases wait").

---

## R12 Store names and "who is at a store" in the data

**Goal.** Both apps can store a store's name and a member's store. Nothing shows it yet except the store sheet.

**Read.** 20.15's store sheet, 20.16's data part; DESIGN 8, 9.1, 12; RUNBOOK "Rules-first deployments for new fields".

**Files.** `firebase/firestore.rules`, `firebase/test/rules.test.js`; `feature/grocery/domain/GroceryModels.kt`
(`StoreLocation`), `GroceryService.kt`, `feature/grocery/data/GroceryChangeMapper.kt`,
`FirestoreGroceryRepository.kt`, `feature/grocery/ui/StoreLocationSheet.kt`;
`feature/household/domain/HouseholdModels.kt`, `HouseholdRepository.kt`,
`feature/household/data/FirestoreHouseholdRepository.kt`, `SessionManager.kt`;
`feature/settings/domain/HouseholdExport.kt`, `backend/reminder/src/backup.ts`, `shapes.ts`;
`web/src/domain/grocery/models.ts`, `domain/household.ts`, `data/grocery.ts`, `data/households.ts`,
`domain/settings/export.ts`, `ui/grocery/StoreLocationDialog.tsx`.

**Do.**

1. **Rules, tests first.** In `storeLocationOk` allow `name`, at most 60 characters. For members, add a third way to
   update, separate from the name change so the two can't mix:

   ```
   || (me() == uid && onlyChanges(['atStore']) && atStoreOk(request.resource.data))
   ```

   ```
   function atStoreOk(d) {
     let a = d.get('atStore', null);
     return a == null || (a is map && a.keys().hasOnly(['listId', 'since'])
       && s(a.get('listId', ''), 1, 128) && a.get('since', null) == request.time);
   }
   ```

   This is a draft: the tests decide. (They did: the list must also exist, DECISIONS 2026-12-23.) `create` on members
   doesn't change, so a new member can't arrive "at a store".
2. Rules tests: your own `atStore` works; another member's and the owner's attempt on yours fail; a `since` that isn't
   the server's time fails; extra keys (`lat`, `lng`) fail; null clears it; changing `atStore` and `displayName` or
   `role` in one write fails; someone outside the household can't read it. For `name`: 60 characters pass, 61 fail.
3. `Member.atStore: StoreVisit?` (list id and since). Read it leniently: a wrong type is null (`WrongTypeReadTest`
   shows how). `HouseholdRepository.setAtStore(householdId, uid, listId)` writes it, or null.
4. Sign-out clears it in `signOutNow`, next to `devices.unregister`: best effort and with a 3-second limit, because a
   write never finishes offline and sign-out must not hang.
5. Leave `atStore` out of the app's export and of the nightly export: it is a moment, not data to restore.
6. *Store name* in both store sheets, required. `StoreLocation.name` is optional in the data; when it is empty, show
   the list's name. New stores start at 150 m: `DEFAULT_RADIUS_METERS` is 120, which none of the sheet's choices
   shows. Saved stores keep their radius.

**Watch out.** Each app writes `storeLocation` whole, so a phone with an older build that saves the store drops its
name. Release 2 therefore raises `minSupportedBuild` and `minWebBuild`.

**Tests.** Rules as above; `GroceryChangeMapperTest`, `GroceryReadTest`, `HouseholdReadTest`, `SessionManagerTest` (a
change to `atStore` doesn't restart the session; offline sign-out finishes), `ExportFormatTest`, `backup.test.ts`; the
web's counterparts.

**Docs.** DESIGN 8.2, 9.1, 12.3, 12.4; SECURITY_REVIEW: a member can only write their own. **Owner step:** deploy the
rules to `dev`, try both current apps, then `prod`, before release 2.

**Done when.** All rules tests pass, and 1.7.0 works against the new rules in the emulator. (Group 7 ran before 1.7.0 was
released, so it checked what tag `v1.7.0-beta.1` writes, as rules tests.)

---

## R13 Store mode by location

**Goal.** 20.15, complete. The heart of it is one small set of pure rules, so most of it is tested without a phone.

**Read.** 20.15. Pictures: [store], [store-dark], [openStore], [pantry-while-in-store], [leftStore], [locOff],
[storeLoc]. R00's phone test result.

**New files.**

- `feature/grocery/domain/StoreMode.kt`: `LocationFix(lat, lng, accuracyMeters, at)`, `StoreModeState(listId,
  enteredAt, …)` and `StoreModeRules.next(state, fix, lists, now, openedAt)`: every row of 20.15's rules table, no
  Android classes.
- `feature/grocery/domain/StoreLocationSource.kt`: an interface: permission state, last known fix, one fresh fix, a
  flow of fixes.
- `feature/grocery/domain/StoreModeTracker.kt`: `@Singleton`. Combines session, lists, settings and fixes; exposes
  `state: StateFlow<StoreModeState>` and one-time events (arrived, left).

**Changed files.** `data/StoreGeofenceManager.kt` implements the source with the phone's own `LocationManager`;
`GroceriesViewModel.kt` and `GroceriesScreen.kt` drop `inStoreMode`, `autoTriggeredStore`, `exitPromptStore`,
`toggleInStoreMode`, `leaveStore`, `checkForegroundStoreArrival`, the dock, the header's *Leave*, *Test arrival*, the
pin, the status pill and `ExitStoreUnpackBanner`; `core/navigation/AppShell.kt` (badge, opening on Shop, the snackbars
on any tab), `DeepLinks.kt`, `core/prefs/AppPreferences.kt`, `ui/StoreGeofenceReceiver.kt`.

**Do.**

1. Write `StoreModeRules` and its tests first, then the tracker with a fake source and clock, then the phone's source,
   then the screens.
2. The tracker runs only between resume and pause of the activity. It asks for a fix every 30 s, with no minimum
   distance (with one, a phone that stands still never sends the second fix), and only when *Store geofence In-Store
   Mode* is on, a list has a store with its switch on, and precise location is allowed. On pause it stops them; the
   state stays, so coming back within 5 minutes changes nothing.
3. Read lists from the cache (`observeCachedLists`), which works without signal and adds no server listener.
4. Opening on Shop: use a last known fix at most 2 minutes old at once; otherwise ask for a fresh one and switch only
   if it arrives within 8 seconds and the person hasn't touched anything. Never during the tour or after a deep link.
5. Save the store mode's list and time in DataStore. It powers "You left …" at the next open, and it is cleared on
   sign-out.
6. An arrival notification's tap (`inStore=1`) opens that list and counts as one good fix inside; a real fix can still
   end it. Old notifications keep working.
7. *Turn on* asks for the permission. If Android won't ask again it opens the app's settings page; if the phone's
   location is off, the location settings.
8. If R00 showed that background alerts never arrive, keep the receiver (it does no harm) and say so in DESIGN 5.3.
   Never add `ACCESS_BACKGROUND_LOCATION` (D8).

**Tests.** `StoreModeRulesTest`, at least: first good fix on open enters; one fix while open doesn't, two 30 s apart
do; a 3-minute-old fix and a 500 m accuracy are ignored; radius + 40 m stays, + 60 m twice leaves; nearest store wins;
same place prefers the list with things to buy; an empty list still enters; switching the setting off ends it;
deleting the list ends it. `StoreModeTrackerTest`: no location calls while paused, with the setting off, without
permission or without a store. `GroceriesViewModelTest`, `StoreGeofenceTest`, `DeepLinkTest`, `AppShellTest`: opens on
Shop at a store, stays on Home with a deep link, tabs work in store mode, back on Home the badge shows. Delete
`ExitStoreUnpackBannerTest`. Screenshots of store mode, light, dark, 2×. `cd firebase && npm run quota-sim` compared
with RUNBOOK.

**Docs.** DESIGN 5.3, 9.1, 20.15; QA: a flow with a mock location app (arrive, switch tabs, unpack, leave, open at the
store); PRIVACY: when the location is read, and that it stays on the phone.

**Web half.** `web/src/domain/grocery/geofence.ts` gets the same rules (add shared cases to `ParityCasesTest`'s set),
`GroceriesScreen.tsx`, `AppShell.tsx`. Browsers can't watch the location of a closed page, and an iPhone may ask for
permission again: read it only while the page is visible, ask only from a tap on *Turn on*, and drop the button that
entered store mode by hand.

**Owner, on a real phone.** Open the app at a saved store; walk in with it open; switch tabs; leave with it open;
drive past with it open.

**Done when.** No control anywhere starts or stops store mode, and the battery page shows no location use while the
app is closed.

---

## R14 Who is shopping; release 2

**Read.** 20.16, 20.14's last point. Pictures: [homeMany], [homeStore], [costco], [both], [listMenu].

**Files.** New `feature/grocery/domain/Shoppers.kt` (who is where, names, freshness) with its tests;
`HomeViewModel.kt`, Home's store card, `GroceriesViewModel.kt`, `GroceriesScreen.kt`, `StoreModeTracker.kt`,
`feature/settings/ui/SettingsSections.kt`, `SettingsViewModel.kt`, `core/prefs/AppPreferences.kt`.

**Do.**

1. Preferences: `share_store_presence`, on by default, and `store_share_told` for the one-time "Your household can see
   that."
2. The tracker writes `atStore` on entering, again every hour while still there and on screen, and null on leaving or
   when either switch goes off. No write when nothing changed. A failed write is never shown and never blocks
   anything.
3. `Shoppers`: drops visits older than 2 hours, visits to a list that no longer exists, and yourself (your own state
   comes from the tracker, so it's instant). Groups by store, yours first, then by name; joins names as in 20.16's
   table.
4. Home: the rows, on top. The count needs the items of the lists being shopped, so observe those (`observeItems` is
   shared per list) only while someone is there.
5. Shop: the card, the menu's tags, "Jordan got it" (from `checkedBy`), and no *Clear cart* or *Unpack* while someone
   else shops the list and you don't.
6. Settings: *Show when I'm in store*, under the geofence switch.

**Strings.**

| Key | Text |
| --- | --- |
| `store_at_one` | %1$s is at %2$s |
| `store_at_many` | %1$s are at %2$s |
| `store_at_you` | You\'re at %1$s |
| `names_two` | %1$s and %2$s |
| `names_three` | %1$s, %2$s and %3$s |
| `names_more` (plural) | %1$s, %2$s and %3$d more |
| `store_left_to_get` (plural) | %1$d left to get |
| `store_need_anything` | %1$s. Need anything? |
| `store_all_in_cart` | Everything is in the cart |
| `store_card_progress` | Got %1$d of %2$d so far. Add what you need. |
| `store_here_too_one`, `_many` | %1$s is here too, %1$s are here too |
| `store_both_see`, `store_all_see` | You both see what gets checked off., You all see what gets checked off. |
| `store_tag_one`, `store_tag_many` (plural) | %1$s is there, %1$d people there |
| `store_arrived`, `store_arrived_shared` | You\'re at %1$s, You\'re at %1$s. Your household can see that. |
| `store_left` | You left %1$s |
| `settings_share_store`, `_sub` | Show when I\'m in store, Your household sees the store\'s name, never your location |

**Tests.** `ShoppersTest`: one, two, three, four and more people; two stores; you alone and you with others; 1 h 59
min shows and 2 h 1 min doesn't; a deleted list. Tracker: writes once on entering, hourly, null on leaving, nothing
with the switch off. `HomeScreenshotTest` with nobody, one, several; `GroceriesTabScreenshotTest` with someone there.
A two-user emulator test like `HouseholdFlowTest`: Jordan enters, Sam's Home shows it within 3 seconds, Jordan leaves,
it goes away. `quota-sim`: add two visits a day to its model and compare the household count in RUNBOOK.

**Docs.** PRIVACY, in the "Your membership" row: which store's list you are at, and since when; seen by your
household; removed when you leave or switch it off, and hidden after 2 hours at the latest. Also change the line "No
live location tracking": positions still never leave the phone, the store's name does. SECURITY_REVIEW, DESIGN 5.6,
9.1, 9.7, QA with two phones.

**Web half.** `web/src/ui/home/HomeScreen.tsx`, `grocery/GroceriesScreen.tsx`, `settings/SettingsSections.tsx`, and
`Shoppers` in `web/src/domain/grocery/`.

**Release 2, with the owner.** Rules are already in prod (R12). Android as 1.8.0, then the web with `WEB_BUILD`
raised. After the testers have it: `minSupportedBuild` to its `versionCode`, `minWebBuild` to its `WEB_BUILD` (RUNBOOK
"Beta releases"). R15 needs both.

---

## R15 Delete the saved pantry notes

**This deletes data for every household and can't be undone from the app.** The owner decided it (D7) and still
confirms the count before it runs.

**Do.**

1. Check first: `minSupportedBuild` and `minWebBuild` in prod are at release 1 or later, so no phone can write a note
   again.
2. Write `backend/reminder/src/drop-notes-main.ts` and `.github/workflows/drop-pantry-notes.yml`, modeled on
   `restore-main.ts` and `restore.yml`: started by hand, in the `restore` environment (it waits for the owner's
   approval), **a dry run unless `apply` is ticked**, keys as that workflow has them.
3. It goes through `households/*/stock`, and removes only the field `note`, only where it exists, 400 at a time. It
   doesn't touch `updatedAt`: the apps no longer read notes, and changing it would make every phone download those
   items again.
4. The log says how many documents and households, never a note's text or a full household ID. The repository is
   public.
5. Test in the emulator: items with and without a note, a deleted item's tombstone, grocery items, recipes and meals
   **keep** their notes; a second run finds nothing.

**Owner, in this order** (RUNBOOK, "Delete the saved pantry notes"). Let the workflow sign in. Check that last night's `nightly-export` is green. Run it dry. Read the count. Run it with
`apply`. Run it dry again: it must say 0.

**After it says 0**, in one pull request: take `note` out of `stock` in `firestore.rules` (not before: the rules check
the whole document, so items that still have a note could no longer be edited), out of `shapes.ts`' stock part and out
of the export's description, and delete the script and the workflow. Restoring an export from before must skip the notes
instead of refusing the file or bringing them back. Then the owner deploys the rules.

**Good to know.** The nightly exports from before keep the notes for up to 14 days. A phone's own cache can keep them
until its next full sync, up to 6 days; nothing shows them.

**Done when.** The second dry run says 0 and the rules no longer mention a pantry note.

---

## R16 Speed, accessibility, docs clean-up

**Do.**

1. `./scripts/baseline-profile.sh`, then `StartupBenchmark` and `PantryScrollBenchmark`. Compare with DESIGN 13.1. If
   startup or scrolling is slower than its budget, find out why before anything else.
2. Go through all screens at 1.5× and 2× text, with Remove animations on, with TalkBack and with a keyboard. On the
   web, 200% text and VoiceOver. The prototype was not checked at 200%, so expect to decide a few layouts here.
   The web's small buttons outside dialogs and snackbars are still 40 px tall (R01, #225): decide their size here.
3. All seven color themes, light and dark: Home, Shop in store mode, Add item.
4. Remove what nothing uses: strings, icons, test tags, `LeafShape` if no caller is left, old screenshots.
5. DESIGN 19: fold what section 20 replaced into one short history paragraph. QA: one pass over every flow so none
   names a button that is gone. README's screenshots, if it has any.
6. Mark this plan done in its first line, with the releases and their dates, and take R00's line out of CLAUDE.md.

**Done when.** All of CLAUDE.md's checks pass, the budgets hold, and a search for "In-Store: ON", "bottom card" and
"Add note" finds only history.

---

## What was not verified when this was written

- The app wasn't built or run here. Files, functions, tests and rules were read at `440a174`; line counts and names
  come from there.
- material3 1.5.0 for BOM 2026.12.00 comes from other projects' reports, not from this repo's build (R00 checks it).
- That arrival alerts don't reach a closed app without background location is my reading of Android's rules and the
  manifest, not a test (R00's phone check).
- The prototype was checked on a computer: 121 click-through checks, text contrast in all themes. Not on a phone, and
  not at 200% text.
