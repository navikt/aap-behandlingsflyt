package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.simulering.Simulering
import no.nav.aap.behandlingsflyt.behandling.simulering.SimuleringRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId

object InMemorySimuleringRepository : SimuleringRepository {
    private data class Versjon(val simulering: Simulering, var aktiv: Boolean)

    private val simuleringer = mutableMapOf<BehandlingId, MutableList<Versjon>>()

    @Synchronized
    override fun lagre(behandlingId: BehandlingId, simulering: Simulering) {
        deaktiver(behandlingId)
        simuleringer.getOrPut(behandlingId) { mutableListOf() }
            .add(Versjon(simulering, true))
    }

    @Synchronized
    override fun hentHvisEksisterer(behandlingId: BehandlingId): Simulering? =
        simuleringer[behandlingId]?.singleOrNull { it.aktiv }?.simulering

    @Synchronized
    override fun deaktiver(behandlingId: BehandlingId) {
        simuleringer[behandlingId]?.forEach { it.aktiv = false }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
    }

    @Synchronized
    override fun slett(behandlingId: BehandlingId) {
        simuleringer.remove(behandlingId)
    }
}
