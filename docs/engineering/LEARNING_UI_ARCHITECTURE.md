# TalkMe XML learning UI architecture (incremental refactor)

## Single Activity

`MainActivity` is the only Activity declared in `AndroidManifest.xml`.
Its XML NavHost hosts `LearningFlowFragment` and the preserved
`ChatFragment` full-screen AI Tutor.

## Separation of concerns

- `domain/LearningCatalog.kt`: Android-free language list (13), CEFR levels,
  lesson catalog and ordered reading/listening/speaking/writing skills.
- `domain/LearnerPreferences.kt`: persistence abstraction and immutable settings.
- `data/AndroidLearnerPreferences.kt`: Android SharedPreferences adapter.
- `presentation/LearningOptionRenderer.kt`: shared XML option/card renderer.
- `presentation/LearningFlowFragment.kt`: navigation and screen event wiring.
- `res/layout/screen_*.xml`: dedicated XML screens.
- `presentation/ChatFragment.kt`: original AI Tutor. Intentionally unchanged.

## SOLID assessment

- SRP: catalog, persistence and reusable card rendering are now separate.
  The learning Fragment remains too large and still coordinates many features.
- OCP: add language/lesson entries to catalog without changing adapters.
  Adding a new screen still changes the Fragment mapping.
- LSP/ISP: small domain settings contract allows alternate implementations.
- DIP: a domain preference interface exists, but the Fragment currently
  creates the Android adapter directly; Hilt constructor injection is future work.

## Not yet production-complete

Google/Telegram OAuth, multilingual translated XML strings, audio lesson content,
scenario-specific AI prompting, honest assessed progress persistence, and AI
writing feedback need dedicated implementations and tests. A UI selection or
confirmation is not equivalent to a completed authenticated lesson.

## Verification

`bash ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-daemon`
is the CI command. Check the latest GitHub Actions result; this document does
not assert that the build passed.
