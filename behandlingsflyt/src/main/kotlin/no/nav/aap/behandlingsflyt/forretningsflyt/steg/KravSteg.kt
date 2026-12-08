package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.arena.ArenaKrav
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringMapper
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Avslag11_27FraVurderinger
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.AvslagSomGirNyttKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravKlassifiserer
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravValidering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory
import java.time.Instant

class KravSteg(
    private val unleashGateway: UnleashGateway,
    private val kravRepository: KravRepository,
    private val mottattDokumentRepository: MottattDokumentRepository,
    private val avklaringsbehovService: AvklaringsbehovService,
    private val sakRepository: SakRepository,
    private val sakService: SakService,
    private val arenaMigreringService: ArenaMigreringService,
    private val avslagSomGirNyttKrav: AvslagSomGirNyttKrav,
) : BehandlingSteg {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        // Migreringssaker har egne krav, kunne vært i den normale switch-casen, men vi ønsker at disse alltid
        // skal gå gjennom selv om feature-toggelen under er skrudd av så lenge krav-steget er skrudd på
        // så midlertidig legges koden fort sette her for å være utenfor feature-toggelen.
        if (kontekst.erMigreringFraArena()) {
            val migrerKravAutomatisk = unleashGateway.isEnabled(BehandlingsflytFeature.MigrererKravFraArenaAutomatisk)
            if (migrerKravAutomatisk) {
                migrerStegFraArena(kontekst)
            }
            avklaringsbehovService.oppdaterAvklaringsbehov(
                definisjon = Definisjon.VURDER_KRAV,
                vedtakBehøverVurdering = { !migrerKravAutomatisk },
                erTilstrekkeligVurdert = { erTilstrekkeligVurdertForMigrering(kontekst) },
                tilbakestillGrunnlag = { },
                kontekst = kontekst
            )
            return Fullført
        }

        val manuellVurderingIkkeAktivertForSak = !unleashGateway.erPåskruddForSak(
            BehandlingsflytFeature.KravManuellVurdering,
            "saksnummer"
        ) { sakRepository.hent(kontekst.sakId).saksnummer }

        if (manuellVurderingIkkeAktivertForSak && harIkkeMigrertKrav(kontekst)) {
            vurderHelautomatisk(kontekst)
        } else {
            when (kontekst.behandlingType) {
                TypeBehandling.Førstegangsbehandling, TypeBehandling.Revurdering -> {
                    when (kontekst.vurderingType) {
                        VurderingType.FØRSTEGANGSBEHANDLING, VurderingType.REVURDERING -> {
                            vurderAutomatiskHvisMulig(kontekst)

                            avklaringsbehovService.oppdaterAvklaringsbehov(
                                definisjon = Definisjon.VURDER_KRAV,
                                vedtakBehøverVurdering = { vedtakBehøverVurdering(kontekst) },
                                erTilstrekkeligVurdert = { erTilstrekkeligVurdert(kontekst) },
                                tilbakestillGrunnlag = { },
                                kontekst = kontekst
                            )
                        }

                        VurderingType.MIGERING_FRA_ARENA,
                        VurderingType.OVERGANG_UFORE_STANS,
                        VurderingType.MELDEKORT,
                        VurderingType.UTVID_VEDTAKSLENGDE,
                        VurderingType.MIGRER_RETTIGHETSPERIODE,
                        VurderingType.AUTOMATISK_BREV,
                        VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
                        VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
                        VurderingType.G_REGULERING,
                        VurderingType.IKKE_RELEVANT -> {
                        }
                    }
                }
                else -> {}
            }
        }

        return Fullført
    }

    private fun erTilstrekkeligVurdert(kontekst: FlytKontekstMedPerioder): Boolean {
        val søknaderIBehandling =
            mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)
        val kravVurderinger = kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.orEmpty()

        return KravValidering.erKravVurderingTilstrekkeligVurdert(søknaderIBehandling, kravVurderinger)
    }

    private fun erTilstrekkeligVurdertForMigrering(kontekst: FlytKontekstMedPerioder): Boolean {
        return !kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.isNullOrEmpty()
    }

    private fun vedtakBehøverVurdering(kontekst: FlytKontekstMedPerioder): Boolean {
        val søknaderIBehandling =
            mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)
        val harSøknadIBehandling = søknaderIBehandling.isNotEmpty()
        val kravVurderinger = kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.orEmpty()

        val erAlleSøknaderIBehandlingAutomatiskVurdert =
            søknaderIBehandling.all { søknad -> kravVurderinger.any { it.forJournalpostId(søknad.referanse.asJournalpostId) && it.erAutomatiskVurdert() } }

        return (harSøknadIBehandling && !erAlleSøknaderIBehandlingAutomatiskVurdert) || kontekst.vurderingsbehovRelevanteForSteg.contains(
            Vurderingsbehov.VURDER_KRAV
        )
    }

    private fun vurderAutomatiskHvisMulig(kontekst: FlytKontekstMedPerioder) {
        if (harMigrertKrav(kontekst)) {
            vurderSøknaderSomTilleggsopplysningTilMigrertKrav(kontekst)
            return
        }
        if (erFørstegangsbehandlingUtenEksisterendeKrav(kontekst)) {
            val søknaderMottattIBehandling =
                mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)

            if (søknaderMottattIBehandling.size == 1) {
                val søknad = søknaderMottattIBehandling.first()
                kravRepository.lagre(
                    kontekst.behandlingId, vurderinger = setOf(
                        RelevantSøknadKrav(
                            referanse = Kravreferanse.ny(),
                            journalpostId = søknad.referanse.asJournalpostId,
                            vurdertAv = SYSTEMBRUKER,
                            begrunnelse = "Automatisk vurdert",
                            vurdertIBehandling = kontekst.behandlingId,
                            opprettet = Instant.now(),
                            søknadsdato = Søknadsdato(
                                søknad.mottattTidspunkt.toLocalDate(),
                                SøknadsdatoÅrsak.SøknadMottatt,
                                begrunnelse = "Automatisk vurdert"
                            ),
                            overstyrMuligRettFra = null,
                            muligRettFra = søknad.mottattTidspunkt.toLocalDate()
                        )
                    )
                )
            }
        }
    }

    /**
     * Migrert krav er fasit for saker fra Arena. Søknader som kommer inn senere er opplysninger til den
     * eksisterende saken (ferie, barnetillegg o.l.) og skal ikke tolkes som nytt krav.
     *
     * OBS OBS: Her må vi huske på å tenke på nye krav. Hvis vi får en søknad på slutten av saken
     * så skal det trolig gjøres 11-12 vurdering og potensielt bli et nytt krav. Da vil ikke dette fly
     */
    private fun vurderSøknaderSomTilleggsopplysningTilMigrertKrav(kontekst: FlytKontekstMedPerioder) {
        val eksisterendeVurderinger = kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.orEmpty()
        val nyeTilleggsopplysninger = mottattDokumentRepository
            .hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)
            .filter { søknad -> eksisterendeVurderinger.none { it.forJournalpostId(søknad.referanse.asJournalpostId) } }
            .sortedBy { it.mottattTidspunkt }
            .map { tilleggsopplysning(kontekst.behandlingId, it) }

        if (nyeTilleggsopplysninger.isNotEmpty()) {
            kravRepository.lagre(kontekst.behandlingId, eksisterendeVurderinger + nyeTilleggsopplysninger)
        }
    }

    /**
     * Antar ett relevant krav, bortsett fra når saken har avslag på § 11-27 i forrige behandling og
     * [BehandlingsflytFeature.NyttKravEtterAvslag11_27] er på for saken. Da kan søknader mottatt etter avslaget bli
     * eget krav, se [KravKlassifiserer]. Når vi skal støtte flere relevante krav generelt må vi løfte avklaringsbehov.
     */
    private fun vurderHelautomatisk(kontekst: FlytKontekstMedPerioder) {
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)

        if (kravGrunnlag == null && kontekst.forrigeBehandlingId != null) log.warn("Fant ikke krav for vedtatt behandling")

        val søknaderMottattIBehandling =
            mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)

        val vedtatteVurderinger =
            kontekst.forrigeBehandlingId?.let { kravRepository.hentHvisEksisterer(it) }?.vurderinger.orEmpty()

        val avslåtteKrav = finnAvslåtteKrav(kontekst)

        val klassifisering = KravKlassifiserer.klassifiser(
            søknaderMottattIDenneBehandlingen = søknaderMottattIBehandling,
            vedtatteKrav = KravGrunnlag(vedtatteVurderinger.toSet()).gjeldendeSøknadKrav(),
            kravFraDenneBehandlingen = kravGrunnlag?.gjeldendeSøknadKrav().orEmpty()
                .filter { it.vurdertIBehandling == kontekst.behandlingId }
                .toSet(),
            avslåtteKrav = avslåtteKrav,
        )

        if (avslåtteKrav.isNotEmpty()) {
            log.info(
                "Klassifiserte søknader med avslag på § 11-27 i forrige behandling. " +
                        "Behandling ${kontekst.behandlingId}, antall avslåtte krav: ${avslåtteKrav.size}, " +
                        "nye krav: ${klassifisering.nyeKrav.size}, tilleggsopplysninger: ${klassifisering.tilleggsopplysninger.size}"
            )
        }

        val vurderinger = klassifisering.nyeKrav.map { nyttKrav(kontekst.behandlingId, it.søknad, it.overstyrMuligRettFra) } +
                klassifisering.tilleggsopplysninger.map { tilleggsopplysning(kontekst.behandlingId, it) }

        // Nedgrader det vedtatte kravet til Tilleggsopplysning ved å legge til ny rad med samme referanse.
        // gjeldendeVurderinger() plukker maxBy { opprettet } per referanse, så den nye Tilleggsopplysning vinner.
        val nedgradertVedtattKrav = klassifisering.nedgraderteKrav.map { krav ->
            Tilleggsopplysning(
                referanse = krav.referanse,
                journalpostId = krav.journalpostId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = "Automatisk vurdert",
                vurdertIBehandling = kontekst.behandlingId,
                opprettet = Instant.now(),
            )
        }.toSet()

        val resultat = vedtatteVurderinger + vurderinger + nedgradertVedtattKrav
        if (resultat.isNotEmpty()) {
            kravRepository.lagre(kontekst.behandlingId, resultat)
        }
    }

    private fun finnAvslåtteKrav(kontekst: FlytKontekstMedPerioder): Set<Kravreferanse> {
        val forrigeBehandlingId = kontekst.forrigeBehandlingId ?: return emptySet()
        val påskruddForSak = unleashGateway.erPåskruddForSak(
            BehandlingsflytFeature.NyttKravEtterAvslag11_27,
            "saksnummer"
        ) { sakRepository.hent(kontekst.sakId).saksnummer }
        if (!påskruddForSak) return emptySet()
        return avslagSomGirNyttKrav.avslåtteKrav(forrigeBehandlingId)
    }

    private fun nyttKrav(
        behandlingId: BehandlingId,
        dokument: MottattDokument,
        overstyrMuligRettFra: OverstyrMuligRettFra? = null,
    ): RelevantSøknadKrav {
        return RelevantSøknadKrav(
            referanse = Kravreferanse.ny(),
            journalpostId = dokument.referanse.asJournalpostId,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Automatisk vurdert",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.now(),
            søknadsdato = Søknadsdato(
                dokument.mottattTidspunkt.toLocalDate(),
                SøknadsdatoÅrsak.SøknadMottatt,
                begrunnelse = "Automatisk vurdert"
            ),
            overstyrMuligRettFra = overstyrMuligRettFra,
            muligRettFra = listOfNotNull(
                dokument.mottattTidspunkt.toLocalDate(),
                overstyrMuligRettFra?.dato,
            ).min(),
        )
    }

    private fun tilleggsopplysning(behandlingId: BehandlingId, søknad: MottattDokument): Tilleggsopplysning {
        return Tilleggsopplysning(
            referanse = Kravreferanse.ny(),
            journalpostId = søknad.referanse.asJournalpostId,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Automatisk vurdert",
            vurdertIBehandling = behandlingId,
            opprettet = Instant.now(),
        )
    }

    private fun erFørstegangsbehandlingUtenEksisterendeKrav(kontekst: FlytKontekstMedPerioder): Boolean {
        val erFørstegangsbehandling =
            Vurderingsbehov.MOTTATT_SØKNAD in kontekst.vurderingsbehovRelevanteForSteg && kontekst.behandlingType == TypeBehandling.Førstegangsbehandling
        return erFørstegangsbehandling
                && kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.isNullOrEmpty()
    }

    private fun migrerStegFraArena(kontekst: FlytKontekstMedPerioder) {
        val kravdataFraArena = arenaMigreringService.hentKravDataForSak(kontekst.sakId)
        val eksisterendeKrav = kravRepository.hentHvisEksisterer(kontekst.behandlingId)
        requireNotNull(kravdataFraArena) { "Kan ikke migrere krav. Klarte ikke finne relatert sak i Arena." }
        validerAtAlleMeldekortErBehandlet(kravdataFraArena)

        if (!kravdataFraArena.erLikVurdering(eksisterendeKrav)) {
            arenaMigreringService.lagreMigreringsdataForSporing(kontekst.behandlingId, StegType.KRAV, kravdataFraArena)
            kravRepository.lagre(
                kontekst.behandlingId,
                setOf(ArenaMigreringMapper.tilMigrertKrav(kravdataFraArena, kontekst.behandlingId))
            )

            val sak = sakService.hent(kontekst.sakId)
            sakService.overstyrRettighetsperioden(
                sak = sak,
                startDato = kravdataFraArena.migreringsdato,
                sluttDato = Tid.MAKS
            )
        }
    }

    private fun harMigrertKrav(kontekst: FlytKontekstMedPerioder): Boolean {
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)
        return kravGrunnlag?.gjeldendeMigrertKrav() != null
    }

    private fun harIkkeMigrertKrav(kontekst: FlytKontekstMedPerioder): Boolean {
        return !harMigrertKrav(kontekst)
    }

    /**
     * Gjelder bevisst bare automatisk migrering. Manuelt [RelevantMigrertKrav] sendes i praksis bare inn når
     * saksbehandler revurderer et krav som allerede er migrert automatisk og kontrollert her. Endrer
     * saksbehandler migreringsdato eller kvote da, er det en aktiv avgjørelse som vi ikke skal hindre.
     */
    private fun validerAtAlleMeldekortErBehandlet(krav: ArenaKrav) {
        val sisteTilDato = checkNotNull(krav.sisteFerdigBehandledeMeldekortTilDato) {
            "Kan ikke migrere Arena-sak ${krav.arenaSaksnummer}: Arena har ingen ferdig behandlet meldekortperiode. " +
                    "Migrering krever at alle meldekort er levert av bruker og ferdig behandlet."
        }
        check(sisteTilDato.plusDays(1) == krav.migreringsdato) {
            "Kan ikke migrere Arena-sak ${krav.arenaSaksnummer}: Migreringsdato ${krav.migreringsdato} må være dagen " +
                    "etter siste ferdig behandlede meldekortperiode (til og med $sisteTilDato), " +
                    "dvs. ${sisteTilDato.plusDays(1)}. Migrering krever at alle meldekort er levert av bruker og ferdig behandlet."
        }
    }

    private fun ArenaKrav.erLikVurdering(grunnlag: KravGrunnlag?): Boolean {
        val migrerteKravVurderinger = grunnlag?.vurderinger?.filterIsInstance<RelevantMigrertKrav>()

        if (migrerteKravVurderinger.isNullOrEmpty()) {
            return false
        }

        return migrerteKravVurderinger.any {
            it.resterendeKvoteOrdinær == this.gjenståendeKvoteOrdinær
                    && it.arenaSaksnummer == this.arenaSaksnummer
                    && it.muligRettFra == this.migreringsdato
                    && it.virkningstidspunktArena == this.søknadsdato
        }
    }

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): BehandlingSteg {
            return KravSteg(
                unleashGateway = gatewayProvider.provide(),
                kravRepository = repositoryProvider.provide(),
                mottattDokumentRepository = repositoryProvider.provide(),
                avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
                sakRepository = repositoryProvider.provide(),
                sakService = SakService(repositoryProvider, gatewayProvider),
                arenaMigreringService = ArenaMigreringService(repositoryProvider, gatewayProvider),
                avslagSomGirNyttKrav = Avslag11_27FraVurderinger(repositoryProvider.provide()),
            )
        }

        override fun type(): StegType {
            return StegType.KRAV
        }
    }
}
