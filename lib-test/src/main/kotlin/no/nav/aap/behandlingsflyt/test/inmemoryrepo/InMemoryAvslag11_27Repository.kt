package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Grunnlag
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Vurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryAvslag11_27Repository : Avslag11_27Repository {
    private val store = Grunnlagshistorikk<Set<Avslag11_27Vurdering>>()

    override fun lagre(behandlingId: BehandlingId, vurderinger: Set<Avslag11_27Vurdering>) {
        store[behandlingId] = vurderinger
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): Avslag11_27Grunnlag? {
        val vurderinger = store.hentPåTidspunkt(behandlingId, tidspunkt) ?: return null
        if (vurderinger.isEmpty()) return null
        return Avslag11_27Grunnlag(vurderinger)
    }

    override fun tilbakestillGrunnlag(behandlingId: BehandlingId, forrigeBehandling: BehandlingId?) {
        store[behandlingId] = null
        forrigeBehandling?.let { store[it]?.let { v -> store[behandlingId] = v } }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        store[fraBehandling]?.let { store[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        store.slett(behandlingId)
    }
}