package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.filterNotNull
import no.nav.aap.komponenter.type.Periode

/**
 * Midlertidig kravsjekk for steg som lager sin egen `nårVurderingErRelevant` (lovvalg og medlemskap, forutgående
 * medlemskap) og derfor ikke får kravlogikken fra [no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService].
 *
 * Sjekken er tilstandsbasert, slik at den kan kjøres på nytt hver gang steget kjører: den sammenligner dagens
 * stønadsperioder mot forrige behandling ([no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder.forrigeBehandlingId]),
 * ikke mot tidsstempler. Uten forrige behandling finnes ingenting nytt.
 */
class NyeStønadsperioder(
    private val kravRepository: KravRepository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
) {
    /**
     * Stønadsperioder i [rettighetsperiode] som ikke fantes i forrige behandling (annen kravreferanse), og som krever
     * ny vurdering av [definisjon]. Stønadsperiodene filtreres mot kravene i samme behandling, så vurderinger for krav
     * som ikke lenger gjelder, er ikke med.
     */
    fun sidenForrigeBehandling(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        rettighetsperiode: Periode,
        definisjon: Definisjon,
    ): Tidslinje<StønadsperiodeVurdering> {
        if (forrigeBehandlingId == null) {
            return Tidslinje.empty()
        }

        return Tidslinje.map2(gjeldende(behandlingId), gjeldende(forrigeBehandlingId)) { nå, forrige ->
            nå?.takeIf { it.referanse != forrige?.referanse && it.relevantKravType.kreverNyVurdering(definisjon) }
        }
            .filterNotNull()
            .begrensetTil(rettighetsperiode)
    }

    /**
     * Perioder med ny stønadsperiode der ingen av [manuelleVurderinger] starter innenfor perioden. En vurdering fra
     * før den nye stønadsperioden dekker den ikke, selv om den gjelder videre uten sluttdato.
     */
    fun udekketAvManuellVurdering(
        nyeStønadsperioder: Tidslinje<StønadsperiodeVurdering>,
        manuelleVurderinger: Tidslinje<*>,
    ): Tidslinje<Boolean> {
        val vurderingerStarter = manuelleVurderinger.segmenter().map { it.periode.fom }
        return nyeStønadsperioder.map { periode, _ -> vurderingerStarter.none { periode.inneholder(it) } }
    }

    private fun gjeldende(behandlingId: BehandlingId): Tidslinje<StønadsperiodeVurdering> {
        val krav = kravRepository.hentHvisEksisterer(behandlingId) ?: return Tidslinje.empty()
        val stønadsperiode = stønadsperiodeRepository.hentHvisEksisterer(behandlingId) ?: return Tidslinje.empty()
        return stønadsperiode.tilTidslinje(krav)
    }

    private fun RelevantKravType.kreverNyVurdering(definisjon: Definisjon): Boolean {
        return when (this) {
            RelevantKravType.NY_STØNADSPERIODE, RelevantKravType.MIGRERT_STØNADSPERIODE -> true
            RelevantKravType.GJENINNTREDEN_ETTER_OPPHØR -> definisjon.måRevurderesEtterOpphør
            // Gjenopptak krever ny vurdering bare når stansen var på vilkåret definisjonen vurderer. Definisjonene
            // denne klassen brukes for har ikke vurdererVilkår, så de kan aldri være stanset på.
            is RelevantKravType.GJENOPPTAK_ETTER_STANS -> false
            RelevantKravType.AVSLAG -> throw NotImplementedError("AVSLAG er ikke i bruk som stønadsperiode ennå")
        }
    }
}
