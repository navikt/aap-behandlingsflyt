package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import java.time.LocalDateTime
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SøknadUtenlandsoppholdLøsning
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdGrunnlag
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdRepository
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdUtfall
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdValidering

class SøknadUtenlandsoppholdLøser(
    private val søknadUtenlandsoppholdRepository: SøknadUtenlandsoppholdRepository,
    private val behandlingRepository: BehandlingRepository,
) : AvklaringsbehovsLøser<SøknadUtenlandsoppholdLøsning> {
    constructor(repositoryProvider: RepositoryProvider) : this(
        søknadUtenlandsoppholdRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: SøknadUtenlandsoppholdLøsning
    ): LøsningsResultat {
        val behandlingId = kontekst.kontekst.behandlingId

        val vedtatt = kontekst.kontekst.forrigeBehandlingId?.let { søknadUtenlandsoppholdRepository.hentHvisEksisterer(it) }
        val innsending = løsning.innsending()

        val kanEndreVedtatte =
            behandlingRepository.hent(behandlingId).årsakTilOpprettelse == ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE

        SøknadUtenlandsoppholdValidering.valider(
            innsending,
            løsning.utfall,
            løsning.begrunnelse,
            vedtatt,
            kanEndreVedtatte,
        )

        if (løsning.utfall == SøknadUtenlandsoppholdUtfall.INGEN_ENDRING) {
            søknadUtenlandsoppholdRepository.lagre(behandlingId, vedtatt)
            return LøsningsResultat(løsning.begrunnelse)
        }

        søknadUtenlandsoppholdRepository.lagre(
            behandlingId,
            SøknadUtenlandsoppholdGrunnlag.medNyVurdering(
                vedtatt = vedtatt,
                innsending = innsending,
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
