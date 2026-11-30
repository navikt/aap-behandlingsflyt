package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.Repository

interface SøknadUtenlandsoppholdRepository : Repository {
    fun hentHvisEksisterer(behandlingId: BehandlingId): SøknadUtenlandsoppholdGrunnlag?

    /** Lagrer ny aktiv versjon av grunnlaget. `null` deaktiverer grunnlaget uten å lagre et nytt. */
    fun lagre(behandlingId: BehandlingId, grunnlag: SøknadUtenlandsoppholdGrunnlag?)

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId)
}
