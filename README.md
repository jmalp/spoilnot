# Spoil Not

Spoil Not is an Android app, with a web app for iPhone and computers, for a household that shares one kitchen. It
keeps track of the food you have, reminds you before it expires, plans the week's meals, and keeps a grocery list
that everyone in the home can see and add to.

I designed it and directed its construction, and [Claude Code](https://claude.com/claude-code) wrote the code. This
README covers what the app does and, in more detail, how I planned, guided and checked the work.

## Why I built it

Two problems in a shared home kept coming up for me. Food got thrown away because nobody noticed it was about to
expire. And groceries were hard to coordinate: someone buys milk that is already in the fridge, or nobody buys the
eggs because everyone assumed someone else would.

I wanted to learn agentic software engineering properly. Not asking an AI for
snippets, but running a whole project with an AI agent doing the implementation while I own the product, the
architecture and the quality bar. A small app that solves a real problem at home was a good way to practice that.

## What I took from it

- **The spec does the heavy lifting.** The more precise the design document and its acceptance criteria were, the
  less I had to correct later.
- **The agent needs firm boundaries.** It works best with clear rules on architecture, cost and security, and a
  person deciding anything that touches real users, real data or real money.
- **Small checkpoints beat one big review.** Milestones, acceptance checks and beta rounds gave me regular points to
  steer instead of one large reveal at the end.
- **Owning the product is still the job.** Most of my time went into deciding what to build, testing it with people
  and reviewing what came back. Writing code was the smallest part.

## What the app does

- **Pantry.** Everything in the house, with quantity, where it is stored (fridge, freezer, pantry) and its expiry
  date. Each purchase is its own row, colored and labeled by how soon it expires. Marking something as opened moves
  its date to how long it keeps once open.
- **Expiry reminders.** One daily notification at the time each person chooses, listing what expires in the next
  few days and what should be thrown away.
- **Shared grocery lists.** Quick add and check-off, then *Unpack* moves the cart into the pantry in one tap, with an
  estimated expiry date for food that has no date of its own yet. Staples are added to the list automatically when they
  run low, and the app says when something you add is already at home or keeps getting thrown away.
- **Several items at once.** Say, type or paste a list the way people talk ("so, eggs, two breads, and maybe oil"). The
  app drops the filler words, leaves what you weren't sure about unticked, and shows the list before adding it.
- **Store mode.** Open the app at a saved store and Shop goes straight to that store's list. The household sees who is
  shopping and where, never a position on a map, and each person can turn that off.
- **Recipes.** Import from a recipe website (share a link from the browser or use the built-in browser), scale
  servings, cook step by step with timers, and send the ingredients to the grocery list as things you can buy: "3/4
  tsp paprika" becomes Paprika. Each one says if it is probably at home already. Home suggests saved recipes that use
  up what expires soon.
- **Households.** One person creates a household and shares an invite code; the owner approves each person who asks
  to join. Changes on one phone show up on the others in about a second, and the app keeps working offline.
- **Meal planner.** A shared week of breakfasts, lunches and dinners with who is cooking, suggestions that use what
  expires soon, the week's ingredients sent to the grocery list in one step, and a reminder line for whoever cooks
  today. In the evening Home asks if you cooked the planned dinner, and a yes takes its ingredients out of the pantry.
- **Your kitchen.** A monthly view of how much was used versus thrown away, with charts, a streak and the reasons food
  was wasted.
- **App tour.** On Android, a short follow-along tour on the first open that points at each tab and its main button,
  and can be taken again from Settings.
- **Web app for iPhone.** The same app as a web app added to the iPhone's Home Screen, with the same look, sharing the
  household live with Android phones, offline use and push reminders; [DESIGN 18](docs/DESIGN.md) lists the few
  differences.
- **On a computer.** In a wide browser window the web app has its own layout: the tabs sit at the side, Pantry and
  Recipes open an item beside the list, and Plan shows the whole week at once.
- **Personalization.** Light and dark mode, Material You colors, and five preset color themes built from palettes I
  picked, on a look redesigned in December 2026 with the sizes, shapes and patterns of Material 3 Expressive.

Every destructive action can be undone, and status is never shown by color alone.

## How it's built

A native Android app in Kotlin with Jetpack Compose and Material 3, and a web app in TypeScript with
React and Vite that takes its colors, strings and icons from the Android sources. Firebase handles sign-in, the
shared database (Firestore), push notifications and the web app's hosting, all on the free Spark plan. A small
TypeScript job on GitHub Actions sends the daily reminders on time and makes a nightly backup.
There are no paid services, no ads and no analytics.

It is past 1.0. The Android app is shared through Firebase App Distribution, and the web app runs on Firebase Hosting.

## How I built it with Claude Code

The project went from an empty repository to a tested beta in about a week, with the design work done beforehand.
Claude Code wrote the code; the planning, the decisions and the review were mine.

### 1. I started with a design document, not code

Before anything was built, I worked through the product with Claude in a chat and turned it into one specification,
[docs/DESIGN.md](docs/DESIGN.md). It defines every screen, the data model, the security rules and a budget for the
free Firebase quota, and splits the work into eight milestones with acceptance criteria. It also lists up front the
steps only I could do, such as creating accounts and signing keys.

### 2. I turned the plan into rules the agent follows every time

[CLAUDE.md](CLAUDE.md) holds the rules Claude Code reads at the start of every session. They cover the architecture
(no Firebase code in the UI layer, business logic in tested pure Kotlin), hard limits like no paid services and no
committed secrets, and the full set of checks that must pass before any task counts as done.

### 3. I built it in milestones, and nothing moved forward until the last one passed

Each milestone started with Claude Code listing what it needed from me, such as Firebase projects, keys and console
settings, and ended with its acceptance checks and a summary I reviewed. Every milestone was its own pull request,
and nothing merged until CI passed and I approved it.

### 4. I kept the decisions that matter with me

Anything with real-world consequences, like deploying security rules or sending a build to testers, needed my
approval each time, and keys and personal data never entered the repository. The product calls were mine too: which
icon to ship, what to build next, and what to cut or skip when the cost outweighed the value. For the computer
layout, I approved before and after screenshots of each round of changes.

### 5. I tested with real people and fed back what I saw

Eleven betas went to testers before 1.0.0, and their feedback reshaped the pantry, the add and edit forms and several smaller
interactions. For larger requests I had Claude Code restate the changes in its own words before writing any code,
which caught misunderstandings early.

### 6. I held the line on quality, security and cost

The app has hundreds of automated tests: unit, screenshot, security-rule, reminder-job, web and browser tests run in
[CI](.github/workflows/ci.yml) on every pull request, and the two-phone instrumented tests and the screenshot
comparisons run on the Mac before a change is done. I signed off a security review against the design. When a simulation showed the free quota would run
out at about seven households, I made cheaper syncing a priority, which cut reads by about 60%.

### 7. I had the whole product reviewed, then fixed what it found

In November, with the milestones done, I planned an in-depth review: security, logic, syncing, reliability, user
experience, accessibility, performance, cost and code. Each area got its own Claude Code session that could only find,
verify and report problems, not fix them. I went through the findings with Claude Code, decided what to fix and what
to leave, and the fixes went out as themed pull requests. The [plan and the reports](docs/reviews) are in the
repository; the security ones were published once their fixes had shipped. One result is that the scheduled jobs now
sign in to Google without any stored key.

### 8. I redesigned it from a prototype, in small groups

In December I chose a direction for a new look and approved a clickable prototype before the build started. It became a
new section of the design document and a [build plan](docs/redesign/PLAN.md) with a picture of every screen, the order
of the work and the checks for each step. When the first steps took too long, I put the rest into ten larger groups
and cut the checks repeated along the way, keeping the full tests for where they mattered. While I was away, groups
merged on my standing approval once their checks passed, but releases and security rules still waited for me.

### 9. Every change leaves a record

Every deviation from the design goes in [docs/DECISIONS.md](docs/DECISIONS.md) with its reason. After v1, every
change also updates the design document in the same pull request, so anyone can trace why the app is the way it is.

## Documentation

| Document | What it covers |
| --- | --- |
| [docs/DESIGN.md](docs/DESIGN.md) | The full product and technical design, kept current, with a log of changes since v1 |
| [docs/DECISIONS.md](docs/DECISIONS.md) | Every decision and deviation, with its reason |
| [docs/RUNBOOK.md](docs/RUNBOOK.md) | Releases, backups and restores, quota checks and other operations |
| [docs/QA.md](docs/QA.md) | The manual test script for each release |
| [docs/SECURITY_REVIEW.md](docs/SECURITY_REVIEW.md) | The security review and its sign-off |
| [docs/PRIVACY.md](docs/PRIVACY.md) | What data the app keeps and why |
| [docs/reviews](docs/reviews) | The in-depth review of November 2026: its plan, reports and the roadmap of fixes |
| [docs/redesign](docs/redesign/PLAN.md) | The build plan for the December 2026 redesign, with a picture of each screen |
| [CLAUDE.md](CLAUDE.md) | The working rules for Claude Code |

The repository's layout is in [DESIGN Appendix B](docs/DESIGN.md#appendix-b-repository-layout).
