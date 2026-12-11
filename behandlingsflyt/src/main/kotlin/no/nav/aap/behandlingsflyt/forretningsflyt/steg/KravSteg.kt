package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.arena.ArenaKrav
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringMapper
import no.nav.aap.behandlingsflyt.arena.ArenaMigreringService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avslag11_27.Avslag11_27Repository
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokument
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravValidering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Kravreferanse
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.OverstyrMuligRettFra
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Søknadsdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.SøknadsdatoÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.Tilleggsopplysning
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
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
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.krav.DelautomatiskKravvurdering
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
    private val avslag11_27Repository: Avslag11_27Repository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
    private val trukketSøknadService: TrukketSøknadService,
    private val vilkårService: VilkårService,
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

        // KravManuellVurdering skal ikke skrus av igjen etter at den har vært på: saker kan da ha flere krav, som
        // vurderHelautomatisk ikke håndterer.
        val manuellVurderingErAvskrudd = unleashGateway.isDisabled(BehandlingsflytFeature.KravManuellVurdering)

        if (manuellVurderingErAvskrudd && harIkkeMigrertKrav(kontekst)) {
            vurderHelautomatisk(kontekst)
        } else {
            when (kontekst.behandlingType) {
                TypeBehandling.Førstegangsbehandling, TypeBehandling.Revurdering -> {
                    when (kontekst.vurderingType) {
                        VurderingType.FØRSTEGANGSBEHANDLING, VurderingType.REVURDERING -> {
                            vurderDelautomatisk(kontekst)

                            avklaringsbehovService.oppdaterAvklaringsbehov(
                                definisjon = Definisjon.VURDER_KRAV,
                                vedtakBehøverVurdering = { vedtakBehøverVurdering(kontekst) },
                                erTilstrekkeligVurdert = { erTilstrekkeligVurdert(kontekst) },
                                tilbakestillGrunnlag = { },
                                kontekst = kontekst
                            )

                            if (!manuellVurderingErAvskrudd) {
                                oppdaterRettighetsperiodenFraKrav(kontekst)
                            }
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
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)
        val kravVurderinger = kravGrunnlag?.vurderinger.orEmpty()

        if (!KravValidering.erKravVurderingTilstrekkeligVurdert(søknaderIBehandling, kravVurderinger)) {
            return false
        }

        // Fanger opp en vurdering som er blitt ugyldig, for eksempel etter tilbakeføring.
        val søknaderISak = mottattDokumentRepository.hentDokumenterAvType(kontekst.sakId, InnsendingType.SØKNAD)
        return try {
            KravValidering.validerRelevanteKrav(søknaderISak, kravGrunnlag?.gjeldendeVurderinger().orEmpty())
            true
        } catch (e: UgyldigForespørselException) {
            log.info("Kravvurderingen i behandling ${kontekst.behandlingId} er ikke gyldig: ${e.message}")
            false
        }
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

    /**
     * Vurderer søknader med åpenbart svar automatisk og lar søknader som må vurderes manuelt stå til saksbehandler (se [DelautomatiskKravvurdering]).
     * Migrerte saker beholder egen regel: søknader er tilleggsopplysninger til det migrerte kravet.
     */
    private fun vurderDelautomatisk(kontekst: FlytKontekstMedPerioder) {
        if (harMigrertKrav(kontekst)) {
            vurderSøknaderSomTilleggsopplysningTilMigrertKrav(kontekst)
            return
        }

        val eksisterendeVurderinger = kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger.orEmpty()
        val vedtatteVurderinger =
            kontekst.forrigeBehandlingId?.let { kravRepository.hentHvisEksisterer(it) }?.vurderinger.orEmpty()
        val vurderingerIBehandling =
            eksisterendeVurderinger.filter { it.vurdertIBehandling == kontekst.behandlingId }.toSet()
        val søknader = mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)
            .map { DelautomatiskKravvurdering.Søknad(it.referanse.asJournalpostId, it.mottattTidspunkt.toLocalDate()) }

        val resultat = DelautomatiskKravvurdering(
            behandlingId = kontekst.behandlingId,
            vedtatteVurderinger = vedtatteVurderinger,
            vurderingerIBehandling = vurderingerIBehandling,
            avslag11_27Grunnlag = avslag11_27Repository.hentHvisEksisterer(kontekst.behandlingId),
            tidspunkt = Instant.now(),
        ).vurder(søknader)

        if (resultat.søknaderTilManuellVurdering.isNotEmpty()) {
            val saksnummer = sakRepository.hent(kontekst.sakId).saksnummer
            log.info(
                "Krav må vurderes manuelt i sak $saksnummer: " +
                        resultat.søknaderTilManuellVurdering.map { it.årsak }.distinct().joinToString()
            )
        }

        val saksbehandlersVurderinger = vurderingerIBehandling.filterNot { it.erAutomatiskVurdert() }
        val nyeVurderinger = vedtatteVurderinger + saksbehandlersVurderinger + resultat.automatiskeVurderinger
        if (nyeVurderinger != eksisterendeVurderinger) {
            kravRepository.lagre(kontekst.behandlingId, nyeVurderinger)
        }
    }

    /**
     * Rettighetsperioden starter på tidligste mulig rett fra blant de relevante kravene fra søknad, også krav med
     * avslag etter § 11-27 (avslaget må ligge innenfor perioden for å komme med i vedtaket). Erstatter den gamle
     * rettighetsperiodevurderingen når manuell kravvurdering er på.
     *
     * Perioden endres ikke:
     * - før alle søknader i behandlingen er gyldig vurdert, så den ikke flyttes fram og tilbake underveis
     * - for migrerte saker, som får perioden fra Arena
     * - når søknaden er trukket, fordi [SøknadSteg] da har satt en ugyldig periode
     * - når behandlingen er kant i kant med Arena, fordi [AvklarStønadsperiodeSteg] da bestemmer starten
     */
    private fun oppdaterRettighetsperiodenFraKrav(kontekst: FlytKontekstMedPerioder) {
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId) ?: return
        if (kravGrunnlag.gjeldendeMigrertKrav() != null) return
        if (!erTilstrekkeligVurdert(kontekst)) return
        if (trukketSøknadService.søknadErTrukket(kontekst.behandlingId)) return
        if (erKantIKantMedArena(kontekst)) return

        val fom = kravGrunnlag.gjeldendeSøknadKrav().minOfOrNull { it.muligRettFra } ?: return
        val nyPeriode = Periode(fom, Tid.MAKS)
        val sak = sakService.hent(kontekst.sakId)
        if (sak.rettighetsperiode == nyPeriode) return

        log.info(
            "Endrer rettighetsperioden for sak ${sak.saksnummer} fra ${sak.rettighetsperiode.fom} til $fom " +
                    "ut fra relevante krav."
        )
        sakService.overstyrRettighetsperioden(sak, nyPeriode)
        vilkårService.tilpassTilRettighetsperiode(kontekst.behandlingId, nyPeriode)
    }

    private fun erKantIKantMedArena(kontekst: FlytKontekstMedPerioder): Boolean =
        stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)
            ?.gjeldendeVurderinger().orEmpty()
            .any { it.erKantIKantMedArena }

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

    // Denne antar kun ett relevant krav. Når vi skal støtte flere relevante krav må vi løfte avklaringsbehov
    private fun vurderHelautomatisk(kontekst: FlytKontekstMedPerioder) {
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)

        if (kravGrunnlag == null && kontekst.forrigeBehandlingId != null) log.warn("Fant ikke krav for vedtatt behandling")

        val søknaderMottattIBehandling =
            mottattDokumentRepository.hentDokumenterAvType(kontekst.behandlingId, InnsendingType.SØKNAD)

        val alleDokumenter = (søknaderMottattIBehandling)
            .sortedBy { it.mottattTidspunkt }

        // Dersom saksbehandler har overstyrt muligRettFra i denne behandlingen, bevarer vi overstyringen
        // (verdien) men lar KravSteg re-vurdere hvilken søknad som er RelevantKrav.
        val overstyringFraDenneBehandlingen = kravGrunnlag
            ?.gjeldendeSøknadKrav()
            ?.firstOrNull { it.vurdertIBehandling == kontekst.behandlingId }
            ?.overstyrMuligRettFra

        val vedtatteVurderinger =
            kontekst.forrigeBehandlingId?.let { kravRepository.hentHvisEksisterer(it) }?.vurderinger.orEmpty()

        val gjeldendeKravFraForrige = KravGrunnlag(vedtatteVurderinger.toSet())
            .gjeldendeSøknadKrav()
            .minByOrNull { it.muligRettFra }

        // Dersom eldste nye dokument er eldre enn det vedtatte kravets søknadsdato, overtar det som nytt RelevantKrav.
        val dokumentSomOvertarSomKrav = if (gjeldendeKravFraForrige != null) {
            alleDokumenter.firstOrNull {
                it.mottattTidspunkt.toLocalDate().isBefore(gjeldendeKravFraForrige.søknadsdato.dato)
            }
        } else null

        val overstyringFraVedtattKrav = dokumentSomOvertarSomKrav
            ?.let { gjeldendeKravFraForrige?.overstyrMuligRettFra }

        val gjeldendeOverstyring = overstyringFraDenneBehandlingen ?: overstyringFraVedtattKrav

        val vurderinger = alleDokumenter.mapIndexed { index, dokument ->
            val erNyttKrav = dokumentSomOvertarSomKrav?.referanse == dokument.referanse
                    || (gjeldendeKravFraForrige == null && index == 0)
            when {
                erNyttKrav -> nyttKrav(kontekst.behandlingId, dokument, gjeldendeOverstyring)
                else -> tilleggsopplysning(kontekst.behandlingId, dokument)
            }
        }

        // Nedgrader det vedtatte kravet til Tilleggsopplysning ved å legge til ny rad med samme referanse.
        // gjeldendeVurderinger() plukker maxBy { opprettet } per referanse, så den nye Tilleggsopplysning vinner.
        val nedgradertVedtattKrav = if (dokumentSomOvertarSomKrav != null && gjeldendeKravFraForrige != null) {
            setOf(
                Tilleggsopplysning(
                    referanse = gjeldendeKravFraForrige.referanse,
                    journalpostId = gjeldendeKravFraForrige.journalpostId,
                    vurdertAv = SYSTEMBRUKER,
                    begrunnelse = "Automatisk vurdert",
                    vurdertIBehandling = kontekst.behandlingId,
                    opprettet = Instant.now(),
                )
            )
        } else emptySet()

        val resultat = vedtatteVurderinger + vurderinger + nedgradertVedtattKrav
        if (resultat.isNotEmpty()) {
            kravRepository.lagre(kontekst.behandlingId, resultat)
        }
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
                avslag11_27Repository = repositoryProvider.provide(),
                stønadsperiodeRepository = repositoryProvider.provide(),
                trukketSøknadService = TrukketSøknadService(repositoryProvider),
                vilkårService = VilkårService(repositoryProvider),
            )
        }

        override fun type(): StegType {
            return StegType.KRAV
        }
    }
}
