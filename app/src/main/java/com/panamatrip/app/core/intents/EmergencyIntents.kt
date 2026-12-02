package com.panamatrip.app.core.intents

import android.content.Intent
import android.net.Uri

/**
 * Llamada de emergencia: `ACTION_DIAL` solo abre el marcador con el número
 * listo, sin pedir `CALL_PHONE`. Funciona sin datos móviles.
 */
object EmergencyIntents {

    const val PANAMA_EMERGENCY_NUMBER = "911"

    fun dial911(): List<Intent> = listOf(
        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$PANAMA_EMERGENCY_NUMBER")),
    )
}
