# TalkMe Tutor Character Previews (21)

Brand: **TalkMe** only. Legacy placeholder label *Menag* is not used.

These are 21 separate, **vector SVG full-body visual concept previews**, assembled with consistent graphite, purple and mint light, chrome accents and gentle CSS idle/blink/wave animations. They load offline into `screen_tutor_preview.xml` via a local WebView with JavaScript disabled.

**Limitations**: These are *not* rigged 3D meshes/GLB, and cannot be rotated freely in real 3D. They are a lightweight 2.5D prototype. The original full-screen TalkMe Robot `ChatFragment`, `TutorCharacterView`, splash and app icon are unchanged. Selecting a new tutor saves the design preference, but current AI conversation still shows the original robot; no fake hookup.

## Further implementation
1. For a production 3D avatar, generate a textured GLB from multi-view turnarounds.
2. Rig with a humanoid skeleton, blendshapes for phonemes/emotions, and ~30 reusable motion clips.
3. Keep the original microphone / STT / TTS / Gemini pipeline and swap rendering only once stable.
4. For Android, render via a lightweight glTF runtime and test memory/performance on real devices.

Each `<slug>.svg` is independent, text-editable, and fully scalable without raster upscaling.