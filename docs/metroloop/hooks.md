# MetroLoop hooks and upstream sync

MetroLoop's player work lives in fork-owned files under `shared/src/*/kotlin/com/metrolist/shared/ui/metroloop/`, which never conflict. The rest is a small set of hooks inside upstream files, each marked with a `// MetroLoop:` comment.

Line numbers below were refreshed after the T150 upstream sync (2026-12-26). They move when upstream lands, so refresh them after every merge.

**Refreshing the line numbers** (run in the worktree; any shell):

1. Every tagged line, by file: `git grep -n "MetroLoop:" -- . ":!**/metroloop/**"`. Fork-owned files (the `MetroLoop (Metrolist fork)` header) are listed in NOTICE.md, not here; skip them. The workflows' tags are described in `ci.md`.
2. For one file: `git grep -n "MetroLoop:" -- <path>`, then copy the numbers into that file's table. A row named by code (for example `` `ml.lyricsBackdropCovers` ``) needs no number; search for the code.
3. The tagged-line count of a file: `git grep -c "MetroLoop:" -- <path>`.
4. Untagged edits: `git diff --stat $(git merge-base HEAD upstream/main) HEAD -- . ":!**/metroloop/**"` lists every upstream file the fork has changed. Each must have a section below or a row in the untagged table; `git diff -U0 <merge-base> HEAD -- <path>` gives the line numbers.

As of T150, `PlayerScreen.kt` has 72 tagged lines. The counts of the other files in the tables are from `bdabcf56` unless a row says otherwise.

## Hook list

### `androidApp/src/main/kotlin/com/metrolist/android/di/AppModule.kt` (Automix)

| Lines | Purpose |
|---|---|
| 14, 30–32, 45 | Imports (untagged): `AutomixAnalysisScheduler`, `AnalysisStore`, `FileAnalysisDirectory`, `Settings`, `java.io.File`. |
| 80 | `SongDownloadManager(onDownloaded = ...)`: a finished download is handed to the Automix analysis scheduler (untagged). |
| 84–99 | `// MetroLoop: Automix analysis cache, shared with the planner.`: the `AnalysisStore` (files under `automix_analysis`) and `AutomixAnalysisScheduler` singletons; the scheduler runs only while `metroLoopAutomix` is on. |

### `androidApp/src/main/kotlin/com/metrolist/android/playback/AndroidPlaybackPlayer.kt` (T15, Automix)

| Lines | Purpose |
|---|---|
| 15, 70–71 | T15: `playedAudioFormat`, the format the player selected for the current song (tagged import and KDoc). |
| 153–156 | Automix (untagged): `holdNextPlaybackAtStart` takes a position (default 0, so upstream callers are unchanged), and `releaseNextPlaybackHold`. |
| 160–172 | `// MetroLoop: Automix phase B.`: `setNextPlaybackRate`, `setPrimaryPlaybackRate` and `setAutomixPollLead`, implemented in `ExoPlaybackPlayer.kt`. |

### `androidApp/src/main/kotlin/com/metrolist/android/playback/AndroidQueueTransitions.kt` (T12)

| Lines | Purpose |
|---|---|
| 35, 40, 67 | Imports for `PlannedMixWindow`, `plainCrossfadeMixWindow` and `asStateFlow`. |
| 181–182 | Holds and publishes the mix window of the current song for the progress marker. |
| 397 | Recomputes the window on every input of the crossfade decision, not only position ticks. |
| 615 | `updatePlannedMixWindow` picks the span by the same rules that decide whether a crossfade happens. |

A7 adds more hooks in this file (find them with `git grep -n "MetroLoop: Automix"`; no line numbers, they move):

| Hook | Purpose |
|---|---|
| Constructor `analysisStore`, `analysisStored` | The analysis cache and the "analysis stored" signal Automix plans from. |
| Position collector, first lines | With `metroLoopAutomix` on, `noteAutomixSeek` then `maybeStartAutomixMix` run and the crossfade decision below never does. A seek (a position jump playing cannot explain, `AutomixTransitions.isSeek`) bumps `automixSeekEpoch`, an input of the replan. |
| `automixNextSong` | Automix's next song is only the song right after the current one (the one the preload prepares), so the repeat-all wrap gets no plan and no marker. |
| `updatePlannedMixWindow`, first branch | With Automix on, the window is the planner's; with it off the T12 code below runs untouched. |
| `replanAutomix`, `applyAutomixHold`, `maybeStartAutomixMix` | Planning, parking the incoming track at its cue, and the start rule. |
| `startAndroidCrossfade(mix)` | The optional `mix` replaces the fade window, the incoming cue and the gains; with `mix == null` it is the old crossfade. A late start fades over `MixTiming.fadeWindowFrom` (never shorter than 1.5 s). |
| `applyAutomixHold(sleepTimer)` | Parks the incoming track only for a live Mix decision; with stop-after-song it drops the preload. |

Phase B (tempo matching, `// MetroLoop: Automix phase B`). Everything here is behind `MixTiming.isMatched`, which is only true when the Match tempo option is on and the pair is beat matched; with the option off none of it runs:

| Hook | Purpose |
|---|---|
| Replan inputs and `replanAutomix` | `Settings.metroLoopMatchesTempo` is an input of the replan and is passed to `AutomixTransitions.plan(matchTempo = …)`. The two analyses of a matched plan are kept (`automixGrids`) for the phase lock. The plan also publishes the fine-poll lead (`player.setAutomixPollLead`). With repeat-one the planner gets the current song as the next one, so its repeat-one reason is the one logged. |
| `maybeStartAutomixMix` | A window that passed without a mix (a 5 s background poll stepped over it) bumps `automixSeekEpoch` once per window, so the plan is made again from the real position. |
| `startAndroidCrossfade(mix)` | For a matched mix: sets the incoming rate (`setNextPlaybackRate`), parks the incoming track at a pre-rolled cue (`BeatPhase.preRolledCueMs`, from the measured start latency `startLatency`), runs the phase lock in the frame loop (`MatchRun.step`, logs `phase err=…` under the `Automix` tag), and after the swap eases the rate back to 1.0 (from above or below) over 8 bars of the playing song, 10 to 20 s, on a cosine curve every 100 ms (B2: `easeRateBack(from, durationMs)`, `RateEase.backMs`; cancelled by `cancelAndroidCrossfade`). `maxGainStep` is only measured while no skip ramp runs. |
| B3 (`// MetroLoop: Automix phase B`, same function) | The pre-roll uses `usedLatencyMs` from `StartLatencyTracker` (a prior, calibrated per mix, not timed). Once the phase lock has its first settled error (`PhaseLockLoop.settledErrorMs`, taken after the 400 ms in which a fresh player's position is ignored) `MatchRun.takeSettledError` feeds `StartLatencyTracker.calibrate`; a pre-roll the planner's limit cut (`preRollClamped`) never calibrates, and one mix moves the estimate by at most 80 ms. The loop gets its correction horizon from the blend length (`PhaseLock.horizonFor`) and holds the heard rate to 0.9-1.1. Log lines (tag `Automix`): `match start ... preRoll(cue= outAtPreRoll= behind= renderedAfterMs= incStepMs= clamped= unclampedHold=)`, `phase err=...ms(settling) ... outPos= incPos=`, `latency calibrated usedMs= settledErrorMs= inferredLatencyMs= recordedMs= preRollClamped= nextEstimateMs=`, `mix skip requested ...` (also `... before the first frame (setup)` from `finishCrossfadeForSkip`), `mix done ... atProgress= elapsedMs= plannedMs= ended=completed|skipped@p`, `match done ... within20msAll= settledMs=`. |
| B3 planner changes (shared, no hook; they apply with Automix on whatever Match tempo says) | `AutomixPlanner.beatOnlyMix` ends a window at the last beat when a quiet tail (`tailIsRingOut`: tail energy at most half the 16 s before it) of up to 8 s and 16 beats follows it, where phase A fell back to a timed fade. Intentional, also with Match tempo off (`RealPairsReplayTest.theMatchTempoOffPlansAreAlsoFreeOfFallbacksOnTheseSongs`); with Between songs set to Off or Crossfade the planner is not called. Fallback plans carry `note=` with the numbers. Matched blends are at least 16 beats (12 s cap); a long blend needs one calm edge, is 8/16 bars with a trusted downbeat and 32 beats (`bars=0`) without. |
| B4 nudge (`// MetroLoop: Automix B4` comments in `startAndroidCrossfade`, `matchRunFor`, `MatchRun`) | `matchRunFor` builds the loop with `nudgeEnabled = true` and the blend length, and `MatchRun` gets the player. In the frame loop the incoming gain is `mix.gainsAt(progress, incomingCap)` with `incomingCap = matchRun.incomingCap(now, progress)` (-18 dB while the nudge waits and on the burst's ramp, -14 dB for the rest of the burst and until the rate is back within 1% of its base, then released at 0.6 a second, one frame counting for at most 100 ms; 1 during a skip and for a mix that starts past 25% of its blend). B4 fix round: `MatchRun.step(now, progress, gain)` delegates to the shared `MatchStepper` (`MatchStep.kt`, tested with a fake player) through a `MatchPlayer` adapter over the player; the stepper reads `automixPositionSources()` every tick while the nudge is open and once a second after, and passes `MeasurementSource.trusted(...)` (two timestamps, one route, latencies within 15 ms) and `MeasurementSource.measurable(...)` (no player paused) to the loop. `MatchRun.takeSettledError()` takes the stepper's `takeCalibrationError()`, which is null for a mix whose slow lock settled on untrusted samples (logged once as `latency not calibrated reason=untrusted-source`), so such a mix never calibrates the start latency. A skip calls `matchRun.onSkip` (stops a running burst) and keeps stepping only while `matchRun.unwinding`. Log lines: `nudge=start method=rate measuredMs= direction= expectedMs= partial=`, `nudge=burst|none|off method=rate result=settled|deadline|tiny|skip|untrusted-source|window-closed|no-rate-room|lost-measurement|no-measurement measuredMs= residualMs= burstMs= peakPct= source=out/in trusted= measurable= outLatencyMs= incLatencyMs= outRoute= incRoute= latencyGate=on|off progress= incomingGain=`; `phase err=…` adds `raw= src= gain= nudge=`; `match start` adds `source= outLatencyMs= incLatencyMs= outRoute= incRoute=`; `match done` adds `within20msRawAll= nudge= nudgeMeasuredMs= nudgeResidualMs= nudgeBurstMs= audibleSamples= within20msAudible= within20msRawAudible=` (and keeps `within20msAll=`). |
| `App.onCreate`, debug branch | `AutomixFileLogTree.createOrNull(File(filesDir, "automix-log"), BuildConfig.DEBUG)` (`// MetroLoop: Automix`): debug builds only copy the `Automix` and `MetroLoopAutomix` log tags to `files/automix-log/automix.log` and `automix.log.1` (1 MB each). Pull with `adb exec-out run-as com.ander.music.debug cat files/automix-log/automix.log`. Release builds never create the tree. |
| B2 tuning (`// MetroLoop: Automix B2`): meet in the middle | The tempo change is split. `MatchRun` moves the outgoing track too (`setPrimaryPlaybackRate`, `outgoingMoved`, the loop's `outgoingRate`) from 1.0 (or from the speed of an ease-back that is still running, `easingRate`) to the meeting tempo over half the blend (2 to 6 s), and the incoming rate is the locked relative rate times the outgoing speed. Every abort, cancel and no-swap path gives the outgoing track its own speed back (`abandonMatch`, `restore` in `cancelAndroidCrossfade`). |
| `fadeWindowFrom(position, trackEndMs)` | A late fade is capped to the end of the outgoing track (at least 300 ms), so it never runs past `transitionEndMs` into the next song's start. |

Merge notes (upstream sync 2026-12-09, PR #1):

- Upstream's skip-during-crossfade (`crossfadeSkip`, `finishCrossfadeForSkip`, `player.skipDuringCrossfade`) is shared with Automix: the skip ramp raises `progress`, and the gains then come from the plan's curve when `mix != null`. The two edits sit next to each other in the frame loop (`crossfadeSkip?.let { … }` is upstream's, the `mix?.gainsAt(progress) ?: playbackCrossfadeGains(progress)` line is ours). If upstream changes how `progress` feeds the gains, keep the `mix` ternary.
- The Automix hold only exists while the incoming track is preloaded and not yet started, and upstream's skip path only acts on a started incoming track (`nextStarted`), so a skip while parked still goes through `consumePreloadedNext`, which releases the hold.
| `startPreloadedNextAtEof`, `consumePreloadedNext` | Release an Automix hold so a track that ends without a mix starts the next one from its start. |

### `androidApp/src/main/kotlin/com/metrolist/android/playback/ExoPlaybackPlayer.kt` (A7)

| Hook | Purpose |
|---|---|
| `holdNextPlaybackAtStart(positionMs)`, `releaseNextPlaybackHold` | Parks the preloaded next player at a position (the cue) before it starts; nothing called the old no-argument version. |
| `metroLoopMixesBetweenSongs` in the offload check, the preference snapshot and the next-track preload test | Automix counts as crossfade here: no audio offload, and the next track is preloaded as a second player. |
| Progress poll `Triple(...)` and `crossfadeDurationMs` | Fine position polling starts 20 s before the end when Automix is on. Upstream's `urgentBackgroundCheck` argument sits next to it; both stay. |

Phase B adds to this file (all `// MetroLoop: Automix phase B`):

| Hook | Purpose |
|---|---|
| `primaryRateFactor` / `primaryRatePlayer`, `nextRateFactor` / `nextRatePlayer`, `primaryFactor()`, `nextFactor()`, `scaled(...)` | A rate factor (0.9 to 1.1) for the incoming (next) and the playing (primary) player. It is bound to the player instance it was set for, so a stale factor never leaks onto a replaced player. It multiplies the user's own speed and goes through the same tempo/pitch-lock path (Sonic), so pitch is unchanged. |
| `setNextPlaybackRate`, `setPrimaryPlaybackRate` | The interface calls the engine uses. `applyTempoPitch`, `setPlaybackSpeed` and `setPlaybackPitch` multiply the factor in, so a speed change in the middle of a mix keeps both. |
| `swapToPreloaded` | The next player's factor moves to the primary at the swap (`carriedRate`), so the incoming track keeps its speed until the ease-back lowers it. |
| `automixPositionSources()` (B4, `// MetroLoop: Automix B4` and the `MeasurementSource` import) | Reports, for the playing and the next player, where its reported position comes from now (`SilenceSkippingSupport.positionSource`: audio timestamp, playhead fallback or paused), the platform's output latency and the routed device type. Read-only; used by the nudge's trust test and its log lines. |
| `automixPollLeadMs`, `setAutomixPollLead` | The fine-poll lead is the plan's (window start to file end, 20 s to 120 s) instead of a fixed 20 s; used in the progress poll `Triple(...)` only with Automix on. |

Merge note: upstream's native repeat-one (`setRepeatOne`, `repeatLoopCount`) needs no hook: Automix never mixes on repeat-one (the planner decision is NoMix) and the repeat-one queue schedules no preload.

### `androidApp/src/main/kotlin/com/metrolist/android/playback/MusicService.kt` (T12, A7)

| Lines | Purpose |
|---|---|
| 157 | Import of `PlannedMixWindow`. |
| 573 | `plannedMixWindow` exposed from the transition controller for the UI. |
| `AndroidQueueTransitions(...)` call | A7 passes `analysisStore` and `analysisStored` from the analysis scheduler. |

### `androidApp/src/main/kotlin/com/metrolist/android/playback/PlayerConnection.kt` (T12)

| Lines | Purpose |
|---|---|
| 45 | Import of `PlannedMixWindow`. |
| 356–357 | Local state that mirrors the service's mix window. |
| 674 | Clears the mirrored window when the connection is torn down. |
| 984 | Collects the service flow into the mirrored value. |

### `androidApp/src/main/kotlin/com/metrolist/android/ui/MetrolistApp.kt` (MetroLoop morph, T39, T40)

| Lines | Purpose |
|---|---|
| 367, 415–416 | Imports for the sheet motion, the bloom overlay and the style resolver. |
| 1521 | Reads the resolved MetroLoop style for the player sheet. |
| 2531 | Adds `.metroLoopBloomOverlay(...)` to the player sheet, starting at the mini player's centre and only while `0 < progress < 1`. |
| T39 (`// MetroLoop: T39`) | Imports `SystemBarAppearance`, `HomeLookTheme`, `rememberHomeLook`; resolves `homeLook` once from `homeCoverColor` and upright-phone checks, publishes `homeLook` and `isPlayerExpandedOrExpanding` into `SystemBarAppearance`, wraps `MetrolistNavigationScaffold` via `HomeLookTheme(homeLook, ...)` with `containerColor = homeLook?.background ?: ...`, and wraps `BottomSheetMenu` in `HomeLookTheme(if (isPlayerExpandedOrExpanding) null else homeLook)`. The two pure black top bar colours apply only while `homeLook == null`. |
| T131 (`// MetroLoop: T131`) | Imports `LocalWindowInfo` and `isSidewaysWindow`; the `landscape =` argument of `anderHomeUpright` is the window's shape (wider than tall), the same rule Settings uses, not the upstream `isLandscape` value, which the other callers keep. So Settings re-sorts live when a split-screen window crosses square: intended, one rule everywhere. One more tagged line provides `LocalDeviceSmallestWidthDp` (and its import), so the Ander player and the Settings row locks see a tablet in a narrow split-screen pane as a tablet, as Home does. |
| T40 (`// MetroLoop: T40`) | Imports `previewThumbnailUrl`, `HomeStyle`, and the `home.bar` API; computes `homeBarLayout` from the settled tab target (`if (shouldShowNavigationBar) 1f else 0f`), and `homeBarPaint` (`liveBlur = false`), and `homeBarMiniPlayerStyle` when `homeLook != null`; derives `miniPlayerHeight` (MODERN), `miniPlayerCollapsedBound`, `floatingActionsMinInset`, and snackbar bottom padding from that settled layout, while `miniPlayerContentInset` and the collapsed clip compute their own moving layout inside the layout/draw lambdas; passes `HomeBar` through `MetrolistNavigationScaffold`'s `customBottomBar` slot with `tabsShown = { navigationVisibilityProgress.value }` (read only in layout/draw); and provides `LocalInHomeBar` and `LocalHomeBarMiniPlayerStyle` around `MiniPlayer` inside `collapsedContent` without wrapping the player sheet in `HomeLookTheme`. `homeBarSheetOffsetNow` gives the sheet and `HomeBar` the distance the folding tabs still have to travel, so the mini player and tabs move as one. |
| T41 (`// MetroLoop: T41`) | Imports `rememberLiveBackdrop` and `supportsNativeBlur`; computes `homeBarPaint` with `liveBlur = supportsNativeBlur()` (Solid's paint below Android 12), creates `homeBarBackdrop` with `rememberLiveBackdrop(material, blurSupported, barVisible, playerOpen)` beside the sheet state so `playerBottomSheetState.progress` is read in draw only, and passes it to `MetrolistNavigationScaffold` as `pageBackdrop` and to `HomeBar` as `backdrop`. The opening bloom is drawn by `metroLoopBloomOverlay` while the card lifts off the tabs. |
| T42 (`// MetroLoop: T42`) | Renames the old `shouldShowNavigationBar` expression to `topLevelPageShowsTabs` and makes `shouldShowNavigationBar` its own answer (`tabsFolding.tabsShown`) while a home style is on, so the tabs fold on opened pages and the bar still shows the mini player. Owns one `TabsFolding`, calls `onPage` from a `SideEffect` (same page is a no-op) and drives it from one `NestedScrollConnection` added to the Scaffold modifier's `nestedScroll` chain (post-scroll, signs flipped so pulling down is positive; reads only, no state write unless the answer changes). Gives `animateFloatAsState` the plan's 300 ms tween and easing while the home bar is on (Metrolist keeps its spring), passes `homeButton = homeButtonInBar` to `homeBarLayout`, passes `homeItem` (the Home tab) to `HomeBar`, provides `LocalHomeBarHomeRoom` around `MiniPlayer`, adds `homeButtonInBar` to the backdrop's `barVisible`, and shifts the bloom origin by half the Home button's room so the bloom still starts at the mini player's centre. Draws `FloatingHomeButton` for `HomeButtonPlace.BESIDE_BACK` after the scaffold, inside `HomeLookTheme`. |
| T48 (`// MetroLoop: T48`) | Reads `metroLoopHomeBarNames`; passes it to `homeBarTabsHeight` and to `HomeBar` as `showNames`, so without names the tabs are icons only and the bar is lower. |
| T49 (`// MetroLoop: T49`) | Style B's Home page. Imports (`LocalAppAccountButton`, `LocalOpenPlayer`, `HomeBRoute`, `HomeBSlots`, `rememberHomeBAccountExtras`, `LocalHomeLook`); `shouldShowTopBar` is false on Home while B is on (about line 962); `val homeBSlots` and `val homeBOn` (about 1132) and the two providers `LocalOpenPlayer` and `LocalAppAccountButton` beside `LocalPlaylistAdder` (about 1157); the account menu gets History and the extra rows while B is on (about 1190); `SideEffect`, only while B is on, that hands `appAccountButton` to the slots (about 1218); `homeBSlots.openPlayerAction` next to `pendingOpenPlayer` (about 1337); `entry<Screen.Home>` shows `HomeBRoute` instead of `HomeScreen` while B is on (about 2907). |

### `androidApp/src/main/kotlin/com/metrolist/android/ui/Navigation.kt` (T40)

| Hook | Purpose |
|---|---|
| `customBottomBar` parameter, `useFloatingNavigation`, and `AdaptiveNavigationScaffold(..., customBottomBar = customBottomBar)` (`// MetroLoop: T40`) | Passes an optional bottom bar slot through to `AdaptiveNavigationScaffold`, reusing `items`, `selectedKey`, `onSelect`, and `itemModifier` (keeping Search's long press and TalkBack action). While non-null, disables `floatingNavigationItems()` reordering so the tabs follow `visibleNavigationItems()` (Home, Search, Library) and honour show/hide settings. |
| `pageBackdrop` parameter and `AdaptiveNavigationScaffold(..., pageBackdrop = pageBackdrop)` (`// MetroLoop: T41`) | Passes the live backdrop through to the page slot. Null (the default) leaves every other caller unchanged. |

### `androidApp/src/main/kotlin/com/metrolist/android/ui/components/MiniPlayer.kt` (T40)

| Hook | Purpose |
|---|---|
| Imports of `HomeBarShape`, bar geometry constants, `LocalInHomeBar`, `LocalHomeBarMiniPlayerStyle` (`// MetroLoop: T40`) | Read home bar state and ink via composition locals without wrapping the player sheet in `HomeLookTheme`. |
| `MiniPlayer`, `MiniPlayerCard`, `ModernMiniPlayerContent` (`// MetroLoop: T40`) | While `LocalInHomeBar.current` is true, forces Metrolist's MODERN layout at the bar's width (side padding from `homeBarSide`: 20 dp for Mural's Floating bar, 12 dp for Slate's, 0 dp for Edge), clips the card to that width so a sideways skip cannot draw its content over the page, suppresses blurred/gradient/solid-black mini player backgrounds, drops card elevation and border, passes `paint.base` and `transparentWhenCollapsed = true` to `PlayerSheetSurface`, and uses `paint.ink` / `paint.inkSoft` for text, progress ring, and actions. Leaves every gesture and TalkBack action untouched. |
| T42 (`// MetroLoop: T42`) | Reads `LocalHomeBarHomeRoom` and, inside the home bar only, adds one `layout` modifier after the horizontal padding that measures the player `room` narrower and places it `room` from the start (`placeRelative`, so it mirrors in RTL). The room is 0 unless the bar's Home button is there, so the card keeps its width on every other page and gesture bounds follow the narrower card, which is what keeps a sideways skip inside the player's own part. |

### `androidApp/src/main/kotlin/com/metrolist/android/ui/player/AndroidPlayerPlatform.kt` (T12, T14b)

| Lines | Purpose |
|---|---|
| 73, 87 | Imports for `PlannedMixWindow` and `StateFlow`. |
| 138 | Exposes the connection's mix window to the shared player. |
| 157 | Reads the song id when called, so the artwork flip signal stays fresh when the URL does not change. |
| 231 | Immersive hides the status bar only; the navigation bar stays. |

### `androidApp/src/main/kotlin/com/metrolist/android/ui/theme/Theme.kt` (T31, T39)

| Lines | Purpose |
|---|---|
| 144 | `val mlBackdropLight = ...metroLoopLyricsBackdropLightSystemBars()`: true while a lyrics style's dark backdrop is at least half drawn (`LyricsBackdrop.lightContent`). |
| 151 | `isAppearanceLightNavigationBars = pageDarkIcons && !mlBackdropLight`: light navigation bar icons over the lyrics backdrop, or following `pageIconsAreDark` otherwise. |
| T39 (`// MetroLoop: T39`) | Imports `HomeLook` and `pageIconsAreDark`, adds `homeLook` and `homePlayerOpen` to `SystemBarAppearance`, and routes both status and navigation bar icon darkness through `pageIconsAreDark(SystemBarAppearance.homeLook, darkTheme, SystemBarAppearance.homePlayerOpen)` while keeping `playerLightStatusBars`, `imageOwners` and T31 rules ahead of it. |

### `androidApp/src/main/kotlin/com/metrolist/android/viewmodels/PlaybackViewModel.kt` (T39)

| Hook | Purpose |
|---|---|
| Import of `HomeStyle` (`// MetroLoop: T39`) | Tells the cover colour collector whether a home style is active. |
| `_homeCoverColor`, `homeCoverColor`, `homeCoverUrl`, `init` collector, `extractHomeCoverColor` (`// MetroLoop: T39`) | Second cover colour flow extracted like `seedColor`, only while `metroLoopHomeStyle != METROLIST` (T90: in release builds too); leaves `seedColor` untouched. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/settings/Settings.kt` (MetroLoop style)

| Lines | Purpose |
|---|---|
| 172–216 | Imports of the nine MetroLoop preference keys. |
| 204, 1376 | Automix phase B: the `MetroLoopMatchTempoKey` import and `var metroLoopMatchTempo by preference(MetroLoopMatchTempoKey, false)`. |
| 1312 | One block of nine `by preference(...)` properties: master switch, layout, song transition, progress bar, morph, squish, blur-in, Live Background, Immersive. Master defaults off, the rest `AUTO`. |
| T22 | Lyrics style, `// MetroLoop: lyrics style key` on the two imports (`MetroLoopLyricsStyleKey`, `MetroLoopLyricsBlurKey`) and one block of two properties after the Immersive one: `metroLoopLyricsStyle` (default `METROLIST`) and `metroLoopLyricsBlur` (default `ON`). New keys, so no migration: a missing key reads the default, and `METROLOOP_STYLE_KEYS` and the presets do not include them. |
| T33 | Timeline colour source: the `MetroLoopTimelineColorsKey` import (`// MetroLoop: T33 Timeline colour source key`) and one property after the blur one, `metroLoopTimelineColors` (`TimelineColorSource`, default `ALBUM_ART`, `// MetroLoop: T33`). A new key with no migration, outside the presets. |
| T38 | Timeline picked colour: the `MetroLoopTimelineOneColorKey` import and one property after it, `metroLoopTimelineOneColor` (`Long`, default `0L`, same format as `selectedThemeColor`). The fork settings reuse `ThemeSeedColorSetting` and the backdrop reuses `parseThemeSeedColor`. |
| T39 | Home styles: eight imports (`// MetroLoop: T39 home style keys`) and one block of eight properties after `metroLoopTimelineOneColor`: `metroLoopHomeStyle` (`HomeStyle`, default `METROLIST`), `metroLoopHomeThemeA` and `metroLoopHomeThemeB` (`HomeThemeChoice`, `LIGHT`), `metroLoopHomeBackgroundA`, `metroLoopHomeLetteringA` (`HomeLettering`, `PLAIN`), `metroLoopHomeLetteringColorA`, `metroLoopHomeWallB` and `metroLoopHomeAccentB` (colours as `Long`, defaults `0xF6EFE2`, `0x1C6B45`, `0xB9C8DA`, `0xE4354A`). New keys, no migration, outside the presets. |
| T40 | Home bottom bar: three imports (`// MetroLoop: T40 home bar keys`) and three properties after `metroLoopHomeAccentB`: `metroLoopHomeBarShape` (`HomeBarShape`, default `FLOATING`), `metroLoopHomeBarMaterialA` (`HomeBarMaterial`, default `FROSTED`), and `metroLoopHomeBarMaterialB` (`HomeBarMaterial`, default `ACRYLIC`). New keys, no migration, outside the presets. |
| T42 | Tabs on opened pages: the `MetroLoopHomeOpenedTabsKey` import (`// MetroLoop: T42 opened page tabs key`) and `metroLoopHomeOpenedTabs` (`OpenedPageTabs`, default `SHRINK_NOW`) after `metroLoopHomeBarMaterialB`. The enum is appended in `MetroLoopSettingEnums.kt`. New key, no migration, outside the presets. |
| T48 | Tab names: the `MetroLoopHomeBarNamesKey` import and `metroLoopHomeBarNames` (`Boolean`, default `false`) after `metroLoopHomeOpenedTabs`. New key, no migration, outside the presets. |
| T49 | Style B page: three imports (`// MetroLoop: T49 style B page keys`) and three properties after `metroLoopHomeBarNames`: `metroLoopHomeTopButtonsB` (`HomeTopButtons`, default `WITH_NAMES`), `metroLoopHomeMixLookB` (`HomeMixLook`, default `NAMES`), `metroLoopHomeCubeSidesB` (`HomeCubeSides`, default `ACRYLIC`). New keys, no migration, outside the presets. |
| T47 | The day's picks: two `blobPreference` properties after `lastHomePageJson`, `metroloopHomePicksJson` and `metroloopHomeReleasesJson` (the saved day and the release store). Both are new keys, outside the presets, and are added to `largeSettingKeys` in `PlatformSettings.kt`. |
| T56 | The podcast side: one `blobPreference` property after the T47 pair, `metroloopHomePodcastsJson` (the podcast first-seen store). A new key, outside the presets, also added to `largeSettingKeys` in `PlatformSettings.kt`. |

### T49: style B page (other upstream hooks)

| File | Hook | Purpose |
|---|---|---|
| `androidApp/.../LocalComposition.kt` | `LocalOpenPlayer`, `LocalAppAccountButton` and their two imports (`// MetroLoop: T49`) | Style B plays, then opens the full player, and shows the app's account button in its own top row. MetrolistApp provides both. |
| `androidApp/.../ui/components/AccountMenu.kt` | Two parameters `onNavigateToHistory`, `afterMenuContent`, passed to `AccountPopupDialog` (`// MetroLoop: T49`) | While B is on the account menu also lists History, Listen Together, Devtools and Recognition. Both default to null, so nothing changes otherwise. |
| `shared/.../ui/settings/MetroLoopHomeSettingsRegistration.kt` | Three imports and the call `homeBPageRows(settings)` in the `HOME_B` branch (`// MetroLoop: T49`) | The rows Top buttons, Your Mix look and Cube sides. This file is MetroLoop's own. |
| `shared/.../constants/MetroLoopPreferenceKeys.kt`, `settings/MetroLoopSettingEnums.kt` | Three keys, three enums (no marker: both files are MetroLoop's own; the enum file names T49 in its comments) | `metroloop_home_top_buttons_b`, `metroloop_home_mix_look_b`, `metroloop_home_cube_sides_b`. Stored as ordinals, append only. |

### T47: today's picks (upstream hooks)

The picks themselves are in `shared/.../ui/metroloop/home/picks/`; only the stored text is touched outside it. Search the files for `// MetroLoop: T47`.

| File | Hook |
|---|---|
| `settings/PlatformSettings.kt` | `metroloopHomePicksJson` and `metroloopHomeReleasesJson` in `largeSettingKeys`, so both are whole files, not preferences. |
| `auth/YouTubeSession.kt` | `clearStoredYouTubeSession` clears both texts next to `lastHomePageJson`, because the saved picks belong to the account that was cleared. |
| `state/GlobalYouTube.kt` | `applyContentRegion` clears both texts where `lastHomePageJson` is cleared, on a country or language change. |
| `viewmodels/HomeViewModel.kt` | The session-change branch and `invalidateCacheForLocaleChange` clear both texts, like `lastHomePageJson`. |
| `api/YouTubeRepository.kt` | `getAlbumWithoutFallback(albumId)` below `getAlbum`: the album list with `allowOfflineFallback = false`, so a complete downloaded album is a good answer and a failed request throws. Used by `YouTubeHomePicksSource.album` for Go deeper. |

### T58: the Podcasts/Music button (upstream hooks)

The side rules are MetroLoop's own (`shared/.../ui/metroloop/home/side/HomeSide.kt`, moved there from `home/b/` by T59). Search the files for `// MetroLoop: T58`.

| File | Change | Why |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | Four string imports, four class imports (one an alias, `SideBackHandler`), the block that builds `homeSideButton` and `homeSideBackEnabled` (after `homeBarNames`), `sideButton = homeSideButton` in the `HomeBar` call, a `SideBackHandler` registered after the scene's own handler, the side's back first in the scene's `onBack`, and the predictive back state off while it applies (all `// MetroLoop: T58`) | The bar gets a Podcasts/Music button only with style B and podcasts not hidden. It closes opened pages (`navigateToRoot(Screen.Home)`) and goes to the side it names. Back on the podcast side returns to music before anything else. |

`HomeBar.kt` is MetroLoop's own file: it gained `HomeBarSideButton` and an optional `sideButton` parameter (default null), so nothing changes without a button.

### T59: style A's frame (upstream hooks)

Style A's pages are MetroLoop's own (`shared/.../ui/metroloop/home/a/`, `androidApp/.../ui/metroloop/HomeARoute.kt`). Search the files for `// MetroLoop: T59`.

| File | Change | Why |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | Imports `HomeARoute` and `homeSideUse`; `HomeSide` and `HomeSideHolder` imports now come from `home.side` (T58 lines, new package). `shouldShowTopBar` is also false on Home while A is on. `homeBOn` is now "style A or B is on" (History, the extra account rows and the account button slot). The block that builds `homeSideButton` asks `homeSideUse(style, Settings.shared.metroLoopHomePodcastsA, hidePodcasts)`: the bar button is B always, A only with "Button in the bottom bar"; side back is on for both. `entry<Screen.Home>` shows `HomeARoute` while A is on. | A draws its own top row and Home page; the Podcasts/Music choice is a switch at the top unless the owner puts it in the bar. |
| `shared/.../settings/Settings.kt`, `constants/MetroLoopPreferenceKeys.kt`, `settings/MetroLoopSettingEnums.kt` | Key `metroloop_home_podcasts_a`, property `metroLoopHomePodcastsA` (`HomeAPodcasts`, default `SWITCH_AT_TOP`), enum `HomeAPodcasts { SWITCH_AT_TOP, BUTTON_IN_BAR }` (ordinals, append only) | New key, no migration, outside the presets. |
| `shared/.../settings/Settings.kt`, `constants/MetroLoopPreferenceKeys.kt`, `settings/MetroLoopSettingEnums.kt` (`// MetroLoop: T76`) | Keys `metroloop_home_shows_look_a` (property `metroLoopHomeShowsLookA`, `HomeShowsLookA { LIST, ROW }`, default `LIST`) and `metroloop_home_shows_order_b` (property `metroLoopHomeShowsOrderB`, `HomeShowsOrderB { NEW_FIRST, TIME_LEFT }`, default `NEW_FIRST`). Ordinals, append only. | New keys, no migration, outside the presets. |
| `androidApp/.../ui/metroloop/HomeARoute.kt`, `HomeBRoute.kt` (`// MetroLoop: T76`) | A passes `showsLook = settings.metroLoopHomeShowsLookA` to `HomeAPodcastPage`; B passes `showsOrder` and `onShowsOrder` (stores the order) to `HomeBPodcastPage`. | One argument each, no behaviour of upstream code changes. |
| `shared/.../ui/settings/MetroLoopHomeSettingsRegistration.kt`, `composeResources/values/metroloop_strings.xml` | The "Podcasts sits" row in the `HOME_A` branch; five strings (three for the setting, two for the placeholder boxes) | MetroLoop's own files. |
| `shared/.../ui/metroloop/home/side/HomeSide.kt` | New `HomeSideUse` and `homeSideUse(style, placementA, podcastsHidden)`: which styles get the bar button and side back | MetroLoop's own file; MetrolistApp reads it (T59 lines above). |
| `shared/.../ui/metroloop/home/HomeLook.kt` (`// MetroLoop: T59`) | Style A's From the cover lettering uses `fromCoverInk` (the mockup's OKLab rule, then moved until it reads 4.5:1) instead of the cover moved towards black or white | MetroLoop's own file. Only the hidden style A Custom look changes. |

### T83 and T84: the cover tint (upstream hooks)

The logic is MetroLoop's own (`shared/.../ui/metroloop/home/HomeCoverTint.kt`), one state machine and driver for both styles with a source rule each (`CoverTintRule`). Search the files for `// MetroLoop: T83` and `// MetroLoop: T84`.

| File | Change | Why |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | Imports (`HomeCoverTint`, `HomeThemeChoice`); the `cover =` argument is `HomeCoverTint.mural.color ?: homeCoverColor` in Mural, `HomeCoverTint.slate.color ?: homeCoverColor` in Slate's From cover theme, `homeCoverColor` otherwise; `HomeCoverTint.songCover` is set from `homeCover` | Each route publishes its settled colour with no animation; the app theme never animates |
| `androidApp/.../ui/metroloop/HomeARoute.kt` | Runs `HomeCoverTintDriver(HomeCoverTint.mural, ...)` while the route is composed and the app is RESUMED; rule from `muralTintRule(theme, settings.metroLoopHomeTintFollowsA)` | Timers only while Mural is shown and in front |
| `androidApp/.../ui/metroloop/HomeBRoute.kt` | Runs `HomeCoverTintDriver(HomeCoverTint.slate, ...)` only when `slateTintRule(themeB)` is not null (From cover) and the app is RESUMED | Slate's other themes start no timer |
| `androidApp/.../viewmodels/PlaybackViewModel.kt` | `homeCover` flow (`SongCover(url, colour)`), set beside `homeCoverColor` | Colour travels with its cover |
| `shared/.../ui/metroloop/home/a/HomeAPage.kt`, `HomeAPodcastPage.kt` | The top tint animates with `rememberTintSpec(HomeCoverTint.mural, ...)` | Fade drawn in the page only |
| `shared/.../ui/metroloop/home/b/HomeBPage.kt`, `HomeBPodcastPage.kt`, `HomeBBackground.kt`, new `HomeBRoomFade.kt` | The four background colours come from `rememberHomeBRoom` (the shared 2 s fade, read while drawing) | Slate's fade is drawn in the page only |
| `shared/.../settings/Settings.kt`, `MetroLoopSettingEnums.kt`, `constants/MetroLoopPreferenceKeys.kt` | New key `metroloop_home_tint_follows_a` (`metroLoopHomeTintFollowsA`, default on); `metroLoopHomeThemeA` reads a stored From cover as Dark (`muralTheme`); the T83 Dark tint key is gone | T84 owner decision: Mural has no From cover theme; the switch replaces it |
| `shared/.../ui/settings/MetroLoopHomeSettingsRegistration.kt`, `composeResources/values/metroloop_strings.xml` | Mural's theme list has no From cover; the "Colour follows what's playing" switch (not shown for Custom); the Dark tint slider and strings removed | Same |
| `shared/.../ui/metroloop/home/HomeLook.kt` | `COVER_SHARE_TOP_A_DARK = 0.25`; `darkTintShareA` removed; Mural's From cover look removed | Fixed Dark tint of 25% |

### T85: the clip player (upstream hooks)

The state machine and controller are MetroLoop's own (`shared/.../ui/metroloop/home/sound/`), and so is `androidApp/.../playback/sample/SamplePlayer.kt` (its own ExoPlayer; it never goes through `ExoPlaybackPlayer.request`, the queue coordinator or the playback reporter). Search the files for `// MetroLoop: T85`.

| File | Change | Why |
|---|---|---|
| `androidApp/.../playback/ExoPlaybackPlayer.kt` | Two imports, constructor parameter `onOwnerCommand` (default no-op), and one call beside each existing `onPlaybackCommand()` in `play(song, ...)` (PLAY, or PAUSE when it does not start), `pause()` and `stop()` (PAUSE), `resume()` (PLAY), and `seekTo` (MOVE, only when `isOwnerSeekSource(source.name)`: the owner's seeks by the names classified in `OWNER_SEEK_SOURCES`; queue restore, error recovery, SponsorBlock and video mode do not count). `request()` reports nothing: next, previous and queue picks are reported where the owner enters (PlayerConnection, MediaSessionPlayer). | The owner's commands are the only way to tell a headset pause key, the sleep timer or a skip from the clip's own pause. The player reports each command before it acts. |
| `androidApp/.../playback/MediaSessionPlayer.kt` | Constructor parameter `onOwnerMove` (default no-op) and one call in `seekToNext`, `seekToPrevious`, `seekToNextMediaItem`, `seekToPreviousMediaItem`, the SELECT branch of `seekTo(index, ...)` and the two queue-replacement skips in `setMediaItems` / `replaceMediaItems` (all after the lock and Device Connect checks) | Notification, headset, car and TV moves end a clip. MusicService passes it to the controller. |
| `androidApp/.../playback/MusicService.kt` | Seven imports and `ACTION_DEBUG_CLIP`; `webSoundHolder` / `webSoundOrNull`, `clipHoldsMusic()`, `clipsAllowedNow()` and `ensureWebSound()` (builds the player and controller on first use, watches `player.wantsPlaybackState`, turns clips off while casting or in a Listen Together room); `onOwnerCommand = { webSound?.onOwnerCommand(it) }` in the `ExoPlaybackPlayer(...)` call; `playDebugClip` and one line in `onStartCommand`, debug builds only (remove before release); `webSound?.shutdown()` and `samplePlayer?.release()` in `onDestroy`, after the final save and before `player.release()`; `onOwnerMove` and `onHoldEnded` (saves the playback state again, posted) wired into the controller and `MediaSessionPlayer`, `wantsPlaybackOrKept()` and `playingForHandover()` (both through small tested functions in `ClipDecisions.kt`), two collectors that tell the controller when the music really plays or gives up,, and reads of `clipHoldsMusic()`: in `buildPersistPlayerState`, in `stopPlaybackService` (the `playingAtStop` value), in `castTo` (the `playing` the handover reads, now `playingForHandover()` = `isPlaying` or held or being given back; with no clip it is exactly `isPlaying`) and in `handleDeviceVolumeChanged` (the `playing` input of pause on mute) | The service owns the clip player. It pauses and resumes the owner's music with the player's own `pause()` and `resume()`, and finds the clip's resource with `fetchPlaybackResource` (saved file first, then the stream resolver, nothing reported). While a clip holds the music, everything that saves or hands over "was it playing" says yes. |
| `androidApp/.../playback/PlayerConnection.kt` | Six imports, `webSoundState` and `val webSound: WebSound` (forwards to the service; `play` does nothing with Home style Metrolist and otherwise makes the clip player on first use; not connected means no clip), a reset in `disconnect()`, in `observeService` one line that makes the clip player when the home style is not Metrolist plus one collector, `ownerMoved()` called in `skipToNextInternal`, `skipToPreviousInternal`, both `skipToQueue*` and `startRadio`, and `localSongChangeStartsPlayback` reading `wantsPlaybackOrKept()`; each owner move reads the play value first and reports the move after (`readThenReportMove`) | The UI's view of the clip player; the owner's own moves end a clip; held music counts as playing when the "keep paused on song change" rule decides. |
| `shared/.../settings/Settings.kt`, `constants/MetroLoopPreferenceKeys.kt` | Key `metroloop_sample_seconds`, property `metroLoopSampleSeconds` (Int seconds, default 15; the choices are 10, 15, 20, 30) | New key, no migration, outside the presets. `MetroLoopHomeStoredValuesTest` pins it. |
| `shared/.../ui/settings/MetroLoopHomeSettingsRegistration.kt`, `composeResources/values/metroloop_strings.xml` | The "Clip length" row (`clipLengthRow`, both styles, after "New episodes count for"); three strings | MetroLoop's own files. |

Phone proof without UI (debug build, app open): `adb shell am startservice -n com.ander.music.debug/com.metrolist.android.playback.MusicService -a com.ander.music.debug.DEBUG_CLIP --es id <videoId> --el start 60000 --el length 15000`; add `--ez stop true` to end it.

### T87: Full song and return (upstream hooks)

The decisions are MetroLoop's own (`shared/.../ui/metroloop/home/sound/FullSong.kt`, `WebSoundController.kt`, `WebTrail.kt`, `WarmUp.kt`) and so is `androidApp/.../playback/sample/FullSongHost.kt` (the kept queue, its storage, the edit watch). Search the files for `// MetroLoop: T87`. With Home style = Metrolist none of it runs, except reading a kept queue left by a killed app at the start (`takeKeptQueue`).

| File | Change | Why |
|---|---|---|
| `androidApp/.../playback/ExoPlaybackPlayer.kt` | Constructor parameter `onOwnerNext` (default false) and its first line in `skipToNext`: when it returns true a Full song has handed the kept queue back and the skip is done | Every next (app, notification, headset, car, widget) ends in `skipToNext`; a one-song queue has no next |
| `androidApp/.../playback/MediaSessionPlayer.kt` | Constructor parameters `onOwnerNext` and `fullSongOn`; `seekToNext` and `seekToNextMediaItem` call `onOwnerNext()` right after `onOwnerMove()` and stop when it returns true; `hasNextMediaItem` is also true while a Full song plays | The notification, headset, car and widget reach next here; a one-song queue has no next, so without this they did nothing |
| `androidApp/.../playback/AndroidQueueCoordinator.kt` | `buildPersistPlayerState(keepForFullSong)` skips the "remember queue" check; `restorePersistedQueue(replaceExisting, live)` may replace a queue that is not empty and puts back the playlist paging and radio continuation; `LiveQueueSession` and `liveQueueSession()` | The kept queue is built from the live queue; the return replaces the one-song queue with the restore code the app start already uses, and a return in the same process keeps the live paging |
| `androidApp/.../models/PersistPlayerState.kt` | Field `savedAtMs`, stamped by `PlaybackPersistenceWriter.write` | At a restart a kept queue older than the normal saved queue is ignored |
| `androidApp/.../playback/AndroidListeningHistory.kt`, `shared/.../scrobble/ScrobbleManager.kt` | `carryOver(songId)` and a `ListeningCarry` (MetroLoop's own, `shared/.../playback/ListeningCarry.kt`) | The owner's song, back after a Full song, continues its earlier listening session and is not counted twice |
| `androidApp/.../playback/MusicService.kt` | Imports; `onOwnerNext` passed to the player; `ensureWebSound` builds `AndroidFullSongHost` and passes it to the controller, watches the queue's entry keys and keeps repeat off while a Full song is on; `playFullSongQueue`, `commitKeptQueue`, `fullSongNext`, `fullSongFailed` (called at the top of `publishTerminalPlaybackError`, `skipFailedTrackOrStop` and the offline branch of `skipUnavailableOfflineSong`), `webSound?.beforeHandover()` at the top of `castTo`, `clipsAllowedNow` made public, `warmUpFacts`, `warmClipLookup`; `buildPersistPlayerState` returns null while a Full song (or its leftover one-song queue) is on; `handlePlaybackCompletion` hands the kept queue back before the normal end-of-song steps; `startPreloadedNextAtEof` is skipped while a Full song is on; `resumeAfterOwnerMove` checks `returnCount`; `restorePersistedPlayback` reads the kept queue first, in a `runCatching`, and uses it only if it is not older than the normal saved queue (and clears it when queues are not remembered); the debug trigger `--ez full true` | The service owns the player and the queue |
| `androidApp/.../playback/PlayerConnection.kt` | `webSound.fullSong` (nothing with Home style Metrolist; with casting, Listen Together or a locked guest it is `playSong`, the ordinary tap) and `warmUp`; `skipToNextInternal` asks `fullSongNext()` first | The UI's view of the controller |
| `shared/.../settings/Settings.kt`, `settings/PlatformSettings.kt` | Blob `metroloopKeptQueueJson` (large-setting file, never a style key) | The kept queue, so a killed app can bring it back |
| `androidApp/.../playback/sample/SamplePlayer.kt` | `warmUp` (makes the player, runs the warm-up lookup once per app start) | MetroLoop's own file |

Phone proof without UI (debug build): `adb shell am startservice -n com.ander.music.debug/com.metrolist.android.playback.MusicService -a com.ander.music.debug.DEBUG_CLIP --ez full true --es id <videoId>`. Remove the trigger before release (with T85's).

### T60: style A's Your Mix (upstream hook)

Your Mix is MetroLoop's own (`shared/.../ui/metroloop/home/a/HomeAMix.kt`). Search the files for `// MetroLoop: T60`.

| File | Change | Why |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | One import (`HomeAMixLeaderColor`) and the `cover =` argument of `rememberHomeLook`: while style A is on it is `HomeAMixLeaderColor.color ?: homeCoverColor`, otherwise `homeCoverColor` as before | Style A's page tint follows the cover that leads Your Mix, not the playing song. Style B's look is unchanged. |

### T61: style A's Three for today, New this week, You used to play these

The parts are MetroLoop's own (`shared/.../ui/metroloop/home/a/`). Search the files for `// MetroLoop: T61`.

| File | Change | Why |
|---|---|---|
| `shared/.../home/a/HomeAMetrics.kt` (`// MetroLoop: T61`) | `homeAPartHasData`, `homeASections`, `stableHomeASections` and `drawnHomeASections` take a `todayPending` flag (default false) | Keeps the Three for today section in the page while a dismissed card waits for its replacement, even when the state has momentarily lost its last pick. |
| `shared/.../home/a/HomeAPage.kt` (`// MetroLoop: T61`) | Reads `HomeATodayPending.state` and passes the flag to the layout calls | The page decides section visibility, so the pending card inside the slot cannot keep its own section. |
| `shared/.../home/a/HomeATodaySlots.kt` | `HomeATodayPending` holds the pending card for the page and the slot | MetroLoop's own file. |

### T56: podcast picks (upstream hooks)

The picks and service are in `shared/.../ui/metroloop/home/podcasts/`; only the saved text and one parser parameter are touched outside it. Search the files for `// MetroLoop: T56`.

| File | Hook |
|---|---|
| `settings/PlatformSettings.kt` | `metroloopHomePodcastsJson` in `largeSettingKeys`, so the first-seen store is a whole file, not a preference. |
| `settings/Settings.kt` | The `blobPreference("metroloopHomePodcastsJson")` property after the T47 pair. |
| `api/YouTubePodcastParser.kt` | `SongItem.toEpisodeItem` takes an optional `publishDateText` and copies it into the `EpisodeItem`. A `SongItem` carries no date, so only a caller that already knows the text can pass it; rows that arrive as `EpisodeItem` keep their own date. |
| `auth/YouTubeSession.kt` | `clearStoredYouTubeSession` clears `metroloopHomePodcastsJson` beside the T47 picks, because the store belongs to the account that was cleared. |
| `state/GlobalYouTube.kt` | `applyContentRegion` clears `metroloopHomePodcastsJson` in both resets (country and language) where the T47 picks are cleared. |
| `viewmodels/HomeViewModel.kt` | The session-change branch and `invalidateCacheForLocaleChange` clear `metroloopHomePodcastsJson` beside the T47 picks. |

### T80: Your shows by day, the sort icon, mark as played (upstream hooks)

The parts are MetroLoop's own (`shared/.../ui/metroloop/home/podcasts/`, `home/a/`, `home/b/`). Search the files for `// MetroLoop: T80`.

| File | Change | Why |
|---|---|---|
| `shared/.../settings/Settings.kt`, `constants/MetroLoopPreferenceKeys.kt`, `settings/MetroLoopSettingEnums.kt` (`// MetroLoop: T80`) | Keys `metroloop_home_shows_order_a` (`metroLoopHomeShowsOrderA`, `HomeShowsOrderB`, default `NEW_FIRST`), `metroloop_home_new_days` (`metroLoopHomeNewDays`, `HomeNewDays { DAYS_3, DAYS_7, DAYS_14, DAYS_30 }`, default `DAYS_7`), `metroloop_home_play_buttons_a` (`metroLoopHomePlayButtonsA`, default off) and `metroloop_home_chip_tint_a` (`metroLoopHomeChipTintA`, default off). Ordinals, append only. | New keys, no migration, outside the presets. `MetroLoopHomeStoredValuesTest` pins them. |
| `shared/.../ui/settings/MetroLoopHomeSettingsRegistration.kt` (`// MetroLoop: T80`) | `homeNewDaysRow` (both styles), "Play buttons on Your shows" and "Tint show chips by cover" (style A only), after the T76 rows. | MetroLoop's own file. |
| `androidApp/.../ui/metroloop/HomeARoute.kt`, `HomeBRoute.kt` (`// MetroLoop: T80`) | Pass the order, `newDays` and `progress` (and A's two switches) to the pages. `progress` is one `PlayedProgressWriter(scope on Dispatchers.IO, DatabasePlayedStore(database))`, closed when the route leaves. | The page marks an episode played, or takes it back, through ONE queue over the app's own position store; no second store. |
| `shared/.../state/PodcastPlaybackProgress.kt` (`// MetroLoop: T80`) | Two new constructor parameters with defaults (`marks`, `clock`). A song marked played while it is loaded is checkpointed at its full length, and written at once; the mark is dropped when the player moves to another song, when the owner plays the episode again (it was marked during the pause that ends, or the pause lasted 2 s or more), and one made before the song was loaded is ignored. MusicService, PlayerState and IosPlaybackController are untouched (the defaults are the shared marks). | Without it the player's 30 s checkpoint wrote the live position over the mark and the episode came back. |
| `shared/.../state/PodcastPlayedMarks.kt`, `PlayedProgressWriter.kt` (new, MetroLoop's own) | `PodcastPlayedMarks`: the episodes marked played, shared by the home page and the player's checkpoint writer. `PlayedProgressWriter`: one unbounded queue with one consumer; a mark reads the stored position inside the queue and writes the full length, Undo writes that same position back (null stays null), so an Undo always lands after its mark. | Review fixes (marking a playing episode, stale Undo position, unordered writes). |
| `shared/.../ui/metroloop/home/podcasts/PodcastHome.kt` (`newsFor`), `PodcastPicks.kt` | New episodes inside the owner's window only, minus episodes already started or finished; the first-seen store keeps 30 days (was 7) so a 30 day window has data. `PodcastHomeState.newsPool` holds the same unplayed news over all 30 days, and Your shows applies the window itself (`showStatuses`), so changing "New episodes count for" shows at once without a new publish. | One function feeds both publish paths. |
| `shared/.../ui/metroloop/home/b/PodcastNew.kt`, `home/a/HomeAPodcastParts.kt` (`PodcastANew`) | Deleted: the sideways New episodes strip (A) and the New episodes day list (B). Your shows takes over. | Round 19 decision. |

### T66: podcast suggestions

The suggestions live in the same fork-only files as T56 (`shared/.../ui/metroloop/home/podcasts/`, `home/b/`) plus one string; no upstream file changes.

| File | Hook |
|---|---|
| `api/YouTubeBrowseOperations.kt` | Read only: `getHomePageData(browseId = "FEmusic_non_music_audio")` reads YouTube Music's Podcasts page (the `FEmusic_podcasts` alias answers with the same page), at most once a day (the day of the last attempt is kept in the store, success, empty or failed) and only while the owner saves fewer than three shows. Two shelves matter: shows (`MPSP` ids) and "Popular episodes". |
| `settings/PlatformSettings.kt`, `settings/Settings.kt`, `auth/YouTubeSession.kt`, `state/GlobalYouTube.kt`, `viewmodels/HomeViewModel.kt` | Unchanged: the suggestions ride the T56 store (`metroloopHomePodcastsJson`), so the existing account and language resets drop them with the first-seen store. |
| `composeResources/values/metroloop_strings.xml` | `metroloop_podcast_popular_heading` ("Popular on YouTube Music"). |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/BottomSheet.kt` (MetroLoop morph, sheetOverlay, T40)

| Lines | Purpose |
|---|---|
| 76–77 | Imports for `SheetReleasePolicy` and `SheetSettle`. |
| 212, 426 | `sheetOverlay: Modifier` parameter, drawn over the sheet surface only; no-op unless the morph passes one. |
| T40 (`// MetroLoop: T40`) | In `morphCollapsedContainer`, when `style.transparentWhenCollapsed` is true, keeps the sheet surface fill at alpha 0 while `progress <= 0f` (so `HomeBar` shows cleanly behind the collapsed mini player) and ramps it smoothly to full opacity over `progress` in `0f..HOME_BAR_SHEET_FILL_END` (the constant shared with `HomeBarLayout.kt`) using `style.color` (`paint.base`) -> `expandedColor` as the player opens. `sheetOffset` (default 0 dp) draws the sheet that much higher and moves the drag area with it; the sheet state itself is unchanged. T41: with no mini player yet (`style == null`) a collapsed sheet draws no fill, so app start shows no blank card. |
| 528, 733 | `releasePolicy` field on the sheet state, used instead of the stock rule when non-null. |
| 844 | `metroLoopReleaseSettle`: the MetroLoop decision, but null (stock rule) when no policy is set or the sheet is in the dismiss zone. |
| 871–872, 894, 896 | `rememberBottomSheetState` takes `spatialSpec` and `releasePolicy`; both default to null (stock Material behaviour) and are state keys. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/MiniPlayerActions.kt` (T40)

| Hook | Purpose |
|---|---|
| `LocalHomeBarMiniPlayerStyle` in `MiniPlayerActions` (`// MetroLoop: T40`) | On the home bar, the filled heart uses `paint.heart` and a subscribed artist uses `paint.ink`, because the app theme's colours can be too pale there. Elsewhere the colours are unchanged. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/PlayerSheetContainer.kt` (T40)

| Hook | Purpose |
|---|---|
| `transparentWhenCollapsed: Boolean = false` on `PlayerSheetContainerStyle` and `PlayerSheetSurface` (`// MetroLoop: T40`) | Allows `MiniPlayer` inside `HomeBar` to keep recording its collapsed bounds and morph colour (`paint.base`) while drawing no card background, border, or shadow while collapsed. Defaults to `false`, leaving all other callers unchanged. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/navigation/AdaptiveNavigationScaffold.kt` (T40)

| Hook | Purpose |
|---|---|
| `customBottomBar` slot, `hasCustomBottomBar`, `floatingBar`, `slimBar`, `customNavigation`, overlay `Box` (`// MetroLoop: T40`) | Optional bottom bar slot rendered at `Alignment.BottomCenter` beside `FloatingNavigation`. When non-null on a navigation-bar layout, disables both `floatingBar` and `slimBar` and passes `visibleItems`, `selectedKey`, `onSelect`, and `itemModifier` to the custom bar; when null, every code path is unchanged. |
| `pageBackdrop` parameter and `.recordBackdrop(pageBackdrop)` on the page slot's `Box` (`// MetroLoop: T41`) | While `backdropActive` is true the page records itself into the backdrop's sharp `page` layer and draws that layer. The bar records its own blurred copy of the part behind it into a second, bar-sized layer, so scrolling costs one page record and one blurred draw. With no backdrop (or while inactive) the modifier adds nothing and the page draws exactly as before, with no extra layer. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/sliders/PlaybackProgressSlider.kt` (H9)

| Lines | Purpose |
|---|---|
| 15, 61 | Imports for pressed interaction and `MetroLoopLinearTrack`. |
| 84–86 | Opt-in parameters: `metroLoopSquiggly`, `metroLoopLinear`, `mixWindow` (0..1 range, linear track only). |
| 112 | Branch that draws the chosen MetroLoop track while the M3 `Slider` keeps seek, drag and semantics. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/mobile/MobileApp.kt` (MetroLoop morph, T12)

| Lines | Purpose |
|---|---|
| 247–249 | Imports for the sheet motion, bloom overlay and style resolver. |
| 268 | Imports `LocalPlayerPlatformOrNull`. |
| 2186 | Reads the resolved MetroLoop style for the iOS player sheet. |
| 2255 | Provides the player platform (with its mix window) into the composition. |
| 2287 | Adds the bloom overlay; a no-op on iOS and desktop. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerArtworkBackground.kt` (T14a)

| Lines | Purpose |
|---|---|
| 85–86 | Imports of the full-bleed transition host and source. |
| 303 | `artworkTransition` parameter that lets the transition take over the static cover. |
| 357 | Body extracted so the normal path and the transition path draw the same background. |
| 371 | Classic and the Ander effects take over the static cover (since T129 with its blurred continuation, one whole-screen pane); everything else keeps Metrolist's cross-fade. |
| 752 | Made `internal` so the transition panes can load their own cover. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerLayout.kt` (T22, lyrics style)

One hook in `LyricsViewWithPosition`, placed first in the function (find it with `git grep -n "MetroLoop: lyrics style"`; no line numbers, they move):

| Hook | Purpose |
|---|---|
| Import of `MetroLoopLyricsHost` | One tagged import. |
| `hostDrawsStyles: Boolean = false` | A new defaulted parameter. The player's own layouts set it (see the next row and the `PlayerScreen.kt` section); the fullscreen sheet and every other caller keep Metrolist's view. |
| `hostDrawsStyles = rememberLyricsStyleHost(), // MetroLoop: T131` on the `LyricsViewWithPosition` calls in `TabletPlayerContent` (two) and `LandscapePlayerContent` (one), plus its import | Sideways phones, tablets and unfolded foldables draw the fork lyrics styles too; only a TV does not. A new upstream lyrics call in these layouts needs the same line, or it silently keeps Metrolist's view. |
| `@Suppress("ktlint:standard:max-line-length", "ktlint:standard:argument-list-wrapping") // MetroLoop: lyrics style` and the `if (MetroLoopLyricsHost(hostDrawsStyles, viewModel, lyrics, ...)) return` below it | One call, one line. The suppression is needed: 13 arguments do not fit 140 columns, and ktlint then demands one argument per line (20 lines). The host draws a fork lyrics style and returns true, or returns false having drawn nothing, and then the rest of the function (Metrolist's `LyricsView` call) runs untouched. With the style at Metrolist, or a style whose renderer has not landed, the host reads one setting and returns false before it looks at the lyrics. |

The host file is `shared/src/commonMain/kotlin/com/metrolist/shared/ui/metroloop/lyrics/MetroLoopLyricsHost.kt`.

T25 (Fluid) adds no hook and no edit to an upstream file. `FluidLyricsReady` is now `true`, so choosing Fluid (on any device but a TV since T131) draws `FluidLyricsView` and six lyrics row locks start to apply for it (the eight rows minus singer lanes and auto-scroll, which Fluid reads). Fluid calls two upstream functions, so a signature change shows up as a compile error in `FluidLyricsView.kt` or `FluidLineItem.kt`: `WordLevelLyrics` (the word wipe) and `rememberSmoothLyricsPositionState`, plus `resolveLyricsTextColor`, `LyricsViewWithPosition` (the empty-rows safety net) and `isLocalLyricsProvider`.

T29 (Timeline) adds no hook and no edit to an upstream file. `TimelineLyricsReady` is now `true`, so choosing Timeline (on any device but a TV since T131) draws `TimelineLyricsView` and all eight lyrics row locks apply for it (Timeline reads none of them; it reads `lyricsTextSize`, `lyricsClickToSeek`, `isLyricsRomanizationActive` and `lyricsRomanizeAsMain`, plus the fork's `metroLoopLyricsBlur`, which in Timeline blurs the backdrop artwork as in the original, since it has no blurred lines, and (T33) `metroLoopTimelineColors` with the app's colour scheme (`LocalPlayerAppColorScheme`, else `MaterialTheme.colorScheme`); its words are white and tinted as the original, so it does not read the text colour). Timeline calls these upstream functions, so a signature change shows up as a compile error in `TimelineLyricsView.kt` or `timeline/TimelineBackdrop.kt`: `rememberSmoothLyricsPositionState`, `isSameLyricsText`, `LyricsViewWithPosition` (the empty-plan safety net), `PlayerPlatform.lyricsShareAction`, `supportsNativeBlur` and `BlurredArtworkBackground`.

Timeline's and Kinetic's own backdrops are drawn by T31's backdrop layer (see the `PlayerScreen.kt` section): while a view draws with the lyrics open it requests its style in `LyricsBackdropSignal` (computed with `lyricsOwnsBackdropNow`), `LyricsBackdropDriver` (called from `rememberMetroLoopPlayer`) turns the request into `LyricsBackdrop.target` and the open progress, and `MetroLoopLyricsBackdropLayer` draws it full screen. The layer registers itself in `LyricsBackdropSignal` while composed (`layerPresent`); the Kinetic disc and the Timeline view ask `LyricsBackdrop.layerShows(style)` (the layer is present and is drawing or about to draw that style), so where it is not (desktop, any other host) the disc keeps full opacity and the Timeline view draws its backdrop inside its own stage, as before. T29's `MetroLoopLyricsBackdropSwap` is gone.

T27 (Kinetic) adds no hook and no edit to an upstream file. `KineticLyricsReady` is now `true`, so choosing Kinetic (on any device but a TV since T131) draws `KineticLyricsView` and all eight lyrics row locks apply for it: Kinetic reads none of them (it always follows the song, has no singer lanes or line spacing, and draws its own blur). It reads the text size (as a scale), tap to seek, the offsets, the romanization settings ("romanize as main" swaps the text, as in Fluid) and the MetroLoop blur toggle. Upstream functions it calls, so a signature change shows up as a compile error in `KineticLyricsView.kt` or `kinetic/KineticViewRules.kt`: `rememberSmoothLyricsPositionState`, `LyricsViewWithPosition` (the empty-plan safety net), `isLocalLyricsProvider`, `lyricsProviderUrl`, `romanizedSyllableText`, `isSameLyricsText` and the platform's `lyricsShareAction`. Its backdrop is `kinetic/KineticDisc.kt`'s `KineticLyricsBackdrop`, drawn full screen by T31's layer; the disc and halo stay in the stage, which publishes the disc centre (`LyricsBackdrop.kineticDiscCenterYDp`) so the wash centres on it.

Merge note: the hook passes the parameters of `LyricsViewWithPosition` by position into `MetroLoopLyricsHost`, which copies them into `LyricsHostParams`. If upstream adds a parameter **with a default** to `LyricsViewWithPosition`, nothing fails to compile and a fork style would not receive it. Add it to the hook call, `MetroLoopLyricsHost` and `LyricsHostParams` when a style needs it. A parameter without a default, or a renamed one, fails to compile in the hook.

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerPlatform.kt` (T12, T14b)

| Lines | Purpose |
|---|---|
| 13–14, 19 | Imports for the mix-window types and `StateFlow`. |
| 25 | Exposes the crossfade engine's own progress for the song-change effect transition. |
| 38 | Declares the mix window of the current song for the progress marker; null when none is planned. |
| 71 | Adds the `hideStatusBars` flag (status bar alone) next to `hideSystemBars`. |
| 176 | `LocalPlayerPlatformOrNull`, so optional readers (the mix marker) never crash. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerProgressSlider.kt` (H10)

| Lines | Purpose |
|---|---|
| 40, 42, 52–53 | Imports: `NoPlannedMixWindow`, `ProgressBarStyle`, the style resolver and `metroLoopMixWindowFractions`. |
| 168 | Forwards the opt-in MetroLoop bar to the slider; Metrolist styles and the stock path are unchanged. |
| 231–233 | Passes `metroLoopSquiggly`, `metroLoopLinear` and `mixWindow` through. |
| 329 | `rememberMetroLoopMixWindow`: turns the platform window into 0..1 fractions; a window of another song gives null. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerScreen.kt` (T17: H3–H8, T13, T14a, T14b)

T17 moved all of MetroLoop's player code out of this file into `ui/metroloop/player/` (`MetroLoopPlayer.kt`, `MetroLoopScene.kt`). Against the merge-base with upstream (`4c740121`) the diff went from +472/−69 to +229/−48, and every untagged line outside `ArtworkSwipeBox` is upstream's again. What is left is one import block, the swipe-box edits, and one call per place where the code used to be inline.

The calls come in three stages, each at the spot where the old inline code sat, so composition order and state lifetimes are unchanged:

| Stage | Call | Purpose |
|---|---|---|
| 1 | `mlStyle = rememberMetroLoopStyle(...)` (near the `shouldHideSystemBars` rule) | Resolved MetroLoop style, phone check, Immersive capability. |
| 2 | `ml = rememberMetroLoopPlayer(...)` (right after `usesCanvasThumbnail`) | Immersive state, moving-cover predicate, Live Background decision. |
| 3 | `mlScene = ml.scene(...)` (after `staticFullscreenArtwork`) | MetroLoop layout plan, tracker, song-change transition inputs. |

Hook calls in the body (find them with `git grep -nE "mlScene|mlStyle|ml\." -- shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerScreen.kt`):

| Call | Purpose |
|---|---|
| `mlStyle.immersiveCapable` in `shouldHideSystemBars`, `usesFullscreenThumbnail`, `prefersTallCover` | Immersive sets Metrolist's `immersivePlayer` rule and FULLSCREEN style aside. One edited token per line. |
| `ml.backgroundStyle(...)` | The `playerBackground` stand-in (BLURRED_ARTWORK) while Live Background or Immersive shows. |
| `hideStatusBars = mlStyle.hidesStatusBarOnly(...)` | Immersive hides the status bar alone. |
| `mlStyle.artworkShape ?: ...` | MetroLoop artwork corner radius. |
| `ml.liveBackgroundVisible` + `mlScene.background(...)` | Live Background draws instead of the background style chain. T31 adds `\|\| ml.lyricsBackdropCovers` to the same tagged line: while a lyrics style's backdrop covers the player, this branch is taken with Live Background on or off and draws nothing, so neither Live Background nor Metrolist's background style is composed under it. |
| `&& !ml.lyricsBackdropCovers` on the `LyricsContrastScrim` condition (T31, `// MetroLoop: T31 no scrim`) | No contrast scrim under a lyrics style's own backdrop. |
| `mlScene.lyricsBackdrop(currentSong?.displayThumbnail)` (T31, after the scrim, before the Immersive art) | The full-screen backdrop of the drawing lyrics style (Kinetic, Timeline): `MetroLoopLyricsBackdropLayer` in `ui/metroloop/lyrics/LyricsBackdrop.kt`. Draws nothing for any other style or case. |
| `ml.lyricsBackdropLight \|\|` as the first term of the `textBackgroundColor` condition (T31) | Light text, controls and status bar icons over the dark backdrop, whatever the background style; animated by the existing spring. It follows what is drawn, not the target: true while the backdrop is at least half opaque (`LyricsBackdrop.lightContent`), so on a light theme the content stays light while the backdrop fades out and turns dark only once the backdrop is mostly gone. |
| `mlScene.backgroundArtwork(...)` in place of `PlayerBackgroundArtwork(...)` in the BLURRED_ARTWORK branch (T129) | The blurred artwork background changes with the artwork, through the same effect and clock. At rest, and when no transition leads, it is `PlayerBackgroundArtwork` itself. |
| `mlScene.immersiveArtwork(...)` | The expanded Immersive artwork layer, above the background and behind the controls. |
| `artworkTransition = mlScene.fullBleedSource(...)` | Classic and the Ander effects on the FULLSCREEN cover. |
| `mlBlend = rememberPlayerBlend(...)` around `platform.artworkCrossfade(...)`, `canvasLayers.landedSongId`, `canvasAlpha`, and in `CanvasLayers.updateCurrent` the `blendedOut` rule (T158) | A crossfade's end is held until the player shows the new song, so neither the cover nor the background colors fall back to the old song. A moving cover fades out through the crossfade over the still covers, and does not fade out a second time afterwards. |
| `mlScene.deckInsets(...)` | Immersive keeps the room of the hidden status bar. |
| `MetroLoopTopBar(...)` and `&& !mlScene.portrait` | MetroLoop top bar; Metrolist's is hidden in the MetroLoop layout. |
| `mlScene.swipe(...)` plus `slideEnabled`, `onSwipeNavigate`, `fill` | Classic and the Ander effects replace the pane slide. See the note below. |
| `.then(mlScene.cardModifier)`, `mlScene.artworkCard(...)`, `mlScene.cardPlaysCover` | Compact artwork card: bottom fade, song-change transition, hidden with Immersive. |
| `metroLoopTitleTransition(mlScene)` | H5 title slide and fade. |
| `ml.immersiveCapable` in the title `modifier`, `mlScene.titleBlurIn`, `titleStyle`, `titleWeight` | Title measurement for Immersive, blur-in, MetroLoop text styles. |
| `like = mlScene.like(isLiked, toggleDisplayedLike)` inside the `titleActions` call (T21) | The title-row heart while the top bar is not on screen (Immersive, or open lyrics). One tagged line; the call and the host rule (`metroLoopLikeHost`) live in `MetroLoopScene.kt`. |
| `mlScene.titleActions(...)`, `mlScene.codecBadge(...)`, `mlScene.controls(...)`, `mlScene.actionRow(...)`, `mlScene.menuActions(...)` | MetroLoop title-row menu, codec label, transport controls, action row and menu actions. |
| `hostDrawsStyles = rememberLyricsStyleHost()` on the `LyricsViewWithPosition` call, plus its import (T22, `// MetroLoop: lyrics style`) | Tells the lyrics hook this player hosts the fork styles (T131: any device but a TV). This is the upright player's call; the sideways and tablet ones are in the `PlayerLayout.kt` section. |

**One song change, one motion (T129).** `SongChangeStage` (remembered in `ml.scene(...)`) links the two: the artwork's transition leads and announces its change there, and the background (`MetroLoopLiveBackground`, `MistBackground`, `SongChangeBackgroundArtwork`) follows in `SongChangePanes` with the same progress and direction. The shaders take the whole background as their field (`uField`, `uOffset`), so the wave runs on from the cover into the background. Nobody leads in landscape, with lyrics open, with video or animated covers, in Metrolist style, or without song-change shaders (Android 12 and older, desktop, iOS; `changesWholeScreen`): there the background keeps its own color fade, and each full-screen pane its own scrim, as before T129. Metrolist's GRADIENT, ANIMATED_GRADIENT, SOLID and LIQUID backgrounds do not follow; they change as upstream has them.

`ArtworkSwipeBox` (top of the file) keeps about 14 tagged edits inside the gesture code: `slideEnabled` and `onSwipeNavigate` parameters, and the places that skip the pane slide. They cannot move without copying Metrolist's gesture code, so they stay.

Merge notes:

- `MetroLoopScene.swipe(...)` mirrors the condition of Metrolist's compact artwork card (`!usesFullscreenThumbnail && !usesCanvasThumbnail && !artworkBesideTitle && …`) through `artworkTransitionSlotAvailable`. The card's `else if` is upstream's own text, so a change to it upstream merges silently. When that condition changes, change `artworkTransitionSlotAvailable` to match.
- If upstream changes the arguments of a call that a hook wraps (`CrossfadeArtwork` on the card, the `MetroLoopLiveBackground` inputs, `MetroLoopPlayerControls`), the fix is in the hook file, not in PlayerScreen.

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/AppearanceSettingsRegistration.kt` (MetroLoop style, T39)

| Lines | Purpose |
|---|---|
| 400 | Calls `metroLoopStyleGroup(settings, host)` in the Appearance page, non-desktop block. Since T32 the lyrics style and its blur are not in it: they are on the Lyrics page (see `LyricsSettingsRegistration.kt`). |
| 401 | T39 (`// MetroLoop: T39`): calls `metroLoopHomeGroup(settings, host)` beside `metroLoopStyleGroup`; registers the "Home page" group on Android, release and test builds alike (T90); only its picks test row is test-only. |
| `disableAnimatedArtworkOnMobileData` switch (T36) | The description points at `metroloop_animated_artwork_mobile_data_desc` in `metroloop_strings.xml` instead of upstream's `disable_animated_artwork_on_mobile_data_desc`, which does not mention Canvas videos. One tagged line (`// MetroLoop: Canvas wording`); the title is upstream's. If a merge conflicts here, take upstream's block and re-apply the one line. The upstream string stays in `strings.xml`, unused by this switch. |

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/LyricsSettingsPreview.kt` (T32, lyrics style)

The preview at the top of the Lyrics page follows the chosen lyrics style. Seven tagged lines; the fork side is `ui/metroloop/lyrics/LyricsPreview.kt`.

| Lines | Purpose |
|---|---|
| 58–59 | Imports of `MetroLoopLyricsPreviewNote` and `metroLoopLyricsPreview`. |
| 187–188 | `@Suppress("ktlint")` and `val mlStyle = metroLoopLyricsPreview(...)`: the chosen style's content for the preview (Fluid, with the preview's lyrics and clock, or the playing song's), or null. The call is kept on one line on purpose (`@Suppress("ktlint")`), so a merge shows it as one line. Null for Metrolist, Kinetic, Timeline, unsynced lyrics and TVs. |
| 192 | `MetroLoopLyricsPreviewNote()` under the "Preview" label: one note when the preview cannot show the chosen style (Kinetic and Timeline fill the whole player; any style on a TV). Draws nothing otherwise. |
| 222–223 | A `when` branch before `else`: `mlStyle != null -> { mlStyle() }` (its closing brace is untagged), so Metrolist's `LyricsView` is not drawn while the style is. |

Merge note: the call passes the preview's own values by position (`useCurrentLyrics`, the lyrics, agents, `provider`, `timingOffsetMs`, `position`, `currentPosition`, `positionReader`, `isPlaying`, `previewPlaying`, `playbackSpeed`, `songId`, `isCasting`, `isBuffering`, `onSeek`, and a lambda that sets `seekPosition`). If upstream renames one, the call stops compiling; pass the new name. The `key(...)` list of the `else` branch is upstream's and was not changed. Do not turn the branch into an early `return@key` inside `else`: a non-local return out of that inline composable block fails dexing for Android (`$$$$$NON_LOCAL_RETURN$$$$$`).

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/LyricsSettingsRegistration.kt` (T22, lyrics style)

Line 66 (T32): `metroLoopLyricsGroup(settings, host)`, the first line of the Lyrics page, registers the "Lyrics" group with the lyrics style choice (`metroloopLyricsStyle`), "Blur unfocused lines" (`metroloopLyricsBlur`) and, only while Timeline is the style, "Timeline colours" (`metroloopTimelineColors`: Album art / App theme, key `metroloop_timeline_colors`, T33). They used to sit in Appearance > MetroLoop style; that group is gone from there, so there is one place, and the settings search (built from the registry) finds them here. The stored keys `metroloop_lyrics_style` and `metroloop_lyrics_blur` did not change. The function is in `MetroLoopSettingsRegistration.kt`; it registers nothing on desktop. `SettingsOrdering.kt` puts the group first.

Up to eight Metrolist rows are locked while a fork lyrics style is **ready** (its renderer has landed) and does not read them: six under Fluid, all eight under Kinetic and Timeline. The lock is **static**: the settings page has no song context, so it cannot know whether the style draws for the song on screen. Metrolist's own view still draws, and still reads these rows, for unsynced, placeholder and loading lyrics, landscape, tablets and the fullscreen sheet. The lock text says so (`isLyricsRowOverridden`, which takes the host's readiness set, so nothing locks while a style is still a stub). Each locked row has the same three tagged lines: a `val xLock = metroLoopRowLock(settings, host, MetroLoopOverriddenRow.LYRICS_…, <its own description>)` before the row, then `description = xLock.description` and `enabled = xLock.enabled` inside it. One import is tagged too. Find them with `git grep -n "MetroLoop: lyrics style" -- shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/LyricsSettingsRegistration.kt`. The lock text is "Not used by the <Style> lyrics style".

| Row id | `MetroLoopOverriddenRow` | Other readers of the value (why it is or is not lockable) |
|---|---|---|
| `lyricsPosition` | `LYRICS_TEXT_POSITION` | `LyricsView`; `LyricsShareDialog` (opened only from the view's selection); the default alignment of `ActiveLyricsLineContent`, which every caller overrides with `activeLyricsTextPosition`. |
| `respectAgentPositioning` | `LYRICS_AGENT_POSITIONING` | `LyricsView` (`assignLineAlignments`); the desktop player menu (desktop has no lock). Live under Fluid. |
| `lyricsAutoScroll` | `LYRICS_AUTO_SCROLL` | `LyricsView` only. Live under Fluid. |
| `lyricsAlwaysShowBackgroundLines` | `LYRICS_BACKGROUND_LINES` | `LyricsView` / `InlineLyricsLine` only. |
| `lyricsLineSpacing` | `LYRICS_LINE_SPACING` | `InlineLyricsLine` only. |
| `lyricsActiveByRealTiming` | `LYRICS_REAL_TIMING` | `LyricsView` only. |
| `lyricsProgressiveBlur` | `LYRICS_PROGRESSIVE_BLUR` | `LyricsView` only. |
| `lyricsPlusLighter` | `LYRICS_PLUS_LIGHTER` | `LyricsView` only. |
| `lyricsAnimation` (never locked) | none | `ActiveLyricsLineContent` (the one-line caption in `PlayerLayout.kt` and `FullscreenPlayer.kt`) and the caption's clock (`rememberCaptionLyricsPositionState`). |
| `lyricsColor` (never locked) | none | `resolveLyricsTextColor`: the caption and `LyricsContrastScrim`. |
| `activeLyricsPosition` (never locked) | none | The caption, in `PlayerLayout.kt`, `FullscreenPlayer.kt` and the desktop player. |

If upstream adds a reader of a locked value outside `LyricsView` (a new caption, a widget), unlock that row. The stored Metrolist values are never written by a lock.

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/PlaybackSettingsRegistration.kt` (Between songs)

| Lines | Purpose |
|---|---|
| 27 | Imports `metroLoopMixesBetweenSongs`. |
| 281 | One call, `metroLoopBetweenSongsRow(settings, host)`, in place of Metrolist's `crossfadeEnabled` switch (that switch block is deleted here; the function re-emits it unchanged on desktop and iOS). |
| 295–297 | Crossfade length: disabled under Automix, with the note "Automix picks the length of each transition." (Automix's planner never reads `crossfadeDuration`). |
| 307 | Gapless (same album): enabled for crossfade or Automix. |

Phase B: `metroLoopBetweenSongsRow` (in `MetroLoopSettingsRegistration.kt`) adds a "Match tempo" switch (`metroloopMatchTempo`) right under the choice, only on Android and only while Automix is the selected choice (`metroLoopShowsMatchTempo`). It is off by default and sits in the Between songs group, so `PlaybackSettingsRegistration.kt` needs no change.

Merge notes: the function and the choice are in `MetroLoopSettingsRegistration.kt`; the row keeps the id `crossfadeEnabled`. If upstream changes the switch's text or behaviour, copy the change into the non-Android branch of `metroLoopBetweenSongsRow`. The Between songs choice used to sit in Appearance > MetroLoop style; that group, its order entry and its string are gone.

### `shared/src/commonMain/kotlin/com/metrolist/shared/ui/settings/SettingsOrdering.kt` (MetroLoop style, T32, T39)

| Lines | Purpose |
|---|---|
| 11–17 | Appearance: the MetroLoop style groups (`metroloopStyle`, `metroloopLayout`, `metroloopBackground`, `metroloopMotion`, `metroloopProgressBar`) and `"metroloopHome"` (`// MetroLoop: T39`, debug Android only) right after `theme`. |
| 31 | Lyrics: `"metroloopLyrics"` first in the page's order, so the lyrics style sits right under the preview (T32, tagged). |

### `shared/src/commonMain/kotlin/com/metrolist/shared/viewmodels/PlayerViewModel.kt` (song-change transition)

| Lines | Purpose |
|---|---|
| 74 | Imports `ManualSkipSignal`. |
| 1154, 1159 | Marks next and previous as manual skips, so the transition does not treat them as a track end. |

### Song marks (T39)

| File | Purpose (`// MetroLoop: T39`) |
|---|---|
| `shared/.../ui/components/Badges.kt`, `ui/menu/SheetMediaMenu.kt`, `ui/screens/ArtistScreen.kt`, `androidApp/.../ui/components/HomeScreenItems.kt` | The heart, library, download and explicit icons take `songBadgeTint(...)` instead of `Color.Unspecified`. It is unspecified while no home style is active and in the player, so both are unchanged. |
| `shared/.../ui/components/SpeedDialGrid.kt` | The marks on a speed dial tile sit on artwork, so they are drawn with `LocalHomeLook` set to null and keep their light colours. |
| `shared/.../ui/components/Badges.kt`, `SpeedDialGrid.kt` (`// MetroLoop: T140`) | `ExplicitBadge` is tinted with the caller's color, else `songBadgeTint()`, else the text color around it. The speed dial tile provides white, because its badge sits on artwork. |
| `shared/.../ui/player/PlayerScreen.kt`, `ui/menu/LyricsMenu.kt`, `ui/menu/SheetMediaMenu.kt`, `androidApp/.../ui/menu/PlayerMenu.kt` (`// MetroLoop: T140`) | On the upright Ander player with lyrics open, the lyrics options are a "Lyrics" section of the player menu (`ui/metroloop/player/LyricsInPlayerMenu.kt`): the player provides `LyricsMenu` drawn embedded, and both player menus show it under their header. Whether it is there is decided when the menu opens. On Android the AI translation switch shows only the per-track choice, and the AI rows are left out while AI translation is off (`AndroidPlayerPlatform.kt`). |

### `androidApp/src/main/kotlin/com/metrolist/android/playback/`: `AndroidPlaybackPlayer.kt`, `AudioPositionDiagnostics.kt`, `SilenceSkippingSupport.kt`, `TimestampAudioOutput.kt` (Automix B4)

All tagged `// MetroLoop: Automix B4`; all read-only additions, nothing upstream computes changed.

| Hook | Purpose |
|---|---|
| `AndroidPlaybackPlayer`: `AutomixPositionSources`, `automixPositionSources()` with a default | The interface call, and `AutomixPositionSources` as a type alias of the shared `PositionSources` (B4 fix round: the trust test and the engine step that read it are shared and tested). The default reports everything unknown: the nudge does not trust it (it stays off and the slow lock runs as in B3), so other players (fakes, tests) need nothing. |
| `TimestampAudioOutput.positionSource` | Set in `getPositionUs()`: `timestamp` when the AudioTrack timestamp clock gave the position, `fallback` when Media3's own position was used, `paused` while not playing. The position returned is unchanged. |
| `AudioPositionDiagnostics`: `ActiveOutput.timestampOutput`, `positionSource`, `outputLatencyMs`, `routeType` | The timestamp output is kept next to the wrapped one so its source can be read; the latency is the hidden `AudioTrack.getLatency()` the diagnostics already call (null when blocked). |
| `SilenceSkippingSupport.positionSource`, `outputLatencyMs`, `outputRouteType` | Pass-throughs to the player's own `AudioPositionDiagnostics` (each player has its own, built by `createPlayer`). |

### Skip-latency log and the cellular warm-up (T81)

New fork-owned files: `androidApp/.../playback/SkipLatencyLog.kt` and the tests `SkipLatencyRecorderTest`, `NextStreamWarmTest`. Debug builds only; release builds record nothing. Hooks in upstream files (each `// MetroLoop: T81`):

| File | Hook |
|---|---|
| `ExoPlaybackPlayer.kt` | `request()` begins a `REQUEST` record (and reads whether a preload was ready, in flight or not started, before `cancelNextInternal()`; a second player still opening counts as in flight); `swapToPreloaded` ends with a `PROMOTE` record; `onIsPlayingChanged(true)` reports the first audio; `stop()` closes an open record; the playlist-promotion branch of `cancelNextInternal` notes an auto-advance. |
| `MusicService.kt` | `onDestroy` puts the preload probe back to its default; `playQueueRequest` marks resolve start/end, prepare start and prepared; `handlePlaybackCompletion` notes auto-advance; `AutomotiveSessionCallback.onPlayerCommandRequest` (the existing override; still returns the super result) notes, only once the command is accepted, who asked for a skip: the car (`isAutoCompanionController`), the notification (`isMediaNotificationController`) or another controller; `ITEM_CHANGE_COMMANDS`. |
| `PlayerConnection.kt` | `skipToNextInternal` and `skipToPreviousInternal` note the app's own button (`ui`) or a skip from another device (`remote`). |
| `AndroidQueueTransitions.kt` | `observe` sets the preload probe (`SkipLatencyLog.setPreloadProbe`, debug builds only); the mix-end swap notes `automix` or `crossfade`; a new collector over `nextStreamWarmTargets` and `warmNextStream`, which skips a track that plays from a download or the audio cache. |
| `AndroidPlaybackPolicies.kt`, `NextTrackPreloadTrigger.kt` | `NEXT_STREAM_WARM_DELAY_MS`, `shouldWarmNextStream`, `nextStreamWarmTargets`, `warmNextStreamFor`. |
| `automix/AutomixFileLog.kt` | `AutomixFileLogTree.COPIED_TAGS` adds `SkipLatency` (T81), so the lines land in `files/automix-log/automix.log`; T86 adds `MetroLoopWeb` for the web-move timing lines (`HomePicks.goTo`). |

One line per item change, tag `SkipLatency`: `item=<n> cause=<ui|car|notification|external|remote|auto-advance|automix|crossfade|other> path=<promote|request> preloaded=<ready|in-flight|none> net=<cellular|wifi-or-other|offline> reqPosMs= resolveStartMs= resolveEndMs= prepareStartMs= preparedMs= firstAudioMs= firstAudioPosMs= end=<playing|superseded|ended>`. Times are milliseconds after the command (a skip's own button press, or the change itself when nothing asked for it); `-` means the step did not happen. `item` is a per-process counter: no titles, artists or video IDs. `net=wifi-or-other` because the app only knows cellular or not. A `warm-up` line (`next stream warm-up outcome=<SKIPPED_ON_DEVICE|SKIPPED_COUNTERPART_ON_DEVICE|LOOKED_UP_FOUND|LOOKED_UP_NOT_FOUND> ms=`) is written when the cellular look-ahead finishes.

Cellular warm-up: 1.0 s into a track, on cellular only, `warmNextStream` does nothing when the track plays from a download or the audio cache (`getCachedPlaybackResource(touch = false)`); otherwise it picks the same song the preload will (`resolveAndroidAudioTrackSelection`, so a video's audio twin) and calls the same `fetchPlaybackResource` the preload and a skip use, and drops the result. `DefaultStreamResolver` keeps it (cache and one lookup in flight at a time), so a skip before the full preload (1.5 s in since T128, then resolve and prepare) finds the address ready. It loads no audio.

### T108 and T109: Library and Search in Mural and Slate

Everything here does nothing while neither style is on (`libraryLook()` is null). The pages themselves are fork-only files in `ui/metroloop/library/` and `ui/metroloop/explore/`, plus `LibraryParts.kt` and `ExploreRoute.kt` in androidApp.

| File | Hook | What it does |
|---|---|---|
| `shared/.../ui/screens/LibraryContent.kt` | `// MetroLoop: T108` | Wraps the page in `LibraryFrame`; title, filters, second row and sort row as the grid's first items; side margins, gaps and three columns (more on a wide window, T133); Slate's sheet behind the grid, starting at the item after the header; `LibraryCell` for each item; the automatic lists leave the grid and stand in the second row. |
| `shared/.../ui/components/LibraryItemContainer.kt` | `// MetroLoop: T108` | The cell's touch shape and inset. |
| `shared/.../ui/components/MediaHeaderActions.kt` | `// MetroLoop: T108` | The compact search field takes the page's shape and colour. |
| `androidApp/.../ui/screens/LibraryScreen.kt` | `// MetroLoop: T108` | Page background, top padding without a top bar, the buttons beside the title, no floating plus, the podcast side under the same title. |
| `androidApp/.../ui/screens/PodcastLibraryScreen.kt` | `// MetroLoop: T108` | `topPadding` and `header` parameters; row colour, shape and margins; Slate's sheet. |
| `androidApp/.../ui/MetrolistApp.kt` | `// MetroLoop: T49, T59, T108` | No top bar on Library in the two styles. |
| `androidApp/.../ui/screens/SearchScreen.kt` | `// MetroLoop: T109` | `showsExplore`: until the box is tapped the tab shows `ExploreRoute`, the keyboard stays down and the recognition button is hidden. Back from typing or results returns there. The long-press menu chooser moved into `showItemMenu` so both pages use it. |

### T130: "Add a song" in the playlist's Shuffle / Play all row

On a playlist the user can edit, a round "+" ends the Shuffle / Play all row (in the single-pane layout, directly over
the search button), and the floating
"Add a song" button shows only while that row is off screen. The button and the on-screen rule are in the fork-only
`ui/metroloop/library/PlaylistAddSong.kt`.

| File | Hook | What it does |
|---|---|---|
| `shared/.../ui/components/PlaylistHeaderActions.kt` | `// MetroLoop: T130` | Optional `modifier` and `onAddSong`; the "+" is the row's last item. |
| `shared/.../ui/screens/PlaylistContent.kt` | `// MetroLoop: T130` | Passes both to the header row (one- and two-pane), measures the row and the area below the back bar, takes the content padding off it, and hides the floating button while the row shows. |

### T136: "Your year so far"

Metrolist's Wrapped, drawn as Ander's own pages on Mural and Slate. Everything here does nothing while neither style is on
(`LocalHomeLook` is null) or in the desktop layout, so Metrolist's Wrapped stays as it is there. The statistics,
the listening age and the soundtrack are still Metrolist's; the pages, the rules (dates, card, playlist,
timing) and the Home card are fork-only files in `ui/metroloop/recap/`, plus `RecapCardHost.kt` in androidApp. The card shares
`wrappedCardDismissedYear` with Metrolist's own December card; only a swipe puts Ander's away.

The recap says "so far" only before December; from December 1 to January 1 it is "Your year" (`tellsWholeYear`).

The soundtrack plays by default (the owner's decision, 2026-12-23; it used to wait for a tap). `RecapMusic` starts it once, when
the story is in front. It stays silent, with no message, during a call (`isPhoneBusy`), when nothing can be played within ten
seconds, or when the user played something meanwhile. A failure is told only after a tap. The button pauses and resumes. Leaving
the story or the app ends the soundtrack (T148: it goes on after a trip to an artist, an album or the playlist), and the user's own playback goes on if it was playing and nothing else was played. Only
a trip to share a picture is different: the soundtrack holds its place and its files, and goes on when the story is back in front
(`RecapMusic.whileSharing`, `back`). The opening song plays as soon as it is there, also when the story has moved on by then; when
a page's own song cannot be fetched, another one plays.

The story stays upright while it is open (the owner's decision, 2026-12-23): `RecapStaysUpright` in androidApp locks the screen and
puts back what was asked for before. Android ignores the lock on large screens.

Every page has Share in its header, and the last page has it as a button too. The page is drawn once more, unseen and without its
buttons, into a 1080 x 1920 picture (`RecapShare.kt`) that goes to the share sheet through Metrolist's `onExport`.

| File | Hook | What it does |
|---|---|---|
| `shared/.../ui/wrapped/WrappedScreen.kt` | `// MetroLoop: T136` | With a Home look the soundtrack is started by `RecapMusic` instead of here (see below); the loading, empty and failed states draw `RecapNotice` (with a back button); the report draws `AnderRecap` and returns before Metrolist's pager. The report stands in `FreshEachOpening`, so opening the story again starts at page one (the navigator keeps a closed page's state for its forward history); `Navigator.navigate` reports each opening to `RecapOpenings` (`// MetroLoop: T136` in `NavigationState.kt`). The pager counts `recapPageCount`, which `RecapPages` sets together with its pages, because a chapter can still come late (listening age, see T148) and a count that runs ahead of the pages crashes the pager. "Time played" is left out under one minute. Each page plays the song whose cover it shows (`recapChapterSongs`, from Metrolist's picks). `ListeningAgeData`, `playedDays`, `longestStreak` and `wrappedChapterSongs` are internal instead of private. |
| `shared/.../ui/wrapped/WrappedSoundtrack.kt`, `WrappedAudioPlayer.{android,desktop,ios}.kt` | `// MetroLoop: T136` | `pause()` and `resume()` hold the session: the song keeps its place and the user's own playback stays paused until the story closes. `toggle(mayStart)` asks again after the opening download, before the user's playback is touched. The library and player can be handed in, for tests. `onLeave`, `gaveUp` and `anySongFirst` carry the rules above. Metrolist's own Wrapped uses none of it. |
| `shared/.../ui/screens/StatisticsScreen.kt` | `// MetroLoop: T136` | With a Home look the Wrapped button shows all year and says "Your year so far" ("Your year" from December on, or once the title has collapsed). |
| `androidApp/.../ui/screens/settings/StatsScreen.kt` | `// MetroLoop: T136` | `RecapStaysUpright()` in `AndroidWrappedScreen`; does nothing on Metrolist's look or a TV. |
| `androidApp/.../ui/MetrolistApp.kt` | `// MetroLoop: T136` | While a page asks for the full screen (`LocalImmersiveContent`: the recap, the artist photo viewer) Ander's bottom bar, its blurred backdrop and the Home button beside the back arrow are not drawn. Metrolist already hid only the mini player. |
| `androidApp/.../ui/player/AndroidPlayerPlatform.kt` | `// MetroLoop: T136` | The player frees the screen's orientation only when it had locked it itself (`holdSideways`), so a song started inside the story leaves it upright. |
| `androidApp/.../ui/metroloop/HomeARoute.kt`, `HomeBRoute.kt` | `// MetroLoop: T136` | Hand December's card to the page; a tap opens `Screen.Wrapped`. |

### T139: four more recap pages, podcasts apart, beat-aware music

Month by month, New finds, Top podcasts and Listening personality, on both looks. The pages follow Ander's own `RecapChapter`, not
`WrappedChapter`, so Metrolist's Wrapped keeps its pages and its numbers. A page without enough data is left out (`recapChapters`).

`recapData` (`RecapData.kt`) reads what Wrapped does not: the months, artists heard for the first time (only with 50 plays or more
that start 90 days or more before the year), podcasts, hours and sessions. In the recap an episode counts only on the podcasts'
page. An episode is a song marked as one that also names a show; a music video from a watch-later list is marked too, but is music.

A personality type is an entry in a year's set in `RecapPersonality.kt` plus its strings. To add a year's set, add it to
`RECAP_TYPE_SETS`; a year without one uses the latest before it. Only a new kind of number needs code (`RecapSignal`).

For tuning the types, a debug build logs the numbers behind the page while the recap is open (`RecapTuning.kt`): every type's raw
numbers and score, the types shown, how far the history goes back, plays and hours. It never logs a name, and a release build logs
nothing. Release years that only YouTube knows come in late, so the last block is the final one: `adb logcat -d -s RecapTuning`.

Each page plays the song whose cover it shows, or one by the artist or from the album it shows; the podcasts' page keeps the song
before it. Songs change with one blend, `BLEND_MS` in `RecapBlend.kt`, as soon as the page turn is decided (T148). On Android the next song also starts at a strong point, on a beat of the song that
plays, once both have been analyzed (`RecapBlend`, `RecapAnalyzer`, with Automix's analysis but not its setting). Desktop and
iPhone have the plain blend.

| File | Marker | What it does |
|---|---|---|
| `shared/.../db/HistoryStats.kt` | `// MetroLoop: T139` | `HistoryKind` keeps music and podcasts apart; the default counts everything, as before. Some readers are internal instead of private. |
| `shared/.../ui/wrapped/WrappedScreen.kt` | `// MetroLoop: T139` | With a Home look it loads `recapData` and takes pages and songs from `RecapStory`. |
| `shared/.../ui/wrapped/WrappedSoundtrack.kt`, `WrappedAudioPlayer.android.kt` | `// MetroLoop: T139` | `blend` (null: Metrolist's crossfade), `songLimit` (12 unless the recap raises it), `startAt()` and `positionMs()`. An interrupted blend goes on from the louder song, and a pause holds a change that has begun. |
| `androidApp/.../App.kt` | `// MetroLoop: T139` | Installs `RecapAnalyzer`. |

### T145: a song keeps its place in the recap, and an artist's page plays their own song

While the story is open, a song that was heard before goes on where it stopped (`keepsPlaces` in `WrappedSoundtrack`): on the last
beat before that when its beats are known. One that played to its end starts again at its usual place. Two pages in a row with the
same song are one song that goes on. A song that was never heard has no place: it was turned past while the music was paused, or
still waited for its beat. The places outlast `stop()`, so they are still there when the user comes back to the open story from
another app or starts the music again. They belong to one soundtrack, and `rememberWrappedSoundtrack` makes a new one for each
opening, for another year and for Metrolist's Wrapped (`story`). Android only: the players on desktop and iPhone cannot start a song
in the middle (`startAt`).

The top artist's, the second artist's and the finds' page take their song from `songBy` in `RecapStory.kt`: the artist's own songs before
those they are only a guest on, the most heard first, and not the top song or the page before's while there is another. An artist is
found by every id the library has for a song (`RecapData.credits`), then by name: a `SongItem` has no id for an artist that is stored
as local or that the song's last play names differently, and the page then fell back to the year's top song. A song marked as
unavailable is taken only when the artist has no other.

| File | Marker | What it does |
|---|---|---|
| `shared/.../ui/wrapped/WrappedSoundtrack.kt` | `// MetroLoop: T145` | `keepsPlaces` (off in Metrolist's Wrapped), `SoundtrackBlend.resumeMs`, and `story` in `rememberWrappedSoundtrack`. |
| `shared/.../ui/wrapped/WrappedScreen.kt` | `// MetroLoop: T145` | Hands the recap's year to `rememberWrappedSoundtrack`. |

### T137: Ander in Android Auto

Four tabs: Your Mix, Liked, Podcasts, Library; Three for today is the first thing in Library. The tab order, the Library
order, the cover hints and the button order are pure functions in the fork-only `playback/AnderCarLibrary.kt`, tested by
`AnderCarLibraryTest`. With Metrolist's own Home the first tab is that Home; with podcasts hidden there is no Podcasts tab.

Your Mix and Three for today come from the `HomePicks` the phone's Home uses, through `HomePicks.carPicks()` (fork-only
`home/picks/CarPicks.kt`). It never asks the network. `HomePicks` sets the car's lists wherever it publishes the phone's, so
the saved text is read at most once, and `carUpdates` speaks up only when those lists change. `SavedPicks.previousMix` and
`previousToday` keep the day before until the new day's own answers are in; offline the car shows exactly what the phone
shows, and `notToday` also drops the day before's pick of that kind. A connecting car, or opening either folder, starts one
`HomePicks.refresh()` in the background, at most every ten minutes; looking up one album or artist does not. `observePicks`
tells the car about changes and runs only while `CarBrowsers` knows of a car or of the app's own car screens.

| File | Hook | What it does |
|---|---|---|
| `androidApp/.../playback/AutomotiveMediaLibrary.kt` | `// MetroLoop: T137` | The IDs `YOUR_MIX` and `THREE_FOR_TODAY`; `rootChildren` and `libraryChildren` put upstream's `allRootChildren` folders in Ander's order; `anderFolder` gives the five Ander folders their name, tab icon and cover hints, also inside `allRootChildren`, so upstream's "Liked songs" is never built; `item` answers nothing for a tab that is switched off; `todayPick`; an album or artist from Three for today is read online though it is not in the library. `rootChildren` lost `browsableOnly`: the tabs are always folders. |
| `androidApp/.../playback/MusicService.kt` | `// MetroLoop: T137` | `onGetLibraryRoot` starts the refresh and `carPicksWatch`, and answers with `anderCarRootParams`: Media3 sends the car the extras of the result's params, not those of the root item, so upstream's cover hint never arrived. `createMediaButtonPreferences` uses `mediaButtonOrder`: Like, Start radio, then the rest while `carConnected`; upstream's order otherwise. `radioButtonSlots` and `repeatButtonSlots` say the same to clients that go by slot. The phone's notification follows while a car is connected: Android Auto and the notification read the same platform session, and Media3 fills that only from the shared list, so `setMediaButtonPreferences(controller, ...)` cannot reach the car alone. `carBrowsers` stops `carPicksWatch`. |
| `androidApp/src/main/AndroidManifest.xml`, `androidApp/.../car/MetrolistCarAppService.kt` | `// MetroLoop: T137` | "Driver-focused car screens" (beta) start off. They replace the tabs with one long page. The setting still turns them on. |
| `androidApp/.../car/CarScreens.kt` | `// MetroLoop: T137` | When those screens are on: Your Mix is the first preview, and the four Ander folders are one grid of covers in their own order. `gridItem` draws the app's own icons (`carResourceId`) for the tabs and Shuffle. |
| `androidApp/src/main/res/drawable/ic_car_*.xml` | New: `your_mix`, `liked`, `podcasts`, `library`, `three_for_today` | Tab icons. Android Auto needs them as Android resources. |

### T143: the playing song's line in the recap

While the recap's music plays or is paused (T148), a line at the bottom of every page names the song (`RecapNowPlaying.kt`); the pages get a little
smaller to make room (`aboveLine`), and the shared picture never has it. A tap opens the app's own `SongMenu`
(`RecapSongMenuHost.kt` in androidApp). The story and its music wait until the menu, or the list of playlists after it, is closed.
Under a share sheet opened from the menu they wait until the user is back. Play and Start radio leave the story; an artist or album
opens over it, the recap's music stops and the user's own goes on until they are back (`RecapMenuStory`, T148). Save as playlist takes the year's first 50 songs and every
song the story plays.

| File | Marker | What it does |
|---|---|---|
| `shared/.../ui/wrapped/WrappedScreen.kt` | `// MetroLoop: T143` | `songMenu` opens the app's menu; the default opens nothing. |
| `shared/.../ui/wrapped/WrappedSoundtrack.kt` | `// MetroLoop: T143` | `playingSong` is the louder song during a blend, not the one that was loaded last. With `queueMayGrow` the user's paused place is their song's entry, whatever its number, so songs can be added to the queue; `addToQueue` also lets their player load the first song of an empty queue. |
| `androidApp/.../ui/screens/settings/StatsScreen.kt` | `// MetroLoop: T143` | Hands `rememberRecapSongMenu` to the story. |

### T148: a smoother recap

- **One set of numbers per opening** (`RecapVisit.kt`). The story opens when YouTube's sync and Last.fm are in, at the latest after 3
  seconds, and then stands still, also over a trip to an artist: the visit lives outside the screen, which the navigator takes down.
  Last.fm plays that come later are kept in memory for the next opening. Release years on the phone are read before the story opens
  (`ReleaseYears.kt`, moved out of `WrappedScreen.kt` and shared by both looks). A listening age or personality that needs YouTube's
  years may still come in just before the last page, if the story has not got that far.
- **Music.** The first page waits up to 8 seconds for its song; not when music cannot start. A blend lasts 2 seconds (the owner's
  ears, 2026-12-25). Before a page turns by itself it starts about half of that earlier (`RECAP_EARLY_MS`, `turnsEarly`), on a beat at
  0.7 to 1.3 seconds before the turn, so both pages have about as much of it. What is left of the page counts, so holding or reading
  moves it too; a blend that has begun is finished, and the page follows. After a tap or a swipe it starts at once, or on a beat that is
  at most 0.4 seconds away (`BEAT_WAIT_MS`). Analysis that is already saved is looked up first, for at
  most 0.3 seconds. The last page's song plays to its end, fades out and rests; it does not repeat. The button on the top song's cover
  pauses the story's music while that plays the song, and lets it go on while it is paused on it. During a call nothing starts by itself. Albums choose their song by the artists' rules (T145).
- **Page times** are in `recapPageMs`: 8, 12 or 14 seconds. With animations off or TalkBack on, only the user turns pages. The
  bar of a page that slides in stays empty until its own time starts. TalkBack reads
  "Page 4 of 15" at the bars and has actions for the next and the previous page.
- **Screen on** (`recapStaysAwake`, `RecapStaysAwake` in androidApp) while the story plays; not in the background, and not once the last
  page and its song are done.
- **Watch again** stands where Share is on the other pages, on the last page only (the owner's decision, 2026-12-25). It goes to the
  first page and starts the music over, also when that was paused or had ended; no song keeps its place. During a call the story runs
  without music. The last page is shared with its own button.
- **Playlist.** Once saved, the button opens it. A "so far" playlist is offered an update in December: missing songs go to its end and it
  gets the year's name. Nothing is removed or moved, a name the user gave stays, and a playlist linked to YouTube is left alone.

| File | Marker | What it does |
|---|---|---|
| `shared/.../ui/wrapped/WrappedScreen.kt` | `// MetroLoop: T148` | Takes the story from the visit, tells the soundtrack the page the story is on its way to, and has `keepAwake` and `openPlaylist`. The release-year lookup is in `ReleaseYears.kt`; three helpers are internal instead of private. |
| `shared/.../ui/wrapped/ReleaseYears.kt` | New | Metrolist's own release-year lookup, moved out of `WrappedScreen.kt` in two halves: `localReleaseYears` (the phone) and `withFetched` (YouTube). |
| `shared/.../ui/wrapped/WrappedSoundtrack.kt`, `WrappedAudioPlayer.android.kt` | `// MetroLoop: T148` | `places` can be handed in; `restsAtEnd` with `rested` and `mayWake`, `startOver()`, `turnsEarly`, `clock` (for tests), `pageSong`, `SoundtrackBlend.lookUp` and `durationMs()`. All off in Metrolist's Wrapped. |
| `androidApp/.../ui/screens/settings/StatsScreen.kt` | `// MetroLoop: T148` | Keeps the screen on and opens the playlist. |

### T134: the Ander player on a phone held sideways (upstream hooks)

A phone held sideways keeps the Ander player inside Metrolist's two-column `LandscapePlayerContent`: controls, action row, heart,
codec, song-change transitions, live background and Immersive. While the queue is open beside the player, `TabletPlayerContent`
gets the same deck. The rules and the button sizes are in the fork-only `ui/metroloop/layout/MetroLoopSidewaysPlan.kt`, the drawing
in `ui/metroloop/player/MetroLoopSideways.kt`.

**Moving the heart or the codec:** change `SidewaysLike` (`TITLE_ROW` or `ACTION_ROW`) or `SidewaysCodec` (`SEEK_BAR` or
`UNDER_ARTIST`) at the top of `MetroLoopSidewaysPlan.kt`. Nothing else needs to change.

| File | Hook | What it does |
|---|---|---|
| `shared/.../ui/player/PlayerScreen.kt` | `// MetroLoop: T134` | `mlSideways = mlScene.rememberSideways(...)` after `mlScene`, passed to both two-column layouts; null on tablets, TVs and in one column. `queueProgress` on `mlScene.immersiveArtwork(...)`: the full-bleed art leaves while the queue comes in. `landscapeOverlayControls` is on for the Ander layout whatever the player type. |
| `shared/.../ui/player/PlayerLayout.kt` | `// MetroLoop: T134` | One defaulted `mlSideways` parameter on `LandscapePlayerContent` and `TabletPlayerContent`. Inside: the insets, the swipe rule, the cover (`Cover`), the title actions, `progressColor` and `Codec` (in `PlayerProgressSlider`'s `betweenTimes`), the controls and the action row. Each is an extra first branch; Metrolist's own branches are unchanged behind it. |

Rules:

- **Which windows:** a phone (smallest width under 600 dp, not a TV) with a window wider than tall, at least 600 dp wide and 320 dp
  tall, Metrolist's own two-column rule (`playerLayoutMode`). A shorter or narrower sideways window (split screen) keeps one column
  with Metrolist's controls, as T131 decided. Tablets, desk mode and TV are unchanged.
- **Layout option off:** the Metrolist layout keeps its own sideways controls, but the chosen song-change transition plays on the cover.
- **Player menu:** always the last button of the action row, so it does not move when the lyrics open. Cast stands before it; the
  audio/video switch is in the menu.
- **Immersive:** `sidewaysArtWidthPx` makes the art as tall as the window and, since T147, as wide as it is tall, from the window's edge
  (under a cutout). A square cover is shown whole, sharp to three quarters of its width, and fades toward the deck. Right to left it is
  mirrored. The outer fade is on the whole layer, so a cover sliding in on a song change never shows its edge beside the title. Over Mist
  it uses the ordinary fade, because Mist's melt follows the upright art.
- **Queue open:** the deck puts a small cover beside the title (`MetroLoopSideways.BesideQueue`, an early branch in
  `TabletPlayerContent`), because Metrolist's 160 dp cover above the title leaves a sideways phone no room for the seek bar and the
  controls. With the lyrics or a video open there it keeps Metrolist's scrolling column. The small cover takes no swipes or taps.
- **Cutouts:** both columns keep clear of cutouts and bars on every side (`safeDrawing`, as before); only the full-bleed art and the
  background run under them.
- **Mini player (Android):** in a window at least 600 dp wide and under 480 dp tall on a touch screen, the mini player (any style) is a
  card at the bottom end, 45% of the window wide (360 to 480 dp; with Mural or Slate on a sideways phone T138's width), at its usual height. The rules are in the fork-only
  `ui/metroloop/layout/MiniPlayerDock.kt`; `MetrolistApp.kt` places it with `miniPlayerPlace` (which also holds upstream's rail offset)
  and starts the opening bloom at the card. Pages keep the bottom room to scroll past it; the left Settings pane
  (`SharedSettingsScreen.kt`, `paneBottomInset`) drops it when the card ends beside the pane. A playlist's two panes (`PlaylistContent.kt`)
  run on beside and under the card instead of stopping above it. Upright phones, full-screen tablets, TV
  and desk mode keep the full bar.
- **Not changed:** the full-screen lyrics and the moving Canvas cover keep Metrolist's own overlay controls sideways.

Merge note: a new control in Metrolist's `LandscapePlayerContent` shows up in the Ander deck only if it is added to `MetroLoopSideways`.

### T147: bigger sideways deck, Next line and resting poster (upstream hooks)

| File | Hook | What it does |
|---|---|---|
| `shared/.../ui/player/PlayerLayout.kt` | `// MetroLoop: T147` | `LandscapePlayerContent`: `titleStyle`, `artistStyle` and `timeStyle` give the bigger words, null keeps Metrolist's. The deck's column alone moves down by the bottom padding while there is room for the Next line; the cover and the lyrics stay. `LandscapePlayerContent` and `TabletPlayerContent` pass `contentColor` to `deck.ActionRow`. |
| `shared/.../ui/player/PlayerScreen.kt` | `// MetroLoop: T147` | `mlScene.RunResting(...)` runs the wait; `restingWatch` on the root box sees every touch and key; `controlsAlpha()` in the content's layer; `mlSideways?.RestingPoster(...)` above the content and under the sheets and menus. A new menu or sheet of the player belongs in `menuOpen`. `rememberSideways` no longer takes `statusBarTopPadding`. |
| `shared/.../ui/player/PlayerPlatform.kt`, `androidApp/.../AndroidPlayerPlatform.kt` | `// MetroLoop: T147` | `needsSteadyControls()`: a screen reader, or on Android any enabled accessibility tool (`SteadyControls.kt`). Before Android 12 a service does not say whether it is a tool, so any service counts, a password manager too. |
| `shared/.../ui/components/PlayerArtworkPrefetch.kt` | `// MetroLoop: T147` | `nextQueueIndex` is `internal` instead of `private`: the Next line names the song the queue itself would play. |
| `shared/.../settings/Settings.kt` | `// MetroLoop: T147` | `metroLoopRestingPoster`, on by default, outside the presets. |

Rules:

- **Sizes:** `sidewaysFullDeckSizes` uses the bigger sizes only where the whole deck fits the window's height that way
  (`sidewaysDeckHeight`, which follows the font size) and the pane is at least 320 dp wide. Everything else, and the deck beside the open
  queue, keeps T134's sizes.
- **Next line:** in the room that is left, 40 dp at most; Compose lets it answer to 48 dp. The room is kept while nothing follows, so the buttons do not move. Hidden for
  a Listen Together guest, while one song repeats, after the last song, and while the rest of a radio is not loaded (`nextUp`).
  After a restart the player's own queue is empty until opening the full player has loaded it; for that short time the line reads the
  saved queue (`withSavedQueue`).
- **Status bar:** with Immersive it stays hidden sideways with the lyrics open too (`hidesStatusBarOnly` in the fork's `MetroLoopPlayer.kt`), so
  opening them does not make the deck smaller. The deck keeps clear of the bar only while the system shows it (`safeDrawing`): it moves up
  as the bar leaves after the player opens, and stays below the bar in a split screen.
- **What wakes the poster:** a touch, the mouse wheel and every key that reaches the app, except the volume keys: at a desk the volume is
  changed without wanting the buttons back. The touch or key that wakes it presses nothing, up to its release. A swipe that shows the
  status bar for a moment belongs to the system and does not wake it either.
- **Resting poster:** `restingAllowed` lists every reason not to show it. See "Resting poster" in design-language.md.

### T92: no Metrolist crash reporting or support prompt on Android

Android builds never start Sentry, carry no Metrolist Sentry address, and never show Metrolist's support prompt.
`isCrashReportingAvailable()` is false on Android, which hides onboarding's crash-report page (its step count is
`pages.size`, so it stays right) and Settings > Privacy's crash-report row. The stored `sentryEnabled` key is kept so
old backups still restore; a stored `true` has no effect. Desktop and iOS are untouched and still send when opted in.

| File | Change | Why |
|---|---|---|
| `shared/.../utils/CrashReporting.kt` | `// MetroLoop: T92`: `platformCrashReportingAvailable` expect property ANDed into `isCrashReportingAvailable()` | Lets the shared UI hide crash reporting on Android only. |
| `shared/src/androidMain/.../utils/CrashReporting.android.kt` | New: `platformCrashReportingAvailable = false` | Android never offers or starts crash reporting. Debug builds previously showed the page even though their reporter was a no-op. |
| `shared/src/desktopMain/.../utils/CrashReporting.desktop.kt`, `shared/src/iosMain/.../utils/CrashReporting.ios.kt` | New actuals returning `true` | Keep upstream's `'+' !in appVersion` rule unchanged off Android. |
| `androidApp/src/sentry/.../utils/SentryManager.kt` | Replaced Sentry initialisation with the debug-style no-op (keeps the stored `sentryEnabled` write and calls `PlaybackClientStats.takeReportOnLaunch()` so counters stay bounded); removed the Metrolist DSN and SDK imports | Release Android must not contain the address or start Sentry. |
| `androidApp/src/sentry/.../playback/PlaybackErrorReporter.kt` | Replaced Sentry forwarding with the debug-style no-op | Release Android never reports playback errors or logs. |
| `androidApp/src/standardRelease/AndroidManifest.xml`, `androidApp/src/benchmark/AndroidManifest.xml` | Removed `io.sentry.auto-init`/tombstone metadata; `tools:node="remove"` on `SentryInitProvider` and `SentryPerformanceProvider` | No manifest metadata or content provider can start Sentry. |
| `androidApp/build.gradle.kts` | Removed the `io.sentry.android.gradle` plugin, `sentryAuthToken`, the `sentry { }` upload block and `releaseImplementation(libs.sentry.android.ndk)` | Builds upload no source context, mapping or native symbols to Sentry; release has no Sentry NDK. |
| `androidApp/src/main/.../ui/MetrolistApp.kt` | `// MetroLoop: T92`: removed the `SupportPrompt()` call and its import | Android never shows Metrolist's support pop-up or counts launches for it. The shared `SupportPrompt.kt` and its stored keys are untouched, and About's credits stay. |
| `shared/src/desktopTest/.../ui/metroloop/MetroLoopTelemetryGuardTest.kt` | New source guard | Fails if an Android production source regains a Sentry address/SDK call, plugin/upload settings, manifest auto-init, or a `SupportPrompt` call/count. |

### T133: the Ander look sideways and on tablets (landscape Stage 1)

Two rules in `ui/metroloop/home/AnderHomeUpright.kt` now, where there was one. `anderLookShown` (any touch screen; not desk mode, a mouse, a TV or a car) decides the colors and fonts, and with them Library and Settings. `anderHomeUpright` (an upright phone) still decides the Mural and Slate Home pages, Explore and the Ander bar. `LocalHomeLook` holds the look; `LocalAnderHomeUpright` says whether those pages and the bar are drawn. A new hook that needs the bar or a Home page must ask the second one too.

| File | Hook | What it does |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | `// MetroLoop: T133` | `homeLookShown` feeds `rememberHomeLook` and the cover color. `homePageLook` (the look, only while `homeUprightPhone`) replaces `homeLook` for the bar, its paint, the Podcasts/Music button, the account menu extras, the Home button beside a deep page's back arrow (`FloatingHomeButton`) and Home's missing top bar. `rememberSidewaysWindow()` redraws the app only when the window turns. The cover color goes through `pageTintColor`: Home's settled color counts only where `homeDrivesTint` says a Home route can keep it up to date (widen that function when a new layout draws Home). The strips beside a cutout or side buttons take the look's background. Home's entry reads `LocalAnderHomeUpright`, so the classic Home stays sideways. |
| `androidApp/.../viewmodels/PlaybackViewModel.kt` | `T90` lines | `setHomeLookShown` (was `setHomeLayoutDrawn`): the cover color is taken wherever the look is worn. |
| `androidApp/.../ui/screens/SearchScreen.kt` | `// MetroLoop: T133` | `exploreLook` is null without the bar: Search stays classic, in the style's colors (Explore scales by width until Stage 3). |
| `androidApp/.../ui/screens/LibraryScreen.kt` | `// MetroLoop: T133` | `searchInBar`: the bar's search row and the typing overlay only where the bar is drawn; each search closes when the phone turns to the other place, and Back closes an open field before it leaves the filter (`libraryBackEndsSearch`). |
| `shared/.../ui/screens/LibraryContent.kt` | `// MetroLoop: T133` | `AnderLibraryCells` instead of a fixed number of columns; without the bar, a search button beside the title opens a field on the page. `libraryGridPinch` on a wide page starts at the covers shown, moves one at a time and saves `metroLoopLibraryCoverWidth`; the upright `libraryPinchColumns` stays. |
| `shared/.../settings/LibraryGridPinch.kt` | `// MetroLoop: T133` | The range is a parameter. |
| `shared/.../settings/Settings.kt`, `constants/MetroLoopPreferenceKeys.kt` | `// MetroLoop: T133` | Key `metroloop_library_cover_width`, property `metroLoopLibraryCoverWidth` (Int dp, default 0 = never pinched on a wide page). New key, no migration, outside the presets. |
| `shared/.../ui/listentogether/ListenTogetherSettingsComponents.kt` | `// MetroLoop: T124` line | `ProvideSettingsLook` without the old `twoPanes` argument. |
| `shared/.../ui/settings/SharedSettingsScreen.kt` | `// MetroLoop: T133` | `ProvideSettingsLook` around the two panes as well; `SettingsLookPaneItem` for the left pane's rows; no card behind the right pane in Mural and Slate. |

Pure rules, each with a test: `libraryColumnCount` (an upright phone keeps the chosen number, wider pages add columns, covers there stay 80 to 240 dp wide), `lowTitleMaxWidth` (the filters keep 200 dp beside the title), `libraryBackgroundScale` (the shorter side, at most 600 dp, so a wide window's background does not grow taller), `settingsChosenFill`, `anderLookShown`. `homeBBackground` stretches its glows across a page wider than its scale and leaves every height alone.

Settings: `sortedForAnder` tells `metrolistHome` (classic Home and bar on screen: their rows show) from `metrolistColors` (no look worn: the Classic look page leads). On a tablet in Mural or Slate the first is true and the second false (T138: on a phone held sideways both are false).

### T138: Mural and Slate Home and Search on a phone held sideways (landscape Stage 3)

A third rule, `anderHomeSideways` in `ui/metroloop/home/AnderHomeSideways.kt`: a phone (smallest width under the tablet limit), wider than tall, with touch and the side rail. It is never true together with `anderHomeUpright`. `LocalAnderHomeSideways` hands it down; `HomeAPage`, `HomeBPage`, the two podcast pages and `ExplorePage` branch on it in their first lines, so the routes call them as before. Tablets, opened foldables, desk mode, a TV, and a phone that keeps the bottom bar stay as T133 leaves them.

| File | Hook | What it does |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | `// MetroLoop: T138` | `homeSideways`, `sidewaysOn`, `sidewaysLook`; `homeOwnLook` (upright or sideways) feeds the paint, the mini player's style, the Podcasts/Music button, the account menu extras and Home's missing top bar. The sideways mini player is a card at the bottom end like T134's (always docked, `miniPlayerDocked`) with its own bottom and insets, but as wide as Home's fixed column less 12 dp at both sides, in the same place on every page (`sidewaysCardPlace`, T146), so it never moves or changes width between pages, and the full player always opens out of the same card; the search field on Search stands left of it. The rail hides while the keyboard is up on Search. One wall (`sidewaysWall`) is drawn behind the rail, the page and the strip beside a cutout; it shows on every page with the rail (Home, Search, Library) and fades to the plain page color elsewhere. The sideways pages draw none (`libraryBackground` adds nothing there), so a page put anywhere else needs it around it. `homeDrivesTint` counts the sideways Home, as its route keeps the cover color up to date. |
| `androidApp/.../ui/Navigation.kt`, `shared/.../ui/navigation/AdaptiveNavigationScaffold.kt` | `// MetroLoop: T138` | Optional `customRail` in place of Metrolist's rail; null (the default) changes nothing. |
| `androidApp/.../ui/components/MiniPlayer.kt` | `// MetroLoop: T119, T138` | The side margin comes from `HomeBarMiniPlayerStyle.side`; its default is the old value. |
| `androidApp/.../ui/screens/SearchScreen.kt` | `// MetroLoop: T138` | The style's own Search page sideways too; the field's room only while typing. `isEditing` is saved like `isTyping`. |
| `androidApp/.../ui/metroloop/ExploreRoute.kt` | `LocalAnderHomeSideways` | No room for the bar's search row sideways: it stands left of the mini player. |
| `androidApp/.../ui/metroloop/HomeSearchOverlay.kt` | `// MetroLoop: T138` | `sideways`: the field above the keyboard in the sideways paint. |
| `shared/.../ui/settings/MetroLoopSettingsPages.kt` | `T138` | `ourHomeIsDrawn` counts the sideways Home, so the classic Home sections, bar and mini player rows are hidden there too. `forceBottomNavBar` stays, with the tabs: it takes our rail and Home away. The player rows the Ander player replaces go as upright, unless the window is too small for its two columns (`metroLoopDevice().twoColumns`, which also locks them with the Classic look). |
| `shared/.../ui/screens/SearchContent.kt` | `// MetroLoop: T138` | Sideways with the keyboard up, `SidewaysAnswers` (two columns) instead of the suggestion and recents lists. |

New files: `home/AnderHomeSideways.kt` (the pure rules), `home/SidewaysFrame.kt` (the two columns and the wall), `home/SidewaysNew.kt`, `home/a/HomeASidewaysPage.kt`, `home/b/HomeBSidewaysPage.kt`, `home/bar/SidewaysBar.kt` (rail, mini player panel, search field), `explore/ExploreSideways.kt`.

Pure rules, each with a test: `sidewaysColumns` (384 to 411, as in the mockup), `sidewaysScaleCap` (a design unit is never bigger than on the same phone upright, so a longer phone gets room, not bigger things), `sidewaysFontScale`, `sidewaysTextFactor` (how large text really is in a small column; ask this, not `fontScale`, inside `SidewaysText`), `sidewaysFixedSp`, `mixAWhyPlace` (Mural's text gives way to the cover above it), `sidewaysStack`, `sidewaysBelowButtons`, `sidewaysButtonsWidth`, `mixSidewaysSlots` (no cover stands on a name), `sidewaysCardWidth` (the fixed column less a gap at both sides), `sidewaysSearchWidth` (from the rail to a gap before the card; the card never moves), `exploreSidewaysScale`.

**T146: the columns are mirrored.** From the left: the rail, the list (411 parts of 795, scrolls), the fixed column (384 parts, stands still). `SidewaysPage` in `home/SidewaysFrame.kt` draws them.

- **The list** runs to the bottom of the screen with nothing over it, so only the system's own bar gets room under its end. Its first heading stands on the round buttons' line (`sidewaysStack`). With nothing in the fixed column the list keeps its place, clear of the mini player.
- **The fixed column** holds the round buttons (they no longer scroll), Your Mix or Carry on under them, and the mini player under that. It cannot scroll, so `sidewaysColumns` makes everything in it smaller until it fits between the buttons, which keep their 48 dp, and the mini player, whose room is kept while nothing plays. What is drawn there can get smaller than 48 dp; the touch areas of the play buttons and covers do not (`sidewaysTouch`), except in a narrow split window, where they stop at their neighbours.
- **Titles** beside the buttons end at `fixedTitleEnd` and stand on `fixedTitleLine`: Mural's Your Mix is 58 at most, Slate's 52. On Podcasts the `heading` slot draws "Carry on" at the list's scale, level with the list's first heading, and the card starts at `fixedUnderButtons`.
- **Slate:** with Floating panels or Cubes the front covers stand below the buttons and the info panel moves beside the play button (`MixBSidewaysFronts`). The small Carry on covers have touch areas of 48 dp that stay inside the panel and off the big cover (`carrySwapBox`). Your Mix's title stands a little higher than the buttons' middle, as in the approved drawing, with "Led by" close under it.
- **Right to left:** the covers of Your Mix are moved by their layers, which do not mirror on their own, so the sideways page mirrors them itself. Upright does not yet (older than T138).
- **The Podcasts list** starts with "How long have you got?" in both styles (upright keeps its own order), then Your shows, which keeps its sort button on its own heading line. In Slate that first heading ends above the panels (`timeHeadingRoom`), and the number and "minutes" on them shrink until they are whole (`wholeWords`), so a small phone or large text cuts nothing. Upright does not do this.
- **Search** has the same split (`exploreSidewaysLeft` is the list's share): the field stands under the left part and the mini player under the right part: the moods, or the rows of a full list.

### T141: the media menus in Mural and Slate

The menus from a long press or the three dots (songs, albums, artists, playlists, podcasts) and the player's menu. Everything is drawn by `ui/metroloop/menu/MenuLook.kt`, which acts only where `LocalMenuLook` holds a look. Only the Android menu sheet provides it, so About, the equalizer, dialogs outside the sheet, the desktop menus and the Classic look keep Metrolist's pieces. Items, order and behavior are the upstream ones.

| File | Hook | What it does |
|---|---|---|
| `androidApp/.../ui/menu/MediaMenuComponents.kt` | `// MetroLoop: T141` | `MenuLookTheme` around the sheet, with the style's corners, color, handle and Slate's wall. The look is `LocalHomeLook`, or `SystemBarAppearance.homeLook` in the player, so the player's menu follows the app's light or dark theme. |
| `androidApp/.../ui/component/AdaptiveModalBottomSheet.kt` | `// MetroLoop: T141` | Optional `shape`; the default is the old one. |
| `androidApp/.../ui/menu/PlayerMenu.kt` | `// MetroLoop: T141` | `MenuLookVolume` instead of the volume card; the sides and gaps (`menuSide`, `menuGap`), also on the video resolution page. |
| `shared/.../ui/menu/SheetMediaMenu.kt` | `// MetroLoop: T141` | `MenuLookHeader` instead of the header; the sides and gaps, also around T140's lyrics section. The header's buttons take `enabled` from their action, in every style (Play on an unavailable song). |
| `shared/.../ui/menu/LyricsMenu.kt` | `// MetroLoop: T141` | T140's "Lyrics" section takes the menu's gap, heading style and heading inset (`menuGap`, `menuHeadingStyle`, `menuHeadingInset`). The lyrics menu that opens on its own is unchanged. |
| `shared/.../ui/menu/LyricsMenu.kt` | `// MetroLoop: T144` | "Copy" has no second line when the first lyrics line is blank or there are no lyrics, so its title stands in the middle of the row. This one also reaches the lyrics menu that opens on its own. |
| `shared/.../ui/components/PlayerMenuComponents.kt` | `// MetroLoop: T141` | One line each hands the group, the tiles and the pair to `MenuLookActionGroup`, `MenuLookTiles` and `MenuLookPair`; the pair's words are measured in the style's size, gap and inset (`menuPairGap`, `menuPairInset`). `playerMenuActionClickable` is `internal`. |
| `shared/.../ui/components/Material3MenuGroup.kt` | `// MetroLoop: T141` | One line hands the rows to `MenuLookItemGroup`. |

`menuLookFor` is the pure rule (tested in `MenuLookTest`): no look for Classic; a dark Mural menu is raised to the panel color so its edge shows on the dark page, and a dark color of the owner's own is lifted a step in its own hue; Slate's small words are moved until they read where the wall is lightest; the heart follows `heartOn` for the surface it stands on.

### T156: Liked order, player colors from a canvas, song and video doubles (upstream hooks)

| File | Tag | What it does |
|---|---|---|
| `shared/.../state/SongLikeState.kt` | `// MetroLoop: T156` | `replaceLikesFromRemote`: a song the account's Liked list lacks (a like it hasn't confirmed, a local file, an import) keeps its place beside its neighbors instead of going on top at every sync; only likes made while the list was loading go on top. An import is no longer counted as such a like (`queueVotes(imported)`). `repairLikedOrder`: once per install (`metroLoopLikedOrderRepaired`), likes still waiting for the account go back to the place of their like date, and no like is dropped if the two saved lists do not match. On a conflict keep ours; the rules are in the fork-only `state/LikedOrder.kt`. |
| `shared/.../ui/player/CanvasLayers.kt` | `// MetroLoop: T156` | A new canvas gives a few of its frames to `CanvasColors` (fork-only), then frame reading stops again. |
| `shared/.../ui/player/PlayerScreen.kt` | `// MetroLoop: T156` | `colorsUrl`: every player background takes its colors from that small picture of the canvas once it exists, else from the cover. The covers themselves stay the cover. |
| `shared/.../api/YouTubeRepository.kt` | `// MetroLoop: T156` | `musicVideoLinks`: YouTube's own links between a song and its music video, read from the song's album page (fork-only `api/musicvideo/AlbumVideoLinks.kt`); the queue answer has none for many accounts. Links that come along with a queue go to `LikedDoubles.learn`. |
| `androidApp/.../ui/screens/AutoPlaylistScreen.kt`; `desktopApp/.../ui/screens/LocalPlaylistScreen.kt`; `shared/.../ui/mobile/MobileLibrary.kt`, `ui/screens/LibraryContent.kt` | `// MetroLoop: T156` | The Liked list leaves out a music video whose linked song is liked too (`LikedDoubles`, fork-only). Both stay liked. Desktop hands the whole list back after sorting by hand (`withHiddenLikes`). |
| `androidApp/.../ui/screens/LibraryScreen.kt`, `viewmodels/PlaylistViewModel.kt`; `desktopApp/.../ui/components/ItemContextMenu.kt`; `shared/.../ui/mobile/MobileItemMenu.kt`, `widget/WidgetQuickPicks.kt`, `viewmodels/HomeViewModel.kt` | `// MetroLoop: T156` | Play, shuffle and queue of Liked music, the Liked widget and its song count use the list the page shows (`LikedDoubles.toPlay`, `withoutLinkedVideos`, `hiddenCount`). Downloads, export from a menu and Android Auto still use every like. |
| `shared/.../ui/components/lyrics/LyricsContrastScrim.kt` | `// MetroLoop: T156` | Over a gradient the shade behind the lyrics fades in step with the gradient (500 ms) when its colors change. |
| `shared/.../ui/settings/SettingsRegistrySchema.kt`, `ContentSettingsRegistration.kt`, `SettingsSearch.kt`; the three hosts (`SettingsScreen.kt`, `SettingsOverlay.kt`, `MobileApp.kt`) | `// MetroLoop: T156` | The Tidy doubles page (`LIKED_DOUBLES`, fork-only `LikedDoublesSettingsRegistration.kt`), its row on the Content page, and its songs kept out of the settings search. |

### T155: Metrolist's opened pages in Mural and Slate (upstream hooks)

All of them ask `openedPageLook()` (fork-only `metroloop/page/PageKit.kt`) and leave Metrolist's page alone where it is null: Classic, tablet, sideways, TV, desktop.

| File | Tag | What it does |
|---|---|---|
| `androidApp/.../ui/MetrolistApp.kt` | `// MetroLoop: T155` | Hands each opened page its own route, so the bar finds that page's search row; the account menu is `AccountSheet` in a look. |
| `androidApp/.../ui/screens/HistoryScreen.kt`, `viewmodels/HistoryViewModel.kt`, `data/PlayHistoryRepository.kt`; `shared/.../ui/screens/HistoryContent.kt`, `db/HistoryStats.kt`, `db/daos/HistoryDao.kt` | `T155` | `HistoryPage`: the history by day, with a query for only what the days show. The page and Metrolist's list share selection and clock. T160: the view model no longer loads by itself (the screen asks once), and the newest days are read before the list's rows. |
| `androidApp/.../ui/screens/settings/StatsScreen.kt`; `shared/.../ui/screens/StatisticsScreen.kt`, `ui/statistics/StatisticsFormatter*.kt` | `T155` | `StatisticsPage` and `StatisticsListPage`; the whole weekday name; plays as a number. |
| `androidApp/.../ui/screens/AlbumScreen.kt`, `ui/menu/AlbumMenu.kt`; `shared/.../ui/screens/AlbumContent.kt`, `ui/components/AlbumComponents.kt` | `T155` | The cover leads; sorting and searching inside the album are in its three dots. |
| `androidApp/.../ui/screens/PlaylistScreen.kt`, `AutoPlaylistScreen.kt`; `shared/.../ui/screens/PlaylistContent.kt`, `ui/components/PlaylistComponents.kt`, `PlaylistOrderControls.kt`, `TopPlaylistOrderControls.kt`, `CollectionFilterBar.kt`, `MediaHeaderActions.kt`, `GroupedListItem.kt`, `YTItemCards.kt` | `T155` | Inside `LocalCollectionPage` the header, order line and rows are the page's own; the search is in the bar. |
| `shared/.../ui/screens/ArtistScreen.kt` | `T155` | `ArtistPage`. |
| `shared/.../ui/screens/BrowseContent.kt`; `androidApp/.../ui/screens/HomeSectionScreen.kt` | `T155` | `BrowsePage` for See all; the Your Mix list leads with `SongListHead`. |
| `shared/.../ui/screens/PodcastContent.kt`; `androidApp/.../ui/screens/PodcastScreen.kt` | `T155` | `PodcastShowPage`, with oldest first and the search in the bar. |
| `shared/.../ui/screens/SearchContent.kt`; `androidApp/.../ui/screens/SearchScreen.kt` | `T155` | `SearchIdlePage`, `SearchTypingPage` and `SearchResultsPage`; they reach up behind the clock. |
| `androidApp/.../ui/screens/RecognitionScreen.kt`, `RecognitionHistoryScreen.kt` | `T155` | `RecognitionPage` and `RecognitionHistoryPage` around Metrolist's own states. |
| `shared/.../ui/listentogether/ListenTogetherScreen.kt` | `T155` | `TogetherQuestion` for hosting and joining; the room on `PageList`; `RoomCodeInput` and `ConnectedUsersCard` take a fill. |
| `androidApp/.../ui/screens/DownloadsScreen.kt` | `T155` | `DownloadsPage`; `downloadStatusText` is shared by both rows. |

### T153: typefaces of Mural and Slate (upstream hooks)

| File | Tag | What it does |
|---|---|---|
| `shared/.../ui/player/PlayerLayout.kt` | `// MetroLoop: T153` | The song title of `TabletPlayerContent`, `LandscapePlayerContent` and its `overlayNowPlaying` (beside fullscreen lyrics) goes through `inStyleTitleFont()` (fork-only `layout/MetroLoopPlayerChrome.kt`): Rubik with Slate on, unchanged otherwise and on TV. The player layout is a setting of its own, so Metrolist's layouts are used with Slate too. |
| `shared/.../ui/player/PlayerScreen.kt` | `// MetroLoop: T153` | The same for the upright title in Metrolist's own layout (`titleLarge`); its `titleMedium` over compact lyrics is below the title size and stays as it is. |
| `shared/.../ui/player/FullscreenPlayer.kt` | `// MetroLoop: T153` | The same for the title over fullscreen video. |
| `shared/.../ui/components/CollapsingTopAppBar.kt` | `// MetroLoop: T153` | With no style of its own, a page's large heading takes `collapsingPageTitle()` (fork-only `home/PageTitle.kt`); null, so Metrolist's own, where no look is worn. Every page with this bar gets it. |
| `shared/.../ui/components/AlbumComponents.kt`, `PlaylistComponents.kt`; `ui/screens/ArtistScreen.kt`, `BrowseContent.kt`, `PodcastContent.kt`, `StatisticsScreen.kt`; `ui/listentogether/ListenTogetherScreen.kt`; `ui/TokenLoginScreen.kt`; `androidApp/.../screens/settings/UpdatesScreen.kt` | `// MetroLoop: T153` | The page's own big heading goes through `inPageTitleFont()`: typeface, weight and spacing of the look, the size stays. Unchanged where no look is worn. |
| `shared/.../ui/components/HomeComponents.kt` (`SectionTitle`); `ui/screens/SearchContent.kt`, `StatisticsScreen.kt`, `BrowseContent.kt`; `ui/listentogether/ListenTogetherScreen.kt` (`TabHeading`) | `// MetroLoop: T153` | Section headings of 24 and larger, and the numbers of Statistics' Overview, go through `inSectionTitleFont()`. |
| `shared/.../ui/settings/SharedSettingsScreen.kt` | `// MetroLoop: T153` | `SettingsPageScreen` wraps its page in `ProvideSettingsLook`: it opens on its own, outside `SettingsScreen`. |
| `shared/src/commonMain/composeResources/values-de/strings.xml` | none | `lyrics_romanization_larger_text` held Telugu. The German comes from `OVERRIDES` in `scripts/metroloop/rebrand_strings.py`, which says so when Metrolist fixes it. |

The rest is fork-only: `ui/metroloop/home/HomeFont.kt` holds the typefaces and the rule for what a title is.

### T149: Report a bug (upstream hooks)

| File | Tag | Change |
|---|---|---|
| `shared/.../ui/screens/AboutContent.kt` | `// MetroLoop: T149` | The `BUG_REPORT` link kind, its label (`reportBug`) and icon. `CommunitySection` draws it with the repository link: one connected group in Classic, the style's rows (`CommunityRows`) in Mural and Slate. |
| `shared/.../ui/screens/AboutScreen.kt` | `// MetroLoop: T149` | Builds the link with `currentBugReportUrl` (fork-only `ui/metroloop/BugReport.kt`) from the version and build type About shows and the home style. |

**Issue forms.** `.github/ISSUE_TEMPLATE/` is Ander's own, and an upstream sync keeps it as it is:

- A form upstream changed that Ander deleted (`issue.yml`, `preference.yml`, `question.yml`, `suggestion.yml`) shows as a modify/delete conflict ("deleted by us"): keep the deletion with `git rm <file>`.
- A form upstream adds merges without a conflict: `git rm` it too.
- Any other conflict there: keep ours (`git checkout HEAD -- <file>`, then `git add` it).

T150: the link's Android version comes from the fork-only `ui/metroloop/BugReportPlatform.kt` (`expect`) and its `.android.kt`, `.desktop.kt` and `.ios.kt` files. Metrolist removed `platformOsVersion` and `platformOsSdkVersion` from its Discord code in #6684. `platformOs` still comes from there (`DiscordDefaults.kt`); if a later sync removes it, move it to the same files.

`MetroLoopBugReportTest` fails if a Metrolist form comes back, or if the link and `bug.yml` stop agreeing.

## Untagged changes (found by diff)

Some of these carry no `// MetroLoop:` tag, so grep alone will miss them. Verify them with `git diff upstream/main...HEAD --stat`.

| File | Where | Change |
|---|---|---|
| `androidApp/src/main/kotlin/com/metrolist/android/playback/SongDownloadManager.kt` | 65, 323, 558–566 | Automix: an `onDownloaded` listener (default no-op), called after a download is stored and not cancelled, through `notifyDownloaded`, which logs and swallows a listener failure so it never fails the download. `AppModule.kt` passes the Automix analysis scheduler. |
| `androidApp/build.gradle.kts` | `import java.util.Properties`; the `branding` block (`brand(key)`) | T19: reads `metroloop.properties`. Followed by the `sharedAppName` check (`app_name` equals `displayName`, parsed with the DOM parser, so attribute order does not matter) and the `iconResource` existence check. Line numbers are left out on purpose: they move with every upstream edit, so search for these names. |
| `androidApp/build.gradle.kts` | `applicationId = brand("appId")` | The value is `com.ander.music`, from `metroloop.properties`. Tagged. |
| `androidApp/build.gradle.kts` | `buildConfigField("String", "RELEASE_APK_NAME", ...)` and `manifestPlaceholders["appIcon"]` | The updater's asset name and the launcher icon placeholder. Tagged. |
| `androidApp/build.gradle.kts` | `manifestPlaceholders["appLabel"]` in `release` and `debug` | `displayName` and `displayName + " Debug"`. |
| `androidApp/build.gradle.kts` | `versionCode = 158` and the `check(... versionCodeFloor ...)` after the `android { }` block | `versionCode` only ever goes up: the build fails below `versionCodeFloor` in `metroloop.properties`, and the release workflow fails unless it is above every earlier release's code (see ci.md, Versioning). On an upstream conflict keep the higher number. |
| `gradle.properties` | `appVersion` | `1.0.0`, MetroLoop's own version. On an upstream conflict keep ours. |
| `androidApp/src/main/AndroidManifest.xml` | `<application android:icon>` and the four `activity-alias` entries that used `@mipmap/ic_launcher` (`.MainActivityOriginal`, `.MainActivityDynamicBg`, `.MainActivityDefault`, `.MainActivityDynamic`) | `android:icon="${appIcon}"`, from `metroloop.properties`. The themed alternatives in the icon picker keep their own icons. After an upstream merge, check that no alias went back to `@mipmap/ic_launcher`. |
| `androidApp/src/main/kotlin/com/metrolist/android/update/AppUpdateManager.kt` | `PREFERRED_APK_NAMES`, `GitHubRelease.versionCode`, `isNewerThanInstalled`, the release sort | Tagged. `BuildConfig.RELEASE_APK_NAME` is first in `PREFERRED_APK_NAMES`. A release is newer when its versionCode (read from the release body marker `<!-- metroloop-version-code: N -->`) is higher than `BuildConfig.VERSION_CODE`; the decision is in the fork-only `shared/.../update/MetroLoopUpdatePolicy.kt` and falls back to the version name when a release has no marker. |
| `shared/src/commonMain/composeResources/values*/strings.xml` | many | T132: written by `scripts/metroloop/rebrand_strings.py`; never hand-edit or hand-resolve them (see below). |
| `androidApp/src/main/kotlin/com/metrolist/android/update/AppUpdateManager.kt` | 133–134 | Release and nightly URLs point at `LoopRook/Ander`. |
| `desktopApp/src/jvmMain/kotlin/com/metrolist/desktop/update/DesktopUpdateManager.kt` | 42 | `API_BASE` points at `LoopRook/Ander`. |
| `shared/src/commonMain/kotlin/com/metrolist/shared/update/LatestRelease.kt` | 8 | `LATEST_RELEASE_URL` points at `LoopRook/Ander`. |
| `shared/src/commonMain/kotlin/com/metrolist/shared/ui/mobile/MobilePlayerPlatform.kt` | 111 | Adds the no-op `hideStatusBars` parameter (T14b). |
| `shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/ArtworkBackgroundShader.kt` | search `MetroLoop: T129` | `LocalArtworkBackdropShown`: `BlurredArtworkBackground(url)` reports when its picture is there, so the song change can wait for it. Null everywhere else. |
| `shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/FullscreenArtworkBleed.kt` | search `MetroLoop: T129` | `onScrimTone` parameter: with it set the bleed reports the scrim's tone and leaves the scrim out, and the full-bleed host draws it above the song-change effect with `drawFullscreenScrim` (upstream's own scrim code, moved into a function without change). On a conflict take upstream's scrim and move it again. T14a's `sharpLayer` is gone (T129). |

Fork-only files (no tags needed, take ours on conflict): everything under `shared/src/*/kotlin/com/metrolist/shared/ui/metroloop/`, `settings/MetroLoopSettingEnums.kt`, `constants/MetroLoopPreferenceKeys.kt`, `ui/settings/MetroLoopSettingsRegistration.kt`, `ui/settings/MetroLoopHomeSettingsRegistration.kt`, `playback/automix/PlannedMixWindow.kt`, `state/LikedOrder.kt`, `state/LikedDoubles.kt`, `ui/settings/LikedDoublesSettingsRegistration.kt`, and `composeResources/values/metroloop_strings.xml`, `metroloop.properties` (the branding config) and `update/MetroLoopUpdatePolicy.kt`.

## Merging upstream Metrolist

Once in every clone used for syncs (`<dir>` is the worktree):

```powershell
git -C <dir> config rerere.enabled true       # remember how a conflict was solved
git -C <dir> config rerere.autoupdate true    # and apply that answer again by itself
git -C <dir> config merge.ours.driver true    # makes "README.md merge=ours" in .gitattributes work
```

Then:

```powershell
git -C <dir> fetch upstream
git -C <dir> merge upstream/main
```

**Strings (T132).** Never resolve `values*/strings.xml` by hand and never hand-edit them. After the merge, with or without conflicts, let the script write them from upstream's files, then stage them:

```powershell
python -I <dir>/scripts/metroloop/rebrand_strings.py --upstream MERGE_HEAD   # before the merge commit
git -C <dir> add shared/src/commonMain/composeResources scripts/metroloop/upstream-strings-base.txt
```

If the merge already committed (no conflicts), pass the upstream commit instead of `MERGE_HEAD` and commit the result. If it ends with exit code 4, upstream reworded or removed a sentence in `OVERRIDES`: it prints which; give that entry its new text and run it again (the recorded commit is only updated then). `MetroLoopStringsDriftTest` fails while any strings file is not "upstream + script". See `rebranding.md`.

**Old app icons.** Ander deleted Metrolist's icon drawables, so upstream edits to them show as "deleted by us" conflicts. Keep them deleted:

```powershell
git -C <dir> rm -- "androidApp/src/main/res/drawable/app_icon_*"
```

Other conflicts:

1. Fork-only files: keep ours.
2. Upstream files: take the upstream version, then re-apply each `// MetroLoop:` hunk by grepping this branch at the pre-merge commit (`git grep -n "MetroLoop:" HEAD`). Each tag states what it does, so a moved function usually needs the same small edit in a new place.
3. Re-check the untagged table above; it is the part grep cannot protect.
4. If the merge rewrote a hook beyond recognition, re-read the matching spec section rather than guessing: `plans/piece1-player-transitions.md` (H3–H14) and `plans/piece1b-spec.md` (linear bar, Live Background, Immersive, mix window).

Then run the gate:

```powershell
powershell -NoProfile -File C:\dev\scripts\gradle-locked.ps1 -WorkDir <dir> -LogName <name> -GradleArgs ":shared:desktopTest --rerun --tests com.metrolist.shared.ui.metroloop.* --tests com.metrolist.shared.settings.MetroLoop* --tests com.metrolist.shared.update.MetroLoop* :shared:ktlintCheck :androidApp:ktlintCheck :androidApp:assembleDebug :desktopApp:compileKotlinJvm"
```

`<dir>` is the worktree and `<name>` the log name for that run.

Known Windows-only failures, unrelated to MetroLoop code: `CredentialPersistenceTest`, `LegacyDownloadImportTest` and `LegacyPlaylistCoverRecoveryTest`. Check they are the only failures before treating the gate as passed.

## Merge notes (upstream sync 2026-12-26, T150)

Upstream `d5c980ec6`, 113 commits after `29285c20a`. What was not a plain "keep the hook, take the rest":

- **Metrolist's Mix (beta, #6793, #6825) is switched off.** It is a second automatic mixer beside Ander's Automix. `Automix.isSupported` in `Automix.jvm.kt` is false and `MixedPlaylists.isMixed` and `hasAny` check it, so the playlist toggle, the menu row, the transition chips, the analysis and the mobile data row never show or run. The code, the beat model and database version 73 stay, so later merges and backups keep working. To offer it, return true there and settle which mixer wins when both are on.
- **`AndroidQueueTransitions.kt`:** upstream's `mixingOrigin` and `armedAutomix` paths sit beside Ander's plan. Ander's plan is asked first. The "another device plays" checks are `remote.isFollowing` now (#6768): a linked phone that plays by itself still mixes.
- **`PcmCrossfade.Fade`** has upstream's shape (`outgoing`, `outgoingSpeed`, `gains`) and carries both of Ander's rates and the plan's curve. The hook count of `ExoPlaybackPlayer.kt` fell because upstream passes these itself.
- **Home title (#6759):** Metrolist puts its logo, with a hat in December, and the app name in Home's title. Ander keeps the word "Home" in `MetrolistApp.kt` and `MobileApp.kt` (`MetroLoop: T150`). `HomeTitle.kt` is unused.
- **App icons (#6736, #6783, Christmas):** upstream's shared icon list, its alias generator and the Christmas icon are not taken. Kept from it: one atomic alias switch on Android 13 and later in `IconUtils.kt`.
- **`miniPlayerTargetContentInset` in `MetrolistApp.kt`:** pages now get the resting inset, not one per frame (#6796). The Ander home bar and the sideways bar have their own branches there. Keep them in step with `miniPlayerContentInset`.
- **`PlayerWindowEffects` in `PlayerScreen.kt`** moved below the queue sheet state (#6669). The T14b `hideStatusBars` argument moved with it.
- **Song info while swiping the cover (#6746)** follows `slideEnabled`: without the slide there is no pane and no card.
- **`PlayerArtworkBackground.kt`:** upstream removed the fitted layout for wide covers and `favoriteBounds` (#6788), so T14a's early `return@artworkContent` is gone.
- **Lyrics menu:** upstream has one translation switch (#6658). T140's rule is in `LyricsMenu.kt` now: no setup row while AI translation is off.
- **Scrobbling page (#6808):** rebuilt by upstream with a main switch and every service. T107 is one loop over `offeredScrobblers`.
- **Swipe rows (#6834):** `SwipeGestureHandler` lost its `shape` parameter. The library provides `LocalSwipeRowShape` (public for this) with `libraryCellShape()`.
- **Discord:** the client name sent at sign-in is "Ander" (`DiscordGateway.kt`, tagged).
- **`update-ai-models.yml`** pushes to main every month upstream. Here it only runs in Metrolist's repository.

## Names versus stored data (T19)

The `Obsidian*` identifiers were renamed to `MetroLoop*` or plain names (`ResolvedStyle`, `PlayerTopBar`, `SQUIGGLY`, `LINEAR_GLOW`). Stored data did not move:

- The style options are stored as **enum ordinals** (`putInt`) under fixed key strings (`metroloop_player_layout` and the rest in `MetroLoopPreferenceKeys.kt`). Backups carry the key, the type and the ordinal as text, never a name. So renaming a constant changes nothing on disk, and the enums must keep their order: `MetroLoopPlayerLayout` AUTO, METROLIST, METROLOOP; `SongTransitionStyle` AUTO, METROLIST, CLASSIC, WET_INK, PRINT_DOTS, THICK_GLASS, SOFT_COLOURS; `LiveBackgroundLook` FLOW, CREAM, TWIN_WHIRL; `ProgressBarStyle` AUTO, METROLIST, SQUIGGLY, LINEAR_GLOW; `MetroLoopToggle` AUTO, ON, OFF.
- The old master switch key keeps its string, `metroloop_obsidian_master`, because installs and backups made before T19 carry it. Only the Kotlin names changed (`MetroLoopLegacyMasterKey`, `metroLoopLegacyMaster`).
- `MetroLoopStoredValuesTest` pins the stored values the T19 brief described (layout 2, transition 3, progress 3, toggles 1), covers progress 2 (the value the phone's DataStore actually had) and the order above.
- Provenance comments ("Effect design after Obsidian Music v3.5.1 by Varun…") and `NOTICE.md` still name Obsidian on purpose.
