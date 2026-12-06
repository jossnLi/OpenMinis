# OpenMinis (Fork)

> ⚠️ **Fork Notice**
> This is a personal fork of [OpenMinis/OpenMinis](https://github.com/OpenMinis/OpenMinis). It is **not** the official repository and does not speak for the upstream project or its maintainers.
> The upstream project is actively maintained; please use the [official repo](https://github.com/OpenMinis/OpenMinis) for issues, feature requests and official builds.
> This fork is based on upstream `main` at `1a71df0` (v1.15, 2026-10-26) and currently carries 11 local commits, mostly on the Android client.

---

## Why this fork exists

Upstream ships the same agent runtime on iOS and Android, but the Android client still looked like a port: platform-default icons in a mixed visual language, a set of model-management screens that did not follow the settings pages' row-and-card rhythm, and no automated APK build for the Android side.

This fork is a **product-surface fork, not an engine fork**. It deliberately does not touch the agent runtime, the sandbox (iSH / PRoot), the model providers or the sync layer. The goals:

- make the Android client read as one native app — a single icon language, one card material, one spacing rhythm;
- rebuild the model-management screens (Model Groups) on the same "settings row" language the rest of Settings uses;
- make session management (rename, icon, row actions) reachable without leaving the list;
- produce an installable, self-signed APK from CI instead of a local Xcode/Android Studio build.

If you are looking for features, behaviour fixes or provider support, they belong upstream.

---

## Changes from upstream

**Base commit:** `1a71df0` — `v1.15` (`versionCode` 37), merged 2026-10-26.

### 1. Android icon language

- Added a ChatGPT-style icon set in `src/android/app/src/main/java/com/openminis/app/ui/theme/AppIcons.kt` (+118 lines) and rewired the screens to it.
- Replaced per-screen ad-hoc icons across 28 files: chat, tool detail and formatting, slash extensions, session move sheet, MCP sheet, sub-agent run detail, share selection, quota, sandbox mirror settings, settings, MCP integrations, model groups, shared folders, Shizuku permission, skills, sub-agents, backup / restore and restore-browse.

### 2. Model Groups rebuilt on the settings language

- `ui/settings/ModelGroupsScreen.kt`: full rebuild (+411 / −257) — section cards, row rhythm, trailing actions instead of the previous standalone layout.
- `ui/settings/ModelGroupDetailScreen.kt` and `ui/settings/AddModelsToGroupScreen.kt` (+356) rebuilt to match, including the "add models to group" picker now rendered as a settings list rather than a bespoke dialog.
- `ui/components/SectionDesign.kt`: the shared section-card material moved to **outlined paper on the page surface** instead of white panels, with one card radius everywhere and empty states sized like cards.
- Selection ticks are drawn in warm ink rather than the blue accent, so selected rows do not introduce a second accent colour.
- New strings in `values/strings.xml` and `values-zh/strings.xml` for the rebuilt Model Groups flow and the session screens.

### 3. Session management

- `ui/sessions/SessionListScreen.kt` (+459 / −180): the edit sheet, the icon picker and the per-row menu were rebuilt, so renaming, re-iconing and row actions no longer require a separate screen.

### 4. CI: automatic APK builds

- New `.github/workflows/build-android.yml` (`Build Android APK`): runs on push / PR to `main` and on manual dispatch, checks out submodules recursively, sets up JDK 17, NDK 28 plus the AGP-fallback NDK 27, CMake 3.22.1 and Go 1.26, then builds `assembleRelease` for `android-36` and uploads `openminis-release-apk` (APK) and the native debug symbols as artifacts, kept 30 days.
- Runs are queued rather than cancelled, so a push that lands mid-build no longer kills the APK the previous commit was producing.
- Signing: if the `OPENMINIS_KEYSTORE_*` secrets are configured the release keystore is decoded and used; otherwise the build falls back to the throwaway debug key, which will **not** install over a previous build.
- It went through three revisions to land on the correct GitHub Actions action names.

### Diff range

`git diff 1a71df0..HEAD` — Android client only (`src/android/...`), plus one workflow file. No changes under `deps/`, `src/ios/`, `scripts/` or the shared runtime sources.

---

## Compatibility with upstream

- **Package and data**: application id, data directories and provider configuration are unchanged; the `versionCode` family is the same as upstream v1.15.
- **Signing**: an APK built here is signed with either your own release keystore or (without secrets) the debug key, so it cannot be installed over an official build — uninstall first, and export your data before doing so.
- **Sandbox and native deps**: untouched — the fork still builds the Alpine rootfs, iSH and PRoot from source via `deps/` scripts, so upstream's build instructions apply verbatim.
- **Merge policy**: the fork tracks upstream `main` and rebases its 11 commits on top. Android UI files are the only conflict surface; upstream changes to `SectionDesign.kt`, `SessionListScreen.kt` or the workflow file may need manual resolution.
- **Upstream first**: fixes that are not specific to this fork's UI direction are offered upstream as separate patches rather than absorbed here.

---

## Build

Prerequisites, submodules, native dependencies and the build-time customization files are unchanged from upstream — follow [`BUILDING.md`](BUILDING.md) and, for the Android target, [`ANDROID_BUILD.md`](ANDROID_BUILD.md) in this repository.

Two things worth repeating:

```sh
git clone --recurse-submodules https://github.com/jossnLi/OpenMinis.git
cd OpenMinis
# or, for an existing clone:
git submodule update --init --recursive
```

```sh
cp src/android/app/provider-customization.properties.example \
   src/android/app/provider-customization.properties
```

The first build compiles iSH / PRoot / FFmpeg / LAME and the Alpine rootfs from source and takes roughly 30–60 minutes; later builds reuse the cached artifacts. Leaving the provider-customization values empty is fine — the app compiles and runs, and only the affected sign-in features fail at runtime.

For an APK without a local toolchain, use the `Build Android` workflow (Actions → Build Android → Run workflow) and download the uploaded artifact.

---

## Known limitations

- iOS is not built or tested by this fork; the iOS sources are upstream's, unmodified.
- Only the Android phone layout has been checked; tablet and foldable layouts inherit upstream behaviour and have not been re-reviewed against the new card material.
- The icon set covers the screens listed above; new upstream screens will fall back to their own icons until they are migrated.
- The workflow produces an APK for personal installation (debug key unless you supply a keystore), not a store-ready build; it cannot overwrite an official build on the same device.

## License

This fork keeps upstream's **GPL-3.0** license (see [`LICENSE`](LICENSE)) and retains all upstream copyright notices, `THIRD_PARTY_LICENSES.md` and attribution. Modifications in this fork are released under the same license. Redistribution must keep the upstream repository link and this notice.

## Credits

All engine work — the agent runtime, the on-device Linux sandbox, browser automation, skills, memory and provider integrations — comes from [OpenMinis/OpenMinis](https://github.com/OpenMinis/OpenMinis). This fork only reworks the Android surface.
