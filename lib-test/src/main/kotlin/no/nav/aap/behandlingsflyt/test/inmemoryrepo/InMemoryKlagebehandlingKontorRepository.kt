package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagevurderingKontor
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryKlagebehandlingKontorRepository : KlagebehandlingKontorRepository {
    private val memory = Grunnlagshistorikk<KlagebehandlingKontorGrunnlag>()

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): KlagebehandlingKontorGrunnlag? {
        return memory.hentPåTidspunkt(behandlingId, tidspunkt)
    }

    override fun lagre(
        behandlingId: BehandlingId,
        klagevurderingKontor: KlagevurderingKontor
    ) {
        memory[behandlingId] = KlagebehandlingKontorGrunnlag(klagevurderingKontor)
    }

    override fun deaktiverEksisterende(behandlingId: BehandlingId) {
        memory[behandlingId] = null
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        // Gjør ingen ting, som postgres
    }

    override fun slett(behandlingId: BehandlingId) {
        memory.slett(behandlingId)
    }

}
