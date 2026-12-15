package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime
import java.util.concurrent.*

object InMemorySamordningVurderingRepository : SamordningVurderingRepository {
    private val vurderinger = Grunnlagshistorikk<SamordningVurderingGrunnlag>()
    private val lock = Any()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): SamordningVurderingGrunnlag? {
        synchronized(lock) { return vurderinger.hentPåTidspunkt(behandlingId, tidspunkt) }
    }

    override fun lagreVurderinger(behandlingId: BehandlingId, samordningVurderinger: SamordningVurderingGrunnlag) {
        synchronized(lock) { vurderinger[behandlingId] = samordningVurderinger }
    }

    override fun deaktiverGrunnlag(behandlingId: BehandlingId) {
        synchronized(lock) {
            vurderinger[behandlingId] = null
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        synchronized(lock) {
            vurderinger[fraBehandling]?.let { vurderinger[tilBehandling] = it }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            vurderinger.slett(behandlingId)
        }
    }
}