package no.nav.aap.behandlingsflyt.sakogbehandling.behandling

import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.SakOgBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.lookup.repository.Repository
import org.jetbrains.annotations.TestOnly

interface BehandlingRepository : Repository {

    fun opprettBehandling(
        sakId: SakId,
        typeBehandling: TypeBehandling,
        forrigeBehandlingId: BehandlingId?,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): Behandling

    fun finnFørstegangsbehandling(sakId: SakId): Behandling

    fun hentStegHistorikk(behandlingId: BehandlingId): List<StegTilstand>

    fun hentNyesteEndringForSteg(behandlingId: BehandlingId): List<StegTilstand>
    
    fun hentAlleFor(
        sakId: SakId,
        behandlingstypeFilter: List<TypeBehandling> = TypeBehandling.entries
    ): List<Behandling>

    fun hentAlleIkkeAvbrutteYtelsesbehandlinger(sakId: SakId): List<Behandling>

    fun hentAlleMedVedtakFor(
        sakId: SakId,
        behandlingstypeFilter: List<TypeBehandling> = TypeBehandling.entries
    ): List<BehandlingMedVedtak>

    fun hent(behandlingId: BehandlingId): Behandling

    fun hentReferanse(behandlingId: BehandlingId): BehandlingReferanse

    fun hent(referanse: BehandlingReferanse): Behandling

    fun hentSiste(antall: Int): List<Behandling>

    fun oppdaterVurderingsbehovOgÅrsak(behandling: Behandling, vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak)

    fun hentVurderingsbehovOgÅrsaker(behandlingId: BehandlingId): List<VurderingsbehovOgÅrsak>

    fun hentSakId(referanse: BehandlingReferanse): SakId

    fun oppdaterBehandlingStatus(behandlingId: BehandlingId, status: Status)

    fun leggTilNyttAktivtSteg(behandlingId: BehandlingId, tilstand: StegTilstand)

    fun flyttForrigeBehandlingId(behandlingId: BehandlingId, nyForrigeBehandlingId: BehandlingId)

    fun markerSavepoint()

    fun finnSaksnummer(referanse: BehandlingReferanse): Saksnummer

    @TestOnly
    fun finnAlleGjeldendeVedtatteBehandlinger(): List<SakOgBehandling>

    fun finnGjeldendeVedtattBehandlingForSak(sakId: SakId): SakOgBehandling?

    fun finnBehandlingerSomManglerRedusertDagsats(sakId: SakId): List<BehandlingId>
}

