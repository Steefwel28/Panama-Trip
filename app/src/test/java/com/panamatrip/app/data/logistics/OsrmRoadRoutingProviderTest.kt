package com.panamatrip.app.data.logistics

import com.panamatrip.app.domain.logistics.RoadRouteCacheKey
import com.panamatrip.app.domain.logistics.RoadRouteFallbackReason
import com.panamatrip.app.domain.logistics.RoadRouteResult
import com.panamatrip.app.domain.model.GeoPoint
import java.io.IOException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OsrmRoadRoutingProviderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val origin = GeoPoint(8.98241, -79.51991)
    private val destination = GeoPoint(8.64212, -79.95382)

    private val validOsrmJson = """
        {
          "code": "Ok",
          "routes": [
            {
              "distance": 84520.4,
              "duration": 4680.0,
              "geometry": {
                "type": "LineString",
                "coordinates": [
                  [-79.5199, 8.9824],
                  [-79.7200, 8.8100],
                  [-79.9538, 8.6421]
                ]
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `cachea rutas validas por coordenadas redondeadas y persiste en disco`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cacheFile = tempFolder.newFile("road_cache.json").apply { delete() }
        var networkCalls = 0
        val provider = OsrmRoadRoutingProvider(
            ioDispatcher = dispatcher,
            cacheFile = cacheFile,
            httpGet = {
                networkCalls += 1
                RoadHttpResponse(code = 200, body = validOsrmJson)
            },
        )

        val first = provider.route(origin, destination)
        assertTrue(first is RoadRouteResult.Success)
        val route = (first as RoadRouteResult.Success).route
        assertEquals(84_520, route.distanceMeters)
        assertEquals(78, route.durationMinutes)
        assertEquals(3, route.polyline.size)
        assertEquals(1, networkCalls)

        // Coordenada desplazada < 4 m cae en la misma clave redondeada: 0 llamadas nuevas.
        val jitteredOrigin = GeoPoint(8.98242, -79.51992)
        assertEquals(
            RoadRouteCacheKey.of(origin, destination),
            RoadRouteCacheKey.of(jitteredOrigin, destination),
        )
        val cached = provider.route(jitteredOrigin, destination)
        assertTrue(cached is RoadRouteResult.Success)
        assertEquals(1, networkCalls)

        // Una nueva instancia que lee el archivo de caché responde sin red.
        var secondInstanceCalls = 0
        val offlineProvider = OsrmRoadRoutingProvider(
            ioDispatcher = dispatcher,
            cacheFile = cacheFile,
            isNetworkAvailable = { false },
            httpGet = {
                secondInstanceCalls += 1
                RoadHttpResponse(code = 500, body = "")
            },
        )
        val fromDisk = offlineProvider.route(origin, destination)
        assertTrue(fromDisk is RoadRouteResult.Success)
        assertEquals(0, secondInstanceCalls)
        assertEquals(84_520, (fromDisk as RoadRouteResult.Success).route.distanceMeters)
    }

    @Test
    fun `errores y fallos offline nunca se cachean como ruta valida`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var attempt = 0
        val provider = OsrmRoadRoutingProvider(
            ioDispatcher = dispatcher,
            httpGet = {
                attempt += 1
                when (attempt) {
                    1 -> throw IOException("offline")
                    2 -> RoadHttpResponse(code = 503, body = "")
                    else -> RoadHttpResponse(code = 200, body = validOsrmJson)
                }
            },
        )

        val first = provider.route(origin, destination)
        assertEquals(RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.NO_NETWORK), first)

        val second = provider.route(origin, destination)
        assertEquals(RoadRouteResult.OfflineFallback(RoadRouteFallbackReason.SERVICE_ERROR), second)

        val third = provider.route(origin, destination)
        assertTrue(third is RoadRouteResult.Success)
        assertEquals(3, attempt)
    }
}
