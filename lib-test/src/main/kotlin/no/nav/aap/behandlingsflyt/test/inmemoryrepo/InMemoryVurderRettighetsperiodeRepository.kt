package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.rettighetsperiode.VurderRettighetsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.rettighetsperiode.RettighetsperiodeVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryVurderRettighetsperiodeRepository : VurderRettighetsperiodeRepository {
    private val vurderinger = Grunnlagshistorikk<RettighetsperiodeVurdering>()

    override fun lagreVurdering(behandlingId: BehandlingId, vurdering: RettighetsperiodeVurdering?) {
        if (vurdering == null) {
            vurderinger[behandlingId] = null
        } else {
            vurderinger[behandlingId] = vurdering
        }
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): RettighetsperiodeVurdering? =
        vurderinger.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        vurderinger[fraBehandling]?.let { vurderinger[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        vurderinger.slett(behandlingId)
    }
}
