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
import java.util.concurrent.ConcurrentHashMap

object InMemoryBarnRepository : BarnRepository {
    private val barn = ConcurrentHashMap<BehandlingId, List<String>>()
    private val oppgitteBarn = ConcurrentHashMap<BehandlingId, OppgitteBarn>()
    private val saksbehandlerOppgitteBarn = ConcurrentHashMap<BehandlingId, SaksbehandlerOppgitteBarn>()
    private val registerBarn = ConcurrentHashMap<BehandlingId, List<Barn>>()
    private val vurdertBarn = ConcurrentHashMap<BehandlingId, List<VurdertBarn>>()
    private val lock = Any()

    override fun hentHvisEksisterer(behandlingId: BehandlingId): BarnGrunnlag? {
        synchronized(lock) {
            return if (barn.containsKey(behandlingId) || oppgitteBarn.containsKey(behandlingId) ||
                saksbehandlerOppgitteBarn.containsKey(behandlingId) || registerBarn.containsKey(behandlingId) ||
                vurdertBarn.containsKey(behandlingId)
            ) {
                BarnGrunnlag(
                    oppgitteBarn = oppgitteBarn[behandlingId],
                    saksbehandlerOppgitteBarn = saksbehandlerOppgitteBarn[behandlingId],
                    registerbarn = registerBarn[behandlingId]?.let {
                        RegisterBarn(
                            id = 0,
                            barn = it
                        )
                    },
                    vurderteBarn = vurdertBarn[behandlingId]?.let {
                        VurderteBarn(
                            id = 0,
                            barn = it,
                            vurdertAv = Bruker("ingen"),
                            vurdertTidspunkt = LocalDateTime.now()
                        )
                    }
                )
            } else {
                null
            }
        }
    }

    override fun hentVurderteBarnHvisEksisterer(behandlingId: BehandlingId): VurderteBarn? {
        synchronized(lock) {
            return vurdertBarn[behandlingId]?.let {
                VurderteBarn(
                    id = 0,
                    barn = it,
                    vurdertAv = Bruker("ingen"),
                    vurdertTidspunkt = LocalDateTime.now()
                )
            }
        }
    }

    override fun hent(behandlingId: BehandlingId): BarnGrunnlag {
        return hentHvisEksisterer(behandlingId)
            ?: BarnGrunnlag(null, null, null, null)
    }

    override fun lagreOppgitteBarn(
        behandlingId: BehandlingId,
        oppgitteBarn: OppgitteBarn
    ) {
        synchronized(lock) {
            this.oppgitteBarn[behandlingId] = oppgitteBarn
        }
    }

    override fun lagreSaksbehandlerOppgitteBarn(
        behandlingId: BehandlingId,
        saksbehandlerOppgitteBarn: List<SaksbehandlerOppgitteBarn.SaksbehandlerOppgitteBarn>
    ) {
        synchronized(lock) {
            this.saksbehandlerOppgitteBarn[behandlingId] =
                SaksbehandlerOppgitteBarn(id = 0, barn = saksbehandlerOppgitteBarn)
        }
    }

    override fun lagreRegisterBarn(
        behandlingId: BehandlingId,
        barn: Map<Barn, PersonId?>
    ) {
        synchronized(lock) {
            if (barn.isNotEmpty()) {
                registerBarn[behandlingId] = barn.keys.toList()
            } else {
                registerBarn.remove(behandlingId)
            }
        }
    }

    override fun lagreVurderinger(
        behandlingId: BehandlingId,
        vurdertAv: Bruker,
        vurderteBarn: List<VurdertBarn>
    ) {
        synchronized(lock) {
            if (vurderteBarn.isNotEmpty()) {
                this.vurdertBarn[behandlingId] = vurderteBarn
            } else {
                this.vurdertBarn.remove(behandlingId)
            }
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        synchronized(lock) {
            barn[fraBehandling]?.let { barn[tilBehandling] = it }
            oppgitteBarn[fraBehandling]?.let { oppgitteBarn[tilBehandling] = it }
            saksbehandlerOppgitteBarn[fraBehandling]?.let { saksbehandlerOppgitteBarn[tilBehandling] = it }
            registerBarn[fraBehandling]?.let { registerBarn[tilBehandling] = it }
            vurdertBarn[fraBehandling]?.let { vurdertBarn[tilBehandling] = it }
        }
    }

    override fun tilbakestillGrunnlag(
        behandlingId: BehandlingId,
        forrigeBehandlingId: BehandlingId?
    ) {
        TODO("Not yet implemented")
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
        synchronized(lock) {
            barn.remove(behandlingId)
            oppgitteBarn.remove(behandlingId)
            saksbehandlerOppgitteBarn.remove(behandlingId)
            registerBarn.remove(behandlingId)
            vurdertBarn.remove(behandlingId)
        }
    }
}