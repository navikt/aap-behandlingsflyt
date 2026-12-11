package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.behandling.grunnlag.samordning.tilDto
import no.nav.aap.behandlingsflyt.behandling.samordning.SamordningPeriodeSammenligner
import no.nav.aap.behandlingsflyt.behandling.tidligerevurderinger.TidligereVurderingerDto
import no.nav.aap.behandlingsflyt.behandling.tidligerevurderinger.utledForeløpigBehandlingsutfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningYtelseRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykepengerOgFerieOppgittISøknad.SykepengerOgFerieOppgittISøknadRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryProvider

/** Grunnlag som bare enkelte kort trenger i tillegg til vurderingene, hentet i samme kall som oppsummeringen. */
internal class VilkårsoppsummeringKortGrunnlag(
    val foreløpigBehandlingsutfall: TidligereVurderingerDto?,
    val samordningGrunnlag: SamordningGraderingOppsummeringGrunnlagDto?,
) {
    override fun toString() = "VilkårsoppsummeringKortGrunnlag"

    /** Legger grunnlaget på kortene som viser det. */
    fun leggPå(response: VilkårsoppsummeringResponse) = response.copy(
        avklaringsbehov = response.avklaringsbehov.map { kort ->
            when (kort.avklaringsbehovKode) {
                SKRIV_SYKDOMSVURDERING_BREV_KODE -> kort.copy(foreløpigBehandlingsutfall = foreløpigBehandlingsutfall)
                AVKLAR_SAMORDNING_GRADERING_KODE -> kort.copy(samordningGrunnlag = samordningGrunnlag)
                else -> kort
            }
        }
    )

    companion object {
        private val SKRIV_SYKDOMSVURDERING_BREV_KODE = Definisjon.SKRIV_SYKDOMSVURDERING_BREV.kode
        private val AVKLAR_SAMORDNING_GRADERING_KODE = Definisjon.AVKLAR_SAMORDNING_GRADERING.kode

        /** Henter bare grunnlaget for kortene som finnes i oppsummeringen. */
        fun hent(
            kortene: List<AvklaringsbehovVurderinger>,
            behandling: Behandling,
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider,
        ): VilkårsoppsummeringKortGrunnlag {
            val koder: Set<AvklaringsbehovKode> = kortene.map { it.avklaringsbehovKode }.toSet()

            val foreløpigBehandlingsutfall = if (SKRIV_SYKDOMSVURDERING_BREV_KODE in koder) {
                utledForeløpigBehandlingsutfall(
                    repositoryProvider, gatewayProvider, behandling, StegType.SYKDOMSVURDERING_BREV, StegType.VURDER_ALDER
                )
            } else null

            val samordningGrunnlag = if (AVKLAR_SAMORDNING_GRADERING_KODE in koder) {
                val sykepengerOgFerie = repositoryProvider.provide<SykepengerOgFerieOppgittISøknadRepository>()
                    .hentHvisEksisterer(behandling.id)
                val ytelser = SamordningPeriodeSammenligner(repositoryProvider.provide<SamordningYtelseRepository>())
                    .hentPerioderMarkertMedEndringer(behandling.id)
                SamordningGraderingOppsummeringGrunnlagDto(
                    ytelser = ytelser.map { it.tilDto() },
                    mottarSykepenger = sykepengerOgFerie?.mottarSykepenger,
                    feriePerioder = sykepengerOgFerie?.feriePerioder.orEmpty(),
                    ferieDager = sykepengerOgFerie?.ferieDager,
                )
            } else null

            return VilkårsoppsummeringKortGrunnlag(foreløpigBehandlingsutfall, samordningGrunnlag)
        }
    }
}
