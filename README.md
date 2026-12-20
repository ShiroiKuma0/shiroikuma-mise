<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" width="120" alt="白い熊 店 icon" />

# 白い熊 店

**A Google Play client that looks like the rest of the house — and updates the apps you froze.**

A fork of [Aurora Store](https://gitlab.com/AuroraOSS/AuroraStore) with **major additions**: a full black-yellow theming page with live previews, updates for frozen apps, one filter look on every list, a search history, a category-based backup whose data can be backed up and restored on a wiped phone, and an in-app account picker.

Installs **side-by-side** with Aurora Store (app id `shiroikuma.mise`).

**📥 Latest release: [`4.8.5+2026-11-28.08-05.g5bfabd01+011`](https://github.com/ShiroiKuma0/shiroikuma-mise/releases/latest)** — [all releases & APK downloads »](https://github.com/ShiroiKuma0/shiroikuma-mise/releases)

</div>

---

## 🎨 The 白い熊 店 UI page

Every knob that shapes the app's look, on one page — colours, fonts, roundness, border and divider widths, indent step, row padding, group spacing. It is not a settings screen that takes effect on restart: each write lands in preferences *and* in Compose state, so dragging a slider repaints the whole app underneath you. The page is themed by the very values it edits, which makes the app its own preview.

The border, divider and roundness sliders all reach **0 meaning "draw nothing"** — not "draw the Material default". Colours come from an RGBA picker with a one-click row of colours you have used before, and fonts from a picker that renders every candidate in its own glyphs.

The page is a folding accordion: every section opens on a tap of its heading, and a grid of small chips on top — one per section, each with the section's icon in its colour — jumps straight to any of them. Long-press a chip and it lifts; drag it, and the sections reorder to match. The first section is **App language**: a language for this app alone, whatever the phone speaks.

---

## 🧊 Updates for frozen apps

Stock hides updates for frozen apps unless you turn on "extended updates" — which also drags in apps whose signature does not match Play's, two unrelated things behind one switch. Here frozen apps get their **own** switch, on by default, in Settings › Updates and on the UI page.

Frozen means disabled, suspended, or **hidden** — the last is what device-owner freezers do, and a hidden app is invisible to an ordinary package lookup, so stock never even sees it. A frozen app is still installed and still updatable, so it is listed like any other and set in **italics** to tell it apart. The italics are resolved from live system state, so freezing or thawing an app changes them straight away rather than at the next update check.

---

## 📌 Hold an app at its installed version

Tick **Hold at current version** in an app's ⋯ menu and it stays where it is. Its update is still checked and listed on the Updates tab — under *Ignored*, with the new version and size, so you can see what you are missing — but it is not counted in the badge or the "updates available" total, it is left out of **Update all**, and the background check never notifies or auto-installs it.

Stock had the rule but offered it only from a pending update's sheet, and its background check ignored it anyway; here it is a toggle you can set on any installed app ahead of time, and it holds against the periodic run too.

And a held app can still be **tried**. A newer version shows up as untested, with a **Test** button; install it, and if it disappoints, go back to the old one from a backup — the row then reads *Skipped*, dimmed and struck through with the day, so you never test the same version twice. Only when a still newer version appears does the row light up again. **Skip** marks a version without installing it at all.

---

## ⏪ Install an older version

When an update breaks an app, go back. Every installed app has a **Versions ›** pill: it lists the versions 白い熊 店 has seen, asks Play whether the one you pick is still served, and installs it — over the newer one with root or a root Shizuku, or after a clearly announced uninstall otherwise. One switch holds the app there, so the broken version is not offered again.

---

## 🌍 Choose the store's region

A pill in the search bar shows which country's Play store is being asked, and changes it: “Automatic” follows the phone, or pick any country. The same pill sits on Settings → Languages.

---

## 🔎 Filters you can see, and a search that remembers

Installed apps, the blacklist manager, Downloads and Search share one filter look: a search field always at the top with the count inside it, a share bar of the states (user / system apps; installed, downloaded, running, failed downloads) where a tap chooses one, and a row that shows only what is on, with 族 for 白い熊's own apps. The full filters fold out in place under the row — no sheet, no Apply — and every chip can be dragged into another order or pinned into the row.

Search keeps its history, ready under the empty field, and on a wide screen the results and the app meet at the split bar of 白い熊 GNU Jami: drag it anywhere, or tap its handle to fold the results away and back.

---

## 🖤 The house look, everywhere

Buttons, dividers, sheets and dialogs are drop-in replacements for their Material counterparts that carry the house border by default — a file opts in by changing one import, so call sites stay untouched and screens upstream adds later inherit the styling the moment their imports are switched.

Toasts are ours too: black ground, yellow text, yellow border, corner radius and border width from the same knobs, and the imported font honoured in the View world. And the launcher icon is upstream's basket redrawn as stroke-only line-art, pure `#FFFF00` on black, with the triangle drawn as three separate strokes so all six ends are rounded tips.

---

## 💾 Backup, restore, and automation

A category ZIP — UI, settings, favourites, ignored updates, fonts — written atomically, `.part` first and renamed only once the archive is complete. Import merges per key and skips categories the archive doesn't carry.

Two deliberate omissions: the **accounts** table is never backed up, because it holds live Google auth tokens and a settings backup that carries credentials into a shared directory is a different object; and the automation token lives in its own preferences file, outside every category.

The 保存復元 automation contract lets 白い熊 自由作業盤 drive an export headlessly — real per-category progress, and cancellation at category boundaries with the partial file deleted. Since contract v2 the app answers **out of the box**: the master switch defaults to on and 「Use authorization token?」 defaults to off, because a pasted secret cannot survive a wipe and the point of all this is a phone that has just been wiped. A token sent anyway is ignored rather than refused.

And 白い熊 応用管理 can now back this app up **with its data** and put it back on a clean phone. That runs through a separate door — a `ContentProvider` that identifies its caller by exact package name, by the uid the kernel reports, and by a pinned signing certificate, then moves the archive through a file descriptor the caller opened rather than a path it named. `import` lives only there, never on the exported receiver.

**Your Google account is not in the backup.** Session and auth tokens are never exported, so a restored install comes back fully configured but signed out. That is not only about secrets: restoring the signed-in flag without the accounts table manufactures a session the app cannot use, which this fork has already had to fix once.

---

## 🔐 Signing in without leaving the app

The Google sign-in flow used to hand off to the system's account chooser — a dialog owned by another process, which no amount of theming here can reach. Now the accounts already on the device are listed in our own sheet. Only *adding* a new account still hands off, because that is microG's own activity.

---

## 🧩 Our own Shizuku

Shizuku shows up under Installation method even when the installed build is `shiroikuma.shizuku` rather than the stock package name, because the check takes a list of manager packages with ours first.

---

## Built on Aurora Store

A fork of [Aurora Store](https://gitlab.com/AuroraOSS/AuroraStore) (app id `shiroikuma.mise`, so it coexists with the official build). Aurora Store is an unofficial, FOSS client to Google Play that lets you search and download apps without the proprietary Play Store — the hard part, and all the credit for it belongs upstream. Anonymous login still runs on Aurora's own token dispenser, which is working infrastructure rather than branding and is left exactly as it is.

Like upstream, this app does not own, license or distribute any apps; everything is accessed directly from Google Play, and there is no approval, sponsorship or affiliation from Google or any app developer. The code remains under **GPL-3.0-or-later**.

## Building

```bash
git clone https://github.com/ShiroiKuma0/shiroikuma-mise
cd shiroikuma-mise

# signed release into ~/tmp/ and bump the build counter
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew buildFork

# release APK only
JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:assembleVanillaRelease
```

Needs JDK 21 and the Android SDK (`local.properties` → `sdk.dir`). Signing reads a gitignored `signing.properties` at the repo root; without it the build still succeeds but the APK is unsigned and will not install. The shipped flavor is `vanilla`, and the APK is universal — there is no native code, so no ABI splits.
