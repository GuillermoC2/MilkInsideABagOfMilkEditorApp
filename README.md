<p align="center">
  <img src="app/src/main/res/drawable-nodpi/logo_milk_photo_lab.png" alt="Milk Photo Lab" width="520">
</p>

<p align="center">
  <b>Filtros de foto inspirados en <i>Milk inside a bag of milk</i> y <i>Milk outside a bag of milk</i></b><br>
  <i>Photo filters inspired by Milk inside a bag of milk and Milk outside a bag of milk</i>
</p>

<p align="center">
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white">
</p>

<p align="center">
  <a href="#español">Español</a> · <a href="#english">English</a>
</p>

<table align="center">
  <tr>
    <td align="center"><img src="docs/screenshots/inside.jpg" width="160" alt="Milk Inside"></td>
    <td align="center"><img src="docs/screenshots/outside.jpg" width="160" alt="Milk Outside"></td>
    <td align="center"><img src="docs/screenshots/theme.jpg" width="160" alt="Tema propio / Custom theme"></td>
    <td align="center"><img src="docs/screenshots/compare.jpg" width="160" alt="Antes y después / Before and after"></td>
    <td align="center"><img src="docs/screenshots/home.jpg" width="160" alt="Galería / Gallery"></td>
  </tr>
  <tr>
    <td align="center"><sub>Milk Inside</sub></td>
    <td align="center"><sub>Milk Outside</sub></td>
    <td align="center"><sub>Tus temas<br>Your themes</sub></td>
    <td align="center"><sub>Antes / después<br>Before / after</sub></td>
    <td align="center"><sub>Galería<br>Gallery</sub></td>
  </tr>
</table>

---

## Español

**Milk Photo Lab** es una app de filtros para Android inspirada en *Milk inside a bag of milk
inside a bag of milk* y *Milk outside a bag of milk outside a bag of milk*, las novelas visuales
de Nikita Kryukov. Convierte cualquier foto en una escena con la estética de los juegos: paletas
de tres colores, tramado retro y píxeles bien marcados.

### Qué puedes hacer

- **Dos filtros fieles a los juegos.** *Milk Inside*, en morados y granates, con pixelado y
  tramado ordenado. *Milk Outside*, en rojos y ciruela, con grano fino. Las paletas están
  ajustadas para parecerse lo más posible a los originales.
- **Ajustes en tiempo real.** 23 controles en 5 pestañas (Global, Tono, Color, Retro y Detalle):
  rotar la paleta, cambiar cada color, pixelado, tramado, grano, viñeta… Los cambios se ven al
  instante.
- **Tus propios temas.** Guarda tus ajustes con un nombre y úsalos en cualquier foto.
- **Antes y después.** Mantén pulsada la foto para ver el original, o activa el divisor para
  comparar. Pellizca para hacer zoom.
- **Sin miedo a equivocarte.** Puedes deshacer y rehacer, y cada foto se guarda sola en la galería
  de la app para seguir editándola cuando quieras.
- **Exporta a resolución completa** en PNG, directamente a la galería del móvil.
- **Interfaz pixel-art** que cambia de color con cada filtro, con una transición *glitch* al pasar
  de uno a otro.
- **Privada.** Todo se procesa en tu móvil: la app no usa internet.

### Descarga

Descarga el APK de la última versión en [**Releases**](https://github.com/GuillermoC2/MilkInsideABagOfMilkEditorApp/releases)
e instálalo en tu móvil (Android 7.0 o superior). Es posible que Android te pida permitir la
instalación de apps de origen desconocido.

### Cómo se usa

1. Elige una foto de tu galería o haz una con la cámara.
2. Toca **Milk Inside** o **Milk Outside**.
3. Ajusta los controles a tu gusto. Un doble toque en un control lo devuelve a su valor inicial.
4. Si te gusta el resultado, pulsa **+** para guardarlo como tema.
5. Pulsa el botón de exportar para guardar la foto en tu galería.

### Aviso

Proyecto creado por fans, sin relación con Nikita Kryukov ni con los juegos originales.

---

## English

**Milk Photo Lab** is an Android photo filter app inspired by *Milk inside a bag of milk inside a
bag of milk* and *Milk outside a bag of milk outside a bag of milk*, the visual novels by Nikita
Kryukov. It turns any photo into a scene with the games' look: three-colour palettes, retro
dithering and crisp pixels.

### Features

- **Two filters true to the games.** *Milk Inside*, in purples and maroons, with pixelation and
  ordered dithering. *Milk Outside*, in reds and plum, with fine grain. The palettes are tuned to
  look as close to the originals as possible.
- **Real-time adjustments.** 23 controls in 5 tabs (Global, Tone, Colour, Retro and Detail):
  rotate the palette, change each colour, pixelation, dithering, grain, vignette… Every change
  shows up instantly.
- **Your own themes.** Save your settings under a name and use them on any photo.
- **Before and after.** Press and hold the photo to see the original, or turn on the divider to
  compare. Pinch to zoom.
- **No fear of mistakes.** Undo and redo, and every photo is saved automatically in the app's
  gallery so you can keep editing it later.
- **Full-resolution export** as PNG, straight to your phone's gallery.
- **Pixel-art interface** that changes colour with each filter, with a *glitch* transition when
  you switch.
- **Private.** Everything is processed on your phone: the app doesn't use the internet.

### Download

Get the APK of the latest version from [**Releases**](https://github.com/GuillermoC2/MilkInsideABagOfMilkEditorApp/releases)
and install it on your phone (Android 7.0 or newer). Android may ask you to allow installing apps
from unknown sources.

The interface is currently in Spanish.

### How to use it

1. Pick a photo from your gallery or take one with the camera.
2. Tap **Milk Inside** or **Milk Outside**.
3. Adjust the controls as you like. Double-tap a control to set it back to its starting value.
4. Like the result? Tap **+** to save it as a theme.
5. Tap the export button to save the photo to your gallery.

### Disclaimer

Fan-made project, not affiliated with Nikita Kryukov or the original games.

---

## Para desarrolladores · For developers

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Arquitectura, cómo añadir filtros y otras notas técnicas · Architecture, adding filters and other
technical notes: [`docs/TECHNICAL.md`](docs/TECHNICAL.md).

Fuentes · Fonts: [Silkscreen](licenses/OFL-Silkscreen.txt) y/and [VT323](licenses/OFL-VT323.txt),
SIL Open Font License.
