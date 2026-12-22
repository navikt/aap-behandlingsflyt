package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Grunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Varsel
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.BekreftetVarselgjenbruk11_7
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDate
import java.time.Instant

object InMemoryAktivitetsplikt11_7Repository : Aktivitetsplikt11_7Repository {

    private val memory = HashMap<BehandlingId, List<Aktivitetsplikt11_7Vurdering>>()
    private val varselMemory = HashMap<BehandlingId, Aktivitetsplikt11_7Varsel>()
    private val varselgjenbruk = HashMap<Pair<BehandlingId, Instant>, BekreftetVarselgjenbruk11_7>()
    private val lock = Any()

    override fun lagre(
        behandlingId: BehandlingId,
        vurderinger: List<Aktivitetsplikt11_7Vurdering>
    ) {
        synchronized(lock) {
            memory.put(behandlingId, vurderinger)
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        synchronized(lock) {
            val value = memory[fraBehandling] ?: return@synchronized
            memory[tilBehandling] = value
        }
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(lock) {
            varselgjenbruk.entries.removeIf { (nøkkel, verdi) ->
                nøkkel.first == behandlingId || verdi.kildebehandlingId == behandlingId
            }
        }
    }

    override fun lagreVarselgjenbruk(behandlingId: BehandlingId, bekreftelse: BekreftetVarselgjenbruk11_7) {
        synchronized(lock) { varselgjenbruk.putIfAbsent(behandlingId to bekreftelse.vurderingOpprettet, bekreftelse) }
    }

    override fun hentVarselgjenbruk(behandlingId: BehandlingId, vurderingOpprettet: Instant) =
        synchronized(lock) { varselgjenbruk[behandlingId to vurderingOpprettet] }

    override fun hentHvisEksisterer(behandlingId: BehandlingId): Aktivitetsplikt11_7Grunnlag? {
        return synchronized(lock) {
            memory[behandlingId]?.let { Aktivitetsplikt11_7Grunnlag(it) }
        }
    }


    override fun lagreVarsel(
        behandlingId: BehandlingId,
        varsel: BrevbestillingReferanse
    ) {
        synchronized(lock) {
            varselMemory.put(behandlingId, Aktivitetsplikt11_7Varsel(varselId = varsel))
        }
    }

    override fun lagreFrist(
        behandlingId: BehandlingId,
        datoVarslet: LocalDate,
        svarfrist: LocalDate
    ) {
        synchronized(lock) {
            val oppdatertVarsel = varselMemory[behandlingId]?.copy(
                svarfrist = svarfrist,
                sendtDato = datoVarslet
            ) ?: error("Fant ikke varsel for $behandlingId")
            varselMemory.put(behandlingId, oppdatertVarsel)
        }
    }

    override fun hentVarselHvisEksisterer(behandlingId: BehandlingId): Aktivitetsplikt11_7Varsel? {
        return synchronized(lock) {
            varselMemory[behandlingId]
        }
    }
}