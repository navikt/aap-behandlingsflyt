package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravGrunnlag
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravGrunnlagRepository
import no.nav.aap.behandlingsflyt.behandling.oppholdskrav.OppholdskravVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryOppholdskravGrunnlagRepository : OppholdskravGrunnlagRepository {
    private val grunnlag = Grunnlagshistorikk<OppholdskravGrunnlag>()

    override fun hentGrunnlag(
        behandlingId: BehandlingId,
        tidspunkt: LocalDateTime?
    ): OppholdskravGrunnlag? = grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun lagre(behandlingId: BehandlingId, oppholdskravVurdering: OppholdskravVurdering) {
        grunnlag.oppdater(behandlingId) { eksisterende ->
            val tidligereVurderinger = eksisterende?.vurderinger.orEmpty().filter {
                it.vurdertIBehandling != behandlingId
            }
            OppholdskravGrunnlag(
                tidligereVurderinger + oppholdskravVurdering.copy(
                    vurdertIBehandling = behandlingId,
                    perioder = oppholdskravVurdering.perioder.toList()
                )
            )
        }
    }

    override fun tilbakestillGrunnlag(behandlingId: BehandlingId, forrigeBehandling: BehandlingId?) {
        require(behandlingId != forrigeBehandling)
        grunnlag[behandlingId] = null
        forrigeBehandling?.let { kopier(it, behandlingId) }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = OppholdskravGrunnlag(it.vurderinger) }
    }

    override fun slett(behandlingId: BehandlingId) {
        grunnlag.slett(behandlingId)
    }
}
