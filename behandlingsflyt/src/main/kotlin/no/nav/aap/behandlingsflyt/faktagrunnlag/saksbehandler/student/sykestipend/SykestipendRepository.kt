package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.student.sykestipend

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface SykestipendRepository : Repository, HistoriskGrunnlag<SykestipendGrunnlag> {
    fun lagre(behandlingId: BehandlingId, vurdering: SykestipendVurdering)
    fun deaktiverGrunnlag(behandlingId: BehandlingId)
}