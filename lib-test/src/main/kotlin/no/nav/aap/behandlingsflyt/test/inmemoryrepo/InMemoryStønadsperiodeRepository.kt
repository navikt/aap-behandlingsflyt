package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryStønadsperiodeRepository : StønadsperiodeRepository {
    private val store = Grunnlagshistorikk<StønadsperiodeGrunnlag>()

    fun reset() = store.tøm()

    override fun lagre(behandlingId: BehandlingId, vurderinger: Set<StønadsperiodeVurdering>) {
        store[behandlingId] = StønadsperiodeGrunnlag(vurderinger)
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): StønadsperiodeGrunnlag? =
        store.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun tilbakestillGrunnlag(behandlingId: BehandlingId, forrigeBehandling: BehandlingId?) {
        store[behandlingId] = null
        if (forrigeBehandling != null) {
            kopier(forrigeBehandling, behandlingId)
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        store[fraBehandling]?.let { store[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        store.slett(behandlingId)
    }
}
