package no.nav.aap.meldeplikt

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface OverstyringMeldepliktRepository : Repository, HistoriskGrunnlag<OverstyringMeldepliktGrunnlag> {
    fun lagre(behandlingId: BehandlingId, vurdering: OverstyringMeldepliktVurdering)
    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
    override fun slett(behandlingId: BehandlingId)
}