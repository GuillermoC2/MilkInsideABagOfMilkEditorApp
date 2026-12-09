# Technical notes

Developer documentation for Milk Photo Lab. For what the app does, see the [README](../README.md).

- [`PLAN.md`](../PLAN.md): current status and roadmap.
- [`DECISIONS.md`](../DECISIONS.md): technical and design decisions, and why they were made.

Android photo editor (Kotlin + Jetpack Compose) with real-time GPU filters (OpenGL ES 3.0).

## Architecture

```
core/gl/         EGL context, shader programs, textures, framebuffers
core/render/     FilterPipeline (runs a filter's passes), PreviewRenderer (TextureView, live),
                 OffscreenRenderer (thumbnails + full-resolution export)
core/image/      ImageLoader (decode + EXIF + 4096 px cap), ImageExporter (MediaStore)
filters/model/   FilterDefinition, FilterParam, EditState, EditHistory  ← filters are pure data
filters/library/ MilkPipeline (shared look), MilkInsideFilter, MilkOutsideFilter, FilterRegistry
data/project/    Internal gallery: one folder per photo (original.jpg, edit.json, thumb.jpg)
data/preset/     User-saved configurations (themes), all in filesDir/presets.json
ui/theme/        Design tokens (colours, type, shapes, spacing)   ← restyle the app here
ui/motion/       MotionTokens + navigation/shared-element transitions ← retune animations here
ui/components/   Custom slider, buttons, filter carousel
ui/home, ui/editor, ui/navigation
assets/shaders/  GLSL: fullscreen.vert, palette_prep.frag, palette_map.frag, present.frag
tools/filter_fit/ MilkRender.ps1: CPU port of the palette shaders to tune defaults on a PC
```

Preview, thumbnails and export all go through the same `FilterPipeline`, so the export
looks exactly like the preview. Effect sizes (pixel size, grain, sharpen radius) are expressed in
pixels at a 1080p reference (`uRefScale`), so they look the same at any resolution.

## Adding a filter

1. **Same pipeline, new look:** create a `FilterDefinition` with
   `passes = MilkPipeline.passes` and `params = MilkPipeline.params(MilkDefaults(...))`.
2. **New effect:** write a `.frag` in `assets/shaders/`, declare one `uniform float` per
   parameter, and list the params (`FilterParam(id, label, group, uniform, min, max, default)`).
3. Add it to `FilterRegistry.all`.

The slider UI, persistence, undo/redo and export all come from the definition.
`FilterRegistryTest` checks that every parameter's uniform exists in the shaders (and the other way round).

## The Milk look

Both filters reduce the photo to a **3 colour palette** by thresholding luminance (measured on
`references/`): Milk Inside `#000000 #66001F #890092` (pixelated, Bayer dither), Milk Outside
`#000000 #5B233C #CB2B2B` (full resolution, noise dither). Thresholds: Inside 0.28 / 0.68,
Outside 0.27 / 0.76. Exports are PNG so the palette stays exact.

Tune on a PC without building the app:

```
powershell tools/filter_fit/MilkRender.ps1 -In photo.jpg -Out out.png -Preset inside -Set thresholdLight=0.7
```

## Pixel UI

- Shapes: `PixelShape` (staircase corners) in `ui/theme/Shape.kt`; `PixelUnit` = size of one UI pixel.
- Fonts: Silkscreen (titles, buttons, tabs) and VT323 (labels, values), SIL OFL, see `licenses/`.
- Primitives in `ui/components/Pixel.kt`: hard drop shadows, dithered edges, pixel circles, pixel loader.
- Each filter has a `FilterUiTheme` (accent, accentMuted, background, surface, surfaceHigh); the
  editor animates the whole UI (backgrounds, sliders, tabs, buttons) to the selected filter's theme.
- Switching filter plays a glitch/pixel transition in the preview (`assets/shaders/transition_glitch.frag`,
  constants at the top of the shader; duration `MotionTokens.Duration.FILTER_TRANSITION`, 0 = off).
- The home screen has an animated background in the logo's colours
  (`assets/shaders/home_background.frag`: size, bands, speed… at the top of the shader; darkness =
  `BackgroundDim` in `ui/home/LiquidBackground.kt`). Other screens keep the plain background.
- Icons are 9x9 ASCII art in `tools/pixel_icons/icons.txt`; regenerate the drawables with
  `python tools/pixel_icons/generate.py`. Draw them with `PixelIcon`, which snaps each icon pixel
  to whole device pixels.
- To replace an icon with an image, put `ic_<name>.png` (or `.webp`) in `res/drawable-nodpi/`;
  `generate.py` then skips that icon. Pixel art should be saved at its real size (1 image pixel =
  1 art pixel, ideally 9x9): `PixelIcon` enlarges it by a whole factor without blurring. Greyscale
  images are tinted with the theme; coloured ones keep their colours.

## Build & test

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
