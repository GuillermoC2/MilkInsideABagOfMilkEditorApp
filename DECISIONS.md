# Registro de decisiones

Decisiones técnicas y de diseño del proyecto, con su porqué. Cada entrada: **contexto → decisión →
motivo → consecuencias**. Si una decisión se revisa, no se borra: se marca como *sustituida* y se
añade una nueva entrada que la reemplaza.

Estados: ✅ vigente · 🔁 sustituida

---

## D01 · Jetpack Compose para toda la UI ✅
*2026-11-29*

- **Contexto:** se pedía máxima libertad de diseño y animaciones cuidadas.
- **Decisión:** UI 100 % Compose (ya venía en la plantilla), sin XML de layouts.
- **Motivo:** animaciones declarativas (`animate*AsState`, `AnimatedContent`, transiciones
  compartidas) y componentes propios dibujados en `Canvas` sin pelearse con Views.
- **Consecuencias:** los componentes "de marca" (slider, botones, pestañas) son propios, no
  Material. Material 3 solo se usa para diálogos y snackbars, adaptado al tema.

## D02 · Motor de filtros en OpenGL ES 3.0 con shaders GLSL propios ✅
*2026-11-29*

- **Contexto:** sliders con resultado en tiempo real sobre fotos de hasta ~4K; minSdk 24.
- **Decisión:** pipeline propio de pasadas GLSL (`core/gl`, `core/render`), sin librerías de filtros.
- **Motivo:** mover un slider solo cambia *uniforms* → redibujado en GPU en milisegundos.
  AGSL obligaría a minSdk 33; GPUImage está abandonada y limita las pasadas.
- **Alternativas descartadas:** AGSL/RenderEffect, GPUImage, procesado en CPU.
- **Consecuencias:** hay que mantener código EGL/GL (hilos, contextos, FBOs) y vigilar la
  compatibilidad de GLSL entre GPUs (hash entero en lugar de `sin()`, etc.).

## D03 · Preview en `TextureView` con hilo EGL propio ✅
*2026-11-29*

- **Decisión:** `PreviewRenderer` dibuja en un `TextureView` embebido con `AndroidView`, en un
  `HandlerThread` con su propio contexto EGL; los redibujados se agrupan (coalescing).
- **Motivo:** a diferencia de `GLSurfaceView`, un `TextureView` se puede animar, hacer
  transparente y usar dentro de transiciones de Compose.
- **Consecuencias:** el renderer gestiona a mano el ciclo de vida de la superficie.

## D04 · El mismo pipeline para preview, miniaturas y exportación ✅
*2026-11-29*

- **Decisión:** `FilterPipeline` se usa en pantalla (`PreviewRenderer`) y fuera de pantalla
  (`OffscreenRenderer`) para miniaturas y export a resolución completa.
- **Motivo:** lo que se ve es exactamente lo que se exporta.
- **Consecuencias:** los efectos con tamaño (píxel, tramado, grano, nitidez) se expresan en
  "píxeles a 1080p de referencia" (`uRefScale`) para verse igual a cualquier resolución. La
  semilla del ruido es fija (`DEFAULT_SEED`).

## D05 · Filtros definidos como datos ✅
*2026-11-29*

- **Decisión:** un filtro es un `FilterDefinition` (pasadas de shader + lista de `FilterParam`
  con rango, valor por defecto, tipo y unidad). La UI de sliders, el guardado, deshacer/rehacer y
  la exportación se generan a partir de él.
- **Motivo:** añadir un filtro o un parámetro no debe requerir tocar la UI.
- **Consecuencias:** cada parámetro es un `uniform float`. `FilterRegistryTest` comprueba que todos
  los parámetros existen en los shaders y viceversa. Los valores guardados son
  `Map<id, Float>`; los que falten toman su valor por defecto (compatibilidad hacia atrás).

## D06 · Galería interna en carpetas + JSON, detrás de una interfaz ✅
*2026-11-29*

- **Decisión:** `filesDir/projects/<id>/{original.jpg, edit.json, thumb.jpg}` con
  kotlinx.serialization, accedido solo a través de `ProjectRepository`.
- **Motivo:** sin procesamiento de anotaciones (menos fricción con AGP 9), proyectos
  autocontenidos y re-editables.
- **Alternativa descartada (por ahora):** Room. Se puede cambiar sin tocar la UI.
- **Consecuencias:** se guarda el original (EXIF ya aplicado, ≤ 4096 px) y los ajustes, no el
  render final; la imagen final se genera al exportar.

## D07 · Inyección de dependencias manual ✅
*2026-11-29*

- **Decisión:** `AppContainer` creado en `MilkApp`.
- **Motivo:** suficiente para el tamaño actual; evita KSP/Hilt.
- **Consecuencias:** migrable a Hilt si el proyecto crece.

## D08 · Entrada de fotos con Photo Picker y la cámara del sistema ✅
*2026-11-29*

- **Decisión:** `PickVisualMedia` (con backport a API 24) y `TakePicture` + `FileProvider`.
- **Motivo:** sin permisos de lectura de almacenamiento; mínimo código.
- **Consecuencias:** no hay cámara propia con filtro en vivo (posible ampliación con CameraX).

## D09 · Kotlin 2.3.21 ✅
*2026-11-29*

- **Decisión:** subir Kotlin de 2.2.10 (plantilla) a 2.3.21.
- **Motivo:** compatibilidad con las versiones actuales de kotlinx.serialization, Navigation y
  Lifecycle.

## D10 · Primer look: degradado morado (gradient map) 🔁
*2026-11-29 · sustituida por D11*

- Se modeló el filtro como gradiente de color por luminancia + posterizado + grano.
  El usuario lo rechazó: no se parecía a las referencias.

## D11 · Los filtros Milk son una cuantización a paleta de 3 colores ✅
*2026-11-29*

- **Contexto:** al analizar las referencias (`references/`, solo resultados, sin originales)
  se vio que contienen **exactamente 3 colores planos**.
- **Decisión:** pipeline de 2 pasadas (`palette_prep.frag` → `palette_map.frag`): luminancia
  (con pixelado, suavizado, nitidez, exposición, contraste, gamma) → tramado → 2 umbrales →
  paleta. Cada color de la paleta es ajustable (matiz/saturación/brillo).
- **Paletas medidas:** Milk Inside `#000000 #66001F #890092`; Milk Outside
  `#000000 #5B233C #CB2B2B`. `PaletteTest` verifica que los valores por defecto las reproducen.
- **Consecuencias:** los umbrales son una **estimación** (no hay fotos originales). Si aparecen
  originales, se reajustan.

## D12 · Valores por defecto de Milk Inside ajustados a gusto del usuario ✅
*2026-11-29*

- **Decisión:** umbrales 0,25/0,75 → **0,28/0,68** y píxel 4 → **6 px**.
- **Motivo:** el usuario quería menos granate y más pixelado que lo medido en las referencias.
- **Estado actual:** Inside 0,28/0,68, píxel 6, tramado ordenado 0,3 · Outside 0,27/0,76, sin
  píxel, tramado de ruido 0,45.

## D13 · Exportar en PNG ✅
*2026-11-29*

- **Motivo:** JPEG convierte los colores planos y el tramado de 1 px en colores fuera de paleta
  y artefactos. PNG conserva la paleta exacta (verificado: 3 colores en la imagen exportada).
- **Consecuencias:** archivos algo más grandes; `ExportFormat.JPEG` sigue disponible en código.

## D14 · Herramienta de ajuste en PC en PowerShell/C# ✅
*2026-11-29*

- **Decisión:** `tools/filter_fit/MilkRender.ps1`, un port en CPU de los shaders de paleta.
- **Motivo:** en este equipo no hay numpy/Pillow; System.Drawing viene con Windows.
- **Consecuencias:** sus presets deben mantenerse **sincronizados a mano** con
  `MilkInsideFilter.kt` / `MilkOutsideFilter.kt`.

## D15 · Estética pixel-art en toda la UI ✅
*2026-11-29*

- **Decisión:**
  - Esquinas en escalera (`PixelShape`) en lugar de redondeadas; `PixelUnit` = 3 dp.
  - Fuentes pixel con licencia SIL OFL: **Silkscreen** (títulos, botones, pestañas) y **VT323**
    (etiquetas y números; es monoespaciada y no "baila" al arrastrar).
  - Sombras duras sin difuminado, degradados con tramado (`DitherEdge`), loader de bloques.
  - Iconos como **arte ASCII** editable (`tools/pixel_icons/icons.txt` → `generate.py`), en
    rejilla impar de 9×9 (simétricos con columna central). Un píxel del icono = `PixelUnit`
    redondeado a píxeles enteros del dispositivo (`PixelIcon`), para que no se emborronen.
    `PixelIcon` acepta también imágenes (PNG/WebP), porque los iconos podrían sustituirse por
    imágenes: se amplían por un factor entero sin suavizado, y solo se tiñen si son en grises.
- **Consecuencias:** Material necesita formas basadas en esquinas, así que diálogos y snackbars
  usan un corte diagonal (`CutCornerShape`) como aproximación.

## D16 · Diseño del slider ✅
*2026-11-29*

- **Decisión:** la barra es tan alta como el círculo (que queda dentro); círculo pixel en el
  color de acento del filtro con contorno negro y brillo; barra en el color apagado del filtro;
  movimiento por píxeles; interacción relativa; doble toque restablece; imán en el valor por
  defecto con vibración.
- **Historia:** se probó oscurecer la barra (rechazado) y un círculo blanco (rechazado).

## D17 · Tema de interfaz por filtro (`FilterUiTheme`) ✅
*2026-11-29*

- **Decisión:** cada filtro define acento, acento apagado, fondo, panel y tarjetas. El editor
  anima toda la UI hacia el tema del filtro seleccionado.
- **Valores:** Inside violeta muy oscuro (`#0E0715` / panel `#1A0C24`); Outside vino oscuro
  (`#150A0F` / panel `#26111A`). La galería usa el tema de Inside.
- **Historia:** el fondo pasó por gris → casi negro (rechazado) → morado → algo más oscuro.

## D18 · Transición glitch al cambiar de filtro, solo en la preview ✅
*2026-11-29*

- **Decisión:** `transition_glitch.frag` mezcla el último fotograma del filtro anterior con el
  nuevo: pixelado creciente/decreciente, franjas desplazadas, separación RGB, sustitución por
  bloques. Duración en `MotionTokens.Duration.FILTER_TRANSITION` (0 = desactivada).
- **Consecuencias:** no afecta a exportación ni miniaturas; no se reproduce al abrir una foto.

## D19 · Flujo de Git ✅
*2026-11-29*

- **Identidad:** commits como `GuillermoC2 <284238125+GuillermoC2@users.noreply.github.com>`,
  configurado solo en este repositorio (la identidad global queda intacta).
- **Referencias:** `references/` no se versiona (está en `.gitignore` y se purgó del historial).
- **Ramas:** cambios grandes en una rama `feature/…` y merge a `main` mediante pull request
  (primer caso: PR #1, `feature/pixel-ui`).
- **`.gitattributes`:** `gradlew` siempre LF; imágenes, `.jar` y `.ttf` como binarios.
