package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.ENDRET
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.GODKJENT
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall.UNDERKJENT
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.LocalDateTime

class SøknadOmUtenlandsoppholdValideringTest {

    @Test
    fun `perioder som ligger kant i kant overlapper ikke`() {
        assertThat(
            SøknadOmUtenlandsoppholdValidering.finnOverlapp(
                listOf(periode(1, 10), periode(11, 20))
            )
        ).isNull()
    }

    @Test
    fun `perioder som deler én dag overlapper`() {
        assertThat(
            SøknadOmUtenlandsoppholdValidering.finnOverlapp(
                listOf(periode(11, 20), periode(1, 11))
            )
        ).isEqualTo(periode(1, 11) to periode(11, 20))
    }

    @Test
    fun `periode som ligger inne i en lengre periode overlapper`() {
        assertThat(
            SøknadOmUtenlandsoppholdValidering.finnOverlapp(listOf(periode(20, 21), periode(1, 30)))
        ).isEqualTo(periode(1, 30) to periode(20, 21))
    }

    @Test
    fun `tom liste og én periode overlapper ikke`() {
        assertThat(SøknadOmUtenlandsoppholdValidering.finnOverlapp(emptyList())).isNull()
        assertThat(SøknadOmUtenlandsoppholdValidering.finnOverlapp(listOf(periode(1, 1)))).isNull()
    }

    @Test
    fun `godkjenning og underkjenning uten opphold avvises`() {
        assertThrows<UgyldigForespørselException> {
            valider(NyeOpphold.INGEN, GODKJENT, "b", null)
        }
        assertThrows<UgyldigForespørselException> {
            valider(NyeOpphold.INGEN, UNDERKJENT, "b", null)
        }
    }

    @Test
    fun `ingen endring er gyldig bare uten nye og slettede opphold`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("SWE", 1, 10)))
        assertDoesNotThrow { valider(NyeOpphold.INGEN, SKAL_IKKE_VURDERES, "Ingen endring", vedtatt) }
        assertThrows<UgyldigForespørselException> {
            valider(nye(godkjente = listOf(NyttOpphold("DNK", periode(20, 25)))), SKAL_IKKE_VURDERES, "b", vedtatt)
        }
        assertThrows<UgyldigForespørselException> {
            valider(
                InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN, slettede = listOf(slett("SWE", 1, 10))),
                SKAL_IKKE_VURDERES,
                "b",
                vedtatt,
            )
        }
    }

    @Test
    fun `blank begrunnelse avvises`() {
        assertThrows<UgyldigForespørselException> {
            valider(NyeOpphold.INGEN, SKAL_IKKE_VURDERES, "  ", null)
        }
    }

    @Test
    fun `landkode må være ISO alfa-3`() {
        assertThrows<UgyldigForespørselException> {
            valider(nye(godkjente = listOf(NyttOpphold("SE", periode(1, 5)))), GODKJENT, "b", null)
        }
        assertThrows<UgyldigForespørselException> {
            valider(nye(godkjente = listOf(NyttOpphold("XXX", periode(1, 5)))), GODKJENT, "b", null)
        }
        assertDoesNotThrow {
            valider(nye(godkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), GODKJENT, "b", null)
        }
    }

    @Test
    fun `godkjent og underkjent opphold kan overlappe`() {
        assertDoesNotThrow {
            valider(
                nye(
                    godkjente = listOf(NyttOpphold("SWE", periode(1, 10))),
                    underkjente = listOf(NyttOpphold("SWE", periode(10, 20)))
                ),
                DELVIS_GODKJENT,
                "b",
                null
            )
        }
    }

    @Test
    fun `to underkjente opphold kan overlappe`() {
        assertDoesNotThrow {
            valider(
                nye(
                    underkjente = listOf(
                        NyttOpphold("SWE", periode(1, 10)),
                        NyttOpphold("DNK", periode(5, 15))
                    )
                ),
                UNDERKJENT,
                "b",
                null
            )
        }
    }

    @Test
    fun `to godkjente opphold kan ikke overlappe`() {
        assertThrows<UgyldigForespørselException> {
            valider(
                nye(
                    godkjente = listOf(
                        NyttOpphold("SWE", periode(1, 10)),
                        NyttOpphold("DNK", periode(10, 20))
                    )
                ),
                GODKJENT,
                "b",
                null
            )
        }
    }

    @Test
    fun `delvis godkjenning ved å dele oppholdet kant i kant er gyldig`() {
        assertDoesNotThrow {
            valider(
                nye(
                    godkjente = listOf(NyttOpphold("SWE", periode(1, 9))),
                    underkjente = listOf(NyttOpphold("SWE", periode(10, 20)))
                ),
                DELVIS_GODKJENT,
                "b",
                null
            )
        }
    }

    @Test
    fun `nytt godkjent opphold kan overlappe vedtatt opphold med motsatt status, men ikke vedtatt godkjent`() {
        val vedtatt = vedtatt(
            godkjente = listOf(vedtattOpphold("DNK", 25, 29)),
            underkjente = listOf(vedtattOpphold("DNK", 5, 15)),
        )

        assertDoesNotThrow {
            valider(nye(godkjente = listOf(NyttOpphold("SWE", periode(15, 20)))), GODKJENT, "b", vedtatt)
        }

        val feil = assertThrows<UgyldigForespørselException> {
            valider(
                nye(godkjente = listOf(NyttOpphold("SWE", periode(27, 31)))),
                GODKJENT,
                "b",
                vedtatt,
                kanEndreVedtatte = false,
            )
        }
        assertThat(feil.message).endsWith("Vedtatte opphold må endres i en egen, manuelt opprettet behandling.")
    }

    @Test
    fun `godkjenning kan ikke ha underkjente opphold`() {
        assertThrows<UgyldigForespørselException> {
            valider(
                nye(underkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), GODKJENT, "b", null
            )
        }
    }

    @Test
    fun `underkjenning kan ikke ha godkjente opphold`() {
        assertThrows<UgyldigForespørselException> {
            valider(
                nye(godkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), UNDERKJENT, "b", null
            )
        }
        assertDoesNotThrow {
            valider(
                nye(underkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), UNDERKJENT, "b", null
            )
        }
    }

    @Test
    fun `delvis godkjenning krever både godkjente og underkjente opphold`() {
        assertThrows<UgyldigForespørselException> {
            valider(
                nye(godkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), DELVIS_GODKJENT, "b", null
            )
        }
        assertThrows<UgyldigForespørselException> {
            valider(
                nye(underkjente = listOf(NyttOpphold("SWE", periode(1, 5)))), DELVIS_GODKJENT, "b", null
            )
        }
    }

    @Test
    fun `endring av vedtatt opphold kan overlappe det slettede oppholdet`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15)))

        assertDoesNotThrow {
            valider(
                InnsendteUtenlandsoppholdVurderinger(
                    nye = nye(godkjente = listOf(NyttOpphold("DNK", periode(6, 16)))),
                    slettede = listOf(slett("DNK", 5, 15)),
                ),
                ENDRET,
                "b",
                vedtatt,
            )
        }
    }

    @Test
    fun `vedtatte opphold kan bare slettes ved endring`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15)))

        listOf(GODKJENT, UNDERKJENT, DELVIS_GODKJENT).forEach { utfall ->
            val feil = assertThrows<UgyldigForespørselException> {
                valider(
                    InnsendteUtenlandsoppholdVurderinger(
                        nye = nye(
                            godkjente = listOf(NyttOpphold("SWE", periode(5, 10))),
                            underkjente = listOf(NyttOpphold("SWE", periode(11, 15))),
                        ),
                        slettede = listOf(slett("DNK", 5, 15)),
                    ),
                    utfall,
                    "b",
                    vedtatt,
                )
            }
            assertThat(feil.message).isEqualTo("Vedtatte opphold kan bare slettes ved endring.")
        }
    }

    @Test
    fun `endring avvises når behandlingen ikke er manuelt opprettet`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15)))

        val feil = assertThrows<UgyldigForespørselException> {
            valider(
                InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN, slettede = listOf(slett("DNK", 5, 15))),
                ENDRET,
                "b",
                vedtatt,
                kanEndreVedtatte = false,
            )
        }
        assertThat(feil.message).contains("manuelt opprettet")
    }

    @Test
    fun `vedtatt opphold som ikke er slettet kan fortsatt ikke overlappes`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15), vedtattOpphold("SWE", 20, 25)))

        assertThrows<UgyldigForespørselException> {
            valider(
                InnsendteUtenlandsoppholdVurderinger(
                    nye = nye(godkjente = listOf(NyttOpphold("DNK", periode(5, 20)))),
                    slettede = listOf(slett("DNK", 5, 15)),
                ),
                ENDRET,
                "b",
                vedtatt,
            )
        }
    }

    @Test
    fun `slettet opphold må finnes blant de vedtatte`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15)))

        assertThrows<UgyldigForespørselException> {
            valider(InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN, slettede = listOf(slett("DNK", 6, 15))), ENDRET, "b", vedtatt)
        }
        assertThrows<UgyldigForespørselException> {
            valider(InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN, slettede = listOf(slett("DNK", 5, 15))), ENDRET, "b", null)
        }
    }

    @Test
    fun `endret utfall krever sletting og tillater nye opphold i begge listene`() {
        val vedtatt = vedtatt(godkjente = listOf(vedtattOpphold("DNK", 5, 15)))

        assertThrows<UgyldigForespørselException> {
            valider(InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN), ENDRET, "b", vedtatt)
        }
        assertThrows<UgyldigForespørselException> {
            valider(nye(underkjente = listOf(NyttOpphold("SWE", periode(20, 25)))), ENDRET, "b", vedtatt)
        }
        assertDoesNotThrow {
            valider(InnsendteUtenlandsoppholdVurderinger(NyeOpphold.INGEN, slettede = listOf(slett("DNK", 5, 15))), ENDRET, "b", vedtatt)
        }
        assertDoesNotThrow {
            valider(
                InnsendteUtenlandsoppholdVurderinger(
                    nye(
                        godkjente = listOf(NyttOpphold("SWE", periode(20, 25))),
                        underkjente = listOf(NyttOpphold("ESP", periode(5, 10))),
                    ),
                    slettede = listOf(slett("DNK", 5, 15)),
                ),
                ENDRET,
                "b",
                vedtatt,
            )
        }
    }

    private fun valider(
        nye: NyeOpphold,
        utfall: SøknadOmUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadOmUtenlandsoppholdGrunnlag?,
        kanEndreVedtatte: Boolean = true,
    ) = valider(InnsendteUtenlandsoppholdVurderinger(nye), utfall, begrunnelse, vedtatt, kanEndreVedtatte)

    private fun valider(
        innsending: InnsendteUtenlandsoppholdVurderinger,
        utfall: SøknadOmUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadOmUtenlandsoppholdGrunnlag?,
        kanEndreVedtatte: Boolean = true,
    ) = SøknadOmUtenlandsoppholdValidering.valider(innsending, utfall, begrunnelse, vedtatt, kanEndreVedtatte)

    private fun vedtatt(godkjente: List<Opphold> = emptyList(), underkjente: List<Opphold> = emptyList()) =
        SøknadOmUtenlandsoppholdGrunnlag(godkjente, underkjente, emptyList())

    private fun vedtattOpphold(land: String, fraDag: Int, tilDag: Int) =
        Opphold(land, periode(fraDag, tilDag), Bruker("Z1"), LocalDateTime.now(), BehandlingId(1))

    private fun slett(land: String, fraDag: Int, tilDag: Int, godkjent: Boolean = true) =
        OppholdNøkkel(godkjent, land, periode(fraDag, tilDag))

    private fun nye(godkjente: List<NyttOpphold> = emptyList(), underkjente: List<NyttOpphold> = emptyList()) =
        NyeOpphold(godkjente, underkjente)

    private fun periode(fraDag: Int, tilDag: Int) =
        Periode(LocalDate.of(2026, 1, fraDag), LocalDate.of(2026, 1, tilDag))
}
