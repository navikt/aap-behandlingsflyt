package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkår
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårsresultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId

object InMemoryVilkårsresultatRepository : VilkårsresultatRepository {

    private val memory = HashMap<BehandlingId, Vilkårsresultat>()
    private val lock = Any()

    override fun lagre(
        behandlingId: BehandlingId,
        vilkårsresultat: Vilkårsresultat
    ) {
        synchronized(lock) {
            memory.put(behandlingId, vilkårsresultat)
        }
    }

    override fun hent(behandlingId: BehandlingId): Vilkårsresultat {
        return synchronized(lock) {
            memory[behandlingId] ?: Vilkårsresultat()
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        synchronized(lock) {
            val vilkårsresultat = memory[fraBehandling] ?: return@synchronized
            memory[tilBehandling] = Vilkårsresultat(id = null, vilkår = vilkårsresultat.alle().map {
                Vilkår(
                    type = it.type,
                    vilkårsperioder = it.vilkårsperioder().toSet(),
                    vurdertTidspunkt = it.vurdertTidspunkt,
                )
            })
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            memory.remove(behandlingId)
        }
    }
}