package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.vedtakslengde

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface VedtakslengdeRepository : Repository, HistoriskGrunnlag<VedtakslengdeGrunnlag> {
    fun lagre(behandlingId: BehandlingId, vurderinger: List<VedtakslengdeVurdering>)
    fun deaktiverGrunnlag(behandlingId: BehandlingId)
}