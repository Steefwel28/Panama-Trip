package com.panamatrip.app.domain.social

import com.panamatrip.app.domain.model.Destination
import com.panamatrip.app.domain.model.Ecosystem
import com.panamatrip.app.domain.model.GeoPoint
import com.panamatrip.app.domain.model.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionTagParserTest {

    private fun destination(
        id: String,
        name: String,
        ecosystem: Ecosystem,
    ): Destination = Destination(
        id = id,
        name = name,
        province = "Panamá Oeste",
        ecosystem = ecosystem,
        summary = "",
        description = "",
        accessNotes = "",
        parking = GeoPoint(8.6421, -79.9538),
        attraction = GeoPoint(8.6479, -79.9596),
        heroImageUrl = "",
        walkDistanceMeters = 2300,
        walkMinutes = 65,
        elevationGainMeters = 310,
        recommendedVehicle = VehicleType.SUV,
        vehicleAccess = emptyMap(),
        averageRating = 4.5,
        reviewCount = 4,
        featuredOrder = 1,
    )

    @Test
    fun `parse restringe arroba a usuarios e ignora correos y lugares`() {
        val parsed = CaptionTagParser.parse(
            "Subida con @valeriaquintero y @@diegoaparicio hacia #cerropicacho #4x4 " +
                "contacto hola@ejemplo.com @cerropicacho #cascadas",
        )

        assertEquals(listOf("@valeriaquintero", "@diegoaparicio"), parsed.mentions)
        assertEquals(listOf("#cerropicacho", "#4x4", "#cascadas"), parsed.hashtags)
    }

    @Test
    fun `sugerencias de menciones excluyen lugares ecosistemas y temas`() {
        val suggestions = CaptionTagParser.buildMentionSuggestions(
            captionText = "Con @",
            knownAccounts = listOf(
                "Valeria Quintero",
                "@cerropicacho",
                "@calobre",
                "@cascadas",
                "@4x4",
                "Rafael Beitia",
            ),
            limit = 8,
        )

        assertTrue(suggestions.contains("@valeriaquintero"))
        assertTrue(suggestions.contains("@rafaelbeitia"))
        assertFalse(suggestions.contains("@cerropicacho"))
        assertFalse(suggestions.contains("@calobre"))
        assertFalse(suggestions.contains("@cascadas"))
        assertFalse(suggestions.contains("@4x4"))
        assertTrue(suggestions.all { it.startsWith("@") && !it.startsWith("@@") && !it.contains(" ") })
    }

    @Test
    fun `sugerencias de hashtags cubren lugares ecosistemas y temas sin prefijo duplicado`() {
        val laguna = destination("laguna-san-carlos", "Laguna de San Carlos", Ecosystem.LAGOON)
        val picacho = destination("cerro-picacho", "Cerro Picacho", Ecosystem.MOUNTAIN)
        val silampa = destination("la-silampa", "La Silampa (Calobre)", Ecosystem.WATERFALL)

        assertEquals("#lagunadesancarlos", CaptionTagParser.destinationHashtag(laguna))
        assertEquals("#cerropicacho", CaptionTagParser.destinationHashtag(picacho))
        assertEquals("#lasilampa", CaptionTagParser.destinationHashtag(silampa))

        val tags = CaptionTagParser.buildHashtagSuggestions(
            captionText = "",
            selectedDestination = silampa,
            limit = 10,
        )
        assertTrue(tags.contains("#lasilampa"))
        assertTrue(tags.contains("#rios"))
        assertTrue(tags.contains("#cascadas"))
        assertTrue(tags.contains("#4x4"))
        assertTrue(tags.all { it.startsWith("#") && !it.startsWith("##") && !it.contains("@") })
    }

    @Test
    fun `insertToken elimina prefijos duplicados en menciones y hashtags`() {
        val afterDoubleAt = CaptionTagParser.insertToken(
            currentText = "Con @ @",
            rawToken = "@@valeriaquintero",
            kind = CaptionTokenKind.MENTION,
        )
        assertEquals("Con @valeriaquintero ", afterDoubleAt)

        val afterPartialAt = CaptionTagParser.insertToken(
            currentText = "Salida con @val",
            rawToken = "@valeriaquintero",
            kind = CaptionTokenKind.MENTION,
        )
        assertEquals("Salida con @valeriaquintero ", afterPartialAt)

        val afterDoubleHash = CaptionTagParser.insertToken(
            currentText = "Ruta ##cer",
            rawToken = "##cerropicacho",
            kind = CaptionTokenKind.HASHTAG,
        )
        assertEquals("Ruta #cerropicacho ", afterDoubleHash)

        val fromEmpty = CaptionTagParser.insertToken(
            currentText = "",
            rawToken = "lasilampa",
            kind = CaptionTokenKind.HASHTAG,
        )
        assertEquals("#lasilampa ", fromEmpty)
    }
}
