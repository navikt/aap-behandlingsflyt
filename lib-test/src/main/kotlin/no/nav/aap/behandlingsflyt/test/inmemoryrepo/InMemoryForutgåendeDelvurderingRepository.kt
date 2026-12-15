package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingRepository
import no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap.ForutgåendeDelvurderingerGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId

object InMemoryForutgåendeDelvurderingRepository : ForutgåendeDelvurderingRepository {
    private val grunnlag = mutableMapOf<BehandlingId, List<Long>>()
    private val vurderinger = mutableMapOf<Long, List<ForutgåendeDelvurderingerGrunnlag>>()
    private var nesteId = 0L
    private val lock = Any()

    override fun hentAlle(behandlingId: BehandlingId): List<ForutgåendeDelvurderingerGrunnlag> =
        synchronized(lock) {
            grunnlag[behandlingId]?.lastOrNull()?.let { vurderinger.getValue(it) }.orEmpty()
        }

    override fun lagre(behandlingId: BehandlingId, resultat: List<ForutgåendeDelvurderingerGrunnlag>) {
        require(resultat.isNotEmpty()) { "Må lagre minst én delvurdering" }
        require(resultat.map { it.relevantDato }.distinct().size == resultat.size) {
            "Kun én delvurdering per relevant dato"
        }
        synchronized(lock) {
            if (hentAlle(behandlingId).toSet() == resultat.toSet()) return

            val id = ++nesteId
            vurderinger[id] = resultat.sortedBy { it.relevantDato }
            grunnlag[behandlingId] = grunnlag[behandlingId].orEmpty() + id
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            val slettedeIder = grunnlag.remove(behandlingId).orEmpty()
            slettedeIder.forEach { vurderinger.remove(it) }
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        synchronized(lock) {
            grunnlag[fraBehandling]?.lastOrNull()?.let {
                require(tilBehandling !in grunnlag) { "Målbehandlingen har allerede et grunnlag" }
                grunnlag[tilBehandling] = listOf(it)
            }
        }
    }
}
