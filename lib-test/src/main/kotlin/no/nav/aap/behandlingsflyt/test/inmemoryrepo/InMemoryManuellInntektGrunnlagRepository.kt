package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.ManuellInntektGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.ManuellInntektGrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.ManuellInntektVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryManuellInntektGrunnlagRepository : ManuellInntektGrunnlagRepository {

    private val memory = Grunnlagshistorikk<ManuellInntektGrunnlag>()
    private val lock = Any()

    override fun lagre(behandlingId: BehandlingId, manuellVurderinger: Set<ManuellInntektVurdering>) {
        synchronized(lock) {
            memory[behandlingId] = ManuellInntektGrunnlag(manuelleInntekter = manuellVurderinger)
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        synchronized(lock) {
            require(fraBehandling != tilBehandling)

            val grunnlag = memory[fraBehandling]
            if (grunnlag != null) {
                memory[tilBehandling] = grunnlag
            }
        }
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): ManuellInntektGrunnlag? {
        synchronized(lock) {
            return memory.hentPåTidspunkt(behandlingId, tidspunkt)
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            memory.slett(behandlingId)
        }
    }
}
