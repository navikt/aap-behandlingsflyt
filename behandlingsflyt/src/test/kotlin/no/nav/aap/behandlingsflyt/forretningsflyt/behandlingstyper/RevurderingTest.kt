package no.nav.aap.behandlingsflyt.forretningsflyt.behandlingstyper

import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class RevurderingTest {

    /**
     * Midlertidig regel: kravet endres bare av MOTTATT_SØKNAD og VURDER_KRAV. Steg som skal stoppe ved endring i
     * rettighetsperioden skal derfor stoppe ved VURDER_KRAV på samme måte som ved VURDER_RETTIGHETSPERIODE.
     * RettighetsperiodeSteg er unntatt: det gjelder den manuelle vurderingen av rettighetsperioden selv.
     */
    @Test
    fun `steg som er relevante for VURDER_RETTIGHETSPERIODE er også relevante for VURDER_KRAV`() {
        val flyt = Revurdering.flyt()

        flyt.stegene()
            .filter { it != StegType.VURDER_RETTIGHETSPERIODE }
            .filter { Vurderingsbehov.VURDER_RETTIGHETSPERIODE in flyt.vurderingsbehovRelevantForSteg(it) }
            .forEach { steg ->
                assertThat(flyt.vurderingsbehovRelevantForSteg(steg))
                    .describedAs("Vurderingsbehov relevante for $steg")
                    .contains(Vurderingsbehov.VURDER_KRAV)
            }
    }

    @Test
    fun `stegene som lister VURDER_RETTIGHETSPERIODE eksplisitt har også VURDER_KRAV`() {
        val flyt = Revurdering.flyt()

        listOf(
            StegType.FASTSETT_BEREGNINGSTIDSPUNKT,
            StegType.VURDER_INNTEKTSBORTFALL,
            StegType.BARNETILLEGG,
            StegType.SAMORDNING_GRADERING,
            StegType.SAMORDNING_ANDRE_STATLIGE_YTELSER,
        ).forEach { steg ->
            assertThat(flyt.vurderingsbehovRelevantForSteg(steg))
                .describedAs("Vurderingsbehov relevante for $steg")
                .contains(Vurderingsbehov.VURDER_RETTIGHETSPERIODE, Vurderingsbehov.VURDER_KRAV)
        }
    }

    /**
     * Flytter saksbehandler beregningstidspunktet til et annet år, må inntekt for de nye årene kontrolleres på nytt.
     * Uten disse vurderingsbehovene hopper ManglendeLigningGrunnlagSteg over kontrollen.
     */
    @Test
    fun `ManglendeLigningGrunnlagSteg er relevant for VURDER_RETTIGHETSPERIODE og VURDER_KRAV`() {
        assertThat(Revurdering.flyt().vurderingsbehovRelevantForSteg(StegType.MANGLENDE_LIGNING))
            .contains(Vurderingsbehov.VURDER_RETTIGHETSPERIODE, Vurderingsbehov.VURDER_KRAV)
    }

    @Test
    fun `RettighetsperiodeSteg er ikke relevant for VURDER_KRAV`() {
        assertThat(Revurdering.flyt().vurderingsbehovRelevantForSteg(StegType.VURDER_RETTIGHETSPERIODE))
            .doesNotContain(Vurderingsbehov.VURDER_KRAV)
    }
}
