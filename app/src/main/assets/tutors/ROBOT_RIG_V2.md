# TalkMe body-part rig v2

The original native robot uses separate head, body, left/right arm and leg sprites pivoted around neck, shoulder and ankles. This SVG rig mirrors those *separate pivot groups* for each of the existing 20 non-robot characters.

- No full-actor swaying or wobble animation. Room and microphone are independent Android views.
- Face, eyes, brows, lips, arms, hair back and both legs are independently transformed.
- Professional/age profile constrains the movement: older tutors gentle, coaches athletic, pilots salute, teachers explain, artists adjust hair, medical tutor thoughtful.
- Six fitness variants reuse the robot's native idle-motion samples on athletic characters. Idle slot selection avoids permanently raised arms.
- Mouth shapes use existing approximate visemes, not audio-to-phoneme aligned professional facial capture.
- These current SVG illustrations remain simpler than the original image-generated character. This architecture is a foundation, **not 20 newly rigged high-fidelity 3D GLB models**.

If a character's vector source does not include the standard torso/arm comments, it falls back to available groups; true retargeting requires dedicated layered source art per character.
