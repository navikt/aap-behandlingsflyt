package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.student.OppgittStudent
import no.nav.aap.student.StudentGrunnlag
import no.nav.aap.student.StudentRepository
import no.nav.aap.student.StudentVurdering
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime

object InMemoryStudentRepository : StudentRepository {
    private val mutex = Any()
    private val grunnlag = Grunnlagshistorikk<StudentGrunnlag>()

    override fun lagre(
        behandlingId: BehandlingId,
        oppgittStudent: OppgittStudent?
    ) {
        synchronized(mutex) {
            grunnlag[behandlingId] = (grunnlag[behandlingId] ?: StudentGrunnlag(null, null))
                .copy(oppgittStudent = oppgittStudent)
        }
    }

    override fun lagre(
        behandlingId: BehandlingId,
        vurderinger: Set<StudentVurdering>?
    ) {
        synchronized(mutex) {
            grunnlag[behandlingId] = (grunnlag[behandlingId] ?: StudentGrunnlag(null, null))
                .copy(vurderinger = vurderinger)
        }
    }

    override fun kopier(
        fraBehandling: BehandlingId,
        tilBehandling: BehandlingId
    ) {
        synchronized(mutex) {
            val fraGrunnlag = grunnlag[fraBehandling]
            if (fraGrunnlag != null) {
                grunnlag[tilBehandling] = fraGrunnlag
            }
        }
    }

    override fun hentGrunnlag(behandlingId: BehandlingId, tidspunkt: LocalDateTime?): StudentGrunnlag? {
        return synchronized(mutex) {
            grunnlag.hentPåTidspunkt(behandlingId, tidspunkt)
        }
    }

    override fun hent(behandlingId: BehandlingId): StudentGrunnlag {
        return hentHvisEksisterer(behandlingId)!!
    }

    override fun slett(behandlingId: BehandlingId) {
        synchronized(mutex) {
            grunnlag.slett(behandlingId)
        }
    }
}