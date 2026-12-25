package com.panamatrip.app.core.ui

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Estilo vectorial público de OpenFreeMap (sin API key). */
const val OPENFREEMAP_LIBERTY_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

/**
 * Estilo satelital híbrido público (Esri World Imagery + capas transparentes
 * de referencia de vías/carreteras y etiquetas de lugares, sin API key).
 */
const val ESRI_SATELLITE_STYLE_JSON = """{
  "version": 8,
  "name": "Esri World Imagery Hybrid",
  "sources": {
    "esri-imagery": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "attribution": "Esri"
    },
    "esri-transportation": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "attribution": "Esri"
    },
    "esri-boundaries-places": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "attribution": "Esri"
    }
  },
  "layers": [
    { "id": "esri-imagery-layer", "type": "raster", "source": "esri-imagery" },
    { "id": "esri-transportation-layer", "type": "raster", "source": "esri-transportation" },
    { "id": "esri-boundaries-places-layer", "type": "raster", "source": "esri-boundaries-places" }
  ]
}"""

/** Estilo topográfico / relieve raster público de Esri World Topo (sin API key). */
const val ESRI_RELIEF_STYLE_JSON = """{
  "version": 8,
  "name": "Esri World Topo Relief",
  "sources": {
    "esri-topo": {
      "type": "raster",
      "tiles": [
        "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/{z}/{y}/{x}"
      ],
      "tileSize": 256,
      "attribution": "Esri"
    }
  },
  "layers": [
    { "id": "esri-topo-layer", "type": "raster", "source": "esri-topo" }
  ]
}"""

/**
 * Construye el [Style.Builder] respetando si [spec] es una URL remota
 * (`fromUri`) o un documento JSON embebido (`fromJson`). Pasar una URL a
 * `fromJson` hace que MapLibre falle silenciosamente al parsear el estilo.
 */
fun mapLibreStyleBuilder(spec: String): Style.Builder =
    if (spec.startsWith("http://") || spec.startsWith("https://")) {
        Style.Builder().fromUri(spec)
    } else {
        Style.Builder().fromJson(spec)
    }

/**
 * Instancia un [MapView] con `textureMode = true` para integrarse sin
 * parpadeos ni glitches de `SurfaceView` dentro de Compose (`LazyColumn`,
 * `ModalBottomSheet`, `graphicsLayer`) y ejecuta `onCreate(null)` una sola vez.
 */
fun createTextureMapView(context: Context): MapView {
    MapLibre.getInstance(context)
    val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
    return MapView(context, options).apply {
        onCreate(null)
    }
}

/**
 * Enlaza el ciclo de vida completo de un [MapView] (`onStart`, `onResume`,
 * `onPause`, `onStop`, `onLowMemory` y `onDestroy`) al [LifecycleOwner]
 * vigente de Compose.
 */
@Composable
fun BindMapViewLifecycle(mapView: MapView?) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    DisposableEffect(mapView, lifecycleOwner) {
        val view = mapView
        if (view == null) {
            onDispose { }
        } else {
            val observer = object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    view.onStart()
                }

                override fun onResume(owner: LifecycleOwner) {
                    view.onResume()
                }

                override fun onPause(owner: LifecycleOwner) {
                    view.onPause()
                }

                override fun onStop(owner: LifecycleOwner) {
                    view.onStop()
                }
            }
            val memoryCallbacks = object : ComponentCallbacks {
                override fun onConfigurationChanged(newConfig: Configuration) = Unit
                override fun onLowMemory() {
                    view.onLowMemory()
                }
            }
            val lifecycle = lifecycleOwner.lifecycle
            lifecycle.addObserver(observer)
            context.registerComponentCallbacks(memoryCallbacks)
            onDispose {
                context.unregisterComponentCallbacks(memoryCallbacks)
                lifecycle.removeObserver(observer)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    view.onPause()
                }
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    view.onStop()
                }
                view.onDestroy()
            }
        }
    }
}

/** Red utilizable para cargar teselas vectoriales o satelitales. */
fun isMapNetworkAvailable(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}
