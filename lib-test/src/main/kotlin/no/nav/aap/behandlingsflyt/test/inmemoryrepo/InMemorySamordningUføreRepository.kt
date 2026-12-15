package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemorySamordningUføreRepository : SamordningUføreRepository {
    private val store = Grunnlagshistorikk<SamordningUføreGrunnlag>()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): SamordningUføreGrunnlag? {
        return store.hentPåTidspunkt(behandlingId, tidspunkt)
    }

    override fun lagre(
        behandlingId: BehandlingId,
        vurdering: SamordningUføreVurdering
    ) {
        store[behandlingId] = SamordningUføreGrunnlag(vurdering)
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        store[fraBehandling]?.let { store[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        store.slett(behandlingId)
    }
}