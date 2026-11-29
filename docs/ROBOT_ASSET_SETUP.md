# TalkMe 2D robot asset and holographic branding

## Design

The main screen contains a full-body robot and one microphone control. The previously
generated TalkMe robot artwork is intentionally separate from the source repository
until its binary asset is uploaded. The Android view searches the app's drawable
resources for `talkme_robot` and draws that resource if found. Without it, the
screen renders a lightweight procedural robot fallback.

The chest speech-wave mark is reused as the vector launcher icon and system splash
mark (`res/drawable/ic_launcher.xml`), with holographic mint `#5EFFD0` as the
primary accent and deep graphite `#0B141D` background.

## Install the approved image

Copy the optimized asset into:

`app/src/main/res/drawable-nodpi/talkme_robot.webp`

This image is supplied as a separate TalkMeRobotAssets.zip attachment in the
conversation. The filename must match exactly. No Gradle dependency is needed.

The existing Kotlin `TutorCharacterView` automatically loads the asset on the
next build. Motion uses a subtle body bob and a speech-state glow; it is **not**
phoneme-synchronized facial animation. Do not claim the image's mouth is animated
without separate face layers.

## Test

1. Sync in Android Studio.
2. Build and run debug APK on a device with Android 8 or newer.
3. Check full-body framing, one microphone button, mint/graphite theme,
   launcher icon and launch splash.
4. Grant the microphone permission and test local speech recognition.
5. Configure the Gemini key only for a private debug build as described in README.
   Do not ship an end-user APK with an embedded paid provider key.

The app's speech pipeline and networking are unchanged; real microphone,
model download/native build, Gemini and TTS still require device validation.
