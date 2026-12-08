# Napkin Runbook

## Curation Rules
- Re-prioritize on every read.
- Keep recurring, high-value notes only.
- Max 10 items per category.
- Each item includes date + "Do instead".

## Execution & Validation (Highest Priority)
1. **[2026-12-02] Gradle en Windows exige JAVA_HOME de Android Studio**
   Do instead: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` antes de `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`; éxito = última línea `BUILD SUCCESSFUL` + conteo XML de test-results (ignorar exit code de la tubería).
2. **[2026-12-02] Room valida los `DEFAULT` de columnas tras migrar: el ALTER debe declararlos idénticos al schema JSON**
   Do instead: cada columna de un `Migration` copia el `DEFAULT` exacto de `N.json`; probar la migración en JVM con `org.xerial:sqlite-jdbc` montando el esquema del JSON. Los helpers file-level de esos tests (SnapshotRow, regex) chocan por paquete: sufijo propio por archivo (`SnapshotRow8`).
3. **[2026-12-02] `const val` solo admite primitivos y String**
   Do instead: `24.dp`, `roundToInt()` y cualquier cálculo → `private val`; si no compila como `const`, es `val`.
4. **[2026-12-02] DataStore se testea en JVM sin fake: `PreferenceDataStoreFactory.create(produceFile = { tmp })`**
   Do instead: regla `TemporaryFolder` + `runBlocking` + `preferences.first()`; ver `PreferencesStoreTest`. Campo opcional → `if (v == null) prefs.remove(KEY) else prefs[KEY] = v`; enum leído con `runCatching { valueOf(it) }.getOrNull() ?: DEFAULT`.
5. **[2026-12-02] Overlay por encima de sheets/modales = `Dialog` con `usePlatformDefaultWidth = false` + `decorFitsSystemWindows = false`**
   Do instead: insets manuales (`statusBarsPadding`) dentro del dialog; blur solo sobre la imagen de fondo y con gating `Build.VERSION.SDK_INT >= 31` (antes, scrim sólido).
6. **[2026-12-02] Renombrar APK en AGP 9: `androidComponents { onVariants { it.outputs.forEach { o -> o.outputFileName.set(...) } } }`**
   Do instead: `archivesName` no existe en el DSL KTS de AGP 9 y `const val` está prohibido en `.kts`; usar `val APP_VERSION` + la API de variantes.
7. **[2026-12-02] Versión runtime de la app: `buildConfig = true` en `buildFeatures` + `BuildConfig.VERSION_NAME`**
   Do instead: exponerla una vez como `AppContainer.appVersion` (splash largo y bloque Actualizar la consumen).
8. **[2026-12-07] 213 tests unitarios; `MainDispatcherRule` en `core/testing`; fakes en memoria por repositorio**
   Do instead: activar `stateIn(WhileSubscribed)` con `backgroundScope.launch(UnconfinedTestDispatcher(testScheduler))` y colectar también flujos secundarios (p. ej. `editState`) antes de leer valores.
9. **[2026-12-02] Cambiar la firma de una pantalla rompe `core/preview/ScreenPreviews.kt`**
   Do instead: al agregar callbacks a pantallas o sheets, actualizar previews y `PreviewFixtures` en el mismo cambio o `compileDebugKotlin` falla ahí primero.
10. **[2026-12-06] Quirks de API Kotlin/Compose/MapLibre que solo fallan en compileDebugKotlin**
    Do instead: iconos Material = `import androidx.compose.material.icons.rounded.X` + `Icons.Rounded.X` (jamás FQN inline); MutableStateFlow privado y StateFlow público con el MISMO nombre no compila (renombrar `pendingX`); `kotlin.math.degrees(x)` no existe (usar `Math.toDegrees`); `combine` de 5 flujos exige 6 argumentos de tipo (falta `R`); `PropertyFactory.circleAllowOverlap` no está en MapLibre 11 (usar `iconAllowOverlap` y omitirlo en círculos); viewport = `mapLibreMap.projection.getVisibleRegion().latLngBounds` y al filtrar por zona la cámara jamás se re-centra. [2026-12-07] `circularArea` con fórmula de punto destino haversine exacta (offsets lineales en grados descuadran ~0.5 % el radio y una caja de test lineal deja fuera el vértice norte); estado de cámara de un `MapView` de `AndroidView` no sobrevive rotaciones: flags como `hasCentered` van con `remember`, no `rememberSaveable` (con saveable tras rotar el mapa queda en vista mundial).

## Domain Behavior Guardrails
1. **[2026-12-02] Invitado = solo lectura social desde v0.9**
   Do instead: likes y comentarios gated por `guestMode` (composer oculto con aviso, corazón `enabled = false`); firmar siempre con `preferences.userName.ifBlank { guestAuthorName }`.
2. **[2026-12-02] `updateIdentity` NO abre sesión: `guestMode` solo lo apagan onboarding-registro o `signInLocal()`**
   Do instead: guardar identidad es edición de perfil, no login; el badge de invitado persiste hasta registrar cuenta.
3. **[2026-11-24] Snackbar único en el Scaffold raíz**
   Do instead: leer `LocalSnackbarHostState.current` en cada Route; nunca montar `SnackbarHost` en pantallas hijas.
4. **[2026-11-24] El feed no debe reordenarse al dar like**
   Do instead: `ExploreViewModel` congela `frozenFeedOrder` en `toggleLike`; suéltalo en tab, filtros, `retry` y si aparece un ID nuevo.
5. **[2026-12-02] Biometría: canónico cm/kg en DataStore, la unidad (cm/in, kg/lb) es solo presentación**
   Do instead: convertir con `HeightUnit`/`WeightUnit.toCanonical` antes de validar/guardar y `fromCanonical` para pintar; el selector persiste con `setBodyUnits` y convierte el input al vuelo.
6. **[2026-12-02] Un check de updates fallido nunca borra el caché exitoso**
   Do instead: `recordFailedUpdateCheck` solo refresca marca; clasificar con `ReleaseFetchResult` (403 anónimo = falso fallo típico).
7. **[2026-12-07] Escrituras de track: un solo escritor, secuencia al capturar y actividad elegida antes de iniciar**
   Do instead: un único consumidor de `Channel<PersistenceCommand>` en `persistenceScope`; `TrackPoint.sequence = points.size`; jamás `countPoints()` al insertar. La actividad (`TrackActivity` en `domain/model/Track.kt`) se selecciona en `RecorderIdleCard`, viaja ViewModel→Controller→Service→Engine→Room (columna `activity` DEFAULT 'CAMINATA', migración v7→v8) y queda congelada mientras hay sesión activa.
8. **[2026-11-25] Ubicación y preferencias no se mezclan**
   Do instead: GPS vía `DeviceLocationProvider`; `preferredVehicle` se edita en Perfil/Mi Ruta, no en filtros de sesión.
9. **[2026-12-02] Las estrellas del detalle de post son un upsert de `reviews` por autor**
   Do instead: `rateDestination` dentro de `withTransaction` reemplaza la reseña previa del autor; el promedio se recalcula reactivo.
10. **[2026-12-02] Recorte de perfil/fondo: la UI captura `CropWindow` y `ImageCropper.crop` es autocontenido**
    Do instead: no asumir tamaño de pantalla; `CropWindow` lleva sus px propios, cualquier layout nuevo del canvas es seguro.

## User Directives
1. **[2026-11-24] Material 3 Expressive puro**
   Do instead: superficies sólidas de alto contraste; blur solo al fondo de modales (API 31+); sin Haze ni vidrio.
2. **[2026-11-24] Máximo 5 lecturas directas por sesión**
   Do instead: delegar exploración a subagentes y usar `grep`/rangos puntuales para editar.
3. **[2026-12-02] Monoidioma es-PA: strings SOLO en `values/strings.xml`**
   Do instead: claves por prefijo de feature; símbolos universales (cm/in, A+) sin string.
4. **[2026-12-02] Perfil sin lápices sueltos desde v0.9**
   Do instead: editar foto/fondo/identidad vive en «Editar perfil» (menú ☰ o cápsula de invitado); nunca duplicar affordances sobre banner/avatar.
