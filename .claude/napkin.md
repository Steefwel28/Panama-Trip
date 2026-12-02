# Napkin Runbook

## Curation Rules
- Re-prioritize on every read.
- Keep recurring, high-value notes only.
- Max 10 items per category.
- Each item includes date + "Do instead".

## Execution & Validation (Highest Priority)
1. **[2026-12-02] Gradle en Windows exige JAVA_HOME de Android Studio**
   Do instead: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` antes de `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`.
2. **[2026-12-02] Room valida los `DEFAULT` de columnas tras migrar: el ALTER debe declararlos idénticos al schema JSON**
   Do instead: cada columna de un `Migration` copia el `DEFAULT` exacto de `N.json` (p. ej. `ADD COLUMN comment TEXT DEFAULT NULL`); probar la migración en JVM con `org.xerial:sqlite-jdbc` montando el esquema del JSON.
3. **[2026-12-02] `Flow.combine` anidado no permite destructuring de Triple en el lambda**
   Do instead: `{ bundle, location -> val (a,b,c) = bundle }` dentro del cuerpo, o acceder `bundle.first/second/third`; jamás `{ (a,b,c), x -> ... }` en la firma.
4. **[2026-12-02] `HttpURLConnection` vive en `java.net`, no en `java.io`**
   Do instead: `import java.net.HttpURLConnection`; parsear JSON de red con `org.json` (embarcado) + `withContext(ioDispatcher)`.
5. **[2026-12-02] `stringPreferencesKey` no acepta valores null en `edit`**
   Do instead: campo opcional → `if (v == null) prefs.remove(KEY) else prefs[KEY] = v`.
6. **[2026-12-02] Renombrar APK en AGP 9: `androidComponents { onVariants { it.outputs.forEach { o -> o.outputFileName.set(...) } } }`**
   Do instead: `archivesName` no existe en el DSL KTS de AGP 9 y `const val` está prohibido en `.kts`; usar `val APP_VERSION` + la API de variantes.
7. **[2026-12-02] Arte PNG grande: nunca `imageResource` en pantalla de arranque**
   Do instead: `rememberArtworkBitmap` (`core/designsystem/component/Artwork.kt`) decodifica en `Dispatchers.IO` con `inSampleSize` y devuelve null mientras tanto; Splash y vitrina dibujan la geometría pura.
8. **[2026-12-02] Versión runtime de la app: `buildConfig = true` en `buildFeatures` + `BuildConfig.VERSION_NAME`**
   Do instead: exponerla una vez como `AppContainer.appVersion` (splash largo y bloque Actualizar la consumen).
9. **[2026-12-02] 181 tests unitarios; `ExploreViewModelTest` usa `MainDispatcherRule` en `core/testing`**
   Do instead: fakes en memoria por repositorio + `backgroundScope.launch(UnconfinedTestDispatcher(testScheduler))` para activar `stateIn(WhileSubscribed)`.
10. **[2026-12-02] Cambiar la firma de una pantalla rompe `core/preview/ScreenPreviews.kt`**
   Do instead: al agregar callbacks a pantallas (`onOpenAllGuides`, pickers, hojas), actualizar previews y `PreviewFixtures` en el mismo cambio o `compileDebugKotlin` falla ahí primero.
11. **[2026-12-02] Iconos Material = propiedades de extensión: importar `androidx.compose.material.icons.rounded.Star`**
    Do instead: referencia `Icons.Rounded.Star` tras el import; jamás FQN inline.
12. **[2026-12-02] MutableStateFlow privado + StateFlow público con el MISMO nombre no compila (ambigüedad)**
    Do instead: renombrar el privado (`pendingX`) y exponer `val x: StateFlow<...> = pendingX`.

## Shell & Command Reliability
1. **[2026-11-24] Salida de Gradle en PowerShell marca "NativeCommandError" aunque compile**
   Do instead: leer la última línea `BUILD SUCCESSFUL` y el conteo de `test-results`, no el exit code de la tubería.
2. **[2026-12-02] Archivos con bytes Latin-1 sueltos rompen la edición de archivos ("not valid UTF-8")**
   Do instead: escanear bytes >127 con PowerShell; convertir byte a byte (`E1`→`C3 A1`, `F3`→`C3 B3`, `B7`→`C2 B7`) antes de intentar cualquier edit.

## Domain Behavior Guardrails
1. **[2026-11-24] Snackbar único en el Scaffold raíz**
   Do instead: leer `LocalSnackbarHostState.current` en cada Route; nunca montar `SnackbarHost` en pantallas hijas ni pasar el estado por parámetro.
2. **[2026-11-24] El feed no debe reordenarse al dar like**
   Do instead: `ExploreViewModel` congela `frozenFeedOrder` en `toggleLike`; suéltalo en tab, filtros, `retry` y si aparece un ID nuevo (`rankedPosts.all { it.id in order }`), nunca con `Int.MAX_VALUE`.
3. **[2026-12-02] Un check de updates fallido nunca borra el caché exitoso**
   Do instead: `recordFailedUpdateCheck` solo refresca marca `checkedAt` + flag; `recordUpdateCheck` completo únicamente con release real. Sin señal se muestra «última verificación», jamás «(Actualizado)» falso.
4. **[2026-12-02] Splash largo solo la primera vez por versión instalada**
   Do instead: `SharedPreferences("splash_cache").last_splash_version` comparado contra `AppContainer.appVersion`; arranques repetidos usan un acto corto.
5. **[2026-11-24] `@ColumnInfo(defaultValue)` necesita literal SQL**
   Do instead: textos entre comillas (`"'COMPLETED'"`), enteros sin comillas (`"0"`); luego confirmar en el schema JSON que `createSql` incluye `DEFAULT`.
5. **[2026-11-25] Escrituras de track: un solo escritor y secuencia al capturar**
   Do instead: un único consumidor de `Channel<PersistenceCommand>` en `persistenceScope` (orden cabecera→lotes→cierre); `TrackRecorderEngine` fija `TrackPoint.sequence = points.size`; jamás `countPoints()` al insertar.
6. **[2026-11-25] `RecorderSession.Active` debe exponer `trackId`**
   Do instead: la UI excluye ese id de `findResumable()` y publica `Idle` solo desde el escritor tras guardar/descartar; usa `stopSelf(lastStartId)`.
7. **[2026-11-25] Ubicación y preferencias no se mezclan**
   Do instead: leer GPS con `DeviceLocationProvider` (sin pedir permiso, fallback `UserPreferences.DEFAULT_ORIGIN`); el filtro de vehículo del directorio es solo de sesión y `preferredVehicle` se edita en Perfil/Mi Ruta.
8. **[2026-11-26] `RecorderEvent` es sealed: `Saved(trackId)` lleva el id del track**
   Do instead: al cerrar la grabación navega a `composer?trackId=...` (solo IDs en la ruta); `PostComposerViewModel` escanea MediaStore entre `startedAtEpochMillis` y `finishedAtEpochMillis` con `RecentMediaScanner` y enlaza la ruta.
9. **[2026-11-26] Room v6 añade `movilSignal`/`tigoSignal` a `destinations`**
   Do instead: columnas `TEXT NOT NULL DEFAULT 'MEDIUM'` en `MIGRATION_5_6`; la cobertura se pinta en cápsulas separadas +Móvil/Tigo y los reportes de acceso caducan a las 48 h con ticker de 60 s.
10. **[2026-12-02] El peaje Arraijan-La Chorrera ya no existe (2019): solo Colon es peaje real del istmo**
    Do instead: `TollCatalog.segmentsFor` devuelve caseta solo para "Colon"; toda ruta a Panama Oeste/interior va sin peaje. No reintroducir el segmento sin verificar casetas activas.
11. **[2026-12-02] Las estrellas del detalle de post son un upsert de `reviews` por autor**
    Do instead: `DestinationRepository.rateDestination` dentro de `withTransaction` reemplaza la reseña previa del autor (mismo id); el promedio del destino se recalcula reactivo.
12. **[2026-12-02] Check de updates clasifica su fallo con `ReleaseFetchResult` (NoNetwork/RateLimited/NotFound/Error)**
    Do instead: sin red NO escribir nada en DataStore; 403/429 y 404 solo refrescan `recordFailedUpdateCheck`. El 403 de la API anonima (60 req/h) es el falso fallo tipico con conexion.

## User Directives
1. **[2026-11-24] Material 3 Expressive puro**
   Do instead: superficies sólidas de alto contraste; sin Haze, blur ni efectos de vidrio.
2. **[2026-11-24] Máximo 5 lecturas directas por sesión**
   Do instead: delegar exploración a subagentes y usar `grep`/rangos puntuales para editar.
3. **[2026-12-02] La app es monoidioma es-PA: strings SOLO en `values/strings.xml`**
   Do instead: no crear `values-es/`; añadir claves por prefijo de feature (`emergency_*`, `route_picker_*`, `profile_edit_*`); BloodType usa símbolos universales (A+) sin string.
