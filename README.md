# 🥾 Panama-Trip ᕕ( ᐛ )ᕗ

> **Descubre nuevos destinos naturales en Panamá y planifica tu viaje de principio a fin con precisión logística.**

**Panama-Trip** es una aplicación nativa para Android diseñada con una estética minimalista bajo **Material 3 Expressive**. No es solo un catálogo de ríos, cascadas, lagos y montañas; es un copiloto de ruta que calcula tus gastos reales de viaje, anticipa el clima de la jornada y te alerta sobre detalles críticos en la vía antes de que enciendas el motor.

**Estado actual:** ✅ **v0.12.1-alpha** — nuevo Settings moderno sin selector de emojis, regla estricta OLED independiente vs. temas (`Neomorphism`/`Skeuomorphism`), idiomas `ES`/`EN` con base escalable (`PT`/`FR`/`DE`), tipografía `Plus Jakarta Sans` + `Inter` tabular, barra inferior de 4 destinos, flujo turista/guía y GPX reales + mapa expandible 3D de La Silampa (Calobre, Veraguas).

---

## ✨ Características Principales

* 🗺️ **Exploración de Destinos Naturales:** Directorio curado de senderos, cerros, ríos, lagos y cascadas en Panamá con fichas detalladas, mapa de pines (MapLibre + OpenFreeMap, sin API keys) y conmutador Lista / Mapa.
* 🌦️ **Plan de Ruta con Pronóstico:** Proyección climática estimada para el día exacto de tu expedición.
* ⛽ **Calculadora de Combustible:** Estimación de consumo según la distancia del trayecto y recomendaciones de estaciones de combustible en la vía.
* 🍽️ **Paradas Gastronómicas Inteligentes:** Sugerencias de restaurantes en la ruta filtradas según tu horario (desayuno, almuerzo o cena) si contemplas detenerte a comer.
* 💵 **Presupuesto y Alertas de Peaje:** Cálculo total de gastos operativos (combustible + peajes) con notificaciones preventivas sobre métodos de pago (ej. aviso de peajes *solo en efectivo* como en la autopista hacia Colón).
* 🥾 **Grabador GPS de Expedición:** Registro opcional de la caminata con `ForegroundService`, 100 % offline por satélite, que mide distancia, tiempo activo, velocidad media y desnivel acumulado. Pausa/reanudación, recuperación de grabaciones huérfanas y mapa en vivo durante la caminata.
* 📸 **Comunidad y Reseñas Verificadas:** Feed estilo Strava/Instagram con carrusel de fotos y video, validación de presencia física mediante coordenadas EXIF, likes en publicaciones y comentarios, colecciones de guardados con orden cronológico y modo invitado de solo lectura.
* 🧭 **Directorio de Guías Locales:** Guías certificados por destino con tarifa referencial, idiomas, insignia de verificación y contacto directo por WhatsApp.
* 🌙 **Tema OLED:** modo oscuro con fondo `#0F1412`, primario verde bosque `#1B5E3A` y acento cian `#14BECD`.

---

## 🛠️ Stack Tecnológico

- **Lenguaje:** Kotlin (JDK 17)
- **Interfaz:** Jetpack Compose + Material Design 3 Expressive
- **Arquitectura:** MVVM / Clean Architecture
- **Persistencia Offline:** Room (con migraciones explícitas) + DataStore
- **Mapas:** MapLibre Native + OpenFreeMap (teselas públicas, sin API keys)
- **Compatibilidad SDK:** `minSdk 26` (Android 8.0) / `compileSdk 37` y `targetSdk 37` (Android 17)
- **Distribución:** Android Package (`.apk`)

---

## ✅ Lo que ya funciona (v0.10.1-alpha)

- **Directorio con mapa real:** pines por destino sobre MapLibre con estilo OpenFreeMap, radio de búsqueda por zona, filtros por ecosistema/vehículo y capas calle/satélite.
- **Grabador GPS completo:** `ForegroundService` con `FusedLocationProviderClient`, métricas en vivo (distancia, tiempo activo, velocidad, desnivel), pausa/reanudar, notificación persistente y recuperación de tracks huérfanos al arrancar.
- **Comunidad verificada:** Photo Picker nativo, lectura EXIF con insignia «Foto verificada en sitio», compresión local, carrusel de fotos y video en feed/detalle/perfil, likes en publicaciones y comentarios (solo con sesión local), colecciones con «Ver todos».
- **Perfil limpio:** edición de foto/fondo/identidad centralizada, recorte con cuadrícula, unidades cm/in y kg/lb, insignias sin recortes.
- **Motor logístico offline:** combustible (91/95/Diésel, recargo +15 % montaña), peajes con alerta de efectivo, clima por ecosistema y paradas gastronómicas por horario.

---

## ✅ v0.11.0-alpha — Mapa de detalle, exportación de pistas y rutas de referencia

- [x] **Mapa vectorial en la ficha de destino** con estilo OpenFreeMap, precarga online-first y respaldo visual seguro sin señal.
- [x] **Datos reales de La Silampa (acceso largo):** ida 3.20 km / 01:20:06 activo (+511 m de ganancia) y regreso 2.94 km / 01:10:54 activo (+496 m), con tiempo en movimiento distinto del tiempo total de registro.
- [x] **Exportación nativa de pistas:** botón «Compartir / Exportar pista» con hoja inferior para **GPX** y **GeoJSON**, generado desde Room y compartido vía `FileProvider` + ShareSheet nativo.
- [x] **Rutas de referencia:** trazado manual tocando el mapa (línea punteada, «Referencia aproximada») con distancia estimada al vuelo, y promoción automática a **GPS_VERIFIED** (línea sólida) al grabar una pista real asociada.
- [x] **Sistema visual acotado:** bento grid de métricas en destinos y post-ruta, parallax solo en la cabecera de portada, scrim oscuro únicamente en hojas inferiores y chips flotantes sobre el mapa.

### 🧱 Backlog técnico

- [ ] **Sincronización diferida con WorkManager:** cola local para rutas, reseñas y fotos capturadas sin señal, con subida automática al recuperar conexión.
- [ ] **Tarjeta de visita detectada:** banner sutil cuando exista una visita reciente sin reseñar (ventana de 14 días).
