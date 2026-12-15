package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.lovvalg.InntekterINorgeRegisterGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.LovvalgMedlemskapGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.LovvalgMedlemskapRegisterGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.lovvalgmedlemskap.ManuellVurderingForLovvalgMedlemskap
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap.LovvalgMedlemskapRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryLovvalgMedlemskapRepository : LovvalgMedlemskapRepository {
    private val grunnlag = Grunnlagshistorikk<LovvalgMedlemskapGrunnlag>()
    private val lock = Any()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): LovvalgMedlemskapGrunnlag? =
        synchronized(lock) {
            grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)
        }

    override fun lagreRegisterGrunnlag(
        behandlingId: BehandlingId,
        registerGrunnlag: LovvalgMedlemskapRegisterGrunnlag,
        medlId: Long?
    ) {
        synchronized(lock) {
            val forrige = grunnlag[behandlingId]
            leggTilVersjon(
                behandlingId,
                LovvalgMedlemskapGrunnlag(
                    registerGrunnlag = registerGrunnlag,
                    vurderinger = forrige?.vurderinger ?: emptyList()
                )
            )
        }
    }

    override fun lagreVurderinger(
        behandlingId: BehandlingId,
        vurderinger: List<ManuellVurderingForLovvalgMedlemskap>
    ) {
        synchronized(lock) {
            val forrige = grunnlag[behandlingId]
            leggTilVersjon(
                behandlingId,
                LovvalgMedlemskapGrunnlag(
                    registerGrunnlag = forrige?.registerGrunnlag
                        ?: LovvalgMedlemskapRegisterGrunnlag(null, InntekterINorgeRegisterGrunnlag(emptySet())),
                    vurderinger = vurderinger
                )
            )
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        require(fraBehandling != tilBehandling)
        synchronized(lock) {
            grunnlag[fraBehandling]?.let { leggTilVersjon(tilBehandling, it) }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            grunnlag.slett(behandlingId)
        }
    }

    private fun leggTilVersjon(behandlingId: BehandlingId, versjon: LovvalgMedlemskapGrunnlag) {
        grunnlag[behandlingId] = versjon
    }
}
