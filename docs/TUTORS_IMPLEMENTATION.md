# TalkMe character integration

The Android app remains Single Activity with XML navigation and two core fragments: LearningFlowFragment for Home, the character gallery and the preview; ChatFragment for full-screen voice conversation. The chosen tutor persists in AndroidLearnerPreferences, is resolved by TutorCatalog, and renders behind the original single microphone and transcript.

The reusable TutorAvatarStage displays bundled SVG assets offline, while TutorRoomBuilder injects accent-matched rooms for roles including classroom, library, clinic, tech lab, kitchen, office, travel, music studio, gym and space station. The Phase data (speaking, listening, transcribing) drives CSS speech and gesture animations. No network resources are fetched by the avatar renderer.

These visuals are 2.5D and cannot rotate 360 degrees like real meshes. Original robot remains on TutorCharacterView. For equivalent rigged 3D, each character needs GLB geometry, skeleton, viseme shapes and real-time renderer.

CI: bash ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon.
