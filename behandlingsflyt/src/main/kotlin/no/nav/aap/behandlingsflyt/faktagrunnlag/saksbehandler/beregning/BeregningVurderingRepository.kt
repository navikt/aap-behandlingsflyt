package no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning

import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.lookup.repository.Repository

interface BeregningVurderingRepository : Repository, HistoriskGrunnlag<BeregningGrunnlag> {
    fun hent(behandlingId: BehandlingId): BeregningGrunnlag
    fun lagre(behandlingId: BehandlingId, vurdering: BeregningstidspunktVurdering?)
    fun hentHistoriskeVurderinger(sakId: SakId, behandlingId: BehandlingId): List<BeregningGrunnlag>
    fun lagre(behandlingId: BehandlingId, vurdering: List<YrkesskadeBeløpVurdering>)
    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
}