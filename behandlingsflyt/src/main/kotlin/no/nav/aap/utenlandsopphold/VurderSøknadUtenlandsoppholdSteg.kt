package no.nav.aap.utenlandsopphold

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.lookup.repository.RepositoryProvider

class VurderSøknadUtenlandsoppholdSteg(
    private val avklaringsbehovService: AvklaringsbehovService,
    private val søknadOmUtenlandsoppholdRepository: SøknadOmUtenlandsoppholdRepository,
) : BehandlingSteg {

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        avklaringsbehovService.oppdaterAvklaringsbehovMedGrad(
            definisjon = Definisjon.VURDER_SØKNAD_UTENLANDSOPPHOLD,
            behov = { AvklaringsbehovService.Behov.PÅKREVD },
            // Kalles bare når behovet har en løsning. Ved ingen endring er grunnlaget uendret fra forrige behandling,
            // så grunnlaget kan ikke avgjøre om behovet er vurdert.
            erTilstrekkeligVurdert = { true },
            tilbakestillGrunnlag = {
                søknadOmUtenlandsoppholdRepository.lagre(
                    kontekst.behandlingId,
                    kontekst.forrigeBehandlingId?.let { søknadOmUtenlandsoppholdRepository.hentHvisEksisterer(it) }
                )
            },
            kontekst = kontekst,
        )
        return Fullført
    }

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): BehandlingSteg {
            return VurderSøknadUtenlandsoppholdSteg(
                avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
                søknadOmUtenlandsoppholdRepository = repositoryProvider.provide(),
            )
        }

        override fun type(): StegType {
            return StegType.VURDER_SØKNAD_UTENLANDSOPPHOLD
        }
    }
}
