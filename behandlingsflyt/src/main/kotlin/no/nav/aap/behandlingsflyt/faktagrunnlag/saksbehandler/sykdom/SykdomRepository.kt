package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import java.time.LocalDateTime
import no.nav.aap.lookup.repository.Repository

interface SykdomRepository : Repository, HistoriskGrunnlag<SykdomGrunnlag> {
    fun lagre(
        behandlingId: BehandlingId,
        sykdomsvurderinger: List<Sykdomsvurdering>,
    )

    fun lagre(
        behandlingId: BehandlingId,
        yrkesskadevurdering: Yrkesskadevurdering?
    )

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
    fun hent(behandlingId: BehandlingId): SykdomGrunnlag

    fun hentSykdomsvurderingerPåTidspunkt(behandlingId: BehandlingId, tidspunkt: LocalDateTime): List<Sykdomsvurdering>?
}