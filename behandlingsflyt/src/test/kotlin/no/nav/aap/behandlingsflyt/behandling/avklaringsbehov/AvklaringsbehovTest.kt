package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.GradBehov
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.test.februar
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class AvklaringsbehovTest {
    @Test
    fun `kun bestille brev er et helautomatisk avklaringsbehov`() {
        StegType.entries.forEach { stegtype ->
            Definisjon.entries.forEach { definisjon ->
                if (definisjon != Definisjon.BESTILL_BREV) {
                    assertThat(
                        Avklaringsbehov(
                            id = 1,
                            definisjon = definisjon,
                            funnetISteg = stegtype,
                            kreverToTrinn = false
                        ).erAutomatisk()
                    ).isFalse()
                }
            }
        }

        val ab = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.BESTILL_BREV,
            funnetISteg = StegType.BREV,
            kreverToTrinn = false
        )

        assertThat(ab.erAutomatisk()).isTrue()
    }

    @Test
    fun `Skal ikke kunne gjenåpne et allerede åpnet behov`() {
        val ab = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.SKRIV_VEDTAKSBREV,
            funnetISteg = StegType.BREV,
            kreverToTrinn = false
        )

        org.junit.jupiter.api.assertThrows<IllegalArgumentException> {
            ab.reåpne(
                perioderVedtaketBehøverVurdering = null,
                perioderSomIkkeErTilstrekkeligVurdert = null
            )
        }
    }

    @Test
    fun `Periodene som returneres skal være for det siste åpne avklaringsbehovet i aktivhistorikk`() {
        val behov = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.SKRIV_VEDTAKSBREV,
            funnetISteg = StegType.AVKLAR_SYKDOM,
            kreverToTrinn = false,
            historikk = mutableListOf(
                Endring(
                    status = Status.OPPRETTET,
                    begrunnelse = "Første behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now(),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                )
            )
        )
        assertThat(behov.perioderVedtaketBehøverVurdering()).containsExactly(Periode(2 januar 2020, 1 februar 2020))
        assertThat(behov.perioderSomIkkeErTilstrekkeligVurdert()).isEmpty()

        behov.oppdater(
            perioderVedtaketBehøverVurdering = setOf(Periode(1 januar 2020, 1 februar 2020)),
            perioderSomIkkeErTilstrekkeligVurdert = setOf(Periode(1 januar 2020, 2 januar 2020)),
            perioderVilkåretErRelevant = null,
            gradBehov = null,
        )
        assertThat(behov.perioderVedtaketBehøverVurdering()).containsExactly(Periode(1 januar 2020, 1 februar 2020))
        assertThat(behov.perioderSomIkkeErTilstrekkeligVurdert()).containsExactly(Periode(1 januar 2020, 2 januar 2020))

        behov.løs("Løst", Bruker("test"))

        behov.reåpne(
            perioderVedtaketBehøverVurdering = setOf(Periode(1 januar 2020, 1 februar 2020)),
            perioderSomIkkeErTilstrekkeligVurdert = null
        )

        assertThat(behov.perioderVedtaketBehøverVurdering()).containsExactly(Periode(1 januar 2020, 1 februar 2020))
        assertThat(behov.perioderSomIkkeErTilstrekkeligVurdert() == null)

        behov.avbryt()

        assertThat(behov.perioderVedtaketBehøverVurdering()).isNull()
        assertThat(behov.perioderSomIkkeErTilstrekkeligVurdert()).isNull()

        behov.reåpne(
            perioderVedtaketBehøverVurdering = setOf(Periode(1 februar 2020, 2 februar 2020)),
            perioderSomIkkeErTilstrekkeligVurdert = setOf(Periode(1 februar 2020, 2 februar 2020))
        )
        assertThat(behov.perioderVedtaketBehøverVurdering()).containsExactly(Periode(1 februar 2020, 2 februar 2020))
        assertThat(behov.perioderSomIkkeErTilstrekkeligVurdert()).containsExactly(
            Periode(
                1 februar 2020,
                2 februar 2020
            )
        )
    }

    @Test
    fun `Skal stoppe dersom åpent avklaringsbehov er påkrevd`() {
        val behov = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND,
            funnetISteg = StegType.SAMORDNING_SYKESTIPEND,
            kreverToTrinn = true,
            historikk = mutableListOf(
                Endring(
                    status = Status.OPPRETTET,
                    gradBehov = GradBehov.PÅKREVD,
                    begrunnelse = "Første behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now(),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                )
            )
        )

        assertThat(behov.skalStoppeHer(StegType.SAMORDNING_SYKESTIPEND)).isTrue()
    }

    @Test
    fun `Skal ikke stoppe dersom åpent avklaringsbehov går fra påkrevd til frivillig`() {
        val behov = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND,
            funnetISteg = StegType.SAMORDNING_SYKESTIPEND,
            kreverToTrinn = true,
            historikk = mutableListOf(
                Endring(
                    status = Status.OPPRETTET,
                    gradBehov = GradBehov.PÅKREVD,
                    begrunnelse = "Første behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now(),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                ),
                Endring(
                    status = Status.OPPRETTET,
                    gradBehov = GradBehov.FRIVILLIG,
                    begrunnelse = "Andre behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now().plusDays(1),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                )
            )
        )

        assertThat(behov.skalStoppeHer(StegType.SAMORDNING_SYKESTIPEND)).isFalse()
    }

    @Test
    fun `Skal stoppe ved retur av frivillig avklaringsbehov`() {
        val behov = Avklaringsbehov(
            id = 1,
            definisjon = Definisjon.AVKLAR_SAMORDNING_SYKESTIPEND,
            funnetISteg = StegType.SAMORDNING_SYKESTIPEND,
            kreverToTrinn = true,
            historikk = mutableListOf(
                Endring(
                    status = Status.OPPRETTET,
                    gradBehov = GradBehov.FRIVILLIG,
                    begrunnelse = "Første behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now(),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                ),
                Endring(
                    status = Status.AVSLUTTET,
                    begrunnelse = "Andre behov",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now().plusDays(1),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                ),
                Endring(
                    status = Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER,
                    begrunnelse = "Retur",
                    endretAv = Bruker("test"),
                    tidsstempel = LocalDateTime.now().plusDays(2),
                    perioderVedtaketBehøverVurdering = setOf(Periode(2 januar 2020, 1 februar 2020)),
                    perioderSomIkkeErTilstrekkeligVurdert = setOf(),
                )
            )
        )

        assertThat(behov.skalStoppeHer(StegType.SAMORDNING_SYKESTIPEND)).isTrue()
    }

    private fun behovAvsluttetAv(definisjon: Definisjon, bruker: Bruker) = Avklaringsbehov(
        id = 1,
        definisjon = definisjon,
        funnetISteg = StegType.AVKLAR_SYKDOM,
        kreverToTrinn = false,
        historikk = mutableListOf(
            Endring(
                status = Status.OPPRETTET,
                begrunnelse = "",
                endretAv = SYSTEMBRUKER,
                tidsstempel = LocalDateTime.now(),
            ),
            Endring(
                status = Status.AVSLUTTET,
                begrunnelse = "",
                endretAv = bruker,
                tidsstempel = LocalDateTime.now().plusMinutes(1),
            )
        )
    )

    @Test
    fun `behov løst av saksbehandler regnes som manuelt løst`() {
        assertThat(behovAvsluttetAv(Definisjon.AVKLAR_SYKDOM, Bruker("Z123456")).erManueltLøst()).isTrue()
    }

    @Test
    fun `bare manuelle løsninger etter tidspunktet og i aktiv historikk teller`() {
        val behov = Avklaringsbehov(
            id = 1, definisjon = Definisjon.AVKLAR_SYKDOM, funnetISteg = StegType.AVKLAR_SYKDOM, kreverToTrinn = true
        )
        behov.løs("Oppfylt", Bruker("Z123456"))
        val løst = behov.sistAvsluttet()
        assertThat(behov.erManueltLøst(etter = løst)).isFalse()
        assertThat(behov.erManueltLøst(etter = løst.minusNanos(1))).isTrue()

        behov.avbryt()
        assertThat(behov.erManueltLøst(etter = løst.minusNanos(1))).isFalse()
    }

    @Test
    fun `behov avsluttet av systemet regnes ikke som manuelt løst`() {
        assertThat(behovAvsluttetAv(Definisjon.AVKLAR_SYKDOM, SYSTEMBRUKER).erManueltLøst()).isFalse()
    }

    @Test
    fun `ventebehov regnes ikke som manuelt løst`() {
        assertThat(behovAvsluttetAv(Definisjon.MANUELT_SATT_PÅ_VENT, Bruker("Z123456")).erManueltLøst()).isFalse()
    }
}
