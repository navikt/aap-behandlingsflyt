package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import java.time.LocalDateTime
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SøknadUtenlandsoppholdLøsning
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdGrunnlag
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdRepository
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdValidering

class SøknadUtenlandsoppholdLøser(
    private val søknadOmUtenlandsoppholdRepository: SøknadOmUtenlandsoppholdRepository,
    private val behandlingRepository: BehandlingRepository,
) : AvklaringsbehovsLøser<SøknadUtenlandsoppholdLøsning> {
    constructor(repositoryProvider: RepositoryProvider) : this(
        søknadOmUtenlandsoppholdRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: SøknadUtenlandsoppholdLøsning
    ): LøsningsResultat {
        val behandlingId = kontekst.kontekst.behandlingId

        val vedtatt = kontekst.kontekst.forrigeBehandlingId?.let { søknadOmUtenlandsoppholdRepository.hentHvisEksisterer(it) }
        val innsendteVurderinger = løsning.innsendteVurderinger()

        val kanEndreVedtatte =
            behandlingRepository.hent(behandlingId).årsakTilOpprettelse == ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE

        SøknadOmUtenlandsoppholdValidering.valider(
            innsendteVurderinger,
            løsning.utfall,
            løsning.begrunnelse,
            vedtatt,
            kanEndreVedtatte,
        )

        if (løsning.utfall == SøknadOmUtenlandsoppholdUtfall.INGEN_ENDRING) {
            søknadOmUtenlandsoppholdRepository.lagre(behandlingId, vedtatt)
            return LøsningsResultat(løsning.begrunnelse)
        }

        søknadOmUtenlandsoppholdRepository.lagre(
            behandlingId,
            SøknadOmUtenlandsoppholdGrunnlag.medNyVurdering(
                vedtatt = vedtatt,
                innsending = innsendteVurderinger,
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
