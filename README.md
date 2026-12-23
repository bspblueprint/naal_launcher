# Naal (நாள்)

An Android home screen built around the Tamil daily tear-off calendar.

- **Calendar:** the Tamil and English date, thithi, star, festivals, Pournami, Amavasai and muhurtham days, with Rahu kalam, Yamagandam and Nalla neram. Pull the sheet down to tear it and see the next day.
- **Pages:** swipe right for the Tamil month calendar, and left for your own pages of apps and widgets.
- **Street:** a Tamil street that shows the hour by itself, changes with the Tamil month, and has its own scenes for 17 festivals.
- **People:** a boy who lives in the street. He does something small when the home screen opens and every hour or so, reminds you to drink water, and answers when you tap him. He comes along to every page and finds a free spot to stand, or sits on an app icon. Akka comes to tell the time, and thatha comes to say a Thirukkural, the day's thagaval or a story with a moral (`assets/stories.txt`, written for Naal).
- **What he can do for you:** in Tamil or English, offline. "Open WhatsApp", "Call Amma" (he shows the name and calls only after your tap), torch, volume, alarms and timers, "I drank water", battery, sums, days left, the calendar, the black theme, and fun: dance, sing, a joke, a riddle, or sleep. Tap him and say "What can I ask" for the list.
- **Notifications:** if you switch it on, he says which app a notification came from while the home screen is open. Only the app's name, never the message.
- **Apps:** your own apps with their original icons, a search, and Tamil names for everyday apps. Hold an app to add it to the home screen, remove it, or uninstall it.

It works on Android 8 and later. It has no ads and no accounts, and uses the internet only to look for a newer version of itself.

## Install

Download the APK from the newest [release](../../releases/latest), open it, and choose **Set as home app** in Naal's settings (hold an empty spot of the home screen, then **Naal settings**). Android asks for each permission only when you use what needs it.

In Tamil he, akka and thatha speak with Naal's own recordings, made ahead of time with AI4Bharat's Indic-TTS voices (see `tools/voices`). In English they speak with the phone's own voices. He listens only after you tap him: in Tamil with a listening model inside Naal, in English with the phone's own speech-to-text. For English to work offline, the phone needs the English (India) voice and the offline speech pack. Naal's settings have a button for each.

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
| Commands | `talk/Orders.kt` works out what is asked, `talk/Doer.kt` does it |
| Where he stands on each page | `apps/Seat.kt` |
| Notifications | `notice/Bell.kt` |
| Recorded voices | `tools/voices`: `make.py` speaks, `sing.py` sings, `pack.py` puts the recordings in the app |
| 3D people | `tools/character`: `render.py` draws every frame with Blender (`pip install bpy`), `export.py` puts them in the app |

Moon-based festival dates and muhurtham days are lists that end in December 2027 (`CalendarData.kt`). Tamil months and the festivals that follow the sun go on by themselves.

## Credits and licences

Created by Karunakaran Radhakrishnan. Naal's own code, drawings, people, stories, songs, jokes and riddles are open source under the [MIT licence](LICENSE). Parts made by others keep their own licences:

| Part | By | Licence |
| --- | --- | --- |
| Tamil voices (the recordings) | Indic-TTS by AI4Bharat, from recordings by IIT Madras | MIT |
| Tamil listening model | IndicConformer by AI4Bharat | MIT |
| The engine that runs it | ONNX Runtime by Microsoft | MIT |
| Fonts, Baloo Thambi 2 and Mukta Malar | Ek Type | SIL Open Font License |
| Android building blocks | AndroidX, Jetpack Compose and Kotlin, by Google and JetBrains | Apache License 2.0 |
| Thirukkural meanings in Tamil | Kalaignar M. Karunanidhi, whose works were nationalised by the Tamil Nadu government in 2024 | |
| Thirukkural in English | W. H. Drew and John Lazarus | Public domain |

The licence texts are in [`licenses`](licenses).
