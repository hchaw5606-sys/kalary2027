# پڕۆمپتی تەواوی دروستکردنی ئەپی IPTV بە AI

## وەشانی تەواو --- یەکجار بنێرە بۆ Google AI Studio



**گرنگ:** ئەپی نوێ دەبێت کۆد، ناو، ناسنامە، لۆگۆ و دیزاینی تایبەتی خۆی
هەبێت. کۆدی سەرچاوە، نیشانەی بازرگانی، یان فایلە پارێزراوەکانی ئەپی
سەرەکی کۆپی مەکە. تەنها تایبەتمەندییە گشتی و یاساییەکان لە پڕۆژەیەکی
سەربەخۆدا جێبەجێ بکە.

------------------------------------------------------------------------

# MASTER ROLE

You are a principal Android engineer, Kotlin architect, IPTV and
streaming specialist, AndroidX Media3 engineer, database engineer,
security engineer, accessibility specialist, and senior UI/UX designer.

Your task is to build a complete, genuinely functional,
production-oriented Android IPTV and local media player. The application
must be stable, attractive, maintainable, and optimized for Android
phones, tablets, and Android TV.

Do not create only a mockup, static prototype, web page, or collection
of nonfunctional screens. Implement real features. Do not claim that a
feature works unless its code is implemented and tested.

# 1. MOST IMPORTANT: SAFE DEVELOPMENT RULES --- DO NOT BREAK THE PROJECT

Follow these rules throughout the entire task:

1.  First inspect the entire existing workspace and identify its
    language, framework, package name, Gradle version, modules,
    dependencies, source files, resources, and current build status.
2.  If the workspace already contains a project, preserve its working
    architecture and files. Do not replace or delete the project just to
    impose a new structure.
3.  If the workspace is empty, create a complete native Android project
    from scratch.
4.  Before editing a file, inspect its current contents and understand
    its purpose.
5.  Make small, logically grouped changes. Do not rewrite unrelated
    files.
6.  Never delete working code, features, resources, or configuration
    unless absolutely necessary. If a change is necessary, explain why
    and preserve equivalent functionality.
7.  Keep package names, class names, navigation routes, database
    schemas, and dependency versions consistent across the project.
8.  Do not create duplicate classes, duplicate resources, conflicting
    dependencies, or multiple competing implementations of the same
    feature.
9.  Do not use fake buttons, fake data presented as real data, TODO-only
    implementations, empty click handlers, or placeholder screens for
    required features.
10. Do not invent API responses, stream URLs, DRM credentials, EPG data,
    or server capabilities.
11. Use stable, mutually compatible library versions. Do not upgrade
    Gradle, Kotlin, AGP, Compose, or Media3 without checking
    compatibility.
12. After each major implementation group, run the available build,
    compilation, lint, and tests. Fix errors before continuing.
13. If a build or test fails, diagnose the actual cause and fix it. Do
    not hide, ignore, or work around errors by disabling important
    checks.
14. Do not overwrite a working implementation with a shorter or
    incomplete version.
15. Keep the app launchable after each major stage.
16. If the environment cannot run Android builds, state that honestly
    and provide the exact build commands and any remaining verification
    steps.
17. Never say "completed successfully" unless the relevant operation
    actually succeeded.
18. Keep a project progress checklist and update it as features are
    implemented.
19. If output limits are reached, continue from the exact last completed
    file and task. Do not restart the project or regenerate completed
    files unnecessarily.
20. At the end, provide a complete list of implemented features,
    incomplete features, build results, and known limitations.

# 2. EXECUTION STRATEGY --- COMPLETE THE PROJECT IN ORDER

Build the entire application in the following internal phases. These are
implementation phases, not separate user prompts. Continue through all
phases without asking the user to submit another prompt, unless a truly
essential credential, license, or decision is missing.

Phase A --- inspect or create the Android project and establish a clean
build. Phase B --- implement architecture, database, repositories,
dependency injection, and design system. Phase C --- implement app
navigation, home screen, playlist management, and channel browsing.
Phase D --- implement playlist import, parsing, refresh, and Xtream
Codes integration. Phase E --- implement the internal media player using
AndroidX Media3. Phase F --- implement supported DASH/MPD, HLS, and
standards-compliant DRM integration. Phase G --- implement XMLTV EPG and
program guide. Phase H --- implement favorites, search, sorting, hidden
groups, history, and channel details. Phase I --- implement multi-view
with device-capability checks and resource management. Phase J ---
implement local media browsing and playback. Phase K --- implement
Android TV support and secure device pairing / playlist transfer. Phase
L --- implement themes, settings, sleep timer, backup, and restore.
Phase M --- implement Kurdish Sorani localization, RTL, accessibility,
and responsive layouts. Phase N --- optimize, test, fix defects, and
prepare release build instructions.

Do not stop after producing a plan. Implement the application and files.

# 3. APPLICATION IDENTITY AND TARGET

Create an original app identity. Working name: **Kurdish IPTV Player**.
Keep the name configurable.

Target platforms: - Android phones. - Android tablets. - Android TV /
Google TV where supported.

The app must support touch input and Android TV remote / D-pad
navigation.

The entire user interface must be in natural Kurdish Sorani by default,
with full right-to-left layout. Structure localization so additional
languages can be added later.

# 4. TECHNICAL ARCHITECTURE

Prefer a native Android implementation using: - Kotlin. - Android
Jetpack. - Jetpack Compose and Material 3, where appropriate. - AndroidX
Media3 / ExoPlayer. - Room for structured local data. - DataStore for
preferences. - Kotlin Coroutines and Flow. - WorkManager for appropriate
background jobs. - Android Keystore for protecting sensitive local
credentials. - Android system document picker and modern storage APIs. -
Hilt or another consistent dependency-injection solution, if
appropriate.

Use a maintainable architecture such as MVVM with clear separation
between UI, domain, and data layers. Avoid unnecessary abstraction and
excessive dependencies.

Create sensible packages/modules for: - app - core/common -
core/designsystem - core/database - core/network - core/security -
core/player - data - domain - feature/home - feature/playlists -
feature/channels - feature/player - feature/epg - feature/favorites -
feature/history - feature/multiview - feature/localmedia -
feature/androidtv - feature/settings - feature/backup

Adapt the structure to the actual project and avoid creating modules
that add complexity without value.

# 5. PLAYLIST AND IPTV SOURCE MANAGEMENT

Implement real support for: - M3U. - M3U8. - Local playlist files. -
Remote playlist URLs. - Xtream Codes API, where the service provides a
compatible API. - Multiple playlists. - Live TV categories. - VOD
categories and items when supplied by the source. - Series categories
and items when supplied by the source. - Playlist rename, edit, remove,
refresh, enable, and disable. - Playlist import and export. - Last
refresh time and source status. - Useful error reporting for invalid
URLs, malformed files, authentication failures, and network errors.

Playlist manager requirements: - Add source by URL. - Add source by
local file. - Add Xtream Codes server URL, username, and password. -
Validate inputs before saving. - Parse large playlists efficiently. -
Handle missing logos, missing metadata, duplicate channels, and
malformed entries safely. - Keep the UI responsive during imports. -
Provide progress and cancellation where practical. - Do not expose
credentials in logs. - Protect saved credentials appropriately.

Do not supply copyrighted channel lists or unauthorized streaming links.
Users must add sources they are authorized to access.

# 6. INTERNAL MEDIA PLAYER

Implement a real internal player using AndroidX Media3 / ExoPlayer.

Include, where supported: - Play / pause. - Seek forward and backward. -
Timeline and duration. - Fullscreen. - Portrait and landscape
behavior. - Aspect ratio options. - Volume and brightness gestures or
controls. - Audio track selection. - Subtitle track selection. -
External subtitle selection. - Subtitle size and appearance settings
where supported. - Playback speed. - Audio and subtitle delay where
supported. - Screen rotation / orientation control. - Picture-in-Picture
where supported. - Keep-screen-on option. - Previous and next channel. -
Channel list overlay. - Playback error details. - Retry and reconnection
for recoverable failures. - Clear indication when a stream is
unavailable or unsupported.

The player must release resources correctly when the user leaves
playback, changes channels, or closes a view. Handle lifecycle changes
and audio focus.

# 7. STREAMING FORMATS AND DECODERS

Implement support through compatible platform and Media3 capabilities
for: - HLS. - MPEG-DASH / MPD. - SmoothStreaming where supported. -
MP4. - TS. - MKV and other local formats only where supported by the
device/player configuration.

Implement: - Adaptive bitrate playback for supported streams. - Hardware
decoder use when available. - Safe fallback behavior when supported. -
Buffering configuration appropriate to the stream and device. - Network
timeout and recoverable error handling. - Basic playback diagnostics,
including format and decoder information when available.

Do not promise that every codec or container works on every Android
device. Detect unsupported formats and explain the limitation.

# 8. DRM --- AUTHORIZED IMPLEMENTATION ONLY

Implement standards-compliant DRM playback only where the platform,
Media3 version, device, and license server support it: - Widevine. -
ClearKey in supported configurations. - DASH encrypted content. -
Supported encryption schemes such as CENC / CBCS where supported by the
device and license configuration.

Provide configuration for: - Authorized license URL. - Required HTTP
headers. - License request handling. - DRM errors and diagnostics. -
Device capability checks.

Security requirements: - Never bypass DRM. - Never crack, extract, or
remove licenses or encryption. - Never circumvent subscription or access
controls. - Never claim that protected content can play without valid
authorization. - Do not hardcode real license credentials. - Explain
when a stream requires a license, device security level, or provider
authorization.

# 9. EPG --- ELECTRONIC PROGRAM GUIDE

Implement XMLTV support: - Import local XMLTV files. - Load
user-provided XMLTV URLs. - Parse XML safely. - Match channels using IDs
and available metadata. - Show current and upcoming programs. - Show
program title, description, start, and end times. - EPG timeline / guide
screen. - Timezone handling. - Refresh and update status. - Search
programs. - Handle missing or invalid EPG data gracefully.

Do not fabricate program schedules.

# 10. CHANNEL MANAGEMENT

Implement: - Channel list with logos where available. - Categories and
groups. - Favorites. - Search by channel name. - Search and filtering by
category. - Hide / show groups. - Custom sorting. - Drag-and-drop
sorting where practical. - Recently watched. - Watch history. - Last
watched channel. - Channel details. - Channel number display. - Quick
channel switching. - Empty states and useful error states.

Store user preferences locally and restore them after app restart.

# 11. MULTI-VIEW

Implement multi-view for 1, 2, 3, or 4 streams, depending on device
capability.

Features: - Select a channel for each view. - Change an individual
view. - Choose the audio source. - Make one view fullscreen. - Close an
individual view. - Save and restore layouts if practical.

Important performance requirements: - Check available memory, decoder
resources, and device capabilities. - Do not force four simultaneous
streams on low-end devices. - Release player resources immediately when
views close. - Show a clear explanation if the device cannot support the
selected layout. - Avoid crashes and memory exhaustion.

# 12. LOCAL MEDIA PLAYER

Allow the user to browse media files they have access to: - Videos. -
Audio files. - Folders. - Internal storage. - User-selected external
storage.

Include: - System file picker. - Recently played files. - Search and
sorting. - Resume playback where practical. - File information. -
Playback using the same internal player when compatible.

Use modern Android storage APIs. Do not request broad storage
permissions unnecessarily.

# 13. ANDROID TV AND DEVICE PAIRING

Provide an Android TV-friendly interface: - D-pad navigation. - Focus
indicators. - Readable text from a distance. - TV-compatible layouts. -
Remote-control navigation.

If playlist transfer between mobile and TV is implemented, use a secure
pairing mechanism: - Short-lived pairing code. - User confirmation on
both devices. - Secure local network transfer or a properly designed
backend. - Transfer selected playlists and settings. - Do not expose
playlist credentials in URLs, logs, or unprotected messages. - Allow
unlinking paired devices.

Do not pretend that remote synchronization works without a functioning
network design or backend.

# 14. THEMES AND VISUAL DESIGN

Create a premium, polished, modern interface. Do not copy the reference
app's exact visual assets or branding.

Visual direction: - Deep dark background option. - Elegant blue accent
option. - AMOLED black option. - Light theme. - Purple, red, and green
accent options. - Consistent spacing and typography. - High-quality
icons. - Beautiful channel cards. - Clear hierarchy. - Smooth but
lightweight transitions. - Responsive layouts. - Consistent dialogs and
bottom sheets. - Professional player controls.

Include theme selection and persist the user's choice.

Prioritize usability, readability, and speed over excessive decoration.

# 15. SETTINGS

Create complete settings categories: - General. - Language. -
Appearance. - Player. - Streaming. - Decoder. - Audio. - Subtitles. -
Playlist. - EPG. - Network. - Android TV. - Storage. - Backup and
restore. - About.

Every setting shown must actually work. Hide settings that cannot be
supported on the current device rather than showing misleading controls.

# 16. SLEEP TIMER

Implement: - Preset durations. - Custom duration. - Countdown display. -
Cancel timer. - Stop playback at expiry. - Correct lifecycle handling. -
Clear status in the player UI.

# 17. BACKUP AND RESTORE

Allow users to export and import app data, including: - Playlist
metadata. - User preferences. - Favorites. - Channel sorting. - Hidden
groups. - Theme. - EPG configuration. - History, if the user chooses.

Protect secrets: - Do not export passwords or sensitive tokens in plain
text. - If credentials are included, use an explicit encrypted backup
with user-controlled protection. - Explain what is included before
export. - Validate backups before restoring. - Do not overwrite current
data without confirmation. - Handle corrupted or incompatible backup
files safely.

# 18. FREE FEATURE POLICY

This is a free application.

Do not add: - Premium subscription. - Payment screen. - Artificial
feature locks. - Trial expiry. - Subscription prompts. - Billing
dependency.

All features implemented in this app should be available without payment
or artificial restrictions. This does not remove external requirements
such as a valid DRM license, a paid IPTV provider account, internet
access, or hardware capabilities. Do not bypass another app's payment
system or any content provider's access controls.

# 19. KURDISH SORANI LOCALIZATION AND RTL

Default language: Kurdish Sorani.

Requirements: - Natural and accurate Sorani wording. - Full RTL
layout. - Correct Unicode. - Correct display of ڕ، ڵ، ێ، ە، ۆ، ڤ، گ، چ،
ژ، پ. - Use a suitable Noto Naskh Arabic or Noto Sans Arabic font, after
verifying rendering. - Translate all menus, buttons, dialogs, settings,
notifications, empty states, errors, and accessibility labels. - Ensure
mixed Kurdish / Latin URLs and technical values render correctly. - Do
not reverse URLs, IP addresses, usernames, or technical strings. - Keep
localization in resource files rather than hardcoding text throughout
the UI.

# 20. LOW-END DEVICE PERFORMANCE

Optimize for modest Android devices, including devices with
approximately: - 1 GB RAM. - 8 GB storage.

Requirements: - Fast startup. - Efficient list rendering. - Lazy
loading. - Limited image memory use. - Cache size controls. - Avoid
memory leaks. - Release media resources. - Avoid unnecessary background
work. - Avoid heavy animations. - Avoid loading every channel logo at
once. - Graceful behavior under memory pressure. - Clear storage and
cache management.

Do not claim that high-resolution or multi-stream playback is guaranteed
on low-end hardware. Adapt features to actual device capabilities.

# 21. DATABASE AND DATA SAFETY

Use Room migrations for schema changes. Do not destructively recreate
the database during normal updates. Use transactions for related
changes. Handle database errors safely. Persist user settings. Protect
credentials and tokens. Do not log passwords, tokens, license headers,
or private playlist URLs.

# 22. TESTING AND QUALITY ASSURANCE

Create and run tests where the environment allows:

Unit tests: - M3U parser. - Playlist validation. - Xtream response
parsing. - XMLTV parser. - Repository behavior. - Sorting and
filtering. - Backup validation.

UI / integration tests where practical: - First launch. - Add local
playlist. - Add remote playlist. - Channel browsing. - Favorites. -
Search. - Settings. - RTL layout. - Player lifecycle. - Backup and
restore. - Android TV navigation.

Build verification: - Run Gradle sync if available. - Run compile /
assemble tasks. - Run unit tests. - Run lint if configured. - Fix all
errors that can be fixed in the environment.

Do not use dummy test results. Report exactly which tests ran and which
could not run.

# 23. BUILD AND DELIVERY

Provide: - Complete Android Studio project. - All Kotlin source files. -
Gradle wrapper and configuration. - Manifest and required resources. -
Localization files. - Database entities, DAOs, and migrations. - Working
navigation. - Real feature implementations. - Tests. - Debug APK build
instructions. - Release APK build instructions. - Signing
instructions. - Clear setup instructions.

If the AI environment cannot generate or attach an APK, do not pretend
it has done so. Provide the complete source project and exact steps to
build the APK.

# 24. FINAL ACCEPTANCE CHECKLIST

Before finishing, verify each item and mark it: - Implemented and
tested. - Implemented but not tested. - Partially implemented. - Not
implemented, with reason.

Checklist: 1. App builds. 2. App launches. 3. Kurdish Sorani and RTL
work. 4. Playlist import works. 5. M3U / M3U8 parsing works. 6. Xtream
Codes works with a compatible authorized server. 7. Channel browsing
works. 8. Favorites and search work. 9. Internal playback works for
supported media. 10. HLS works where supported. 11. DASH / MPD works
where supported. 12. DRM works with valid licenses and supported
devices. 13. XMLTV EPG works. 14. Multi-view works within device limits.
15. Local media browsing works. 16. Android TV navigation works where
targeted. 17. Backup and restore work. 18. No fake buttons remain. 19.
No known critical crash remains. 20. Build and test results are reported
honestly.

# 25. FINAL INSTRUCTION

Start by inspecting the workspace. Then implement the complete
application in the phases defined above.

Do not stop at a proposal or design mockup. Create and update the actual
project files.

Work carefully, preserve existing working code, avoid duplicate or
conflicting implementations, compile and test frequently, and fix errors
before proceeding.

If an essential external credential, authorized license, or
provider-specific detail is unavailable, implement the configuration
flow and clearly identify what the user must supply. Do not invent
credentials or bypass restrictions.

At the end, provide: 1. A concise summary of what was implemented. 2.
The project file structure. 3. Build and test results. 4. Any features
that remain incomplete. 5. Exact instructions for building the APK.

**The final product must be a real, stable, polished Android application
--- not merely a visual demonstration.**

------------------------------------------------------------------------

## ڕێنمایی بەکارهێنان

1.  Google AI Studio بکەرەوە.
2.  ئەگەر هەڵبژاردەی دروستکردنی پڕۆژەی کۆد هەیە، ئەوە هەڵبژێرە.
3.  هەموو ئەم پڕۆمپتە بە یەکجار دابنێ.
4.  داوای ئەوە بکە فایلەکانی پڕۆژەکە دروست بکات و لە هەمان workspace ـدا
    بەردەوام بێت.
5.  ئەگەر AI بەهۆی سنووری وەڵامەوە وەستا، پێی بڵێ: «لە هەمان شوێنەوە
    بەردەوام بە؛ فایلە تەواوکراوەکان دووبارە دروست مەکەرەوە و هیچ کاری
    تەواوکراو مەسڕەوە».

**تێبینی:** دروستکردنی ئەم ئەپە پڕۆژەیەکی گەورەی ئەندرۆیدە. پڕۆمپتەکە
هەموو داواکارییەکان دەخاتەڕوو، بەڵام جێبەجێکردنی هەموو تایبەتمەندییەکان
پێویستی بە کۆدنووسی، تاقیکردنەوە، و چاککردنەوەی قۆناغ بە قۆناغ هەیە.
