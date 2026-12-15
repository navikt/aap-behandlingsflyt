package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.meldeplikt.OverstyringMeldepliktGrunnlag
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepository
import no.nav.aap.meldeplikt.OverstyringMeldepliktVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.repository.RepositoryFactory
import java.time.LocalDateTime

class InMemoryOverstyringMeldepliktRepository: OverstyringMeldepliktRepository {
    private val grunnlag = Grunnlagshistorikk<OverstyringMeldepliktGrunnlag>()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?) =
        grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun lagre(
        behandlingId: BehandlingId,
        vurdering: OverstyringMeldepliktVurdering
    ) {
        grunnlag.oppdater(behandlingId) {
            OverstyringMeldepliktGrunnlag(it?.vurderinger.orEmpty() + vurdering.copy(opprettetTid = LocalDateTime.now()))
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        grunnlag.slett(behandlingId)
    }

    companion object: RepositoryFactory<OverstyringMeldepliktRepository> {
        override fun konstruer(connection: DBConnection) = InMemoryOverstyringMeldepliktRepository()
    }
}