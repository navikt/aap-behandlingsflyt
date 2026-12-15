package no.nav.aap.behandlingsflyt.behandling.avslag11_27

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

@Suppress("ClassName")
interface Avslag11_27Repository : Repository, HistoriskGrunnlag<Avslag11_27Grunnlag> {
    fun lagre(behandlingId: BehandlingId, vurderinger: Set<Avslag11_27Vurdering>)
    fun tilbakestillGrunnlag(behandlingId: BehandlingId, forrigeBehandling: BehandlingId?)
    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
    override fun slett(behandlingId: BehandlingId)
}