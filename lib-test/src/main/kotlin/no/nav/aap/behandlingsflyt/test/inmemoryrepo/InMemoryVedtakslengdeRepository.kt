package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde.VedtakslengdeVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryVedtakslengdeRepository: VedtakslengdeRepository {
    private val grunnlag = Grunnlagshistorikk<VedtakslengdeGrunnlag>()
    private val lock = Any()
    
    override fun lagre(
        behandlingId: BehandlingId,
        vurderinger: List<VedtakslengdeVurdering>
    ) {
        synchronized(lock) {
            grunnlag[behandlingId] = VedtakslengdeGrunnlag(vurderinger)
        }
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): VedtakslengdeGrunnlag? {
        return synchronized(lock) {
            grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)
        }
    }

    override fun deaktiverGrunnlag(behandlingId: BehandlingId) {
        synchronized(lock) {
            grunnlag[behandlingId] = null
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        synchronized(lock) {
            grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = it }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            grunnlag.slett(behandlingId)
        }
    }
}