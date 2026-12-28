package no.nav.aap.behandlingsflyt.integrasjon.pdl

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PdlPersonopplysningGatewayTest {

    @Test
    fun `ignorerer postkode når den er lik adresselinjen i oppholdsadresse`() {
        // Mest sannsynlig vil vi få hele adressen i adresselinje 1. I prod har vi hatt denne linjen kopiert til postkode, som databasekolonnen ikke tåler (maks 25 tegn)
        val adresse = mapOppholdsadresse(
            adressenavnNummer = "Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer",
            postkode = "Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer",
            by = null,
        )

        assertThat(adresse.postkode).isNull()
        assertThat(adresse.adresseNavn).isEqualTo("Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer")
    }

    @Test
    fun `beholder postkode når den er ulik adresselinjen i oppholdsadresse`() {
        val adresse = mapOppholdsadresse(adressenavnNummer = "Eksempelgate 1", postkode = "12345", by = "Elsempelby")

        assertThat(adresse.postkode).isEqualTo("12345")
    }

    private fun mapOppholdsadresse(adressenavnNummer: String, postkode: String, by: String?) =
        mapUtenlandsAdresser(
            PdlPersoninfo(
                oppholdsadresse = listOf(
                    OppholdsAdresse(
                        utenlandskAdresse = UtenlandskAdresse(
                            adressenavnNummer = adressenavnNummer,
                            postkode = postkode,
                            bySted = by,
                            landkode = "SWE"
                        )
                    )
                )
            )
        )!!.single()
}
