# Plan del proyecto

Estado actual y siguientes pasos. Las decisiones ya tomadas (y su porqué) están en
[`DECISIONS.md`](DECISIONS.md).

## Objetivo

Editor de fotos Android con dos looks propios, **Milk Inside** y **Milk Outside**, que deben
parecerse lo máximo posible a las referencias, con una interfaz pixel-art muy cuidada y fácil de
ampliar con filtros y efectos nuevos.

## Estado actual (`main`, 2026-11-30)

| Área | Estado |
|---|---|
| Importar foto (galería / cámara del sistema) | ✅ hecho (cámara sin probar en dispositivo real) |
| Motor GPU de filtros + preview en tiempo real | ✅ hecho |
| Milk Inside / Milk Outside (paleta de 3 colores) | ✅ hecho, calibrados con referencias; umbrales estimados |
| Sliders autogenerados por filtro (23 parámetros, 5 pestañas) | ✅ hecho |
| Comparar con el original (mantener pulsado / divisor) | ✅ hecho |
| Deshacer / rehacer, restablecer | ✅ hecho |
| Galería interna re-editable + autoguardado | ✅ hecho |
| Exportar PNG a resolución completa a la galería del móvil | ✅ hecho |
| UI pixel-art + tema por filtro + transición glitch | ✅ hecho (PR #1) |
| Tests unitarios (19) | ✅ pasan |

## Próximos pasos

### 1. Subestilos dentro de cada filtro ⏭️ siguiente
Botones con variantes predefinidas de cada look, inspirados en las distintas referencias.

- **Modelo:** `FilterPreset(id, nombre, overrides: Map<paramId, Float>)` dentro de
  `FilterDefinition`. Aplicar un preset = valores por defecto + overrides (una entrada de
  deshacer). Se guarda en el proyecto qué preset se eligió.
- **UI:** fila de chips pixel debajo del carrusel de filtros, con miniatura o nombre; la
  transición glitch también al cambiar de preset.
- **Propuesta de presets (a validar con el usuario):**
  - Milk Inside: *Pixel* (actual: píxel + tramado ordenado), *Limpio* (sin píxel ni tramado,
    como el supermercado), *Ruido* (tramado de ruido fino, como el bosque).
  - Milk Outside: *Grano* (actual: ruido fino, como el cangrejo), *Pixel* (bloques + ruido,
    como el gato).

### 2. Mejorar los filtros
- Si se consiguen fotos **originales** de las referencias: reajustar umbrales y tramado con
  `tools/filter_fit/MilkRender.ps1` (ahora son estimaciones).
- Valorar **auto-exposición** opcional (normalizar la luminancia por imagen) para que fotos muy
  claras u oscuras no caigan casi enteras en un solo color.
- Valorar **umbral suave** (borde entre colores con tramado más ancho) y paletas de 4 colores.

### 3. Interfaz
- Rediseño de la galería (Home) al nivel del editor: estado vacío ilustrado en pixel-art,
  borrar sin diálogo con deshacer.
- ~~**Icono de la app**: sigue siendo el de la plantilla de Android Studio → icono pixel propio.~~ ✅ hecho
- Zoom con pellizco en la preview.
- Elegir formato al exportar (PNG/JPEG) y opción de **compartir** directamente.
- Más transiciones y microanimaciones (abrir foto, exportar, deshacer).

### 4. Calidad y deuda técnica
- Test instrumentado que compare el render de la GPU con `MilkRender.ps1` / valores esperados.
- Probar en **dispositivo real**: cámara, rendimiento con fotos 4K, Android ≤ 9 (permiso de
  escritura al exportar).
- Las etiquetas de los parámetros están en Kotlin (español); moverlas a `strings.xml` si se
  traduce la app.
- Revisar la build `release` (minificación) antes de publicar.

## Cómo trabajamos

- Cambios grandes en una rama `feature/…` → pull request → merge a `main`.
- Antes de cada commit: `./gradlew testDebugUnitTest assembleDebug` y prueba en el emulador.
- Commits con la cuenta GuillermoC2.
- Al cerrar un paso de este plan: marcarlo aquí y, si hubo una decisión relevante, añadirla a
  `DECISIONS.md`.
