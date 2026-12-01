package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdGrunnlag
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdRepository
import java.util.concurrent.ConcurrentHashMap

/** Holder bare det aktive grunnlaget per behandling. `lagre(null)` tilsvarer deaktivering. */
object InMemorySøknadOmUtenlandsoppholdRepository : SøknadOmUtenlandsoppholdRepository {
    private val grunnlag = ConcurrentHashMap<BehandlingId, SøknadOmUtenlandsoppholdGrunnlag>()

    override fun hentHvisEksisterer(behandlingId: BehandlingId): SøknadOmUtenlandsoppholdGrunnlag? =
        grunnlag[behandlingId]

    override fun lagre(behandlingId: BehandlingId, grunnlag: SøknadOmUtenlandsoppholdGrunnlag?) {
        if (grunnlag == null) {
            this.grunnlag.remove(behandlingId)
        } else {
            this.grunnlag[behandlingId] = grunnlag
        }
    }

    override fun kopier(fraBehandling: BehandlingId, tilBehandling: BehandlingId) {
        require(fraBehandling != tilBehandling)
        grunnlag[fraBehandling]?.let { grunnlag[tilBehandling] = it }
    }

    override fun slett(behandlingId: BehandlingId) {
        grunnlag.remove(behandlingId)
    }
}
