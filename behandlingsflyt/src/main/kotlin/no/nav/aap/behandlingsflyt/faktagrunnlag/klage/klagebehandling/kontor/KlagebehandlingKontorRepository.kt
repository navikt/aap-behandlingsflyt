package no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface KlagebehandlingKontorRepository : Repository, HistoriskGrunnlag<KlagebehandlingKontorGrunnlag> {
    fun lagre(behandlingId: BehandlingId, klagevurderingKontor: KlagevurderingKontor)
    fun deaktiverEksisterende(behandlingId: BehandlingId)
}