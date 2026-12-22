package no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt

import no.nav.aap.behandlingsflyt.behandling.brev.ForhåndsvarselBruddAktivitetsplikt
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingService
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Status.FULLFØRT
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.Instant

data class BekreftetVarselgjenbruk11_7(
    val vurderingOpprettet: Instant,
    val kildebehandlingId: BehandlingId,
    val varselreferanse: BrevbestillingReferanse,
    val begrunnelse: String,
    val bekreftetAv: Bruker
)

class GjenbrukAvForhåndsvarsel11_7(
    private val aktivitetspliktRepository: Aktivitetsplikt11_7Repository,
    private val behandlingRepository: BehandlingRepository,
    private val brevbestillingService: BrevbestillingService
) {
    data class Kandidat(
        val vurdering: Aktivitetsplikt11_7Vurdering,
        val kildebehandlingId: BehandlingId,
        val varsel: Aktivitetsplikt11_7Varsel
    )

    fun finnKandidat(behandlingId: BehandlingId): Kandidat? {
        val vurdering = hentVurdering(behandlingId) ?: return null
        if (vurdering.erOppfylt || vurdering.utfall == null) return null

        val behandling = behandlingRepository.hent(behandlingId)
        val forrige = behandling.forrigeBehandlingId?.let(behandlingRepository::hent) ?: return null
        if (forrige.sakId != behandling.sakId || forrige.typeBehandling() != TypeBehandling.Aktivitetsplikt ||
            !forrige.status().erVedtatt()
        ) return null

        val forrigeVurdering = hentVurdering(forrige.id) ?: return null
        if (forrigeVurdering.erOppfylt || forrigeVurdering.utfall != vurdering.utfall ||
            forrigeVurdering.fom == vurdering.fom
        ) return null

        val varsel = aktivitetspliktRepository.hentVarselHvisEksisterer(forrige.id) ?: return null
        if (varsel.sendtDato == null || varsel.svarfrist == null) return null
        val bestillinger = brevbestillingService.hentBestillinger(
            forrige.id, ForhåndsvarselBruddAktivitetsplikt.typeBrev
        )
        if (bestillinger.none { it.referanse == varsel.varselId && it.status == FULLFØRT }) return null

        return Kandidat(vurdering, forrige.id, varsel)
    }

    fun hentBekreftetVarsel(
        behandlingId: BehandlingId,
        vurdering: Aktivitetsplikt11_7Vurdering?
    ): Aktivitetsplikt11_7Varsel? {
        if (vurdering == null || vurdering.erOppfylt) return null
        val bekreftelse = aktivitetspliktRepository.hentVarselgjenbruk(behandlingId, vurdering.opprettet) ?: return null
        val kandidat = finnKandidat(behandlingId) ?: return null
        return kandidat.varsel.takeIf {
            kandidat.kildebehandlingId == bekreftelse.kildebehandlingId && it.varselId == bekreftelse.varselreferanse
        }
    }

    private fun hentVurdering(behandlingId: BehandlingId) =
        aktivitetspliktRepository.hentHvisEksisterer(behandlingId)?.vurderinger
            ?.singleOrNull { it.vurdertIBehandling == behandlingId }
}
