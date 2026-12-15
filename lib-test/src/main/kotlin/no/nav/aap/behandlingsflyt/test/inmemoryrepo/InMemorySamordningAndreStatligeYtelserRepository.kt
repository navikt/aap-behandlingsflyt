package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.repository.RepositoryFactory
import java.time.LocalDateTime

class InMemorySamordningAndreStatligeYtelserRepository: SamordningAndreStatligeYtelserRepository {
    private val store = Grunnlagshistorikk<SamordningAndreStatligeYtelserGrunnlag>()

    override fun hentGrunnlag(
        behandlingId: BehandlingId,
        tidspunkt: LocalDateTime?
    ): SamordningAndreStatligeYtelserGrunnlag? {
        return store.hentPåTidspunkt(behandlingId, tidspunkt)
    }

    override fun lagre(
        behandlingId: BehandlingId,
        vurdering: SamordningAndreStatligeYtelserVurdering
    ) {
        store[behandlingId] = SamordningAndreStatligeYtelserGrunnlag(vurdering)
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

    companion object: RepositoryFactory<SamordningAndreStatligeYtelserRepository> {
        override fun konstruer(connection: DBConnection) =  InMemorySamordningAndreStatligeYtelserRepository()
    }
}