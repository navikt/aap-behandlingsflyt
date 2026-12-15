package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.Clock
import java.time.LocalDateTime
import java.util.TreeMap

internal class Grunnlagshistorikk<T>(private val clock: Clock = Clock.systemDefaultZone()) {
    private val versjoner = mutableMapOf<BehandlingId, TreeMap<LocalDateTime, T?>>()

    @Synchronized
    operator fun get(behandlingId: BehandlingId): T? = versjoner[behandlingId]?.lastEntry()?.value

    @Synchronized
    operator fun set(behandlingId: BehandlingId, grunnlag: T?) {
        versjoner.getOrPut(behandlingId) { TreeMap() }[LocalDateTime.now(clock)] = grunnlag
    }

    @Synchronized
    fun hentPåTidspunkt(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): T? =
        if (tidspunkt == null) get(behandlingId) else versjoner[behandlingId]?.floorEntry(tidspunkt)?.value

    @Synchronized
    fun oppdater(behandlingId: BehandlingId, endring: (T?) -> T?) {
        this[behandlingId] = endring(this[behandlingId])
    }

    @Synchronized
    fun slett(behandlingId: BehandlingId) {
        versjoner.remove(behandlingId)
    }

    @Synchronized
    fun tøm() = versjoner.clear()
}
