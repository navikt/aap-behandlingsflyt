package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.barnetillegg.Barn
import no.nav.aap.barnetillegg.BarnGrunnlag
import no.nav.aap.barnetillegg.BarnRepository
import no.nav.aap.barnetillegg.OppgitteBarn
import no.nav.aap.barnetillegg.RegisterBarn
import no.nav.aap.barnetillegg.SaksbehandlerOppgitteBarn
import no.nav.aap.barnetillegg.VurderteBarn
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.Fødselsdato
import no.nav.aap.barnetillegg.VurdertBarn
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersonId
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDateTime

object InMemoryBarnRepository : BarnRepository {
    private val grunnlag = Grunnlagshistorikk<BarnGrunnlag>()
    private val tomtGrunnlag = BarnGrunnlag(null, null, null, null)

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?) =
        grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)

    override fun hentVurderteBarnHvisEksisterer(behandlingId: BehandlingId) = grunnlag[behandlingId]?.vurderteBarn

    override fun hent(behandlingId: BehandlingId): BarnGrunnlag {
        return hentHvisEksisterer(behandlingId)
            ?: tomtGrunnlag
    }

    override fun lagreOppgitteBarn(
        behandlingId: BehandlingId,
        oppgitteBarn: OppgitteBarn
    ) {
        grunnlag.oppdater(behandlingId) { (it ?: tomtGrunnlag).copy(oppgitteBarn = oppgitteBarn) }
    }

    override fun lagreSaksbehandlerOppgitteBarn(
        behandlingId: BehandlingId,
        saksbehandlerOppgitteBarn: List<SaksbehandlerOppgitteBarn.SaksbehandlerOppgitteBarn>
    ) {
        val oppgitteBarn = SaksbehandlerOppgitteBarn(0, saksbehandlerOppgitteBarn)
        grunnlag.oppdater(behandlingId) { (it ?: tomtGrunnlag).copy(saksbehandlerOppgitteBarn = oppgitteBarn) }
    }

    override fun lagreRegisterBarn(
        behandlingId: BehandlingId,
        barn: Map<Barn, PersonId?>
    ) {
        val registerbarn = if (barn.isEmpty()) null else RegisterBarn(0, barn.keys.toList())
        grunnlag.oppdater(behandlingId) { (it ?: tomtGrunnlag).copy(registerbarn = registerbarn) }
    }

    override fun lagreVurderinger(
        behandlingId: BehandlingId,
        vurdertAv: Bruker,
        vurderteBarn: List<VurdertBarn>
    ) {
        val vurderinger = vurderteBarn.takeIf { it.isNotEmpty() }?.let {
            VurderteBarn(0, it, vurdertAv, LocalDateTime.now())
        }
        grunnlag.oppdater(behandlingId) { (it ?: tomtGrunnlag).copy(vurderteBarn = vurderinger) }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = it }
    }

    override fun tilbakestillGrunnlag(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?
    ) {
        val forrige = forrigeBehandlingId?.let { grunnlag[it] }
        grunnlag.oppdater(behandlingId) {
            (it ?: tomtGrunnlag).copy(
                vurderteBarn = forrige?.vurderteBarn,
                saksbehandlerOppgitteBarn = forrige?.saksbehandlerOppgitteBarn
            )
        }
    }

    override fun hentBehandlingIdForSakSomFårBarnetilleggForRegisterBarn(ident: Ident): List<BehandlingId> {
        TODO("Not yet implemented")
    }

    override fun hentBehandlingIdForSakSomFårBarnetilleggForSaksbehandlerOppgitteBarn(ident: Ident): List<BehandlingId> {
        TODO("Not yet implemented")
    }

    override fun hentBehandlingIdForSakSomFårBarnetilleggForSøknadsBarn(ident: Ident): List<BehandlingId> {
        TODO("Not yet implemented")
    }

    override fun finnFødselsdatoForRegisterBarn(ident: Ident): Fødselsdato? {
        TODO("Not yet implemented")
    }

    override fun finnSaksbehandlerOppgitteBarn(ident: Ident): SaksbehandlerOppgitteBarn.SaksbehandlerOppgitteBarn? {
        return null
    }

    override fun finnSøknadsBarn(ident: Ident): OppgitteBarn.OppgittBarn? {
        TODO("Not yet implemented")
    }

    override fun slett(behandlingId: BehandlingId) {
        grunnlag.slett(behandlingId)
    }
}