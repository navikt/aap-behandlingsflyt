package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.krav.KravOgAvslag11_27
import no.nav.aap.lookup.repository.RepositoryProvider

class VurderAvslag11_27Steg(
    private val avslag11_27repository: Avslag11_27Repository,
    private val kravRepository: KravRepository,
    private val avklaringsbehovService: AvklaringsbehovService,
    private val tidligereVurderinger: TidligereVurderinger,
    private val unleashGateway: UnleashGateway,
) : BehandlingSteg {

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        avklaringsbehovService.oppdaterAvklaringsbehov(
            kontekst = kontekst,
            definisjon = Definisjon.VURDER_AVSLAG_11_27,
            vedtakBehøverVurdering = { vedtakBehøverVurdering(kontekst) },
            erTilstrekkeligVurdert = {
                avslag11_27repository.hentHvisEksisterer(kontekst.behandlingId) != null
                        && kravSomMåAvslås(kontekst, kontekst.behandlingId).isEmpty()
                        && !mangler11_27VurderingAvNyttKrav(kontekst)
            },
            tilbakestillGrunnlag = {
                avslag11_27repository.tilbakestillGrunnlag(
                    kontekst.behandlingId,
                    kontekst.forrigeBehandlingId
                )
            },
        )

        return Fullført
    }

    private fun vedtakBehøverVurdering(kontekst: FlytKontekstMedPerioder): Boolean {
        return when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.REVURDERING,
            VurderingType.MIGERING_FRA_ARENA ->
                (tidligereVurderinger.muligMedRettTilAAP(kontekst, type())
                        && Vurderingsbehov.VURDER_AVSLAG_11_27 in kontekst.vurderingsbehovRelevanteForSteg)
                        || harFlereIkkeAvslåtteKravEtterVedtatteAvslag(kontekst)

            VurderingType.MELDEKORT,
            VurderingType.AUTOMATISK_BREV,
            VurderingType.UTVID_VEDTAKSLENGDE,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
            VurderingType.G_REGULERING,
            VurderingType.OVERGANG_UFORE_STANS,
            VurderingType.IKKE_RELEVANT ->
                false
        }
    }

    /**
     * Saken har flere relevante krav uten avslag etter § 11-27, regnet med avslagene som var vedtatt før denne
     * behandlingen. Da må saksbehandler vurdere § 11-27 også når et tidligere steg gir avslag, så vedtaket aldri
     * får flere ikke avslåtte krav.
     *
     * Bruker vedtatte avslag og ikke avslag fra denne behandlingen, slik at svaret ikke endrer seg når
     * avklaringsbehovet løses.
     */
    private fun harFlereIkkeAvslåtteKravEtterVedtatteAvslag(kontekst: FlytKontekstMedPerioder): Boolean {
        return kravSomMåAvslås(kontekst, kontekst.forrigeBehandlingId).isNotEmpty()
    }

    /**
     * Et avslag fra denne behandlingen peker på et krav som ikke lenger er relevant, og et nytt krav fra denne
     * behandlingen er ikke vurdert. Da har kravsteget erstattet kravet saksbehandler vurderte, for eksempel fordi en
     * tidligere søknad har blitt nytt krav. Saksbehandler må vurdere § 11-27 for det nye kravet.
     *
     * Saksbehandler kommer ikke ut av dette uten å vurdere det nye kravet:
     * [no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.VurderAvslag11_27Løser] erstatter avslagene fra
     * behandlingen, så det foreldreløse avslaget forsvinner når behovet løses.
     */
    private fun mangler11_27VurderingAvNyttKrav(kontekst: FlytKontekstMedPerioder): Boolean {
        if (unleashGateway.isDisabled(BehandlingsflytFeature.KravManuellVurdering)) return false

        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId) ?: return false
        val avslag11_27Grunnlag = avslag11_27repository.hentHvisEksisterer(kontekst.behandlingId)
        val kravOgAvslag = KravOgAvslag11_27(kravGrunnlag, avslag11_27Grunnlag)
        return kravOgAvslag.nyeKravSomMåVurderesFordiKravErByttetUt(kontekst.behandlingId).isNotEmpty()
    }

    private fun kravSomMåAvslås(
        kontekst: FlytKontekstMedPerioder,
        avslagFraBehandling: BehandlingId?,
    ): List<RelevantSøknadKrav> {
        // KravManuellVurdering skal ikke skrus av igjen etter at den har vært på: saker kan da ha flere krav.
        if (unleashGateway.isDisabled(BehandlingsflytFeature.KravManuellVurdering)) return emptyList()

        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId) ?: return emptyList()
        val avslag11_27Grunnlag = avslagFraBehandling?.let { avslag11_27repository.hentHvisEksisterer(it) }
        return KravOgAvslag11_27(kravGrunnlag, avslag11_27Grunnlag).kravSomMåAvslås()
    }

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): BehandlingSteg {
            return VurderAvslag11_27Steg(
                avslag11_27repository = repositoryProvider.provide(),
                kravRepository = repositoryProvider.provide(),
                avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
                tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
                unleashGateway = gatewayProvider.provide(),
            )
        }

        override fun type(): StegType {
            return StegType.VURDER_AVSLAG_11_27
        }
    }
}
