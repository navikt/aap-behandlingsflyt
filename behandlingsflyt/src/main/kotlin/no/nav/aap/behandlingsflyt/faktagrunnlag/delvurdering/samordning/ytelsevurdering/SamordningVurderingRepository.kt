package no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface SamordningVurderingRepository : Repository, HistoriskGrunnlag<SamordningVurderingGrunnlag> {
    fun lagreVurderinger(
        behandlingId: BehandlingId,
        samordningVurderinger: SamordningVurderingGrunnlag
    )
    fun deaktiverGrunnlag(behandlingId: BehandlingId)

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
}
