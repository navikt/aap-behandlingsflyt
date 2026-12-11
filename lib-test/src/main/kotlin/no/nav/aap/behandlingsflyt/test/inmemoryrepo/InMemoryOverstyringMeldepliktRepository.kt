package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.meldeplikt.OverstyringMeldepliktGrunnlag
import no.nav.aap.meldeplikt.OverstyringMeldepliktRepository
import no.nav.aap.meldeplikt.OverstyringMeldepliktVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.dbconnect.DBConnection
import no.nav.aap.komponenter.repository.RepositoryFactory

class InMemoryOverstyringMeldepliktRepository: OverstyringMeldepliktRepository {
    override fun hentHvisEksisterer(behandlingId: BehandlingId): OverstyringMeldepliktGrunnlag? {
        TODO("Not yet implemented")
    }

    override fun lagre(
        behandlingId: BehandlingId,
        vurdering: OverstyringMeldepliktVurdering
    ) {
        TODO("Not yet implemented")
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        // noop siden resten av repo ikke er implementert
    }

    override fun slett(behandlingId: BehandlingId) {
        TODO("Not yet implemented")
    }

    companion object: RepositoryFactory<OverstyringMeldepliktRepository> {
        override fun konstruer(connection: DBConnection) = InMemoryOverstyringMeldepliktRepository()
    }
}