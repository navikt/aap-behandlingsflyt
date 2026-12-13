package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.tidligerevurderinger.TidligereVurderingerDto
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class VilkårsoppsummeringAvklaringsbehovGrunnlagTest {
    private val utfall = TidligereVurderingerDto(emptyList())
    private val samordning = SamordningGraderingOppsummeringGrunnlagDto(ytelser = emptyList(), mottarSykepenger = true)
    private val grunnlag = VilkårsoppsummeringAvklaringsbehovGrunnlag(utfall, samordning)

    private fun behov(definisjon: Definisjon) =
        AvklaringsbehovVurderingerDto(avklaringsbehovKode = definisjon.kode, vurderinger = emptyList())

    @Test
    fun `legger grunnlaget bare på avklaringsbehovene som viser det`() {
        val resultat = grunnlag.leggPå(
            VilkårsoppsummeringResponse(
                listOf(
                    behov(Definisjon.SKRIV_SYKDOMSVURDERING_BREV),
                    behov(Definisjon.AVKLAR_SAMORDNING_GRADERING),
                    behov(Definisjon.AVKLAR_SYKDOM),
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
