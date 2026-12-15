package no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.lookup.repository.Repository

interface SamordningArbeidsgiverRepository : Repository, HistoriskGrunnlag<SamordningArbeidsgiverGrunnlag> {
    fun lagre(sakId: SakId, behandlingId: BehandlingId, refusjonkravVurderinger: SamordningArbeidsgiverVurdering)
    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
}
