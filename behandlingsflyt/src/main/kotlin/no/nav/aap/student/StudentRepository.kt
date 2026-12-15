package no.nav.aap.student

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface StudentRepository : Repository, HistoriskGrunnlag<StudentGrunnlag> {
    fun lagre(behandlingId: BehandlingId, oppgittStudent: OppgittStudent?)
    fun lagre(behandlingId: BehandlingId, vurderinger: Set<StudentVurdering>?)
    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
    fun hent(behandlingId: BehandlingId): StudentGrunnlag
}