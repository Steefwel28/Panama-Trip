package com.panamatrip.app.domain.logistics

import com.panamatrip.app.domain.model.GeoPoint

/** Medio de pago aceptado en un tramo de peaje panameño. */
enum class TollPayment {
    PANAPASS,
    CASH_ONLY,
}

/** Tramo de peaje referencial, con su tarifa por sentido. */
data class TollSegment(
    val id: String,
    val name: String,
    val payment: TollPayment,
    val oneWayCents: Int,
) {
    val isCashOnly: Boolean get() = payment == TollPayment.CASH_ONLY
}

/**
 * Catálogo de peajes del istmo usado por el planificador. Las tarifas son
 * referenciales y se muestran como estimado: el monto final lo fija cada
 * concesionaria al pasar la caseta.
 */
object TollCatalog {

    private val PANAMA_COLON = TollSegment(
        id = "autopista-panama-colon",
        name = "Autopista Panamá–Colón",
        payment = TollPayment.CASH_ONLY,
        oneWayCents = 250,
    )

    /**
     * Corredores que conectan la Ciudad de Panamá con cada provincia del
     * catálogo. Si la provincia no exige peaje, la lista queda vacía.
     *
     * El peaje de la autopista Arraiján–La Chorrera fue eliminado en 2019
     * (casetas desmanteladas), por lo que ningún tramo hacia Panamá Oeste
     * o el interior debe reportar peaje: la única caseta activa del istmo
     * es la de la Autopista Panamá–Colón, que solo acepta efectivo.
     */
    fun segmentsFor(province: String): List<TollSegment> = when (province) {
        "Colón" -> listOf(PANAMA_COLON)
        else -> emptyList()
    }

    /**
     * Filtro por corredor real: los accesos al este de la capital (Cerro Azul)
     * no cruzan casetas, aunque compartan la provincia de Panamá.
     *
     * Cuando existe geometría vial real ([polyline]), valida además si el
     * trayecto cruza el corredor de la Autopista Panamá–Colón o si el viajero
     * ya parte localmente en Colón sin atravesar la autopista.
     */
    fun segmentsFor(
        province: String,
        parking: GeoPoint,
        polyline: List<GeoPoint> = emptyList(),
    ): List<TollSegment> {
        if (CorridorCatalog.of(province, parking) == PanamanianCorridor.EAST_HILLS) {
            return emptyList()
        }
        if (polyline.size >= 2) {
            val crossesColonHighway = polyline.any { pt ->
                pt.latitude in COLON_HIGHWAY_LAT_MIN..COLON_HIGHWAY_LAT_MAX &&
                    pt.longitude in COLON_HIGHWAY_LNG_MIN..COLON_HIGHWAY_LNG_MAX
            }
            val startsAndEndsNearCoast = polyline.first().latitude >= COLON_LOCAL_LAT &&
                polyline.last().latitude >= COLON_LOCAL_LAT
            return when {
                startsAndEndsNearCoast -> emptyList()
                crossesColonHighway -> listOf(PANAMA_COLON)
                else -> segmentsFor(province)
            }
        }
        return segmentsFor(province)
    }

    fun roundTripCents(segments: List<TollSegment>): Int =
        segments.sumOf { it.oneWayCents } * DIRECTIONS_PER_TRIP

    fun cashOnlyRoundTripCents(segments: List<TollSegment>): Int =
        segments.filter { it.isCashOnly }.sumOf { it.oneWayCents } * DIRECTIONS_PER_TRIP

    private const val DIRECTIONS_PER_TRIP = 2
    private const val COLON_HIGHWAY_LAT_MIN = 9.08
    private const val COLON_HIGHWAY_LAT_MAX = 9.33
    private const val COLON_HIGHWAY_LNG_MIN = -79.88
    private const val COLON_HIGHWAY_LNG_MAX = -79.55
    private const val COLON_LOCAL_LAT = 9.34
}
