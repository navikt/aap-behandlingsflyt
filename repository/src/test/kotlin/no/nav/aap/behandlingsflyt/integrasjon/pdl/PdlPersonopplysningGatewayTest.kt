package no.nav.aap.behandlingsflyt.integrasjon.pdl

import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.AdresseType
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.UtenlandsAdresse
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PdlPersonopplysningGatewayTest {

    @Test
    fun `ignorerer postkode når den er lik adresselinjen for alle adressetyper`() {
        // Mest sannsynlig vil vi få hele adressen i adresselinje 1. I prod har vi hatt denne linjen kopiert til postkode, som databasekolonnen ikke tåler (maks 25 tegn)
        val adresser = mapAlleAdressetyper(
            adressenavnNummer = "Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer",
            postkode = "Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer",
            by = null,
        )

        assertThat(adresser.map { it.adresseType }).containsExactlyInAnyOrderElementsOf(AdresseType.entries)
        assertThat(adresser).allSatisfy {
            assertThat(it.postkode).isNull()
            assertThat(it.adresseNavn).isEqualTo("Eksempelgate 1, Postkode-vi-ikke-forventer, By-vi-ikke-forventer")
        }
    }

    @Test
    fun `beholder postkode når den er ulik adresselinjen for alle adressetyper`() {
        val adresser = mapAlleAdressetyper(adressenavnNummer = "Eksempelgate 1", postkode = "12345", by = "Elsempelby")

        assertThat(adresser).hasSize(3).allSatisfy { assertThat(it.postkode).isEqualTo("12345") }
    }

    private fun mapAlleAdressetyper(adressenavnNummer: String, postkode: String, by: String?): List<UtenlandsAdresse> {
        val adresse = UtenlandskAdresse(
            adressenavnNummer = adressenavnNummer,
            postkode = postkode,
            bySted = by,
            landkode = "SWE"
        )
        return mapUtenlandsAdresser(
            PdlPersoninfo(
                oppholdsadresse = listOf(OppholdsAdresse(utenlandskAdresse = adresse)),
                bostedsadresse = listOf(BostedsAdresse(utenlandskAdresse = adresse)),
                kontaktadresse = listOf(
                    KontaktAdresse(utenlandskAdresse = adresse, utenlandskAdresseIFrittFormat = null)
                )
            )
        )!!
    }
}
