package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SøknadUtenlandsoppholdLøsning
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdGrunnlag
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdRepository
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdValidering
import java.time.LocalDateTime

class SøknadUtenlandsoppholdLøser(
    private val søknadUtenlandsoppholdRepository: SøknadUtenlandsoppholdRepository,
) : AvklaringsbehovsLøser<SøknadUtenlandsoppholdLøsning> {
    constructor(repositoryProvider: RepositoryProvider) : this(
        søknadUtenlandsoppholdRepository = repositoryProvider.provide(),
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: SøknadUtenlandsoppholdLøsning
    ): LøsningsResultat {
        val behandlingId = kontekst.kontekst.behandlingId
        // Bygg alltid på forrige behandlings grunnlag, slik at ny innsending erstatter alt som er vurdert
        // tidligere i denne behandlingen.
        val vedtatt = kontekst.kontekst.forrigeBehandlingId?.let { søknadUtenlandsoppholdRepository.hentHvisEksisterer(it) }
        val nyeOpphold = løsning.nyeOpphold()

        SøknadUtenlandsoppholdValidering.valider(nyeOpphold, løsning.utfall, løsning.begrunnelse, vedtatt)

        søknadUtenlandsoppholdRepository.lagre(
            behandlingId,
            SøknadUtenlandsoppholdGrunnlag.medNyVurdering(
                vedtatt = vedtatt,
                nye = nyeOpphold,
                utfall = løsning.utfall,
                begrunnelse = løsning.begrunnelse,
                vurdertAv = kontekst.bruker,
                vurdertTidspunkt = LocalDateTime.now(),
                behandlingId = behandlingId,
            )
        )

        return LøsningsResultat(løsning.begrunnelse)
    }

    override fun forBehov(): Definisjon = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD
}
