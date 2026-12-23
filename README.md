# Naal (நாள்)

An Android home screen built around the Tamil daily tear-off calendar.

- **Calendar:** the Tamil and English date, thithi, star, festivals, Pournami, Amavasai and muhurtham days, with Rahu kalam, Yamagandam and Nalla neram. Pull the sheet down to tear it and see the next day.
- **Pages:** swipe right for the Tamil month calendar, and left for your own pages of apps and widgets.
- **Street:** a Tamil street that shows the hour by itself, changes with the Tamil month, and has its own scenes for 17 festivals.
- **People:** a boy who lives in the street. He does something small when the home screen opens and every hour or so, reminds you to drink water, and answers when you tap him. Akka comes to tell the time, and thatha comes to say a Thirukkural, the day's thagaval or a story with a moral (`assets/stories.txt`, written for Naal).
- **Apps:** your own apps with their original icons, a search, and Tamil names for everyday apps. Hold an app to add it to the home screen, remove it, or uninstall it.

It works on Android 8 and later. It has no ads and no accounts, and uses the internet only to look for a newer version of itself.

## Install

Download the APK from the newest [release](../../releases/latest), open it, and choose **Set as home app** in Naal's settings (swipe up, then the round button).

In Tamil he, akka and thatha speak with Naal's own recordings, made ahead of time with AI4Bharat's Indic-TTS voices (see `tools/voices`). In English they speak with the phone's own voices. He listens with the phone's own speech-to-text, only after you tap him. For both to work offline, the phone needs the English (India) voice and the offline speech pack. Naal's settings have a button for each.

## Build

Every push to `main` is built by [Build APK](.github/workflows/build.yml) and published as a release. Pull requests are built and also tried on a blank Android 11 phone; the pictures are kept with the run.

To let new versions install over old ones, add an Actions secret named `KEYSTORE_PASSWORD` with 16 or more characters. The first main build after that makes the signing key once and keeps it, locked with that password, on the `signing-key` branch. Until then each build has a throwaway key.

## How it is put together

| Part | Where |
| --- | --- |
| Tamil calendar, kolam, words | `app/src/main/java/com/bspblueprint/naal/calendar` |
| Street drawing code | `app/src/main/assets/scene`, opened for a moment by `scene/ScenePainter.kt` and kept as a picture |
| What the people do | `stage/Stage.kt` |
| Questions and answers | `talk/Brain.kt` |
| 3D people | `tools/character`: `render.py` draws every frame with Blender (`pip install bpy`), `export.py` puts them in the app |

Moon-based festival dates and muhurtham days are lists that end in December 2027 (`CalendarData.kt`). Tamil months and the festivals that follow the sun go on by themselves.

## Credits

Thirukkural meanings: Kalaignar M. Karunanidhi (Tamil), whose works were nationalised by the Tamil Nadu government in 2024, and W. H. Drew and John Lazarus (English). Fonts: Baloo Thambi 2 and Mukta Malar by Ek Type, under the SIL Open Font License (see `licenses`). The street and the people were made for Naal.
