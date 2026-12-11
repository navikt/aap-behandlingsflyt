package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.tidligerevurderinger.TidligereVurderingerDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VilkårsoppsummeringKortGrunnlagTest {
    private val utfall = TidligereVurderingerDto(emptyList())
    private val samordning = SamordningGraderingOppsummeringGrunnlagDto(ytelser = emptyList(), mottarSykepenger = true)
    private val grunnlag = VilkårsoppsummeringKortGrunnlag(utfall, samordning)

    private fun kort(definisjon: Definisjon) =
        AvklaringsbehovVurderingerDto(avklaringsbehovKode = definisjon.kode, vurderinger = emptyList())

    @Test
    fun `legger grunnlaget bare på kortene som viser det`() {
        val resultat = grunnlag.leggPå(
            VilkårsoppsummeringResponse(
                listOf(
                    kort(Definisjon.SKRIV_SYKDOMSVURDERING_BREV),
                    kort(Definisjon.AVKLAR_SAMORDNING_GRADERING),
                    kort(Definisjon.AVKLAR_SYKDOM),
                )
            )
        ).avklaringsbehov

        assertThat(resultat[0].foreløpigBehandlingsutfall).isEqualTo(utfall)
        assertThat(resultat[0].samordningGrunnlag).isNull()
        assertThat(resultat[1].samordningGrunnlag).isEqualTo(samordning)
        assertThat(resultat[1].foreløpigBehandlingsutfall).isNull()
        assertThat(resultat[2].foreløpigBehandlingsutfall).isNull()
        assertThat(resultat[2].samordningGrunnlag).isNull()
    }
}
