# Changelog — 白い熊 店

白い熊 店's own releases, newest first. Each section names our changes under “白い熊 店” and what the
release newly contains from upstream under “Upstream Aurora Store”. Upstream's own history lives in
[`CHANGELOG`](CHANGELOG) beside this file, exactly as upstream maintains it, and is never touched.

## 4.8.6+2026-12-16.19-53.g425156ec+000 — 2026-12-20

Built on **Aurora Store 4.8.6**, upstream `master` at `425156ec` (2026-12-17, the `4.8.6` tag).

### 白い熊 店

- **The Play library is upstream’s again.** gplayapi 4.0.1 contains the fix our pin to the
  unreleased commit `d6e46f04` was for (the EEA merchant of record “Google Commerce Ltd” shown as
  every app’s developer), so the library comes from upstream’s release again, not from JitPack.
- **All-files access stays declared.** Upstream no longer asks for it; 白い熊 店 keeps it in the
  manifest for the automation receiver’s `path` override, which 自由作業盤 uses. It is granted in
  the system settings, and the export answers `ERROR:no-storage-access` while it is not.
- Japanese for upstream’s new strings (in-app purchases, release date); Croatian and Albanian
  strings that newly named Aurora now name 白い熊 店.

### Upstream Aurora Store 4.8.6 (`5bfabd01..425156ec`)

- Fix app details and library failing to load after a Play change
- Install apps silently through Dhizuku
- No longer asks for all files access
- Fix updates for games with OBB files, also in the background
- Fix a crash when leaving the app from an expanded list
- Show in-app purchases and release date on details again
- Load Plexus compatibility ratings on newer devices again
- Translation updates

Also in the range: a cancelled install is no longer reported as an error; stream carousels show
their cluster subtitles again; a new certificate pin for GitLab’s Sectigo root.

## 4.8.5+2026-11-28.08-05.g5bfabd01+011 — 2026-12-20

Built on **Aurora Store 4.8.5**, upstream `master` at `5bfabd01` (2026-11-28) — the same base as
`+007`; this release is fork work only. Builds `+008` to `+010` were test builds and are not
published.

### 白い熊 店

#### Search

- **The split bar of 白い熊 GNU Jami between the search results and the app.** On a wide screen
  the two panes now meet at a thin accent line with a handle halfway down, instead of a dark gap.
  Held anywhere on the line, the split follows the finger; on the handle a sideways move drags at
  once, and the phone ticks when the drag starts. Let go near the left edge, or flicked to the
  left, the results fold away and the handle waits at the edge. A tap on the handle folds the
  results away, and a tap on it at the edge brings them back to where they were. The position is
  remembered and travels in the UI page's export. While the search field is open, or no app is
  shown, the results stay out whatever the fold says — the search field lives in them. The handle
  sits halfway down the part of the screen the keyboard leaves free.
- **Search history.** With the search field empty, the searches you ran are listed under it,
  newest first (at most 50, each once). Typing shows the matching ones above Play's suggestions. A
  tap runs a search again, its ✕ forgets that one, and “Clear search history” under the list
  forgets them all, after asking. The history travels in the backup with the settings.

#### Filters

- **One filter look on every narrowed list** (the black-yellow skill's “Filters”): Installed apps,
  the blacklist manager, Downloads and Search. The sort and filter sheets are gone; filtering is
  live, without an Apply.
  - **A search field always at the top**, with the count “found / total” inside it, a ✕ that
    clears every filter while one is on, and the screen's ⋮. Installed apps and Downloads had no
    search before; it matches app names and package names.
  - **A share bar** under the field, one segment per state as wide as its share: user / system
    apps, and the downloads as installed, downloaded, running and failed. A tap chooses a state,
    a tap on the chosen one goes back to all; held, a segment shows its name and count.
  - **The filter row**: 族 (only 白い熊's own apps) at the left, what is on as tokens with ✕ in
    the middle — or, with nothing on, the pinned filters as thin chips — and the fold button with
    the number of things on.
  - **The fold-under**, opened in place under the row, one line per group: State with counts,
    Installed from (one chip per source), Show only, Sort by (a tap on the chosen order turns it
    round). Search has Rating and Downloads as one-choice lines in place of the two drop-downs,
    and Show only: Free, No ads, No GMS while signed in. “All” makes every line wrap, “Clear”
    switches everything off. It stays open until folded, also after the app was closed.
  - **The blacklist manager** has “Blacklisted” as a filter of its own, to see only the apps on
    the blacklist.
  - **Chips can be rearranged**: held and carried, a chip moves within its line, a group moves by
    its heading, and a chip carried up into the row is pinned there; the phone ticks when the drag
    starts. Held and let go, a chip says what it does. Order and pins are kept per screen and
    travel in the UI page's export; “Reset filter order” on the UI page restores them.
  - **The UI page has a section “Filters”** with every colour of the look, by meaning, and its
    measures: the frames, the glow, the share bar's height and dimming, the badge, the chips and
    the fold-under's corners.

### Upstream Aurora Store 4.8.5 (`5bfabd01`)

Nothing new — the same base as the release before.

## 4.8.5+2026-11-28.08-05.g5bfabd01+007 — 2026-12-09

Built on **Aurora Store 4.8.5**, upstream `master` at `5bfabd01` (2026-11-28) — the same base as
`+005`, with upstream's Play library taken ahead of its release. Build `+006` was a test build of
the new numbering and is not published.

### 白い熊 店

- **The version code is a plain running number.** It is no longer computed from upstream's version
  code and the build counter (`77 × 10000 + N`), but kept as `FORK_VERSION_CODE` and raised by one
  with every build, starting at `770006`. The build counter in the version name can therefore
  restart at `+000` on every new upstream base without the phone or the self-update feed seeing a
  downgrade.

### Upstream Aurora Store 4.8.5 (`5bfabd01`)

The app's base is the same as in `+005`. The Play library is taken ahead of its release, at
upstream's commit `d6e46f04` (2026-12-03) instead of 4.0.0:

- **Apps show their real developer again.** For accounts in the European Economic Area every
  app named “Google Commerce Ltd”, the merchant of record, as its developer — in the Updates
  list, on the details page and in “More by”. The tap on the name leads to the developer's apps
  again.
- **Categories that showed no apps, or the wrong ones, are filled** — Android Auto, Dating,
  Medical, Libraries & Demo, Casino.
- Five more device profiles to spoof (Googlebook laptops).

## 4.8.5+2026-11-28.08-05.g5bfabd01+005 — 2026-12-02

Built on **Aurora Store 4.8.5**, upstream `master` at `5bfabd01` (2026-11-28) — the same base as
`+004`; this release is one fix in the fork.

### 白い熊 店

#### Start-up

- **No more “No network” on a start that is online.** Launched right after being unfrozen, with a
  VPN up, the app lost its very first request — the check of the saved sign-in — to a failed name
  lookup, and stopped on “No network” with the sign-in buttons. Nothing sent the check again; the
  way out was to open the Google sign-in page and go back. The check is now repeated up to five
  times, one second apart, when it fails at once (failed name lookup, refused connection), while
  the splash stays on “Verifying session”. The fault came in with the sync onto 4.8.5, where a
  failed check is no longer followed by a silent second request.
- **The red status line of a failure is tappable** and sends the check again.

### Upstream Aurora Store 4.8.5 (`5bfabd01`)

Nothing new — the same base as the release before.

## 4.8.5+2026-11-28.08-05.g5bfabd01+004 — 2026-11-30

Built on **Aurora Store 4.8.5**, upstream `master` at `5bfabd01` (2026-11-28) — the same base as
`+001`; this release is fork work only. Builds `+002` and `+003` were test builds and are not
published.

### 白い熊 店

#### Install an older version

- **A “Versions ›” pill on the page of every installed app**, and a “Versions” entry in the menu
  of a row on the Updates screen. It opens the fork's own Versions pane, which replaces
  upstream's “Manual download”.
- **The app remembers the versions it has seen** — of every app at each update check, at each
  install, and on its details page — and offers them in a “Known versions” picker with name,
  date and whether Play still serves them. Any other version code can still be typed in.
- **Availability is asked before the download:** the pane says whether Play still has the
  version, instead of a download that fails later.
- **“Hold at this version”** is one switch in the pane: the app is held, and the version being
  left is marked as tried, so the Updates screen shows it as skipped instead of offering it
  straight back.
- **Going down a version is recognised.** With the Root installer, or Shizuku running as root,
  the older version is installed over the newer one and the app keeps its data. Otherwise
  Android refuses that, and a dialog says so plainly — uninstall first, the app's data is lost —
  and installs the chosen version once the uninstall is confirmed.
- The version history travels in the backup, in the held-updates category. The database moves
  to version 18; the update keeps everything.

#### Store region

- **Fixed: search results came from the wrong country.** Since “App language” was introduced,
  Play requests carried a language without a region, and Google fell back to the country of the
  network address — so a search could miss apps that the phone's own country has (Android Auto,
  searched from abroad). The region now comes from the phone's system settings.
- **The region can be chosen.** A pill in the search bar shows the region in force and opens a
  picker — “Automatic” first, then every country, searchable by name or code. A search on screen
  is run again in the new region.
- **Settings → Languages shows the same pill** above the list, with a warning when no region
  can be determined at all.
- The region applies to every Play request and travels in the settings backup. After a change
  the sign-in is renewed on the next start.

#### Not yet checked on the device

This build was released without a report from the phone.

### Upstream Aurora Store 4.8.5 (`5bfabd01`)

Nothing new — the same base as the release before.

## 4.8.5+2026-11-28.08-05.g5bfabd01+001 — 2026-11-29

Built on **Aurora Store 4.8.5**, upstream `master` at `5bfabd01` (2026-11-28) — a sync from
4.8.4 at `3a15ff67`, 158 upstream commits. The build counter restarts at `+001` because upstream's
own version code moved from 76 to 77.

### 白い熊 店

#### App language — the picker in its settled form

- **日本語 and English are two full-width pills on top** that never scroll; the one in force has
  the thick frame.
- **Under them one framed box scrolls by itself:** “System default” first, then every other
  listed language by its own name, the current one in a thick pill.
- **Every pill and row carries a flag** — 32 bundled images, so they look the same on every
  phone — with the country beneath the name and the tag at the right. A language declared without
  a country shows its main country (`cs` reads “Česko”, `cs-CZ`); a globe marks “System default”.
- **The list is re-measured against 4.8.5 and holds 36 languages:** Greek, Galician and Sardinian
  join. One row per language: Portuguese is Portugal's, and the Brazilian variant is no longer
  offered — a phone already set to it keeps it until another language is picked.
- Upstream's new Languages screen does **not** change the app's own language here: that stays
  with “App language” on the 白い熊 店 UI page.

#### Fork work carried over the sync

- **Held apps keep their “tested” marks.** Upstream took the database versions 14 to 16 that the
  fork's mark had used; the mark is now version 17, and the update keeps every held app and mark.
- The fix for the microG consent loop on a removed device account is ported onto upstream's
  rewritten sign-in.
- Upstream's new strings are de-branded in every language, and all 37 have their Japanese.
- Upstream's two new permission dialogs take the house buttons and frame.

#### Not yet checked on the device

This build was released without a report from the phone.

### Upstream Aurora Store 4.8.4 → 4.8.5 (`3a15ff67..5bfabd01`)

- **Smaller updates:** updates are downloaded as Google Play binary patches, and each update shows
  its patch size.
- **More facts per update:** release date, the version change and “View on Play” in the update
  sheet.
- **Updates that request new permissions are held back** and announced with a warning; the switch
  is under Settings → Updates.
- **Downloads are checked** against Play's own security metadata.
- **App details:** the Play listing, permissions grouped by category with the new ones marked,
  developer replies under reviews, and progress when joining or leaving a beta.
- **Installed apps:** select several to favourite, unfavourite or uninstall.
- **Settings → Languages:** the Google Play language and the extra language files in one list,
  with drag to reorder and search.
- **Installing:** silent updates on Android 17 and later, installs can be cancelled, and root
  installs run their post-install steps.
- **Sign-in:** no more redirect loop on repeated rejections, no endless microG spinner, and a
  network error no longer ends the session.
- The Play access library moves to gplayapi 4.0.0; a saved session is renewed once, by itself, on
  the first start.
- Tracker reports come through Aurora's own server; certificate pins and Google's root
  certificates are refreshed.
- Translation updates in 87 commits; AGP 9.5.3, Kotlin 2.4.21, Gradle 9.6.0.

## 4.8.4+2026-10-02.16-53.g3a15ff67+029 — 2026-11-25

Built on Aurora Store 4.8.4, upstream `master` at `3a15ff67` (2026-10-02) — the same base as
`+028`; this release is fork work only.

### 白い熊 店

#### App language

- **The system's per-app language screen offers the same languages as the app's own picker.**
  On Android 13 and later the system listed all 55 languages the package ships, while the picker
  on the UI page offered 34: Japanese, English and the languages in which the app is translated
  to four fifths or more. The app now declares that short list itself, and the picker reads the
  very same declaration, so the two cannot drift apart.
- Every translation stays in the package, and a language chosen earlier that is no longer listed
  stays in force until another is picked.
- Below Android 13 nothing visible changes.

### Upstream Aurora Store 4.8.4 (`3a15ff67`)

Nothing new — the same base as the release before.

## 4.8.4+2026-10-02.16-53.g3a15ff67+028 — 2026-11-25

Built on Aurora Store 4.8.4, upstream `master` at `3a15ff67` (2026-10-02) — the same base as
`+025`; this release is fork work only. `+026` and `+027` were test builds and are not released.

### 白い熊 店

#### The UI page folds, with an index on top

- **Every section folds.** A tap on a heading folds or unfolds its rows, with › when folded and ⌄
  when open. Every section starts folded, and each remembers its state.
- **A chip index sits at the top of the page:** one small outlined chip per section, each as wide
  as its icon and label. A tap on a chip unfolds its section and scrolls to it.
- **The index is draggable.** A long-press lifts a chip; it floats under the finger while the
  other chips reorder beneath it, and the sections below follow on drop. “Reset section order” in
  the Reset section puts them back.
- **Order and fold state travel in the export**, with the colours and fonts.

#### App language

- **A language for this app alone**, as the first section of the UI page: “Language: …” opens a
  list with *System default*, 日本語, English and the 32 languages in which the app is translated
  to four fifths or more. Each row shows the language in its own words, its country and its tag;
  the one in force stands in a pill. A choice applies at once.
- The choice is stored with the page's settings, so it travels in the export, and it survives
  “Restore the black-yellow defaults”.
- What the store itself shows — app descriptions, the sign-in — still follows the system or the
  spoof settings; only the app's own texts change.

#### UI & theming

- **Section icons in seven colours, by what the section is** — the base, controls, words, the
  frame, reaching out, warning, a brief flash — the same icon and colour on a heading and on its
  chip. Each of the seven is a colour you can set, under Colours → “Section icons of this page”.
- **Every row of the UI page has an icon**, sized by its label so it follows the font size.
- **The page's switches are the outlined house switch** — a round outline with a solid dot, never
  filled — and the dot now travels when a switch is flipped, in menus too.

#### Japanese

- All sixteen new strings are translated; both key sets match.

### Upstream Aurora Store 4.8.4 (`3a15ff67`)

Nothing new — the same base as the release before.

## 4.8.4+2026-10-02.16-53.g3a15ff67+025 — 2026-11-25

Built on Aurora Store 4.8.4, upstream `master` at `3a15ff67` (2026-10-02) — the same base as
`+024`; this release is fork work only.

### 白い熊 店

#### Held apps: test a newer version, or skip it

- **A held app remembers the version that was tested.** Installing the offered update of a held
  app marks that version as tested. Going back to the old version — from a backup, say — keeps the
  mark, because it only ever rises.
- **A skipped version is shown as skipped.** Under *Ignored* on the Updates tab, an offered
  version that equals the mark is dimmed and struck through, with “Skipped” and the day, and it
  sorts below the rest. It stays that way until a newer version appears.
- **A newer version is shown as untested**, with a green dot, a bold **Test** button that installs
  it and a **Skip** button that marks it without installing. The line beneath names the version
  skipped last and when.
- **Tapping a held row opens a menu:** *Details*, *Test again* (clears the mark of a skipped
  version) and *Unignore*, which removes the rule and the mark with it.
- The database moves to version 14 with a migration; the *ignored updates* backup category
  carries the mark, and restores it.

#### UI & theming

- **Every popup menu is in the house look.** An action row is an outlined pill across the whole
  menu, with its icon inside at the left; a › at the right marks a row that opens a screen, a
  dialog or the browser; a row that deletes takes the warning colour. All seven menus are switched:
  app details, blacklist, downloads, favourites, spoof, accounts and the search filters.
- **The icon's colour says what the row does** — view, connect, contact, share, block or delete —
  and each of these roles is a colour you can set on the UI page.
- **Toggle rows carry the outlined house switch** instead of a checkbox: “Hold at current version”
  in an app's menu is now such a row.
- **On the UI page, every row that opens something or runs an action is an outlined pill** hugging
  its label, with the explanation beneath it; “Regenerate” is a pill in the warning colour.
- New colour rows on the UI page: the two held-app marks, the five menu roles and the switch's
  off colour.

#### Japanese

- **The app is fully translated.** 140 strings that had no Japanese — upstream's newer ones and
  the fork's — are translated, so the Japanese key set matches the default one.
- **The fork's own screens are translated too:** the UI page, its colour and font pickers, the
  export and import panel, the font import and the automation notifications took their text from
  literals; they now come from resources, each with its Japanese (109 strings).
- The category names the automation contract reports now follow the phone's language.

#### Fixes & behaviour

- Three English texts no longer say “folder” where a directory is meant.

### Upstream Aurora Store 4.8.4 (`3a15ff67`)

Nothing new — the same base as the release before.

## 4.8.4+2026-10-02.16-53.g3a15ff67+024 — 2026-10-22

Built on Aurora Store 4.8.4, upstream `master` at `3a15ff67` (2026-10-02) — synced from
`4b717c67`, 113 upstream commits.

### 白い熊 店

#### Fork changes in this sync

- **Our mark in notifications.** Upstream switched every notification icon to Aurora's own mark;
  ours shows the 白い熊 店 basket instead.
- **The update check's ignore-rule fix is now upstream's own.** Upstream fixed the same hole the
  hold had closed in `+020`, so ours was dropped in favour of theirs; the hold toggle is unchanged.
- **Shizuku detection is upstream's**, which finds our renamed Shizuku build by itself, so the
  fork's own name list is gone.
- **The new notification centre and storage dialog use the house buttons.**
- **New translations de-branded again:** app-name strings in Catalan, Filipino, Italian, Japanese,
  Lao, Latvian, Serbian and Swedish say 白い熊 店; the Filipino locale drops the About links and
  donation strings, like every other locale.
- **Fixed:** the English About text called 白い熊 店 “a fork of 白い熊 店”; it names Aurora Store
  again.

### Upstream Aurora Store 4.8.4 (`4b717c67..3a15ff67`)

- **Installs stalled on a missed system prompt are recovered.** A download whose install prompt
  never appeared used to sit on “Installing” forever; it now waits as “Waiting for confirmation”
  and can be resumed from the notification shade or the new in-app **notification centre**.
- **Free space is checked before a download starts** — a “Not enough space” dialog at the tap,
  instead of a failed download later.
- **Every Shizuku variant is supported**, found by whichever app serves Shizuku rather than by
  package name; a running Shizuku service counts on its own, and the installer row names the fork
  that serves it. Installs go through `pm`.
- **Changing the spoofed device now takes effect:** a session built under another device is
  rebuilt, so Play serves the new device's splits.
- **Downloads can be sorted** by date, name and size, and the files list is back under
  *More about app*.
- Fixes: self-update no longer reinstalls itself in a loop; a session waiting for confirmation is
  no longer re-committed (the stray “Can't install app” dialog); a stream that returns the same app
  twice no longer crashes.
- 89 Weblate translation updates, a new Filipino locale, and REUSE licence headers across the tree.

## 4.8.4+2026-08-02.08-09.g4b717c67+023 — 2026-10-22

Built on Aurora Store 4.8.4, upstream `master` at `4b717c67` (2026-08-02).

(`+021` and `+022` were intermediate test builds and were never released; everything in them is
included here.)

### 白い熊 店

#### Apps frozen by hiding are checked for updates at last

- **A hidden app did not exist for 白い熊 店.** An app frozen by hiding it — what device-owner
  freezers do — is still installed and still updatable, but Android reports it only to a lookup
  that also asks for uninstalled packages, and every lookup here used the plain one. So a hidden
  app was never checked for updates, was missing from the Installed list, and a held hidden app
  vanished from the *Ignored* section. On the phone this was found on, that was 63 apps.
- **Every package lookup now sees hidden apps**, while still rejecting apps uninstalled with
  their data kept, which the same lookup also returns.
- **A hidden app counts as frozen:** its row is in italics, and the “Updates for frozen apps”
  switch covers it. With that switch off, suspended apps are now excluded too, as its description
  always said; the description now names hidden apps.

#### The version now names the upstream base

- **New version format:** `<upstream>+<base date>.<HH-MM>.g<base sha>+<build>`, e.g.
  `4.8.4+2026-08-02.08-09.g4b717c67+023`. Aurora tags a release only every few months, so `4.8.4` alone said
  nothing about which upstream commit a build sits on; the date, time (UTC) and short sha of that
  commit now do. This is the scheme the other 白い熊 forks use.
- **The build counter keeps counting across upstream syncs** and resets only when upstream's own
  version code moves, so a sync build always installs over the previous one and is offered by the
  self-update feed — no more version-code downgrades.

### Upstream Aurora Store 4.8.4 (`4b717c67`)

Nothing new — the same base as the release before.

## 4.8.4+020 — 2026-10-22

Built on Aurora Store 4.8.4.

### 白い熊 店

#### Hold an app at its installed version

- **A “Hold at current version” toggle in the app page's ⋯ menu.** It can be set on any installed
  app, whether or not an update is pending, and cleared from the same place at any time.
- **A held app's update is still listed, for information only.** It appears on the Updates tab
  under *Ignored*, with its new version and size, but is not counted in “N updates available” or
  the tab badge, and is not part of **Update all**. **Unignore** on that row releases the hold.
- **The hold is upstream's “Ignore all updates” rule**, not a second mechanism: the toggle and the
  update sheet's “Ignore all updates” set the same entry, and the existing backup category for
  ignored updates already carries it.
- **A manual Update from the held app's own page still works** — that is a deliberate per-app
  choice, not a batch.

#### The background update check now honours ignore rules

- **Ignored updates were only hidden from the screen.** The periodic check still notified them
  and, in check-and-install mode, downloaded and installed them — so neither “Ignore all updates”
  nor “Skip version” held against the background run. Both now do; the updates are still recorded,
  so the *Ignored* section keeps showing what is available.

### Upstream Aurora Store 4.8.4

Nothing new — the same base as the release before.

## 4.8.4+019 — 2026-09-05

Built on Aurora Store 4.8.4.

Answers a refused foreground start instead of dying on it. (`+018` was an intermediate delivery
during the same fix round and was never released; everything in it is included here.)

### 白い熊 店

#### The automation path no longer crashes when it is started cold

- **A broadcast and a provider `call()` are both background starts on Android 12 and up**, so every
  foreground start in the automation path can be refused with
  `ForegroundServiceStartNotAllowedException`. That is an `IllegalStateException`, so in the
  receiver it escaped `onReceive` and the system killed the process rather than failing the export.
- **This never appeared by hand, and could not have.** The allowance that makes it work comes from
  recent interaction — open the app, run a backup, it succeeds. It fails in the cold unattended
  batch and on a restore onto a clean phone, which is the case the whole contract exists for. The
  failure is inversely correlated with how closely anyone is watching.
- **Four sites could be refused, not one:** the receiver's `startForegroundService`; the export
  service's own `startForeground`, which sat *above* the lines reading where to send the reply, so a
  refusal there had nothing to answer with and died silently; the data door's start of its service;
  and that service's own `startForeground`. Extras are now read first, then the guard, then the
  reply.
- **Catching without answering would only have traded a crash for silence.** The caller would wait
  out its full timeout and report "no response" — indistinguishable from an app that never
  implemented the contract. Every site now replies.

#### How the refusal is reported

- **All four sites route through one decision.** Four copies of a two-branch rule is how the
  branches drift apart, which is the same reason the automation gate lives in a single `refuse()`.
- **The reply is keyed**, so the caller can offer a 「電池最適化を除外」 button on the failed row
  instead of printing an exception.
- **That key is reserved for the case the button can actually fix, and the test is deliberately
  positive** — it is sent only when the app is positively determined not to be exempt from battery
  optimisation. If the check throws, or there is no `PowerManager`, we do not know the exemption is
  the fault and must not promise a repair, so a descriptive line is sent instead. On EMUI a refused
  start can equally be アプリ起動管理 sitting on 自動管理, which no app can change for itself, and a
  button that cannot repair the fault turns one dead end into two.
- **The message is collapsed to a single line before it goes on the wire.** A reply carries one line
  and category listings are newline-delimited, so an embedded newline would corrupt the format
  rather than merely read badly.

**Scope, stated plainly: this makes a cold-phone failure diagnosable, not fixed.** The start is
still refused; the app now reports why instead of disappearing. Granting the app an exemption from
battery optimisation is what actually lets a cold export run.

### Upstream Aurora Store 4.8.4

Nothing new — the same base as the release before.

## 4.8.4+017 — 2026-09-04

Built on Aurora Store 4.8.4.

The 保存復元 automation contract moves to **v2**: the token becomes optional, and a second door is
added through which 白い熊 応用管理 can back this app up *with its data* and put that data back on a
phone that has just been wiped.

### 白い熊 店

#### The gate — a switch that is on, and a token that is off

- **`automation_enabled` now defaults to on, and a new 「Use authorization token?」 defaults to off.**
  v1 shipped the app closed and required a 48-character secret pasted from these settings into the
  caller. That is the wrong shape for a clean phone: a pasted secret cannot survive a wipe, and the
  case this now serves is a restore onto a device where nothing has been configured yet.
- **A token sent to the app while it is not asking for one is ignored, never refused.** Tokens live
  in task arguments that outlive the setting they were pasted for, so refusing them would turn one
  switch being off into half a batch mysteriously failing.
- **Both checks now live in a single `refuse()`** that every entry point asks, rather than being
  written out separately at each one — which is how "automation disabled" and "bad token" drift
  apart into reporting the wrong reason. They stay distinct errors, because they debug differently.
- The token row is **hidden unless a token is actually being asked for**, and is no longer even
  generated in that case. A secret sitting under an off switch invites being pasted somewhere it
  will do nothing.

#### The data door

- **A `ContentProvider` answering `describe`, `export`, `import` and `cancel`.** A broadcast cannot
  say who sent it, and the caller supplies the destination the export is written into — so the
  receiver could never have been given this job.
- **The caller is identified three ways, and each exists because the one before it is not enough:**
  an exact package name, never a prefix, since any sideloaded app may call itself `shiroikuma.evil`;
  the uid the kernel reports, which cannot be borrowed the way a declared attribution can; and a
  pinned signing certificate, which is what covers a caller package being *absent* from the phone —
  precisely the clean-phone case this feature exists for. Both pins were re-derived from the
  callers' own signed APKs rather than taken on trust.
- **The archive moves through a file descriptor the caller opened**, duplicated before it leaves the
  binder call and closed in a `finally`. Not a path: 応用管理 renames its backup into place on
  commit and encrypts and checksums per file it knows about, so a file dropped into that directory
  would be renamed out from under it and would sit in plaintext inside an otherwise encrypted
  backup.
- **`import` exists only on this door.** It never gets a broadcast action — the exported receiver
  has no permission on it, so an import there would let any app on the phone overwrite this one's
  settings.
- A refusal is **returned, never thrown**: an exception across a binder reaches the caller as a
  stack trace, which tells 白い熊 nothing and tells a misbehaving caller rather more than it should.
  Identity is checked before the method is dispatched, so an unrecognised caller cannot even learn
  which methods exist.

#### What a backup does and does not carry

- **The Google account is still excluded — and `describe` now says so verbatim**, so 応用管理 can
  render it on the backup row instead of leaving it to be assumed. A restored install comes back
  fully configured but signed out.
- That exclusion is not only about secrets. Restoring the signed-in flag *without* the accounts
  table manufactures a session the app cannot use — the failure this fork already had to fix in
  4.8.4+013 — so the filter is load-bearing on import, not merely tidy on export.

#### Fixes and hardening in the new code

- **`startForeground()` now runs before every early return in the data service.** Once
  `startForegroundService()` has been called the platform requires it whatever the service then
  decides, so a request carrying a job whose descriptor is already gone would have killed the
  process instead of being ignored.
- **An import flushes both preference stores synchronously before reporting success.** The caller
  force-stops the app the instant it is told the import is done, and that force-stop is a `SIGKILL`
  while both restore paths write with `edit {}` — whose default is an asynchronous `apply()`. A
  restore would otherwise have reported success over settings that never reached disk. Flushing one
  store is not enough: the restore spans two files.
- **A failed service start no longer leaks the caller's descriptor.** A provider call is a
  background start, which the platform can refuse outright; the descriptor is now closed and the
  job dropped before the refusal is answered, rather than holding the caller's file open under a
  job that will never reply.
- **An import is spooled through the cache** instead of being read straight into a growing buffer,
  and an implausibly large archive is refused with a readable error rather than an
  `OutOfMemoryError`.
- **A `<queries>` entry naming both callers** — the app had none. Without it a reply broadcast's
  `setPackage()` fails silently on Android 11+, and package visibility also filters the very lookups
  the caller check depends on.

### Upstream Aurora Store 4.8.4

Nothing new — the same base as the release before.

## 4.8.4+014 — 2026-08-27

Built on Aurora Store 4.8.4.

### 白い熊 店

#### Fixes

- **An unbreakable microG consent dialog when the device account is gone.** A Google session minted
  through microG's `AccountManager` was replayed at every launch with the interactive
  `getAuthToken` overload. With the `com.google` account removed from the device that request can
  never finish: `AskPackageOverrideActivity` persists its grant with `setUserData()` on an account
  that does not exist — a silent no-op in AccountManagerService — so the check that follows fails
  and the consent is offered again, indefinitely. It is one `AccountManager` session looping inside
  the system, so the app never received a callback it could recover from. A saved device-account
  session is now refreshed non-interactively, and one that cannot be refreshed is dropped so the
  login buttons come back.
- **Denying or cancelling the consent no longer crashes the app.** `AccountManagerFuture.result`
  raises `OperationCanceledException` on the main looper, and the splash callback read it unguarded.
- **"Use microG to sign in to accounts" now applies to saved sessions.** The preference gated only
  the login button, so turning it off changed nothing for an already-signed-in user.
- **A blank-token account no longer reports as signed in.** `getLoginToken()` used `&&` where `||`
  was meant.

### Upstream Aurora Store 4.8.4

Nothing new — the same base as the release before.

## 4.8.4+013 — 2026-08-26

Built on Aurora Store 4.8.4.

### 白い熊 店

#### Fixes

- **Every app page failing with "Attempt to invoke virtual method … getClass() on a null object
  reference".** The null is `deviceInfoProvider` on the `AuthData("BOGUS")` placeholder session, and
  every Play-facing call shares the header builder that reads it. `isSavedAuthDataValid()` could not
  report the fault either, because gplayapi implements validity as a live Play call that threw the
  same NPE — so a bad session persisted instead of being rebuilt. It now short-circuits on a
  placeholder session and treats any exception as invalid, so the session repairs itself on the next
  start.
- **Backups no longer carry the signed-in account.** The `settings` category dumped whole
  preferences, including `ACCOUNT_SIGNED_IN`, `ACCOUNT_TYPE`, the three `ACCOUNT_*_PLAIN` token keys,
  `PREFERENCE_AUTH_DATA` and `PREFERENCE_AUTH_VIA_MICROG` — the same live Google credentials the
  `accounts` table is deliberately excluded to keep out. They are filtered on import as well as
  export, so an archive written before this build cannot wedge a working install.

### Upstream Aurora Store 4.8.4

Nothing new — the same base as the release before.

## 4.8.4+012 — 2026-08-25

Built on Aurora Store 4.8.4. First release with the fork README and the self-update feed pointing at
this repository.

### 白い熊 店

#### The fork, in full

Everything 白い熊 店 adds on top of stock Aurora Store — the 白い熊 店 UI page and its live-repaint
theming, updates for frozen apps, the category backup ZIP and the 保存復元 automation contract,
house-styled buttons, dividers, sheets, dialogs and toasts, our own account picker, Shizuku under our
own package name, the black-yellow icon and full de-branding across 53 locales, the self-update feed,
and the fork's packaging and build — is described in the
[release notes](https://github.com/ShiroiKuma0/shiroikuma-mise/releases/tag/4.8.4+012).

### Upstream Aurora Store 4.8.4

The base the fork starts from; upstream's notes for it are in [`CHANGELOG`](CHANGELOG).
