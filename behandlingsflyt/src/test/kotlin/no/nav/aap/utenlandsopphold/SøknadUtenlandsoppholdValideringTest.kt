package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdUtfall.DELVIS_GODKJENT
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdUtfall.GODKJENT
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdUtfall.UNDERKJENT
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import java.time.LocalDate
import java.time.LocalDateTime

class SøknadUtenlandsoppholdValideringTest {

    @Test
    fun `perioder som ligger kant i kant overlapper ikke`() {
        assertThat(
            SøknadUtenlandsoppholdValidering.finnOverlapp(
                listOf(periode(1, 10), periode(11, 20))
            )
        ).isNull()
    }

    @Test
    fun `perioder som deler én dag overlapper`() {
        assertThat(
            SøknadUtenlandsoppholdValidering.finnOverlapp(
                listOf(periode(11, 20), periode(1, 11))
            )
        ).isEqualTo(periode(1, 11) to periode(11, 20))
    }

    @Test
    fun `periode som ligger inne i en lengre periode overlapper`() {
        assertThat(
            SøknadUtenlandsoppholdValidering.finnOverlapp(listOf(periode(20, 21), periode(1, 30)))
        ).isEqualTo(periode(1, 30) to periode(20, 21))
    }

    @Test
    fun `tom liste og én periode overlapper ikke`() {
        assertThat(SøknadUtenlandsoppholdValidering.finnOverlapp(emptyList())).isNull()
        assertThat(SøknadUtenlandsoppholdValidering.finnOverlapp(listOf(periode(1, 1)))).isNull()
    }

    @Test
    fun `tom vurdering med begrunnelse er gyldig`() {
        assertDoesNotThrow {
            valider(NyeOpphold(emptyList(), emptyList()), GODKJENT, "Ingen opphold", null)
        }
    }

    @Test
    fun `blank begrunnelse avvises`() {
        assertThrows<UgyldigForespørselException> {
            valider(NyeOpphold(emptyList(), emptyList()), GODKJENT, "  ", null)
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
    fun `godkjent og underkjent opphold kan ikke overlappe`() {
        assertThrows<UgyldigForespørselException> {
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
    fun `nytt opphold kan ikke overlappe vedtatt underkjent opphold`() {
        val vedtatt = SøknadUtenlandsoppholdGrunnlag(
            godkjente = emptyList(),
            underkjente = listOf(
                Opphold("DNK", periode(5, 15), Bruker("Z1"), LocalDateTime.now(), BehandlingId(1))
            ),
            begrunnelser = emptyList(),
        )

        val feil = assertThrows<UgyldigForespørselException> {
            valider(nye(godkjente = listOf(NyttOpphold("SWE", periode(15, 20)))), GODKJENT, "b", vedtatt)
        }
        assertThat(feil.message).contains("Vedtatte opphold kan ikke endres")

        assertDoesNotThrow {
            valider(nye(godkjente = listOf(NyttOpphold("SWE", periode(16, 20)))), GODKJENT, "b", vedtatt)
        }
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

    private fun valider(
        nye: NyeOpphold,
        utfall: SøknadUtenlandsoppholdUtfall,
        begrunnelse: String,
        vedtatt: SøknadUtenlandsoppholdGrunnlag?,
    ) = SøknadUtenlandsoppholdValidering.valider(nye, utfall, begrunnelse, vedtatt)

    private fun nye(godkjente: List<NyttOpphold> = emptyList(), underkjente: List<NyttOpphold> = emptyList()) =
        NyeOpphold(godkjente, underkjente)

    private fun periode(fraDag: Int, tilDag: Int) =
        Periode(LocalDate.of(2026, 1, fraDag), LocalDate.of(2026, 1, tilDag))
}
