package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Grunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_9Vurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

@Suppress("ClassName")
object InMemoryAktivitetsplikt11_9Repository : Aktivitetsplikt11_9Repository {

    private val memory = Grunnlagshistorikk<Aktivitetsplikt11_9Grunnlag>()
    private val lock = Any()
    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): Aktivitetsplikt11_9Grunnlag? {
        return synchronized(lock) {
            memory.hentPåTidspunkt(behandlingId, tidspunkt)
        }
    }

    override fun lagre(
        behandlingId: BehandlingId,
        vurderinger: Set<Aktivitetsplikt11_9Vurdering>
    ) {
        return synchronized(lock) {
            memory[behandlingId] = Aktivitetsplikt11_9Grunnlag(vurderinger = vurderinger)
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        return synchronized(lock) {
            memory[fraBehandling]?.let {
                memory[tilBehandling] = it
            }
        }

    }

    override fun slett(behandlingId: BehandlingId) {
        memory.slett(behandlingId)
    }

}