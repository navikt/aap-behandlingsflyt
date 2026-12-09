package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.VurderKravLøsning
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravValidering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravValidering.validerRelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.Instant

class VurderKravLøser(
    private val kravRepository: KravRepository,
    private val mottattDokumentRepository: MottattDokumentRepository,
    private val sakService: SakService,
) :
    AvklaringsbehovsLøser<VurderKravLøsning> {
    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        kravRepository = repositoryProvider.provide(),
        mottattDokumentRepository = repositoryProvider.provide(),
        sakService = SakService(repositoryProvider, gatewayProvider)
    )

    override fun løs(kontekst: AvklaringsbehovKontekst, løsning: VurderKravLøsning): LøsningsResultat {
        val søknaderISak =
            mottattDokumentRepository.hentDokumenterAvType(kontekst.sakId(), InnsendingType.SØKNAD)

        val nyeVurderinger = løsning.kravVurderinger.map { vurderingDto ->
            vurderingDto.tilVurdering(kontekst.behandlingId(), kontekst.bruker, Instant.now())
        }.toSet()

        validerGyldighet(nyeVurderinger, søknaderISak)

        val iverksatteVurderinger = kontekst.kontekst.forrigeBehandlingId?.let {
            kravRepository.hentHvisEksisterer(it)
        }?.vurderinger.orEmpty()

        val alleVurderinger =
            nyeVurderinger + beholdteVurderingerIBehandling(kontekst.behandlingId(), nyeVurderinger) +
                    iverksatteVurderinger

        val søknaderIBehandling = søknaderISak.filter { it.behandlingId == kontekst.behandlingId() }.toSet()
        if (!KravValidering.erKravVurderingTilstrekkeligVurdert(søknaderIBehandling, alleVurderinger)) {
            throw UgyldigForespørselException("Mangler vurdering av krav for innsendt søknad.")
        }
        val gjeldendeVurderinger = KravGrunnlag(alleVurderinger).gjeldendeVurderinger()

        KravValidering.validerIkkeBådeMigrertKravOgSøknadKrav(KravGrunnlag(alleVurderinger).gjeldendeRelevanteKravInkludertMigrerteKrav())
        KravValidering.validerRelevanteKrav(søknaderISak, gjeldendeVurderinger)

        kravRepository.lagre(kontekst.behandlingId(), alleVurderinger)

        // Midlertidig hack for å overstyre startdato. På sikt burde kravet i seg selv være nok til å sette datoen
        nyeVurderinger.filterIsInstance<RelevantMigrertKrav>().singleOrNull()?.let {
            val sak = sakService.hent(kontekst.sakId())
            sakService.overstyrRettighetsperioden(
                sak = sak,
                startDato = it.muligRettFra,
                sluttDato = Tid.MAKS
            )
        }

        return LøsningsResultat("Fullført")
    }

    /**
     * Løsningen inneholder bare vurderinger saksbehandler har endret eller lagt til. Vurderinger som allerede er
     * gjort i denne behandlingen (for eksempel systemforslag fra kravsteget), beholdes, med mindre løsningen har en
     * ny vurdering av samme krav: samme referanse, samme journalpost når søknaden ikke hadde referanse, eller et
     * nytt migrert krav (saken kan bare ha ett). Vi tar ikke vare på tidligere vurderinger av samme krav fra samme
     * behandling.
     */
    private fun beholdteVurderingerIBehandling(
        behandlingId: BehandlingId,
        nyeVurderinger: Set<KravVurdering>,
    ): Set<KravVurdering> {
        val vurderingerIBehandling = kravRepository.hentHvisEksisterer(behandlingId)?.vurderinger.orEmpty()
            .filter { it.vurdertIBehandling == behandlingId }

        return vurderingerIBehandling.filterNot { eksisterende ->
            nyeVurderinger.any { ny ->
                ny.referanse == eksisterende.referanse
                        || (ny.journalpostId != null && ny.journalpostId == eksisterende.journalpostId)
                        || (ny is RelevantMigrertKrav && eksisterende is RelevantMigrertKrav)
            }
        }.toSet()
    }

    private fun validerGyldighet(
        vurderinger: Set<KravVurdering>,
        søknaderISak: Set<MottattDokument>
    ) {
        val migrerteKravVurderinger = vurderinger.filterIsInstance<RelevantMigrertKrav>()

        if (migrerteKravVurderinger.size > 1) {
            throw UgyldigForespørselException("Man kan kun sende inn 1 migrert krav.")
        }

        vurderinger.filterIsInstance<RelevantKrav>().forEach { vurdering ->
            when (vurdering) {
                is RelevantSøknadKrav -> validerRelevantKrav(
                    vurdering,
                    søknaderISak.find { it.referanse.asJournalpostId == vurdering.journalpostId })

                is RelevantMigrertKrav -> KravValidering.validerMigrertKrav(vurdering)
            }
        }
    }

    override fun forBehov(): Definisjon {
        return Definisjon.VURDER_KRAV
    }

}
