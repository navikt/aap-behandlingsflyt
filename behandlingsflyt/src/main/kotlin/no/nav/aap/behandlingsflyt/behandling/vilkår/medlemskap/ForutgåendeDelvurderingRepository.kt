package no.nav.aap.behandlingsflyt.behandling.vilkår.medlemskap

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.etterlevelse.sporing.SporbartResultatRepo
import no.nav.aap.lookup.repository.Repository

interface ForutgåendeDelvurderingRepository : Repository, SporbartResultatRepo<List<ForutgåendeDelvurderingerGrunnlag>> {

    fun hentAlle(behandlingId: BehandlingId): List<ForutgåendeDelvurderingerGrunnlag>

    /** Delvurderingen for den nyeste relevante datoen. */
    fun hentHvisEksisterer(behandlingId: BehandlingId): ForutgåendeDelvurderingerGrunnlag? =
        hentAlle(behandlingId).maxByOrNull { it.relevantDato }

    /** Erstatter hele settet med delvurderinger. Det skrives ikke ny historikk dersom settet er uendret. */
    override fun lagre(behandlingId: BehandlingId, resultat: List<ForutgåendeDelvurderingerGrunnlag>)

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
}
