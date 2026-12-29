package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.SakOgBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingMedVedtak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.StegTilstand
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovOgÅrsak
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicLong
import kotlin.collections.all

object InMemoryBehandlingRepository : BehandlingRepository {
    private val log = LoggerFactory.getLogger(javaClass)

    private val idSeq = AtomicLong(10000)
    private val memory = HashMap<BehandlingId, Behandling>()
    private val memoryStegHistorikk = HashMap<BehandlingId, List<StegTilstand>>()
    private val lock = Any()

    override fun opprettBehandling(
        sakId: SakId,
        typeBehandling: TypeBehandling,
        forrigeBehandlingId: BehandlingId?,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling {
        synchronized(lock) {
            val id = BehandlingId(idSeq.andIncrement)
            if (memory.containsKey(id)) {
                throw IllegalArgumentException("Behandling id finnes allerede $id")
            }
            if (forrigeBehandlingId != null && !memory.containsKey(forrigeBehandlingId)) {
                throw IllegalArgumentException("Behandling id finnes allerede $id")
            }
            val behandling = Behandling(
                id = id,
                forrigeBehandlingId = forrigeBehandlingId,
                sakId = sakId,
                typeBehandling = typeBehandling,
                versjon = 1,
                vurderingsbehov = vurderingsbehovOgÅrsak.vurderingsbehov,
                årsakTilOpprettelse = vurderingsbehovOgÅrsak.årsak,
            )
            memory[id] = behandling

            return behandling
        }
    }

    override fun finnFørstegangsbehandling(sakId: SakId): Behandling {
        synchronized(lock) {
            return memory.values
                .filter { behandling -> behandling.sakId == sakId }
                .firstOrNull { behandling -> behandling.typeBehandling() == TypeBehandling.Førstegangsbehandling }!!
        }
    }

    override fun hentAlleFor(sakId: SakId, behandlingstypeFilter: List<TypeBehandling>): List<Behandling> {
        synchronized(lock) {
            return memory.values
                .filter { behandling -> behandling.sakId == sakId }
                .filter { behandling -> behandling.typeBehandling() in behandlingstypeFilter }
        }
    }

    override fun hentAlleIkkeAvbrutteYtelsesbehandlinger(sakId: SakId): List<Behandling> {
        return hentAlleFor(sakId, TypeBehandling.ytelseBehandlingstyper())
            .filter { InMemoryAvbrytRevurderingRepository.hentHvisEksisterer(it.id)?.vurdering == null }
    }

    override fun hent(behandlingId: BehandlingId): Behandling {
        synchronized(lock) {
            return memory.getValue(behandlingId)
        }
    }

    internal fun alle(): List<Behandling> = synchronized(lock) { memory.values.toList() }

    fun hentHvisEksisterer(behandlingId: BehandlingId): Behandling? {
        synchronized(lock) {
            return memory[behandlingId]
        }
    }

    override fun hentReferanse(behandlingId: BehandlingId): BehandlingReferanse {
        return hent(behandlingId).referanse
    }

    override fun hentStegHistorikk(behandlingId: BehandlingId): List<StegTilstand> {
        synchronized(lock) {
            return memoryStegHistorikk[behandlingId].orEmpty()
        }
    }

    override fun hentNyesteEndringForSteg(behandlingId: BehandlingId): List<StegTilstand> {
        synchronized(lock) {
            return memoryStegHistorikk[behandlingId].orEmpty().groupBy { it.steg() }.mapNotNull { it.value.last() }
        }
    }

    override fun hent(referanse: BehandlingReferanse): Behandling {
        synchronized(lock) {
            log.info("Henter behandling med referanse $referanse.")
            return memory.values.single { behandling -> behandling.referanse == referanse }
        }
    }

    override fun hentSiste(antall: Int): List<Behandling> {
        synchronized(lock) {
            return memory.values.take(antall).toList()
        }
    }

    override fun oppdaterVurderingsbehovOgÅrsak(
        behandling: Behandling,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ) {

    }

    override fun hentVurderingsbehovOgÅrsaker(behandlingId: BehandlingId): List<VurderingsbehovOgÅrsak> {
        val behandling = hent(behandlingId)
        val årsak = behandling.årsakTilOpprettelse ?: return emptyList()
        return listOf(VurderingsbehovOgÅrsak(vurderingsbehov = behandling.vurderingsbehov(), årsak = årsak))
    }

    override fun hentSakId(referanse: BehandlingReferanse): SakId {
        TODO("Not yet implemented")
    }

    override fun slett(behandlingId: BehandlingId) {
    }

    override fun oppdaterBehandlingStatus(
        behandlingId: BehandlingId,
        status: Status
    ) {
        synchronized(lock) {
            // ** Disclainer **
            // Benytter reflection her for å ikke kompromitere produksjonskode
            // Anser det som bedre enn å tilpasse produksjonskode til testing
            // da tilpassing av koden vil tilgjengliggjøre funksjonalitet på behandlingen
            // som ikke er tiltenkt at man skal manipulere på.
            //
            // Før du vurderer å gjøre noe tilsvarende, ta en prat med tech-lead.

            val behandling = memory.getValue(behandlingId)
            val field = behandling::class.java.getDeclaredField("status")
            field.trySetAccessible()
            field.set(behandling, status)
        }
    }

    override fun hentAlleMedVedtakFor(
        sakId: SakId,
        behandlingstypeFilter: List<TypeBehandling>
    ): List<BehandlingMedVedtak> = synchronized(lock) {
        memory.values.mapNotNull { behandling ->
            if (behandling.typeBehandling() !in behandlingstypeFilter) {
                return@mapNotNull null
            }

            val sak = InMemorySakRepository.hentHvisFinnes(behandling.sakId) ?: return@mapNotNull null
            if (sak.id != sakId) {
                return@mapNotNull null
            }
            val vedtak = InMemoryVedtakRepository.hent(behandling.id)
                ?: return@mapNotNull null

            BehandlingMedVedtak(
                saksnummer = sak.saksnummer,
                id = behandling.id,
                referanse = behandling.referanse,
                typeBehandling = behandling.typeBehandling(),
                status = behandling.status(),
                opprettetTidspunkt = behandling.opprettetTidspunkt,
                vedtakstidspunkt = vedtak.vedtakstidspunkt,
                vedtakId = vedtak.id,
                virkningstidspunkt = vedtak.virkningstidspunkt,
                vurderingsbehov = behandling.vurderingsbehov().map { it.type }.toSet(),
                årsakTilOpprettelse = behandling.årsakTilOpprettelse,
                forrigeBehandlingId = behandling.forrigeBehandlingId,
            )
        }
    }

    override fun leggTilNyttAktivtSteg(
        behandlingId: BehandlingId,
        tilstand: StegTilstand
    ) {
        synchronized(lock) {
            val stegHistorikk = memoryStegHistorikk[behandlingId].orEmpty()
            check(stegHistorikk.all { it <= tilstand })
            memoryStegHistorikk[behandlingId] = stegHistorikk.plus(tilstand).sorted()
            memory[behandlingId]!!.oppdaterSteg(tilstand)
        }
    }

    override fun flyttForrigeBehandlingId(
        behandlingId: BehandlingId,
        nyForrigeBehandlingId: BehandlingId
    ) {
        synchronized(lock) {
            val behandling = memory[behandlingId]!!
            memory[behandlingId] = Behandling(
                id = behandlingId,
                forrigeBehandlingId = nyForrigeBehandlingId,
                referanse = behandling.referanse,
                sakId = behandling.sakId,
                typeBehandling = behandling.typeBehandling(),
                status = behandling.status(),
                vurderingsbehov = behandling.vurderingsbehov(),
                stegTilstand = behandling.aktivtStegTilstand(),
                opprettetTidspunkt = behandling.opprettetTidspunkt,
                årsakTilOpprettelse = ÅrsakTilOpprettelse.SØKNAD,
                versjon = behandling.versjon,
            )
        }
    }

    override fun finnSaksnummer(referanse: BehandlingReferanse): Saksnummer {
        TODO("Not yet implemented")
    }

    override fun finnAlleGjeldendeVedtatteBehandlinger(): List<SakOgBehandling> {
        TODO("Not yet implemented")
    }

    override fun finnGjeldendeVedtattBehandlingForSak(sakId: SakId): SakOgBehandling? {
        return hentAlleMedVedtakFor(sakId, TypeBehandling.ytelseBehandlingstyper())
            .filter { it.status.erAvsluttet() }
            .maxByOrNull { it.vedtakstidspunkt }
            ?.let { SakOgBehandling(sakId, it.id) }
    }

    override fun finnBehandlingerSomManglerRedusertDagsats(sakId: SakId): List<BehandlingId> {
        TODO("Not yet implemented")
    }

    override fun markerSavepoint() {
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
    }
}