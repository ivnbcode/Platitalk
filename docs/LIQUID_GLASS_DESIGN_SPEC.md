# Guía Técnica y Parámetros de Diseño: Liquid Glass Real

> **Fuente de estudio:** Análisis completo de la biblioteca de 212 prompts y documentación técnica de [liquidglassdesign.com/prompts](https://liquidglassdesign.com/prompts) y sus guías de óptica, Figma, CSS/SVG, accesibilidad y librerías open-source (actualizado a iOS 26 / iOS 27).
> **Propósito:** Manual de consulta permanente para diseñar, escribir prompts y programar **Liquid Glass verdadero** (refracción óptica y comportamiento físico), evitando caer en *glassmorphism* genérico.

---

## 1. Qué es realmente Liquid Glass (y por qué casi todos los prompts fallan)

### El hallazgo clave al analizar los 212 prompts de `liquidglassdesign.com/prompts`
Al revisar la librería de prompts del sitio (cada entrada sigue el formato `Prompt + Negative + Parameters: --ar ... --style raw --stylize ...`), se detecta un patrón crítico que el propio sitio documenta:
- La gran mayoría de los prompts de galería usan palabras como **`frosted`** (151/191 en su auditoría) y **`glassmorphism`** (104/191), y **ninguno** menciona *refraction*, *dispersion* o *caustics*.
- Esos prompts son excelentes para **paleta, composición, atmósfera y mood**, pero por sí solos generan **glassmorphism** (vidrio esmerilado plano estilo 2020–2021), **no Liquid Glass real**.

### Definición real de Liquid Glass
Liquid Glass **no es un filtro estático ni un esquema de color**: es un **material óptico y dinámico** que se comporta como una lente física delgada flotando sobre el contenido.

| Dimensión | Glassmorphism clásico (2020) | Liquid Glass real (iOS 26 / iOS 27) |
| :--- | :--- | :--- |
| **Óptica central vs. borde** | Blur uniforme en todo el panel; el fondo solo sobrevive como mancha de color. | **Centro claro o con blur suave** + **refracción/lente en el borde curvo**: las líneas rectas detrás se doblan y magnifican al cruzar el perímetro. |
| **Borde / Rim light** | Trazo uniforme de `1px` blanco semitransparente alrededor de todo el perímetro. | **Resalte especular direccional** (brillante del lado de la luz, tenue o ausente en el opuesto) + **borde oscurecido** (*Linear Burn* en iOS 27) para separación física. |
| **Dispersión cromática** | No existe. | Sutil separación RGB (*chromatic dispersion*) **únicamente** en la curvatura externa del borde, nunca arcoíris grueso. |
| **Adaptación al fondo** | Estático: mantiene siempre el mismo relleno y el mismo color de texto. | **Adaptativo en tiempo real**: ajusta tinta, luminosidad, sombra y contraste de íconos/texto según si pasa sobre contenido claro u oscuro. |
| **Movimiento e interacción** | Desliza o hace fade manteniendo forma rígida. | **Iluminación interna al tocar** (*glow* desde el dedo), compresión elástica, **fusión y morphing** entre formas cercanas en un mismo contenedor. |
| **Dónde se usa** | Se aplica a todo: cards, dashboards, listas, fondos completos. | **Estrictamente reservado a la capa funcional** (controles y navegación flotante). **Nunca** en la capa de contenido ni *glass sobre glass*. |

### Test rápido de verificación visual (Checklist de 7 puntos)
Para comprobar si una pantalla o render es Liquid Glass real o simple glassmorphism:
1. **Línea recta detrás del borde:** Busca texto, una línea de mapa o borde de tarjeta cruzando el perímetro del vidrio. Si se **curva/dobla en el borde** y sigue recta en el centro → Liquid Glass. Si solo se difumina → Glassmorphism.
2. **Asimetría del borde:** ¿Hay una dirección clara de luz (borde superior brillante, borde opuesto más suave y un micro-bisel oscuro de separación)?
3. **Claridad central:** ¿El blur es bajo en controles pequeños para que exista detalle nítido que refractar?
4. **Franja cromática sutil:** ¿Existe una micro-dispersión prismática apenas perceptible en los bordes curvos (opcional, muy baja)?
5. **Capa arquitectónica:** ¿El vidrio está solo en controles flotantes (barra inferior, pill de búsqueda, toolbar, botones flotantes, knobs activos) y NO en listas/tablas?
6. **Sin vidrio sobre vidrio:** ¿Evita colocar botones/chips de vidrio dentro de una tarjeta que ya es de vidrio?
7. **Contraste del texto/íconos:** ¿El contenido sobre el vidrio pasa WCAG AA incluso sobre el fondo más brillante o ocupado que pueda deslizarse debajo?

---

## 2. Arquitectura de Capas (Regla de Oro)

Liquid Glass divide la interfaz en **dos capas estrictas**:

1. **Capa Funcional (Functional Layer) → SÍ usa Liquid Glass:**
   - Tab bars flotantes / docks tipo cápsula.
   - Navigation bars y toolbars (botones agrupados por propósito compartiendo una sola pieza de vidrio; acción principal o búsqueda separada en su propia cápsula/orbe).
   - Botones flotantes sobre contenido/multimedia/mapas.
   - Sheets, popovers, alertas y menús contextuales (variante *Regular* con mayor difusión).
   - Knobs de sliders y toggles **en el momento en que el usuario los arrastra/toca** (en reposo pueden ser silenciosos/sólidos y cobrar vida óptica al interactuar).
   - Lupas o manijas pequeñas sobre gráficos (*lens handles*).

2. **Capa de Contenido (Content Layer) → NO usa Liquid Glass:**
   - Feeds, listas de transacciones, tablas y filas comparables.
   - Párrafos de texto, formularios, inputs densos, estados de error/advertencia.
   - Gráficos, ejes, leyendas y tooltips de datos.
   - **Qué usar aquí:** Superficies sólidas, casi opacas o materiales estándar de blur suave sin refracción de lente (en iOS: `ultraThin`, `thin`, `regular`, `thick`).

3. **Regla anti-anidamiento ("No Glass on Glass"):**
   - Nunca apilar vidrio dentro de vidrio (ej. chips de vidrio o botones de vidrio encima de una tarjeta de vidrio). Si una tarjeta flotante es de vidrio, los elementos internos deben ser planos/sólidos o usar contraste tipográfico directo.

---

## 3. Parámetros Ópticos Exactos de Referencia

### 3.1 Valores oficiales extraídos del kit Apple iOS / iPadOS 27 (Figma Glass Effect)
En la auditoría de las 1,268 capas de vidrio del kit oficial de Apple para iOS/iPadOS 27, **921 capas** (incluidos toolbars, tab bars y botones) comparten exactamente la misma receta base:

| Perfil / Tipo de elemento | Frost (`radius`) | Refraction (`0..1`) | Depth (`>= 1`) | Dispersion (`0..1`) | Splay (`0..1`) | Light Intensity (`0..1`) | Light Angle | Notas clave |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Controles estándar** (Tab bar, Toolbar, Botones) | `6` | `0.70` | `30` | `0.20` | `0.20` | `0.25` | `0°` (vertical desde arriba) | Receta base del sistema. Blur bajo para conservar detalle refractivo. |
| **Superficies medianas/grandes** (Menús, Alertas, Sheets, Popovers) | `16` | `0.70` | `30` | `0.20` | `0.20` | `0.25` | `0°` | Mayor difusión para proteger bloques de texto largos. |
| **Variante Clear** (Solo sobre fotos/video ricos) | `6` (o menor) | `0.70` | `30` | `0.20` | `0.20` | `0.40` | `0°` | Si el fondo es brillante, colocar capa oscura (*dimming scrim*) de **negro al 35%** detrás del vidrio. |
| **Lentes interactivas / Knobs** (Sliders, Toggles al arrastrar) | `0` | `0.80` | `7` | `0.20` | `0.20` | `0.25` | `0°` | Sin blur: lupa pura que magnifica la pista o ícono debajo. |

#### Significado exacto de los 7 controles ópticos
1. **Light Angle (`0°` vertical superior o `-45°` top-left):** Dirección desde la que incide la luz sobre el bisel curvo. Apple usa luz vertical superior en iOS 27 para coherencia de interfaz.
2. **Light Intensity (`0.25` regular / `0.40` clear):** Brillo del resalte especular que recorre el borde orientado a la luz.
3. **Refraction (`0.70`–`0.80`):** Grado de distorsión óptica en el borde curvo. Es el parámetro que distingue Liquid Glass del vidrio esmerilado.
4. **Depth (`30` en paneles / `7` en knobs):** Qué tanto penetra la curvatura del borde (*bezel*) hacia el interior. Valores más altos generan un domo más grueso; valores bajos mantienen el centro plano y nítido.
5. **Dispersion (`0.20` máx. en UI):** Separación cromática RGB en el borde refractado. Mantener baja (`<= 0.20`) para evitar bordes arcoíris artificiales.
6. **Frost / Blur Radius (`6` controles / `16` overlays / `0` lupas):** Desenfoque del fondo. **Regla crítica:** si el blur es demasiado alto, destruye el detalle del fondo y la refracción deja de notarse.
7. **Splay (`0.20`):** Qué tanto se difunde/abre la luz proyectada sobre la superficie del vidrio.

#### Estructura de doble capa usada por Apple (iOS 27)
Cada elemento de Liquid Glass real combina **dos capas complementarias**:
1. **Capa 1 — Fill + Shadow:**
   - Relleno de muy baja opacidad (en Figma el efecto Glass ni siquiera es visible si el fill está al 100%).
   - Sombra externa adaptativa: **más oscura** cuando flota sobre texto/contenido complejo, **muy suave** sobre fondos claros sólidos.
2. **Capa 2 — Glass Effect + Inner Shadows (clave de iOS 27):**
   - Refracción + frost + especular.
   - **Inner shadow en modo `Linear Burn`:** crea el **borde oscurecido** alrededor del perímetro para dar volumen físico y separación sobre fondos claros.
   - **Inner shadow en modo `Linear Dodge`:** crea el **resalte especular brillante** superior/lateral.

---

### 3.2 Matemática Óptica para Implementación en Código (Shaders / AGSL / WebGL / SVG)

La física mínima para lograr refracción real en pantalla (sin blur plano) usa una **Signed Distance Function (SDF)** de rectángulo redondeado (funciona para cápsulas, píldoras, botones, tarjetas y círculos):

#### 1. SDF del rectángulo redondeado
Dado tamaño `(w, h)` y radio de esquina `r`, para un punto `(x, y)`:
```text
qx = abs(x - w/2) - (w/2 - r)
qy = abs(y - h/2) - (h/2 - r)
sdf(x, y) = hypot(max(qx, 0), max(qy, 0)) + min(max(qx, qy), 0) - r
inset = -sdf(x, y)   // distancia hacia adentro desde el borde (positiva en el interior)
```

#### 2. Campo de desplazamiento refractivo en el bisel (`bezel`)
- **Zona interior plana (`inset >= bezel`):** `dx = 0, dy = 0` → el centro se mantiene sin distorsión para lectura limpia.
- **Zona del borde curvo (`0 < inset < bezel`):**
  ```text
  // Gradiente normal apuntando hacia afuera del borde
  nx = sdf(x + 1, y) - sdf(x - 1, y)
  ny = sdf(x, y + 1) - sdf(x, y - 1)
  n  = normalize(nx, ny)

  // Perfil de caída cuadrático (o derivado de la Ley de Snell para perfil convexo/squircle)
  t = 1.0 - (inset / bezel)       // 1 en el borde exacto, 0 donde empieza el centro plano
  strength = t * t

  // Muestreo hacia el centro cerca del borde (efecto lente convexa)
  offset = (-n) * strength * maxDisplacementPx
  ```
- **Dispersión cromática opcional (solo en borde):**
  Muestrear el contenido de fondo con tres desplazamientos ligeramente distintos:
  - Canal **R:** `offset * (1.0 + dispersion)`
  - Canal **G:** `offset`
  - Canal **B:** `offset * (1.0 - dispersion)`
  *(Con `dispersion` entre `0.02` y `0.06` para UI limpia).*

#### 3. Orden del pipeline óptico (Crítico)
El orden correcto de encadenamiento (como en Apple y `Kyant0/AndroidLiquidGlass`) es:
1. **Color / Vibrancy / Saturation boost** (ej. `saturate(1.4–1.7)` para que el vidrio recoja color vivo del entorno en lugar de verse grisáceo).
2. **Blur controlado** (pequeño en controles: `4–8dp/px`; mayor en overlays con texto: `14–18dp/px`; `0` en lupas).
3. **Refracción de lente SDF** (+ dispersión RGB sutil en el bisel).
4. **Iluminación superficial** (sheen superior, highlight especular direccional en el borde + micro-borde oscuro `Linear Burn` de separación + sombra externa).

---

### 3.3 Parámetros Web (CSS + SVG `feDisplacementMap`)

#### Capa 1 — Base universal (funciona en todos los navegadores, fallback limpio)
```css
.liquid-glass {
  position: relative;
  border-radius: 40px;
  background: rgb(255 255 255 / 0.10);
  -webkit-backdrop-filter: blur(6px) saturate(160%);
  backdrop-filter: blur(6px) saturate(160%);
  box-shadow:
    inset 0 1px 0 rgb(255 255 255 / 0.60),   /* borde superior iluminado */
    inset 0 -1px 0 rgb(255 255 255 / 0.15),  /* rebote inferior tenue */
    inset 0 0 0 1px rgb(255 255 255 / 0.20), /* hairline perimetral */
    0 10px 30px rgb(0 0 0 / 0.25);           /* elevación */
}
.liquid-glass::before {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  pointer-events: none;
  background: radial-gradient(120% 70% at 25% 0%, rgb(255 255 255 / 0.35), transparent 55%);
}
```
#### Capa 2 — Refracción real en Chromium (`feDisplacementMap`)
- Usar `color-interpolation-filters="sRGB"` en el `<filter>` (obligatorio; en `linearRGB` el valor neutro `128` deja de ser `0.5` y descentra toda la imagen).
- Parámetros iniciales recomendados: `scale="60"`, `bezel="24"`, `blur(1px)` al activar refracción (`backdrop-filter: url(#lg-refract) blur(1px) saturate(160%)`).
- Regenerar el mapa de desplazamiento **solo en resize** (con debounce), nunca por frame.
- Detectar soporte real por script (no con `@supports`, ya que Firefox parsea `url()` pero no dibuja `feDisplacementMap` en `backdrop-filter`).
- **Accesibilidad web obligatoria:** Fallback sólido en `@media (prefers-reduced-transparency: reduce), (prefers-contrast: more)` y desactivar transiciones en `prefers-reduced-motion: reduce`.

---

## 4. Anatomía de Componentes y Reglas de Diseño UI

### 4.1 Botones Liquid Glass (6 partes + 6 estados)
**Anatomía:**
1. **Fill (translucidez):** Baja opacidad para absorber color y tono del entorno.
2. **Tint (acento):** **Reservar exclusivamente para la acción primaria** (`.glassProminent`). *"Cuando todo tiene tinte, nada destaca."* Colorear el fondo del botón primario, no su etiqueta de texto.
3. **Rim light:** En fondos planos u oscuros, el borde iluminado asimétrico es lo que comunica "vidrio".
4. **Specular highlight & depth:** Brillo superior + banda inferior sutil que comunica grosor físico.
5. **Shadow:** Sombra más marcada sobre contenido ocupado/texto; casi invisible sobre fondos claros planos.
6. **Label contrast:** Validar contraste del texto/ícono antes que cualquier adorno óptico.

**Estados obligatorios:**
- **Rest (Reposo):** Visualmente tranquilo; el contorno debe cumplir contraste no textual `>= 3:1` (WCAG).
- **Hover (solo `@media (hover: hover)`):** Ligero aumento de opacidad de relleno o brillo del highlight.
- **Press (Pulsado):** Iluminación interna que nace desde el toque (*inner glow*) + compresión elástica (`scale: 0.94–0.97`, sombra más ceñida).
- **Selected / Toggle:** Lente/lupa que se eleva y magnifica o halo de color claro. En toggles/sliders nativos de Apple, el knob se vuelve vidrio **solo al presionarlo/arrastrarlo**.
- **Disabled:** Reducir opacidad de relleno y texto, eliminar sombra, conservar forma reconocible.
- **Focus (teclado/accesibilidad):** Anillo sólido externo (`2px` sólido con `offset: 3px`) porque un glow suave se pierde en el blur.

### 4.2 Tab Bars y Navigation Bars
- **Flotante sobre el contenido:** La barra inferior flota como cápsula permitiendo ver el contenido desplazándose debajo.
- **Acción / Búsqueda separada:** Un botón de búsqueda o acción prominente (ej. micrófono/captura) puede vivir en su propia pieza circular/cápsula separada a la derecha.
- **Agrupación en toolbars:** Botones con propósito afín comparten una sola pieza de vidrio; los grupos distintos se separan con espacio real.
- **Radios concéntricos:** Si un contenedor externo tiene radio `R` y padding `P`, el componente interno debe usar radio concéntrico `R_inner = max(0, R - P)`.
- **Scroll Edge Effect:** Al deslizar contenido debajo de barras superiores/inferiores, aplicar un suavizado/oscurecimiento progresivo en el borde del scroll para que los controles nunca pierdan legibilidad.
- **Máximo 3–5 pestañas**, etiquetas de una sola palabra, íconos rellenos (*filled*) para el estado activo. Si el contenido es colorido, mantener la barra monocroma o con un único acento claro.

### 4.3 Dashboards, Finanzas y Gráficos (Reglas Críticas)
Las apps de finanzas y analítica son mayormente **capa de contenido**, por lo que aplicar vidrio sin criterio destruye la legibilidad:
1. **Números grandes en vidrio, números pequeños fuera:** Un KPI de `36–48px` puede vivir en una tarjeta traslúcida; etiquetas de eje de `12px`, tablas o filas de movimientos deben ir sobre paneles **sólidos o casi opacos**.
2. **Cifras tabulares siempre:** Usar `tabular-nums` / `tnum` (en Compose `fontFeatureSettings = "tnum"`) para que los montos se alineen y no vibren al animar.
3. **Etiquetas directas en gráficos:** Imprimir valores directamente sobre las barras/pasos en lugar de depender de líneas de cuadrícula tenues que se pierden en la translucidez.
4. **Fondo quieto detrás de datos en vivo:** Evitar fondos muy animados o de alto contraste detrás de cifras financieras; si hay textura, difuminarla hasta que actúe como campo de color uniforme.
5. **Patrón híbrido recomendado ("Claridad + Estilo"):**
   - **Opaco / casi sólido:** Listas de transacciones, tablas, formularios, tarjetas de gráficos, leyendas, tooltips, estados de alerta.
   - **Liquid Glass real:** Barra de navegación flotante, píldoras de filtro / selector de mes, botón flotante de acción/voz, controles segmentados, manija/lupa sobre un gráfico o barra de progreso.

---

## 5. Accesibilidad, Modos de Transparencia y Matriz de Pruebas

Apple evolucionó Liquid Glass (iOS 26 → 26.1 → iOS 27) precisamente por problemas iniciales de contraste (betas con ratios de hasta `1.5:1`). Todo diseño personalizado debe soportar **5 estados explícitos**:

| Estado / Modo | Comportamiento requerido del material |
| :--- | :--- |
| **1. Default (Punto medio)** | Equilibrio entre refracción en borde, frost suave y legibilidad garantizada. |
| **2. Ultraclear (Extremo transparente)** | Máxima transparencia y refracción; el contraste de texto **debe seguir pasando** sobre el fondo más brillante posible. |
| **3. Fully Tinted (Extremo tintado/esmerilado)** | Mayor opacidad y difusión para máxima lectura manteniendo la silueta de vidrio. |
| **4. Reduce Transparency (Override)** | **Sin semitransparencia:** reemplazar vidrio por superficies **opacas/sólidas** con borde limpio. (Anula el slider). |
| **5. Increase Contrast (Override)** | Bordes de mayor contraste, etiquetas más oscuras/claras y mayor opacidad de fondo. (Anula el slider). |

### Umbrales de contraste obligatorios (WCAG AA)
- **Texto normal (`<= 17pt` / `<= 18sp`):** mínimo **`4.5:1`** medido contra el píxel más desfavorable detrás del vidrio tras el blur.
- **Texto grande (`>= 18pt` o negrita `>= 14pt`) y contornos de controles UI:** mínimo **`3:1`**.
- **Regla de prueba:** Probar cada componente en **6 configuraciones** (Light default, Light ultraclear, Light tinted, Dark default, Reduce Transparency ON, Increase Contrast ON) sobre **3 fondos de estrés** (foto brillante, página densa de texto negro, imagen oscura).

---

## 6. Sistema de Prompts para Generar Liquid Glass con IA

### 6.1 Vocabulario: Palabras que logran Refracción vs. Trampas de Blur
Usa **2 o 3** términos de la columna izquierda (no todos a la vez) y **evita** los de la columna derecha cuando busques Liquid Glass real:

| ✅ Vocabulario de Liquid Glass Real (Lente) | ❌ Palabras que empujan a Glassmorphism (Blur plano) |
| :--- | :--- |
| `refraction` ("the photo behind the button is refracted and magnified near its edges") | `frosted`, `frosted glass panels` |
| `lensing / magnification at the edges` (distorsión solo en el borde, centro claro) | `glassmorphism`, `glassmorphism aesthetic` |
| `specular rim` / `thin bright specular highlight on the upper edge` | `blurred background`, `heavy blur` |
| `subtle chromatic dispersion` / `faint RGB split only at the outer rim` | `translucent card`, `matte glass` |
| `clear, thin, low-tint glass` (evita aspecto lechoso o de burbuja gruesa) | `milky white panels`, `thick bevels`, `glossy 3D` (en UI) |
| **Contenido nombrado detrás** (crítico: `"a sharp street photo"`, `"a scrolling list of expenses"`, `"vivid abstract artwork"`) | Fondo pastel plano o negro sólido sin detalle (no hay nada que refractar) |
| `caustics` *(solo para arte 3D / hero visuals, evitar en UI)* | `rainbow outlines` (exceso de dispersión) |

### 6.2 Estructura de 6 Partes para Prompts de UI Liquid Glass
Todo prompt sólido debe cubrir estas 6 piezas:
1. **Subject (Qué es):** Pantalla o componente concreto (`"a mobile finance app screen"`, `"a floating capsule tab bar with four icons"`).
2. **Layout (Distribución exacta):** Dónde va cada elemento y cuántos son.
3. **Material y Alcance (Qué ES vidrio y qué NO):** Especificar explícitamente qué elementos son Liquid Glass y que el resto del contenido es opaco/sólido (`"only the floating bottom tab bar and the circular voice button are Liquid Glass; the transaction list cards are clean opaque surfaces"`).
4. **Lighting (Una sola dirección de luz):** Para un borde especular coherente (`"soft vertical skylight from above"` o `"soft light from the top left, casting a thin bright specular rim along the upper edge and a subtle dark micro-bevel for separation"`).
5. **Backdrop Content (Qué hay detrás del vidrio):** Nombrar detalle concreto y nítido que cruce los bordes del vidrio (`"colorful category bars and crisp dark typography scrolling underneath the bottom bar"`).
6. **Camera & Render (Encuadre):**
   - Para UI: `"Flat front-facing UI screenshot, no device frame, portrait 9:16"`.
   - Para arte / hero 3D: `"3D optical render, shallow depth of field, studio lighting, 1:1"`.

### 6.3 Plantillas listas para usar

#### A. Para modelos conversacionales (GPT Image 2 / Nano Banana 2 — Gemini 3.1 Flash Image)
Escribir en prosa clara y directa. *(Atajo eficaz: subir un screenshot plano de tu UI y pedir editar solo los controles).*
```text
[Subject & Layout: e.g., A mobile finance app screen in light stone mode. Clean opaque alabaster cards display a monthly balance and a vertical list of transactions with crisp typography and subtle colored category icons.]
A floating Liquid Glass pill navigation bar and a separate circular voice button sit at the bottom.
Only the bottom navigation capsule, the active tab lens, and the floating voice orb are Liquid Glass: clear, thin, low-tint optical glass, with the scrolling transaction rows and color accents visibly refracted and slightly magnified near their rounded edges, a thin bright specular rim on the upper edge, a subtle darkened edge for separation, and a very faint chromatic fringe only at the outer curvature.
All content cards, numbers, and list rows remain crisp and opaque.
Soft light from above-left. Clean sans-serif labels with tabular numerals.
Flat front-facing UI screenshot, no device frame, portrait 9:16.
Avoid frosted blur, milky white panels, uniform 1px borders, glass-on-glass stacking, thick 3D bevels, rainbow outlines, or garbled text.
```

#### B. Para Midjourney (V8.2+)
En V8.2 usar `--raw` (reemplaza el antiguo `--style raw` de la librería) y `--no` para negativos:
```text
mobile app UI, floating Liquid Glass capsule tab bar over crisp scrolling finance list, clear thin low-tint optical lens glass, background text and subtle color bars refracted and magnified along the rounded rim, thin bright specular highlight on upper edge, subtle dark separation edge, soft top-left skylight, opaque content cards, flat front-facing UI screenshot, no device frame --ar 9:16 --raw --stylize 250 --no frosted blur, glassmorphism, milky panels, thick bevels, rainbow outlines, cluttered layout, watermark, device mockup
```

### 6.4 Diagnóstico de Fallos en Prompts y Soluciones
| Problema en el resultado | Causa | Corrección inmediata |
| :--- | :--- | :--- |
| Sale vidrio esmerilado plano (*frosted blur*) | Se usó `frosted` / `glassmorphism` o el fondo es borroso. | Quitar esas palabras; exigir fondo nítido con líneas/texto y escribir `"refracted and magnified near the edges"`. |
| Parece plástico liso sin refracción | Fondo plano sin detalles detrás del vidrio. | Nombrar contenido concreto cruzando el borde (`"scrolling rows"`, `"sharp photo"`, `"map lines"`). |
| Vidrio grueso, lechoso o tipo burbuja | Faltan modificadores de delgadez o sobra `glossy`/`3D`. | Añadir `"thin, clear, low-tint, flat interface, no thick bevel"`; quitar `"glossy"` y `"3D"`. |
| Bordes arcoíris exagerados | Dispersión demasiado protagonista. | Cambiar a `"very subtle chromatic fringe only at the outer edge"` o eliminar mención a dispersión. |
| Todo se volvió vidrio (listas y tarjetas) | No se delimitó el alcance del material. | Declarar explícitamente: `"only [X] is Liquid Glass; all content cards and lists are opaque"`. |
| Texto ilegible o deformado | Demasiado texto libre en el prompt. | Entrecomillar pocas etiquetas cortas (`"Inicio"`, `"Gráficos"`) o componer tipografía final en Figma/código. |
| El modelo dibujó un teléfono inclinado | Falta instrucción de cámara frontal. | Especificar `"flat front-facing UI screenshot, no device frame"`. |

---

## 7. Guía de Implementación en Android / Jetpack Compose (y Diagnóstico para Platitalk)

### 7.1 Ecosistema Open-Source de Referencia en Android (dic. 2026)
Documentados en `liquidglassdesign.com/blog/liquid-glass-github`:
1. **`Kyant0/AndroidLiquidGlass` (`io.github.kyant0:backdrop`, Apache 2.0):** Referente principal en Jetpack Compose. Captura el fondo y encadena efectos en orden real: `colorFilter → blur → lens` usando `RenderEffect` (Android 12+) y `RuntimeShader` AGSL (Android 13+). Incluye ejemplos de referencia: `LiquidButton`, `LiquidToggle`, `LiquidSlider`, `LiquidBottomTabs`.
2. **`skydoves/Cloudy` (Apache 2.0):** Ofrece `Modifier.liquidGlass()` para Compose Multiplatform con refracción y dispersión cromática en Android 13+ (fallback con borde iluminado en Android ≤ 12).
3. **`QWEA0/Liquid-Glass-Android` (MIT):** Para Android Views tradicionales (`LiquidGlassView` con SDF + AGSL en API 33+).

### 7.2 Estrategia por nivel de API en Android (`minSdk 26` → `API 35`)
- **Android 13+ (API 33+):** **Refracción óptica real** mediante `RenderEffect.createRuntimeShaderEffect(agslLensShader, "content")` encadenado con `RenderEffect.createBlurEffect(...)` (o usando `io.github.kyant0:backdrop`). El shader AGSL **debe muestrear el `uniform shader content`** con desplazamiento SDF en el borde (`bezel`), no solo pintar un overlay blanco encima.
- **Android 12 (API 31–32):** Blur GPU real (`RenderEffect` / `Haze`) con `blurRadius` reducido en controles + resalte especular direccional + borde interno de separación (*Linear Burn* simulado).
- **Android 8–11 (API 26–30):** Fallback limpio de alta legibilidad: superficie traslúcida controlada con saturación/tinte equilibrado, borde especular direccional superior y sombra de separación (sin blur costoso por CPU).
- **Modo Accesibilidad (todos los APIs):** Respetar una preferencia de *Reducir transparencia / Alto contraste* que reemplace el efecto por superficies opacas con contraste `>= 4.5:1`.

### 7.3 Auditoría rápida del estado actual en Platitalk (para futuras iteraciones)
Al revisar [`GlassModifiers.kt`](../app/src/main/java/com/platitalk/app/ui/theme/GlassModifiers.kt), [`Color.kt`](../app/src/main/java/com/platitalk/app/ui/theme/Color.kt), [`FloatingPillDock.kt`](../app/src/main/java/com/platitalk/app/ui/components/FloatingPillDock.kt) y [`GlassIntensity`](../app/src/main/java/com/platitalk/app/domain/model/ReminderConfig.kt):

1. **Qué ya hace muy bien Platitalk:**
   - Separa `LocalBackdropHazeState` (fondo estático) de `LocalContentHazeState` (contenido vivo bajo el `FloatingPillDock`).
   - Tiene estructura de navegación fiel al patrón Liquid Glass: cápsula flotante (`FloatingPillDock`) + botón de voz en orbe separado a la derecha + lente activa deslizable con estiramiento elástico (`scaleX`/`scaleY`) y `liquidPressScale` a 120 Hz.
   - Ya cuenta con un control de intensidad en Ajustes (`Sutil`, `Equilibrado`, `Intenso`) equivalente conceptual al slider de iOS 27.

2. **Brechas actuales frente a Liquid Glass real (qué mejorar al rediseñar):**
   - **El AGSL actual no refracta el fondo:** `LIQUID_LENS_CAUSTIC_AGSL` en `GlassModifiers.kt` usa `ShaderBrush` para pintar un brillo blanco traslúcido encima, pero no desplaza píxeles del contenido subyacente (`uniform shader content` con `RenderEffect.createRuntimeShaderEffect` o `Kyant0/backdrop`).
   - **Blur demasiado alto en controles flotantes:** `GlassIntensity` usa `blurDp` de `16f / 24f / 34f` (y `+6f` en `liveContentBlur`, llegando a `22–40dp`). Ese nivel produce *frosted glassmorphism* denso y borra el detalle necesario para percibir refracción real. Para controles flotantes con lente real, conviene bajar el blur (`4–10dp` en modo claro/equilibrado, subiendo solo en modo *Intenso*/tintado y en sheets grandes a `16–20dp`).
   - **Separación de capas (Contenido vs. Funcional):** Las tarjetas de listas y gráficos (`LiquidGlassCard`) deberían comportarse como **capa de contenido** (superficies más limpias/sólidas o material sutil sin competir visualmente), reservando el Liquid Glass refractivo real para la **capa funcional flotante** (`FloatingPillDock`, lente activa del tab, orbe de voz, `MonthSelectorPill`, `SlidingSegmentedControl` y sheets).
   - **Falta iluminación interna al pulsar y contraste oscuro de borde iOS 27:** Añadir un ligero *inner glow* al presionar controles y reforzar el micro-bisel oscuro interno en modo *Porcelana* para que el vidrio recorte con nitidez sobre fondos claros.
   - **Soporte de accesibilidad explícito:** Añadir modo sólido/opaco (equivalente a *Reducir transparencia*) para garantizar contraste AA en cualquier dispositivo y condición de luz.
