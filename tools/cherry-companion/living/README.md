# Living Cherry motion study 01

Offline artwork review outside the Android build. The foreground is an original orthographic Blender model with five separately rendered transparent layers. The display, shadow, lighting accents, independent rotations and curved eye and mouth strokes run locally. The warm studio setting belongs only to the demo. It has no camera, sound, network dependency, ledger access or AI calls.

## Rebuild

From this directory with Blender 4.3.2, Node 24, @napi-rs/canvas 0.1.100 available to Node, and FFmpeg with libx264. Write the build to a temporary directory outside the app.

```sh
set -eo pipefail
out="$(mktemp -d)"
blender -b -t 8 --factory-startup --python-exit-code 1 -P studio.py -- "$out" 900 240 parts
node pack.mjs "$out"
node export.cjs "$out"
node export.cjs "$out" --video | ffmpeg -v error -f rawvideo -pixel_format rgba -video_size 1008x960 -framerate 30 -i - -vf 'scale=1008:960:out_color_matrix=bt709,format=yuv420p' -colorspace bt709 -color_primaries bt709 -color_trc bt709 -c:v libx264 -threads 5 -crf 15 -preset fast -movflags +faststart "$out/LivingCherry.mp4"
ffmpeg -v error -xerror -i "$out/LivingCherry.mp4" -f null -
ffprobe -v error -show_entries stream=nb_frames,width,height,duration -of csv "$out/LivingCherry.mp4"
```

Open LivingCherry.html offline in a modern browser. Choose auto, idle, typing, thinking, reply or completion. Tap the character to greet. Reduced motion starts paused. Hidden tabs suspend the frame loop. export.cjs exercises the same drawing code and selection callbacks using a minimal DOM substitute. It also exports the static 160 px Home candidate. It cannot measure phone performance.

## Timing and handoff

Auto mode runs a scripted 12.8 s cycle. Idle leads into typing at 2.1 s, thinking at 4.54 s, a reply at 7.04 s, a nod and smile at 9.48 s, then idle at 11.55 s. These are simulated cues only. On Android drive poses from the existing activity reducer, honor stop, error and reduced motion, and reserve completion for a confirmed result. The movie and desktop set are for review only.

For Android, use only the small asset on Home. Lazily acquire the cropped layers for expanded chat, keep a single shared set and release it when unused. At 4 bytes per pixel, the five layers need 3,103,272 bytes and the small asset 102,400. This estimate excludes framework memory, row padding, duplicates, GPU copies and surfaces. Measure cold and warm open, repeated open and close, background and resume, scrolling, typing, stop and ledger entry against Preview 54 before accepting any performance claim.
