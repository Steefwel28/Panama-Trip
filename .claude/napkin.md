# Napkin Runbook

## Curation Rules
- Re-prioritize on every read.
- Keep recurring, high-value notes only.
- Max 10 items per category.
- Each item includes date + "Do instead".

## Execution & Validation (Highest Priority)
1. **[2026-12-08] Room: tipos nuevos en DAOs siempre con import propio**
   Do instead: al agregar entidad/proyección usada por un DAO, agregar el import en el MISMO cambio; KSP reporta `MissingType` genérico sin señalar el import faltante.
2. **[2026-12-08] `Path.moveTo/lineTo` no aceptan `Offset`**
   Do instead: usar `moveTo(point.x, point.y)`; las extensiones con Offset no existen en Compose Path.
3. **[2026-12-02] Gradle en Windows exige JAVA_HOME de Android Studio**
   Do instead: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` antes de `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`; éxito = última línea `BUILD SUCCESSFUL` + conteo XML de test-results (ignorar exit code de la tubería).
4. **[2026-12-02] Room valida los `DEFAULT` de columnas tras migrar: el ALTER debe declararlos idénticos al schema JSON**
   Do instead: cada columna de un `Migration` copia el `DEFAULT` exacto de `N.json`; probar la migración en JVM con `org.xerial:sqlite-jdbc` montando el esquema del JSON. Los helpers file-level de esos tests (SnapshotRow, regex) chocan por paquete: sufijo propio por archivo (`SnapshotRow8`, `SnapshotRow9`, `SnapshotRow10`). [2026-12-23] PK `Long autoGenerate` se declara INLINE (`id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL`): repetirla al final (`PRIMARY KEY(id)`) revienta "more than one primary key"; copiar el createSql de N.json literal. [2026-12-23] `RoomDatabase` se fake directo en tests JVM sin Robolectric: solo `createInvalidationTracker()` (protected) y `clearAllTables()` son abstractos y el constructor JVM no toca clases de Android (verificado con javap); DAOs fake = implementacion manual de las interfaces (los `@Transaction` con cuerpo ya son default); para transacciones inyectar `runInTransaction: suspend (suspend () -> Unit) -> Unit` con default `database.withTransaction` (ver `DatabaseSeederTopUpTest`).
5. **[2026-12-02] `const val` solo admite primitivos y String**
   Do instead: `24.dp`, `roundToInt()` y cualquier cálculo → `private val`; si no compila como `const`, es `val`.
6. **[2026-12-02] DataStore se testea en JVM sin fake: `PreferenceDataStoreFactory.create(produceFile = { tmp })`**
   Do instead: regla `TemporaryFolder` + `runBlocking` + `preferences.first()`; ver `PreferencesStoreTest`. Campo opcional → `if (v == null) prefs.remove(KEY) else prefs[KEY] = v`; enum leído con `runCatching { valueOf(it) }.getOrNull() ?: DEFAULT`.
7. **[2026-12-02] Overlay por encima de sheets/modales = `Dialog` con `usePlatformDefaultWidth = false` + `decorFitsSystemWindows = false`**
   Do instead: insets manuales (`statusBarsPadding`) dentro del dialog; blur solo sobre la imagen de fondo y con gating `Build.VERSION.SDK_INT >= 31` (antes, scrim sólido).
8. **[2026-12-02] Renombrar APK en AGP 9: `androidComponents { onVariants { it.outputs.forEach { o -> o.outputFileName.set(...) } } }`**
   Do instead: `archivesName` no existe en el DSL KTS de AGP 9 y `const val` está prohibido en `.kts`; usar `val APP_VERSION` + la API de variantes.
9. **[2026-12-02] Versión runtime de la app: `buildConfig = true` en `buildFeatures` + `BuildConfig.VERSION_NAME`**
   Do instead: exponerla una vez como `AppContainer.appVersion` (splash largo y bloque Actualizar la consumen).
10. **[2026-12-07] Quirks de API Kotlin/Compose/MapLibre que solo fallan en compileDebugKotlin**
    Do instead: iconos Material = `import androidx.compose.material.icons.rounded.X` + `Icons.Rounded.X` (jamás FQN inline); MutableStateFlow privado y StateFlow público con el MISMO nombre no compila (renombrar `pendingX`); `combine` de 5 flujos exige 6 argumentos de tipo (falta `R`); viewport = `mapLibreMap.projection.getVisibleRegion().latLngBounds`; `circularArea` con haversine exacta; estado de cámara de `AndroidView` con `remember` (no `rememberSaveable`). [2026-12-08] comentarios mojibake en archivos viejos: los edits con acentos normales no matchean; copiar el texto tal como lo imprime `read`. [2026-12-23] `PropertyFactory.lineDasharray` recibe `Array<Float>` (usar `arrayOf(2f, 2f)`, no vararg ni `FloatArray`); `stringResource` nunca dentro de lambdas de callback (hoistear a val antes del composable); previews en `core/preview` rompen al agregar params sin default a pantallas públicas — dar defaults `= emptyList()` / `= {}`. [2026-12-23] `moveCamera(newLatLngBounds)` con `MapView` sin medir (0x0) revienta: posponer con bounds pendientes + `ViewTreeObserver.OnGlobalLayoutListener` que encuadra al primer layout real.

## Domain Behavior Guardrails
1. **[2026-12-08] Semáforo de vía: color por condición, no tono genérico**
   Do instead: `TerrainStatus.semanticTone()` (ROAD_CLEAR = `Tone.Success` verde, resto = `Tone.Danger` rojo); pintar con `TerrainStatusChip` o `TonalTag(tone = status.semanticTone())`. El chip viejo `LOW_HANGING_BRANCHES` se renombró a `LANDSLIDE` en enum + strings + migración v8→v9.
2. **[2026-12-08] Likes de comentarios: tabla `comment_likes` con PK compuesta y autor local**
   Do instead: `toggleCommentLike(commentId, authorName)` en `CommunityRepository` dentro de `withTransaction`; `observeComments(postId, authorName)` ya mergea conteo y `likedByMe`. Invitado = corazón apagado (`likesEnabled = !guestMode`).
3. **[2026-12-08] Media de posts: el carrusel es la fuente de verdad, `imageUrl` solo portada legacy**
   Do instead: renderizar con `PostMediaCarousel(post, ...)` (feed, detalle); el perfil pinta miniatura de `post.media.firstOrNull() ?: imageUrl`. Persistencia ya guarda todo el carrusel en `post_media`.
4. **[2026-12-08] Splash: el morfado interpola radios, no crossfade de paths**
   Do instead: `MorphingSplashWindow(act, actTarget)` — `actTarget` fija el acto saliente para blindar el overshoot del spring; geometrías por `windowRadius` analítico (stadium/union de círculos). Arte decodificado con `targetSizePx` real (900 px splash, 192 px insignias).
5. **[2026-12-08] Orden cronológico de guardados: `CommunityPost.savedAt`**
   Do instead: `CollectionEntryProjection` trae `savedAt`; `SavedViewModel` ordena `sortedByDescending { it.savedAt ?: it.createdAt }`. «Ver todos» = `onSelectCollection(null)`.
6. **[2026-12-02] Invitado = solo lectura social desde v0.9**
   Do instead: likes y comentarios gated por `guestMode` (composer oculto con aviso, corazón `enabled = false`); firmar siempre con `preferences.userName.ifBlank { guestAuthorName }`.
7. **[2026-12-02] `updateIdentity` NO abre sesión: `guestMode` solo lo apagan onboarding-registro o `signInLocal()`**
   Do instead: guardar identidad es edición de perfil, no login; el badge de invitado persiste hasta registrar cuenta.
8. **[2026-11-24] Snackbar único en el Scaffold raíz**
   Do instead: leer `LocalSnackbarHostState.current` en cada Route; nunca montar `SnackbarHost` en pantallas hijas.
9. **[2026-11-24] El feed no debe reordenarse al dar like**
   Do instead: `ExploreViewModel` congela `frozenFeedOrder` en `toggleLike`; suéltalo en tab, filtros, `retry` y si aparece un ID nuevo.
10. **[2026-12-07] Escrituras de track: un solo escritor, secuencia al capturar y actividad elegida antes de iniciar**
    Do instead: un único consumidor de `Channel<PersistenceCommand>` en `persistenceScope`; `TrackPoint.sequence = points.size`; jamás `countPoints()` al insertar. Pausa/reanudar ya existen (engine→service→UI→notificación) y `ResumeTrackCard` recupera huérfanos IN_PROGRESS/PAUSED; `keepRecovered()` solo cierra el track, no retoma la grabación (pendiente conocido).

## User Directives
1. **[2026-11-24] Material 3 Expressive puro**
   Do instead: superficies sólidas de alto contraste; blur solo al fondo de modales (API 31+); sin Haze ni vidrio.
2. **[2026-11-24] Máximo 5 lecturas directas por sesión**
   Do instead: delegar exploración a subagentes y usar `grep`/rangos puntuales para editar.
3. **[2026-12-02] Monoidioma es-PA: strings SOLO en `values/strings.xml`**
   Do instead: claves por prefijo de feature; símbolos universales (cm/in, A+) sin string.
4. **[2026-12-02] Perfil sin lápices sueltos desde v0.9**
   Do instead: editar foto/fondo/identidad vive en «Editar perfil» (menú ☰ o cápsula de invitado); nunca duplicar affordances sobre banner/avatar.
