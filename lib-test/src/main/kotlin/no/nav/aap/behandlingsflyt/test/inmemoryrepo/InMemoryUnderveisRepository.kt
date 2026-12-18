package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object InMemoryUnderveisRepository : UnderveisRepository {
    private val lock = Any()
    private val grunnlag = HashMap<BehandlingId, UnderveisGrunnlag>()
    private var id = 0L
    private val ubesvartePerioder = HashMap<SakId, List<Periode>>()

    fun settUbesvarte(sakId: SakId, perioder: List<Periode>) {
        synchronized(lock) {
            ubesvartePerioder[sakId] = perioder
        }
    }

    override fun hent(behandlingId: BehandlingId): UnderveisGrunnlag {
        return hentHvisEksisterer(behandlingId)!!
    }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): UnderveisGrunnlag? {
        return synchronized(lock) { grunnlag[behandlingId] }
    }

    override fun hentBulk(behandlingIds: List<BehandlingId>): Map<BehandlingId, UnderveisGrunnlag> {
        return synchronized(lock) { grunnlag.filterKeys { it in behandlingIds } }
    }

    override fun harRett(behandlingId: BehandlingId): Boolean {
        return hentHvisEksisterer(behandlingId)?.perioder?.any { it.rettighetsType != null } ?: false
    }

    override fun harRettForBehandlinger(behandlingIds: List<BehandlingId>): Map<BehandlingId, Boolean> {
        return hentBulk(behandlingIds)
            .mapValues { (_, underveisGrunnlag) -> underveisGrunnlag.perioder.any { it.rettighetsType != null } }
    }

    override fun lagre(behandlingId: BehandlingId, underveisperioder: List<Underveisperiode>, input: Faktagrunnlag) {
        synchronized(lock) {
            grunnlag[behandlingId] = UnderveisGrunnlag(
                id = id++,
                perioder = underveisperioder,
            )
        }
    }

    override fun hentSakerForGRegulering(datoForGJustering: LocalDate, nyttGrunnbeløp: Beløp): Set<SakId> {
        TODO("Not yet implemented")
    }

    override fun hentSakerMedSisteUnderveisperiodeFørDato(sisteUnderveisDato: LocalDate): Set<SakId> {
        TODO("Not yet implemented")
    }

    override fun hentUbesvarteMeldeperioderForDollyJobb(sakIds: List<SakId>, idag: LocalDate): Map<SakId, List<Periode>> {
        return synchronized(lock) { ubesvartePerioder.filterKeys { it in sakIds } }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        synchronized(lock) {
            grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = it }
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) { grunnlag.remove(behandlingId) }
    }
}