package no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface KlagebehandlingNayRepository : Repository, HistoriskGrunnlag<KlagebehandlingNayGrunnlag> {
    fun lagre(behandlingId: BehandlingId, klagevurderingNay: KlagevurderingNay)
}