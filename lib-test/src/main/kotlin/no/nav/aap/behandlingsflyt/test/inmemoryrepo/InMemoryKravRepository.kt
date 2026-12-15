package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryKravRepository : KravRepository {
    private val store = Grunnlagshistorikk<KravGrunnlag>()

    override fun lagre(behandlingId: BehandlingId, vurderinger: Set<KravVurdering>) {
        store[behandlingId] = KravGrunnlag(vurderinger)
    }

    override fun hent(behandlingId: BehandlingId): KravGrunnlag =
        store[behandlingId] ?: error("Ingen kravgrunnlag for $behandlingId")

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): KravGrunnlag? =
        store.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun slett(behandlingId: BehandlingId) {
        store.slett(behandlingId)
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        store[fraBehandling]?.let { store[tilBehandling] = it }
    }
}
