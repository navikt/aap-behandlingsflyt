package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SøknadOmUtenlandsoppholdGrunnlagTest {
    private val tidspunkt = LocalDateTime.of(2026, 11, 30, 12, 0)

    @Test
    fun `samme vurdering i annen rekkefølge og med andre tidspunkter er lik`() {
        val grunnlag = grunnlag(tidspunkt)
        val sammeVurdering = grunnlag(tidspunkt.plusHours(1)).let { it.copy(godkjente = it.godkjente.reversed()) }

        assertThat(grunnlag.erSammeVurderingSom(sammeVurdering)).isTrue
    }

    @Test
    fun `endret innhold er ikke lik vurdering`() {
        val grunnlag = grunnlag(tidspunkt)

        assertThat(grunnlag.erSammeVurderingSom(null)).isFalse
        assertThat(grunnlag.erSammeVurderingSom(grunnlag.copy(underkjente = emptyList()))).isFalse
        assertThat(grunnlag.erSammeVurderingSom(grunnlag.copy(godkjente = grunnlag.godkjente.take(1)))).isFalse
        assertThat(
            grunnlag.erSammeVurderingSom(
                grunnlag.copy(begrunnelser = grunnlag.begrunnelser.map { it.copy(begrunnelse = "Endret") })
            )
        ).isFalse
        assertThat(
            grunnlag.erSammeVurderingSom(
                grunnlag.copy(godkjente = grunnlag.godkjente.map { it.copy(vurdertAv = Bruker("Z999999")) })
            )
        ).isFalse
    }

    private fun grunnlag(tidspunkt: LocalDateTime): SøknadOmUtenlandsoppholdGrunnlag {
        val behandlingId = BehandlingId(1)
        fun opphold(land: String, måned: Int) = Opphold(
            land,
            Periode(LocalDate.of(2026, måned, 1), LocalDate.of(2026, måned, 10)),
            Bruker("Z123456"),
            tidspunkt,
            behandlingId,
        )
        return SøknadOmUtenlandsoppholdGrunnlag(
            godkjente = listOf(opphold("USA", 1), opphold("THA", 3)),
            underkjente = listOf(opphold("AUS", 2)),
            begrunnelser = listOf(
                SøknadOmUtenlandsoppholdBegrunnelse(
                    SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT,
                    "Vurdert",
                    Bruker("Z123456"),
                    tidspunkt,
                    behandlingId,
                )
            ),
        )
    }
}
