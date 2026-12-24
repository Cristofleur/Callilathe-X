# R01 — The Lucid Instrument
Source candidate. Based on the field-manual-focus branch and main v25 baseline. Not a release.

## Changes
- Help opens as a full-screen modal retaining the current chamber composition.
- Contextual manual topics prioritize the requested topic and link to the relevant tool or subtab.
- Chamber back history returns to its caller, excluding transient help and stale workstation routes without a project.
- Form & Phantom and Editions selection is shared with the ViewModel, including Batch help.
- Command shows plain-language purposes and exposes search matches across collapsed sections.
- Eight new manual articles; help buttons on Multiplication, Experimental Lab, Specimen, Identity & Batch, Workflow and Personalization.
- Five new regression tests.

## Preservation
No application ID, version, signing, Room schema, assets, font data, renderer or release configuration intentionally changed. This branch must not replace a Play-signed app with a debug-signed build.

## Acceptance gate (pending)
Android SDK/Gradle/emulator unavailable in the editing environment; no automated test or APK build claimed.
Run :app:testDebugUnitTest :app:assembleDebug and the existing instrumented Compose UI tests.
On phone-sized screens: open a project; choose a non-default tab and edit; open contextual help; dismiss and confirm state persists. Open a different lesson from the manual and verify its destination. Try help from a project-free Archive, and inspect nested chamber Back behavior. Verify Command search and absence of overlapping controls at narrow widths and enlarged font scales. Confirm legacy header layouts, insets, TalkBack, portrait/landscape, backups, and all existing features. Build and verify with the original signing/update route before distribution.
