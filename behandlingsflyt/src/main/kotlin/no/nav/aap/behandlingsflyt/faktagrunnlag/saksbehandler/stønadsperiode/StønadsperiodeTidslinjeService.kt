package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.VurderingsPunkt
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.Instant

/**
 * Stønadsperiodetidslinjer for en behandling, enten som de er nå eller slik de var på et tidligere punkt.
 *
 * Stønadsperiodene filtreres mot kravene (vurderinger for krav som ikke finnes, droppes), så krav og
 * stønadsperiode må alltid hentes fra samme behandling og samme tidspunkt. Denne klassen sørger for det, slik at
 * kallere ikke kan blande dem.
 */
class StønadsperiodeTidslinjeService private constructor(
    private val kravRepository: KravRepository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
) {
    constructor(repositoryProvider: RepositoryProvider) : this(
        kravRepository = repositoryProvider.provide(),
        stønadsperiodeRepository = repositoryProvider.provide(),
    )

    /** Stønadsperiodene slik behandlingen har dem nå. Tom hvis behandlingen mangler krav eller stønadsperiode. */
    fun gjeldende(behandlingId: BehandlingId): Tidslinje<StønadsperiodeVurdering> {
        return tidslinje(behandlingId, tidspunkt = null)
    }

    /**
     * Stønadsperiodene slik behandlingen hadde dem da [tidspunkt] var. Bygger på at vurderingene beholder alle
     * versjoner med `opprettet` satt fra kode.
     */
    fun gjeldendeVedTidspunkt(behandlingId: BehandlingId, tidspunkt: Instant): Tidslinje<StønadsperiodeVurdering> {
        return tidslinje(behandlingId, tidspunkt)
    }

    /**
     * Segmenter i dagens stønadsperiodetidslinje med en annen kravreferanse enn da vurderingen ble gjort, og
     * som krever ny vurdering av [definisjon] ([RelevantKravType.kreverNyVurdering]).
     *
     * Er vurderingen vedtatt (kopiert fra forrige behandling), sammenlignes det mot forrige behandling. Ellers
     * sammenlignes det mot behandlingens egne krav og stønadsperioder på tidspunktet vurderingen ble gjort.
     */
    fun nårNyStønadsperiodeSidenVurdering(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?,
        vurdering: VurderingsPunkt,
        definisjon: Definisjon,
    ): Tidslinje<Boolean> {
        val da = if (vurdering.erVedtatt) {
            val forrige = checkNotNull(forrigeBehandlingId) {
                "[Utviklerfeil] Vurderingen er markert som vedtatt, men behandling $behandlingId har ingen forrige behandling."
            }
            gjeldende(forrige)
        } else {
            gjeldendeVedTidspunkt(behandlingId, vurdering.tidspunkt)
        }

        return Tidslinje.map2(gjeldende(behandlingId), da) { nå, før ->
            nå != null && nå.referanse != før?.referanse && nå.relevantKravType.kreverNyVurdering(definisjon)
        }
    }

    private fun tidslinje(behandlingId: BehandlingId, tidspunkt: Instant?): Tidslinje<StønadsperiodeVurdering> {
        val krav = kravRepository.hentHvisEksisterer(behandlingId) ?: return Tidslinje.empty()
        val stønadsperiode = stønadsperiodeRepository.hentHvisEksisterer(behandlingId) ?: return Tidslinje.empty()

        return if (tidspunkt == null) {
            stønadsperiode.tilTidslinje(krav)
        } else {
            stønadsperiode.vedTidspunkt(tidspunkt).tilTidslinje(krav.vedTidspunkt(tidspunkt))
        }
    }
}
