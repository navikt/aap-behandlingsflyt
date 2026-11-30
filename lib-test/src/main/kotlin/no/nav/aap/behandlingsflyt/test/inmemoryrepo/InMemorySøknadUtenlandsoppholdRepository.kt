package no.nav.aap.behandlingsflyt.test.inmemoryrepo

import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdGrunnlag
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdRepository
import java.util.concurrent.ConcurrentHashMap

/** Holder bare det aktive grunnlaget per behandling. `lagre(null)` tilsvarer deaktivering. */
object InMemorySøknadUtenlandsoppholdRepository : SøknadUtenlandsoppholdRepository {
    private val grunnlag = ConcurrentHashMap<BehandlingId, SøknadUtenlandsoppholdGrunnlag>()

    override fun hentHvisEksisterer(behandlingId: BehandlingId): SøknadUtenlandsoppholdGrunnlag? =
        grunnlag[behandlingId]

    override fun lagre(behandlingId: BehandlingId, grunnlag: SøknadUtenlandsoppholdGrunnlag?) {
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
