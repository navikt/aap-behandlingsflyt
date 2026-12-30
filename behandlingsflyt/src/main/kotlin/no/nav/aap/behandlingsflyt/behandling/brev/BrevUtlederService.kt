package no.nav.aap.behandlingsflyt.behandling.brev

import no.nav.aap.barnetillegg.BarnRepository
import no.nav.aap.barnetillegg.VurderingAvForeldreAnsvar
import no.nav.aap.behandlingsflyt.behandling.Resultat
import no.nav.aap.behandlingsflyt.behandling.ResultatUtleder
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.TypeBrev
import no.nav.aap.behandlingsflyt.behandling.tilbakekrevingsbehandling.TilbakekrevingRepository
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.BeregnTilkjentYtelse
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.BeregnTilkjentYtelse.ANTALL_ÅRLIGE_ARBEIDSDAGER
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.MINSTE_ÅRLIG_YTELSE_TIDSLINJE
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Minstesats
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.TilkjentYtelseRepository
import no.nav.aap.behandlingsflyt.behandling.vedtak.Vedtak
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakRepository
import no.nav.aap.behandlingsflyt.behandling.vedtak.VedtakService
import no.nav.aap.behandlingsflyt.behandling.vedtakslengde.VedtakslengdeService
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.avbrytaktivitetspliktbehandling.AvbrytAktivitetspliktbehandlingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.Beregningsgrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.BeregningsgrunnlagRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.Grunnlag11_19
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.GrunnlagInntekt
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.GrunnlagUføre
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.GrunnlagYrkesskade
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.beregning.UføreInntekt
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.andrestatligeytelservurdering.SamordningAndreStatligeYtelserRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.arbeidsgiver.SamordningArbeidsgiverRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.tjenestepensjon.TjenestePensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.uførevurdering.SamordningUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.samordning.ytelsevurdering.SamordningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Avslagsårsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.VilkårsresultatRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Vilkårtype
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.dokument.KlagedokumentInformasjonUtleder
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.kontor.KlagebehandlingKontorRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.klagebehandling.nay.KlagebehandlingNayRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetBehandlingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.påklagetbehandling.PåklagetVedtakType
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.resultat.Avslått
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.resultat.DelvisOmgjøres
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.resultat.KlageresultatUtleder
import no.nav.aap.behandlingsflyt.faktagrunnlag.klage.resultat.Opprettholdes
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt.Grunnbeløp
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.personopplysninger.PersonopplysningRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.YrkesskadeGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.yrkesskade.YrkesskadeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.perioderMedArbeidsopptrapping
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningstidspunktVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.UføreSøknadVedtakResultat
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.refusjonkrav.RefusjonkravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.barnepensjon.BarnepensjonRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.samordning.refusjonskrav.TjenestepensjonRefusjonsKravVurderingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.student.sykestipend.SykestipendRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadUtenlandsopphold
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadUtenlandsoppholdV0
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.SøknadUtenlandsoppholdV1
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.BARNETILLEGG_SATS_REGULERING
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT_11_9
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.FASTSATT_PERIODE_PASSERT
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.FRITAK_MELDEPLIKT
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.G_REGULERING
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.MIGRER_RETTIGHETSPERIODE
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.MOTTATT_MELDEKORT
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov.UTVID_VEDTAKSLENGDE
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.miljo.Miljø
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.tidslinje.Tidslinje
import no.nav.aap.komponenter.tidslinje.orEmpty
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.Prosent.Companion.`0_PROSENT`
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.meldeplikt.MeldepliktGrunnlag
import no.nav.aap.meldeplikt.MeldepliktRepository
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdRepository
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall
import org.slf4j.LoggerFactory
import java.math.RoundingMode
import java.time.LocalDate

class BrevUtlederService(
    private val resultatUtleder: ResultatUtleder,
    private val klageresultatUtleder: KlageresultatUtleder,
    private val behandlingRepository: BehandlingRepository,
    private val vedtakRepository: VedtakRepository,
    private val beregningsgrunnlagRepository: BeregningsgrunnlagRepository,
    private val beregningVurderingRepository: BeregningVurderingRepository,
    private val tilkjentYtelseRepository: TilkjentYtelseRepository,
    private val underveisRepository: UnderveisRepository,
    private val aktivitetsplikt11_7Repository: Aktivitetsplikt11_7Repository,
    private val avbrytAktivitetspliktbehandlingService: AvbrytAktivitetspliktbehandlingService,
    private val arbeidsopptrappingRepository: ArbeidsopptrappingRepository,
    private val sykdomsvurderingForBrevRepository: SykdomsvurderingForBrevRepository,
    private val klageBehandlingNavKontorVurderingForBrevRepository: KlagebehandlingKontorRepository,
    private val klageBehandlingNAYVurderingForBrevRepository: KlagebehandlingNayRepository,
    private val overgangUføreRepository: OvergangUføreRepository,
    private val vedtakslengdeService: VedtakslengdeService,
    private val unleashGateway: UnleashGateway,
    private val samordningVurderingRepository: SamordningVurderingRepository,
    private val samordningUføreRepository: SamordningUføreRepository,
    private val samordningArbeidsgiverRepository: SamordningArbeidsgiverRepository,
    private val tjenestepensjonRefusjonsKravVurderingRepository: TjenestepensjonRefusjonsKravVurderingRepository,
    private val tjenestePensjonRepository: TjenestePensjonRepository,
    private val sykestipendRepository: SykestipendRepository,
    private val barnepensjonRepository: BarnepensjonRepository,
    private val samordningAndreStatligeYtelserRepository: SamordningAndreStatligeYtelserRepository,
    private val sykdomRepository: SykdomRepository,
    private val yrkesskadeRepository: YrkesskadeRepository,
    private val barnRepository: BarnRepository,
    private val meldepliktRepository: MeldepliktRepository,
    private val vilkårsresultatRepository: VilkårsresultatRepository,
    private val behandlingService: BehandlingService,
    private val personOpplysningRepository: PersonopplysningRepository,
    private val sakRepository: SakRepository,
    private val refusjonkravRepository: RefusjonkravRepository,
    private val personinfoBulkGateway: PersoninfoBulkGateway,
    private val klagedokumentInformasjonUtleder: KlagedokumentInformasjonUtleder,
    private val påklagetBehandlingRepository: PåklagetBehandlingRepository,
    private val tilbakekrevingRepository: TilbakekrevingRepository,
    private val vedtakService: VedtakService,
    private val søknadOmUtenlandsoppholdRepository: SøknadOmUtenlandsoppholdRepository,
    private val mottattDokumentRepository: MottattDokumentRepository
) {
    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        behandlingRepository = repositoryProvider.provide(),
        resultatUtleder = ResultatUtleder(repositoryProvider, gatewayProvider),
        klageresultatUtleder = KlageresultatUtleder(repositoryProvider),
        vedtakRepository = repositoryProvider.provide(),
        beregningsgrunnlagRepository = repositoryProvider.provide(),
        beregningVurderingRepository = repositoryProvider.provide(),
        tilkjentYtelseRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide(),
        aktivitetsplikt11_7Repository = repositoryProvider.provide(),
        arbeidsopptrappingRepository = repositoryProvider.provide(),
        sykdomsvurderingForBrevRepository = repositoryProvider.provide(),
        klageBehandlingNavKontorVurderingForBrevRepository = repositoryProvider.provide(),
        klageBehandlingNAYVurderingForBrevRepository = repositoryProvider.provide(),
        overgangUføreRepository = repositoryProvider.provide(),
        vedtakslengdeService = VedtakslengdeService(repositoryProvider, gatewayProvider),
        unleashGateway = gatewayProvider.provide(),
        samordningVurderingRepository = repositoryProvider.provide(),
        samordningUføreRepository = repositoryProvider.provide(),
        samordningArbeidsgiverRepository = repositoryProvider.provide(),
        tjenestepensjonRefusjonsKravVurderingRepository = repositoryProvider.provide(),
        tjenestePensjonRepository = repositoryProvider.provide(),
        sykestipendRepository = repositoryProvider.provide(),
        barnepensjonRepository = repositoryProvider.provide(),
        samordningAndreStatligeYtelserRepository = repositoryProvider.provide(),
        sykdomRepository = repositoryProvider.provide(),
        yrkesskadeRepository = repositoryProvider.provide(),
        barnRepository = repositoryProvider.provide(),
        meldepliktRepository = repositoryProvider.provide(),
        vilkårsresultatRepository = repositoryProvider.provide(),
        personOpplysningRepository = repositoryProvider.provide(),
        sakRepository = repositoryProvider.provide(),
        personinfoBulkGateway = gatewayProvider.provide(),
        refusjonkravRepository = repositoryProvider.provide(),
        avbrytAktivitetspliktbehandlingService = AvbrytAktivitetspliktbehandlingService(repositoryProvider),
        behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
        klagedokumentInformasjonUtleder = KlagedokumentInformasjonUtleder(repositoryProvider),
        påklagetBehandlingRepository = repositoryProvider.provide(),
        tilbakekrevingRepository = repositoryProvider.provide(),
        vedtakService = VedtakService(repositoryProvider, gatewayProvider),
        søknadOmUtenlandsoppholdRepository = repositoryProvider.provide(),
        mottattDokumentRepository = repositoryProvider.provide()
    )

    private val log = LoggerFactory.getLogger(javaClass)

    fun utledBehovForMeldingOmVedtak(behandlingId: BehandlingId, rettighetsperiode: Periode): BrevBehov? {
        val behandling = behandlingRepository.hent(behandlingId)

        return when (behandling.typeBehandling()) {
            TypeBehandling.Førstegangsbehandling ->
                utledBrevbehovForFørstegangsbehandling(behandling, rettighetsperiode)

            TypeBehandling.Revurdering -> utledBrevbehovForRevurdering(behandling, rettighetsperiode)
            TypeBehandling.Klage -> utledBrevbehovForKlage(behandlingId)
            TypeBehandling.Aktivitetsplikt -> utledBrevbehovForAktivitetsplikt(behandlingId)
            TypeBehandling.Aktivitetsplikt11_9 -> VedtakAktivitetsplikt11_9
            TypeBehandling.Tilbakekreving,
            TypeBehandling.SvarFraAndreinstans,
            TypeBehandling.OppfølgingsBehandling -> null // TODO

            TypeBehandling.Utenlandsopphold -> utledBrevbehovForUtenlandsopphold(behandlingId)
        }
    }

    private fun utledBrevbehovForUtenlandsopphold(behandlingId: BehandlingId): BrevBehov? {
        val grunnlag = søknadOmUtenlandsoppholdRepository.hentHvisEksisterer(behandlingId) ?: return null
        val utfall = grunnlag.begrunnelser.firstOrNull { it.vurdertIBehandling == behandlingId }?.utfall
        val typeBrev = when (utfall) {
            SøknadOmUtenlandsoppholdUtfall.GODKJENT -> TypeBrev.UTENLANDSOPPHOLD_INNVILGELSE
            SøknadOmUtenlandsoppholdUtfall.UNDERKJENT -> TypeBrev.UTENLANDSOPPHOLD_AVSLAG
            SøknadOmUtenlandsoppholdUtfall.DELVIS_GODKJENT -> TypeBrev.UTENLANDSOPPHOLD_DELVIS_INNVILGELSE
            SøknadOmUtenlandsoppholdUtfall.ENDRET -> when {
                grunnlag.godkjente.any { it.vurdertIBehandling == behandlingId } ->
                    TypeBrev.UTENLANDSOPPHOLD_ENDRET_INNVILGELSE

                grunnlag.underkjente.any { it.vurdertIBehandling == behandlingId } ->
                    TypeBrev.UTENLANDSOPPHOLD_ENDRET_AVSLAG

                else -> return null
            }

            SøknadOmUtenlandsoppholdUtfall.SKAL_IKKE_VURDERES, null -> return null
        }
        val søknad = mottattDokumentRepository
            .hentDokumenterAvType(behandlingId, InnsendingType.SØKNAD_UTENLANDSOPPHOLD)
            .singleOrNull()
            ?.strukturerteData<SøknadUtenlandsopphold>()
            ?.data

        return when (søknad) {
            is SøknadUtenlandsoppholdV1 -> VedtakUtenlandsopphold(
                typeBrev,
                søknad.mottattDato,
                søknad.omsøkteOpphold.map { VedtakUtenlandsopphold.SøktOpphold(it.land, it.fom, it.tom) }
            )

            is SøknadUtenlandsoppholdV0 -> VedtakUtenlandsopphold(typeBrev, søknad.mottattDato, emptyList())
            null -> VedtakUtenlandsopphold(typeBrev, null, emptyList())
        }
    }

    private fun utledBrevbehovForFørstegangsbehandling(
        behandling: Behandling,
        rettighetsperiode: Periode
    ): BrevBehov? {
        if (harNyArbeidsopptrapping(behandling)) {
            return VedtakArbeidsopptrapping11_23SjetteLedd
        }

        return when (resultatUtleder.utledResultatFørstegangsBehandling(behandling.id)) {
            Resultat.INNVILGELSE -> {
                val perioder = underveisRepository.hentHvisEksisterer(behandling.id)?.perioder.orEmpty()
                val harOrdinærAAP = perioder.any { it.rettighetsType == RettighetsType.BISTANDSBEHOV }
                val harUføretrygd = perioder.any { it.rettighetsType == RettighetsType.VURDERES_FOR_UFØRETRYGD }

                // Nytt brev takler at bruker kan ha en periode med ordinær aap før overgang jmf 11-18
                if (harUføretrygd && unleashGateway.isEnabled(BehandlingsflytFeature.OvergangUfoereBrevbygger)) {
                    brevBehovVurderesForUføretrygdV2(behandling, erRevurdering = false)
                } else if (harUføretrygd && !harOrdinærAAP) {
                    brevBehovVurderesForUføretrygd(behandling)
                } else {
                    brevBehovInnvilgelse(behandling)
                }
            }

            Resultat.AVSLAG -> brevBehovAvslag(behandling, rettighetsperiode)
            Resultat.TRUKKET, Resultat.AVBRUTT -> null
        }
    }

    private fun utledBrevbehovForRevurdering(behandling: Behandling, rettighetsperiode: Periode): BrevBehov? {
        val resultat = resultatUtleder.utledRevurderingResultat(behandling.id)
        if (resultat == Resultat.AVBRUTT) {
            return null
        }

        val automatiskUførevedtakVurdering =
            overgangUføreRepository.hentHvisEksisterer(behandling.id)?.vurderinger?.firstOrNull {
                it.brukerHarFåttVedtakOmUføretrygd in setOf(
                    UføreSøknadVedtakResultat.JA_INNVILGET_GRADERT,
                    UføreSøknadVedtakResultat.JA_INNVILGET_FULL
                ) && it.vurdertIBehandling == behandling.id
                        && it.erAutomatiskVurdert()
                        && behandling.årsakTilOpprettelse == ÅrsakTilOpprettelse.UFØRE_VEDTAK_HENDELSE
            }

        when (automatiskUførevedtakVurdering?.brukerHarFåttVedtakOmUføretrygd) {
            UføreSøknadVedtakResultat.JA_INNVILGET_GRADERT ->
                return Vedtak11_18OpphørDelvisUfør(automatiskUførevedtakVurdering.fom)

            UføreSøknadVedtakResultat.JA_INNVILGET_FULL ->
                return Vedtak11_18OpphørFullUfør(automatiskUførevedtakVurdering.fom)

            else -> {}
        }

        if (harNyArbeidsopptrapping(behandling)) {
            return VedtakArbeidsopptrapping11_23SjetteLedd
        }

        val vurderingsbehov = behandling.vurderingsbehov().map { it.type }.toSet()
        if (harBareVurderingsbehovUtenBrev(vurderingsbehov)) {
            return null
        }

        if (Vurderingsbehov.DØDSFALL_BRUKER in vurderingsbehov) {
            return brevBehovDødsfall(behandling)
        }

        if (vurderingsbehov == setOf(BARNETILLEGG_SATS_REGULERING)) {
            return BarnetilleggSatsRegulering
        }

        if (vurderingsbehov == setOf(UTVID_VEDTAKSLENGDE)) {
            return brevBehovUtvidVedtakslengde(behandling)
        }

        if (harNyRettighetstype(behandling, RettighetsType.VURDERES_FOR_UFØRETRYGD)) {
            return if (unleashGateway.isEnabled(BehandlingsflytFeature.OvergangUfoereBrevbygger)) {
                brevBehovVurderesForUføretrygdV2(behandling, erRevurdering = true)
            } else {
                brevBehovVurderesForUføretrygd(behandling)
            }
        }

        if (harNyRettighetstype(behandling, RettighetsType.ARBEIDSSØKER)) {
            return brevBehovArbeidssøker(behandling)
        }

        if (resultat == Resultat.INNVILGELSE) {
            return brevBehovInnvilgelse(behandling)
        }

        if (
            behandlingService.utledFaktiskBehandlingstype(behandling) == TypeBehandling.Førstegangsbehandling &&
            resultatUtleder.erRentAvslag(behandling)
        ) {
            val avslagsbrev = brevBehovAvslag(behandling, rettighetsperiode)
            if (avslagsbrev is AvslagBrev.AvslagSykdomsvilkåret) {
                return avslagsbrev
            }
        }

        if (
            behandling.årsakTilOpprettelse == ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE &&
            vurderingsbehov == setOf(Vurderingsbehov.VEDTAKSLENGDE_MANUELT)
        ) {
            // TODO: Avklar med fag hvilket brev som skal sendes når saksbehandler beholder sluttdatoen.
            //  Da er ingenting forlenget, men det sendes likevel et vanlig endringsbrev.
            brevBehovManuellForlengelseVedAnnenFullYtelse(behandling)?.let { return it }
        }

        return VedtakEndring
    }

    private fun utledBrevbehovForKlage(behandlingId: BehandlingId): BrevBehov? {
        return when (klageresultatUtleder.utledKlagebehandlingResultat(behandlingId)) {
            is Avslått -> KlageAvvist
            is Opprettholdes, is DelvisOmgjøres -> KlageOpprettholdelse(
                påklagetVedtaksdato = hentPåklagetVedtaksdato(behandlingId),
                klagedato = checkNotNull(
                    klagedokumentInformasjonUtleder.utledKravMottattDatoForKlageBehandling(behandlingId)
                ) {
                    "[Utviklerfeil] Mangler mottaksdato for klagen"
                },
                begrunnelseNavKontor = klageBehandlingNavKontorVurderingForBrevRepository
                    .hentHvisEksisterer(behandlingId)?.vurdering?.begrunnelse,
                begrunnelseNay = klageBehandlingNAYVurderingForBrevRepository
                    .hentHvisEksisterer(behandlingId)?.vurdering?.begrunnelse
            )

            else -> null
        }
    }

    private fun utledBrevbehovForAktivitetsplikt(behandlingId: BehandlingId): BrevBehov? {
        if (avbrytAktivitetspliktbehandlingService.behandlingErAvbrutt(behandlingId)) {
            return null
        }

        val grunnlag = aktivitetsplikt11_7Repository.hentHvisEksisterer(behandlingId)
        val vurderingForBehandling = grunnlag?.vurderinger?.firstOrNull { it.vurdertIBehandling == behandlingId }
            ?: error("Finner ingen vurdering av aktivitetsplikt 11-7 for denne behandlingen - kan ikke utlede brevtype")
        return if (vurderingForBehandling.erOppfylt) {
            VedtakEndring
        } else {
            VedtakAktivitetsplikt11_7
        }
    }

    private fun harNyArbeidsopptrapping(behandling: Behandling): Boolean {
        val harArbeidsopptrapping =
            arbeidsopptrappingRepository.hentHvisEksisterer(behandling.id).perioderMedArbeidsopptrapping().isNotEmpty()
        val harForrigeBehandlingArbeidsopptrapping = behandling.forrigeBehandlingId?.let {
            arbeidsopptrappingRepository.hentHvisEksisterer(it).perioderMedArbeidsopptrapping().isNotEmpty()
        } ?: false
        return harArbeidsopptrapping && !harForrigeBehandlingArbeidsopptrapping
    }

    private fun harNyRettighetstype(behandling: Behandling, rettighetstype: RettighetsType): Boolean {
        val forrigeBehandlingId = behandling.forrigeBehandlingId
        return harRettighetsType(behandling.id, rettighetstype) &&
                forrigeBehandlingId != null &&
                !harRettighetsType(forrigeBehandlingId, rettighetstype)
    }

    private fun harBareVurderingsbehovUtenBrev(vurderingsbehov: Set<Vurderingsbehov>): Boolean =
        setOf(
            FRITAK_MELDEPLIKT,
            MOTTATT_MELDEKORT,
            FASTSATT_PERIODE_PASSERT,
            MIGRER_RETTIGHETSPERIODE,
            EFFEKTUER_AKTIVITETSPLIKT,
            EFFEKTUER_AKTIVITETSPLIKT_11_9,
            G_REGULERING
        ).containsAll(vurderingsbehov)

    private fun hentPåklagetVedtaksdato(behandlingId: BehandlingId): LocalDate? {
        val vurdering = checkNotNull(
            påklagetBehandlingRepository.hentHvisEksisterer(behandlingId)?.vurdering
        ) {
            "[Utviklerfeil] Mangler vurdering av påklaget behandling"
        }

        return when (vurdering.påklagetVedtakType) {
            PåklagetVedtakType.KELVIN_BEHANDLING -> {
                val påklagetBehandlingId = checkNotNull(vurdering.påklagetBehandling) {
                    "[Utviklerfeil] Mangler referanse til påklaget Kelvin-behandling"
                }
                val påklagetBehandling = behandlingRepository.hent(påklagetBehandlingId)
                val vedtakstidspunkt = checkNotNull(vedtakService.vedtakstidspunkt(påklagetBehandling)) {
                    "[Utviklerfeil] Mangler vedtak for påklaget Kelvin-behandling"
                }
                vedtakstidspunkt.toLocalDate()
            }

            PåklagetVedtakType.TILBAKEKREVING -> {
                val referanse = checkNotNull(vurdering.påklagetTilbakekrevingsbehandling) {
                    "[Utviklerfeil] Mangler referanse til påklaget tilbakekrevingsbehandling"
                }
                tilbakekrevingRepository.hent(referanse).vedtaksdato
            }

            PåklagetVedtakType.ARENA_VEDTAK -> null
        }
    }

    private fun brevBehovUtvidVedtakslengde(behandling: Behandling): BrevBehov {
        val forrigeBehandlingId = checkNotNull(behandling.forrigeBehandlingId) {
            "UtvidelsesVedtak mangler forrigeBehandlingId for ${behandling.id}"
        }

        // Datoen utvidelsen gjelder fra
        val underveisGrunnlagVedForrigeBehandling = underveisRepository.hent(forrigeBehandlingId)
        val utvidetAapFomDato = underveisGrunnlagVedForrigeBehandling.sisteDagMedYtelse().plusDays(1)

        // Datoen utvidelsen gjelder til
        val underveisGrunnlag = underveisRepository.hent(behandling.id)
        val sisteDagMedYtelse = underveisGrunnlag.sisteDagMedYtelse()

        val avslagsårsaker = vedtakslengdeService.hentAvslagsårsakerVedStansEllerOpphør(
            behandlingId = behandling.id,
            stansEllerOpphørFom = sisteDagMedYtelse.plusDays(1)
        )
        val tilkjentYtelse = utledTilkjentYtelse(behandling.id, utvidetAapFomDato)
        if (avslagsårsaker.isNotEmpty()) {
            // Støtter kun en avslagsårsak i brev - henter ut høyest prioritert
            val prioritertAvslagsårsak = requireNotNull(prioriterAvslagsårsakUtvideVedtakslengde(avslagsårsaker)) {
                "Fant avslagsårsaker $avslagsårsaker for behandling ${behandling.id}, men ingen av dem er støttet for utvidelse under ett år"
            }

            log.info("Fant avslagsårsak $prioritertAvslagsårsak for brev i behandling ${behandling.id}")

            return UtvidVedtakslengde(
                utvidetAapFomDato = utvidetAapFomDato,
                sisteDagMedYtelse = sisteDagMedYtelse,
                vedtakslengdeTypeBrev = avslagsårsakTilTypeBrev(prioritertAvslagsårsak),
                tilkjentYtelse = tilkjentYtelse
            )
        }

        return UtvidVedtakslengde(
            utvidetAapFomDato = utvidetAapFomDato,
            sisteDagMedYtelse = sisteDagMedYtelse,
            vedtakslengdeTypeBrev = TypeBrev.VEDTAK_UTVID_VEDTAKSLENGDE,
            tilkjentYtelse = tilkjentYtelse
        )
    }

    private fun avslagsårsakTilTypeBrev(avslagsårsak: Avslagsårsak): TypeBrev = when (avslagsårsak) {
        Avslagsårsak.BRUKER_OVER_67 -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_4
        Avslagsårsak.IKKE_MEDLEM -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_MEDLEMSKAP
        Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_12
        Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_3
        Avslagsårsak.IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_26
        Avslagsårsak.ANNEN_FULL_YTELSE -> TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27
        else -> error("Uventet avslagsårsak for utvidelse under ett år: $avslagsårsak")
    }

    private fun prioriterAvslagsårsakUtvideVedtakslengde(avslagsårsaker: Set<Avslagsårsak>): Avslagsårsak? {
        val prioritertRekkefølge = listOf(
            Avslagsårsak.BRUKER_OVER_67,
            Avslagsårsak.IKKE_MEDLEM,
            Avslagsårsak.ORDINÆRKVOTE_BRUKT_OPP,
            Avslagsårsak.BRUDD_PÅ_OPPHOLDSKRAV_STANS,
            Avslagsårsak.IKKE_RETT_UNDER_STRAFFEGJENNOMFØRING,
            Avslagsårsak.ANNEN_FULL_YTELSE,
        )
        return prioritertRekkefølge.firstOrNull { it in avslagsårsaker }
    }

    private fun prioriterAvslagsårsakAvslagsBrevType(avslagsårsaker: Set<Avslagsårsak>): Avslagsårsak? {
        val prioritertRekkefølge = listOf(
            Avslagsårsak.BRUKER_UNDER_18,
            Avslagsårsak.IKKE_SYKDOM_AV_VISS_VARIGHET,
            Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE,
            Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE_VESENTLIGDEL,
            Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE,
        )
        return prioritertRekkefølge.firstOrNull { it in avslagsårsaker }
    }

    private fun brevBehovArbeidssøker(behandling: Behandling): Arbeidssøker {
        val underveisGrunnlag = underveisRepository.hent(behandling.id)
        val datoAvklartForJobbsøk = underveisGrunnlag.utledStartdatoForRettighet(RettighetsType.ARBEIDSSØKER)
        checkNotNull(datoAvklartForJobbsøk) {
            "Vedtak for behandling for arbeidssøker mangler datoAvklartForJobbsøk"
        }
        return Arbeidssøker(
            datoAvklartForJobbsøk = datoAvklartForJobbsøk,
            sisteDagMedYtelse = underveisGrunnlag.sisteDagMedYtelse(),
            tilkjentYtelse = utledTilkjentYtelse(behandling.id, datoAvklartForJobbsøk)
        )
    }

    private fun brevBehovInnvilgelse(behandling: Behandling): Innvilgelse {
        val vedtak = checkNotNull(vedtakRepository.hent(behandling.id)) {
            "Fant ikke vedtak for behandling med innvilgelse"
        }
        checkNotNull(vedtak.virkningstidspunkt) {
            "Vedtak for behandling med innvilgelse mangler virkningstidspunkt"
        }
        // TODO: hentGrunnlagBeregning og utledTilkjentYtelse kaller begge tilkjentYtelseRepository — slå sammen til én henting her
        val grunnlagBeregning = hentGrunnlagBeregning(behandling.id, vedtak.virkningstidspunkt)

        val tilkjentYtelse = utledTilkjentYtelse(behandling.id, vedtak.virkningstidspunkt)

        val sykdomsvurdering = hentSykdomsvurdering(behandling.id)

        val underveisGrunnlag = underveisRepository.hent(behandling.id)

        val samordning = hentForholdTilAndreYtelserForBrev(behandling.id, vedtak)
        val yrkesskader = yrkesskadeRepository.hentHvisEksisterer(behandling.id)

        val yrkesSkadeISøknadIkkeIRegister =
            yrkesskader != null && yrkesskader.oppgittYrkesskadeISøknad == true && !yrkesskader.yrkesskader.harYrkesskade()

        val yrkesskadeBeregning = utledYrkesskadeBeregning(behandling.id, yrkesskader)

        val foreldreAnsvarVurderinger = hentBarnVurderingPerioder(behandling.id)
        return Innvilgelse(
            virkningstidspunkt = vedtak.virkningstidspunkt,
            sisteDagMedYtelse = underveisGrunnlag.sisteDagMedYtelse(),
            grunnlagBeregning = grunnlagBeregning,
            tilkjentYtelse = tilkjentYtelse,
            sykdomsvurdering = sykdomsvurdering,
            forholdTilAndreYtelser = samordning,
            yrkesskadeBeregning = yrkesskadeBeregning,
            yrkesSkadeISøknadIkkeIRegister = yrkesSkadeISøknadIkkeIRegister,
            foreldreansvarVurderinger = foreldreAnsvarVurderinger,
            meldepliktGrunnlag = hentMeldepliktVurderingPerioder(behandling.id),
        )
    }

    private fun hentAvslagsårsaker(behandlingId: BehandlingId, vedtaksdato: LocalDate): Set<Avslagsårsak> {
        val sykdomstidslinje = sykdomRepository.hentHvisEksisterer(behandlingId)
            ?.somSykdomsvurderingstidslinje()
            .orEmpty()

        // Denne snedige logikken sjekker på om §11_5 ikke er oppfylt på bakgrunn av spørsmålene svart på i sykdomsvilkåret,
        // ikke hva som er utledet i SykdomsvilkårUtenVissVarighet.kt, hvor den også sjekker på bistandsbehovet.
        return vilkårsresultatRepository.hent(behandlingId)
            .alle()
            .flatMap { vilkår ->
                Tidslinje.map2(
                    vilkår.tidslinje(),
                    sykdomstidslinje
                ) { vilkårsvurdering, sykdomsvurdering ->
                    val avslagsårsak = vilkårsvurdering?.avslagsårsak
                    val erFallbackFraBistandsvilkåret =
                        vilkår.type == Vilkårtype.SYKDOMSVILKÅRET &&
                                avslagsårsak == Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE &&
                                sykdomsvurdering?.erOppfyltOrdinærMedUtlededeFelter() == true

                    if (erFallbackFraBistandsvilkåret) null else avslagsårsak
                }.segmenter().filter { it.periode.inneholder(vedtaksdato) }.mapNotNull { it.verdi }
            }
            .toSet()
    }

    private fun brevBehovAvslag(behandling: Behandling, rettighetsperiode: Periode): AvslagBrev {
        val sykdomsvurdering = hentSykdomsvurdering(behandling.id)
        val vedtaksdato = checkNotNull(vedtakRepository.hent(behandling.id)?.vedtakstidspunkt) {
            "Mangler vedtakstidspunkt for behandling ${behandling.id}"
        }.toLocalDate()
        val alleAvslagsårsaker = hentAvslagsårsaker(behandling.id, vedtaksdato)
        val avslagsårsak = prioriterAvslagsårsakAvslagsBrevType(alleAvslagsårsaker)

        log.info(
            "Brevvalg avslagsårsak: alleAvslagsårsaker={}, prioritertAvslagsårsak={}",
            alleAvslagsårsaker,
            avslagsårsak
        )
        if (avslagsårsak != null && !sykdomsvurdering.isNullOrBlank()) {
            val sykdomGrunnlag = sykdomRepository.hent(behandling.id)

            val erAvslag11_5 = avslagsårsak in setOf(
                Avslagsårsak.IKKE_SYKDOM_AV_VISS_VARIGHET,
                Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE,
                Avslagsårsak.IKKE_SYKDOM_SKADE_LYTE_VESENTLIGDEL,
                Avslagsårsak.IKKE_NOK_REDUSERT_ARBEIDSEVNE
            )

            if (erAvslag11_5 && sykdomGrunnlag.avslagSykdomForHelePerioden(rettighetsperiode)) {
                return AvslagBrev.AvslagSykdomsvilkåret(
                    sykdomsvurdering = sykdomsvurdering,
                    yrkesSkadeISøknadIkkeIRegister = hentYrkesskadeISøknadIkkeIRegister(behandling.id)
                )
            }
        }
        return AvslagBrev.Avslag(
            sykdomsvurdering = sykdomsvurdering, avslagsårsak = avslagsårsak,
            avslagsårsaker = alleAvslagsårsaker
        )
    }

    private fun hentYrkesskadeISøknadIkkeIRegister(behandlingId: BehandlingId): Boolean {
        val yrkesskader = yrkesskadeRepository.hentHvisEksisterer(behandlingId)

        return yrkesskader?.oppgittYrkesskadeISøknad == true && !yrkesskader.yrkesskader.harYrkesskade()
    }

    private fun brevBehovDødsfall(behandling: Behandling): BrevBehov {
        val dødsdato = personOpplysningRepository
            .hentBrukerPersonOpplysningHvisEksisterer(behandling.id)
            ?.dødsdato
            ?: return VedtakEndring

        val ident = sakRepository.hent(behandling.sakId).person.aktivIdent()
        val personinfo = personinfoBulkGateway.hentPersoninfoForIdenter(listOf(ident)).singleOrNull()
            ?: error("Mangler personinfo for ident i behandling ${behandling.id}")

        return VedtakEndringDødsfall(dødsdato.toLocalDate(), personinfo.fulltNavn())
    }

    private fun brevBehovVurderesForUføretrygd(behandling: Behandling): VurderesForUføretrygd {
        // Sender per nå ikke med dato som betyr at beregningsgrunnlag (beløp) blir null
        val grunnlagBeregning = hentGrunnlagBeregning(behandling.id, null)
        val kravdatoUføretrygd = overgangUføreRepository.hentHvisEksisterer(behandling.id)?.kravdatoUføretrygd()
        checkNotNull(kravdatoUføretrygd) {
            "Vedtak vurdert for uføretrygd mangler kravdato"
        }
        val tilkjentYtelse = utledTilkjentYtelse(behandling.id, kravdatoUføretrygd)
        val underveisGrunnlag = underveisRepository.hent(behandling.id)
        val innvilgedePerioder = underveisGrunnlag.perioder.filter { it.utfall == Utfall.OPPFYLT }
        return VurderesForUføretrygd(
            kravdatoUføretrygd = kravdatoUføretrygd,
            sisteDagMedYtelse = underveisGrunnlag.sisteDagMedYtelse(),
            grunnlagBeregning = grunnlagBeregning,
            tilkjentYtelse = tilkjentYtelse,
            harPeriodeMed11_6 = innvilgedePerioder.any { it.rettighetsType == RettighetsType.BISTANDSBEHOV },
            harPeriodeMed11_18 = innvilgedePerioder.any { it.rettighetsType == RettighetsType.VURDERES_FOR_UFØRETRYGD },
            erFørstegangsbehandling = behandling.typeBehandling() == TypeBehandling.Førstegangsbehandling
        )
    }

    private fun brevBehovVurderesForUføretrygdV2(
        behandling: Behandling,
        erRevurdering: Boolean
    ): VurderesForUføretrygdV2 {
        val overgangUføreGrunnlag = overgangUføreRepository.hentHvisEksisterer(behandling.id)
        checkNotNull(overgangUføreGrunnlag) {
            "Vedtak vurdert for uføretrygd mangler grunnlag"
        }

        val kravdatoUføretrygd = overgangUføreGrunnlag.kravdatoUføretrygd()
        val innvilgedePerioder = underveisRepository.hent(behandling.id)
            .perioder
            .filter { it.utfall == Utfall.OPPFYLT }
        val perioderMed11_18 = innvilgedePerioder
            .filter { it.rettighetsType == RettighetsType.VURDERES_FOR_UFØRETRYGD }
        val maksDatoOvergangUføre = perioderMed11_18.maxOfOrNull { it.periode.tom }
        checkNotNull(kravdatoUføretrygd) {
            "Vedtak godkjent etter 11-18 mangler kravdato"
        }
        checkNotNull(maksDatoOvergangUføre) {
            "Vedtak godkjent etter 11-18 mangler maksdato"
        }

        val innvilgelse = brevBehovInnvilgelse(behandling)

        return VurderesForUføretrygdV2(
            uføreVurdering = UføreVurdering(
                kravdatoUføretrygd = kravdatoUføretrygd,
                sisteDagMedYtelse = maksDatoOvergangUføre
            ),
            ordinærAAP = when (erRevurdering || !harRettighetsType(behandling.id, RettighetsType.BISTANDSBEHOV)) {
                true -> null
                false -> OrdinærInnvilgelse(
                    virkningstidspunkt = innvilgelse.virkningstidspunkt,
                    sisteDagMedYtelse = innvilgelse.sisteDagMedYtelse,
                    grunnlagBeregning = innvilgelse.grunnlagBeregning,
                    tilkjentYtelse = innvilgelse.tilkjentYtelse,
                    sykdomsvurdering = innvilgelse.sykdomsvurdering,
                    forholdTilAndreYtelser = innvilgelse.forholdTilAndreYtelser,
                    yrkesskadeBeregning = innvilgelse.yrkesskadeBeregning,
                    foreldreansvarVurderinger = innvilgelse.foreldreansvarVurderinger,
                    meldepliktGrunnlag = innvilgelse.meldepliktGrunnlag,
                    yrkesSkadeISøknadIkkeIRegister = innvilgelse.yrkesSkadeISøknadIkkeIRegister
                )
            },
            harPeriodeMed11_6 = innvilgedePerioder.any {
                it.rettighetsType == RettighetsType.BISTANDSBEHOV
            },
            harPeriodeMed11_18 = perioderMed11_18.isNotEmpty(),
            erFørstegangsbehandling = !erRevurdering
        )
    }

    private fun brevBehovManuellForlengelseVedAnnenFullYtelse(
        behandling: Behandling
    ): UtvidVedtakslengde? {
        val forrigeBehandlingId = behandling.forrigeBehandlingId ?: return null

        fun innvilgedePerioder(behandlingId: BehandlingId) =
            underveisRepository.hent(behandlingId).somTidslinje()
                .filter { it.verdi.utfall == Utfall.OPPFYLT }
                .map {  it.rettighetsType }
                .komprimer()
                .segmenter()
                .map { it.periode to it.verdi }

        val forrigePerioder = innvilgedePerioder(forrigeBehandlingId)
        val nyePerioder = innvilgedePerioder(behandling.id)
        val (forrigeSistePeriode, forrigeRettighetstype) = forrigePerioder.lastOrNull() ?: return null
        val (nySistePeriode, nyRettighetstype) = nyePerioder.lastOrNull() ?: return null

        if (
            forrigeRettighetstype != RettighetsType.BISTANDSBEHOV ||
            nyRettighetstype != forrigeRettighetstype ||
            nySistePeriode.fom != forrigeSistePeriode.fom ||
            nySistePeriode.tom <= forrigeSistePeriode.tom ||
            nyePerioder.dropLast(1) != forrigePerioder.dropLast(1)
        ) {
            return null
        }

        val avslagsårsaker = vedtakslengdeService.hentAvslagsårsakerVedStansEllerOpphør(
            behandlingId = behandling.id,
            stansEllerOpphørFom = nySistePeriode.tom.plusDays(1)
        )
        if (avslagsårsaker != setOf(Avslagsårsak.ANNEN_FULL_YTELSE)) {
            return null
        }

        val utvidetAapFomDato = forrigeSistePeriode.tom.plusDays(1)
        return UtvidVedtakslengde(
            utvidetAapFomDato = utvidetAapFomDato,
            sisteDagMedYtelse = nySistePeriode.tom,
            vedtakslengdeTypeBrev = TypeBrev.VEDTAK_FORLENGELSE_UNDER_ETT_ÅR_11_27,
            tilkjentYtelse = utledTilkjentYtelse(behandling.id, utvidetAapFomDato)
        )
    }

    private fun hentGrunnlagBeregning(
        behandlingId: BehandlingId,
        dato: LocalDate?
    ): GrunnlagBeregning {
        val grunnlag = beregningsgrunnlagRepository.hentHvisEksisterer(behandlingId)
        val beregningsgrunnlag =
            if (grunnlag != null && dato != null) beregnBeregningsgrunnlagBeløp(grunnlag, dato) else null
        val beregningstidspunktVurdering =
            beregningVurderingRepository.hentHvisEksisterer(behandlingId)?.tidspunktVurdering
        // TODO: tilkjentYtelseRepository kalles også i utledTilkjentYtelse — trekk hentingen opp til kallstedet og send ned til begge
        val minstesats = if (Miljø.erDev()) dato?.let {
            tilkjentYtelseRepository.hentHvisEksisterer(behandlingId)?.segment(it)?.verdi?.minsteSats
        } else null

        return when (grunnlag) {
            is Grunnlag11_19 -> {
                utledGrunnlagBeregning11_9(grunnlag, beregningstidspunktVurdering, beregningsgrunnlag, minstesats)
            }

            is GrunnlagUføre -> {
                utledGrunnlagBeregningUføre(grunnlag, beregningstidspunktVurdering, beregningsgrunnlag, minstesats)
            }

            is GrunnlagYrkesskade -> {
                when (val underliggende = grunnlag.underliggende()) {
                    is Grunnlag11_19 -> {
                        utledGrunnlagBeregning11_9(
                            underliggende,
                            beregningstidspunktVurdering,
                            beregningsgrunnlag,
                            minstesats
                        )
                    }

                    is GrunnlagUføre -> {
                        utledGrunnlagBeregningUføre(
                            underliggende,
                            beregningstidspunktVurdering,
                            beregningsgrunnlag,
                            minstesats
                        )
                    }

                    is GrunnlagYrkesskade -> throw IllegalStateException("GrunnlagYrkesskade kan ikke ha grunnlag som også er GrunnlagYrkesskade")
                }
            }

            null -> GrunnlagBeregning(null, emptyList(), null)
        }
    }

    private fun utledYrkesskadeBeregning(
        behandlingId: BehandlingId,
        yrkesSkadeGrunnlag: YrkesskadeGrunnlag?
    ): YrkesskadeBeregningBrev? {
        val sykdomGrunnlag = sykdomRepository.hentHvisEksisterer(behandlingId)
        val yrkesSkaderMedManuelledatoer = sykdomGrunnlag?.yrkesskadevurdering?.relevanteSaker ?: emptyList()

        val yrkesSkaderFraEksterntRegister = yrkesSkadeGrunnlag?.yrkesskader?.yrkesskader ?: emptyList()
        val andelAvNedsettelsen = sykdomGrunnlag?.yrkesskadevurdering?.andelAvNedsettelsen?.prosentverdi()

        val beregning =
            beregningVurderingRepository.hentHvisEksisterer(behandlingId)?.yrkesskadeBeløpVurdering

        if ((yrkesSkadeGrunnlag == null && sykdomGrunnlag?.yrkesskadevurdering == null)
            || sykdomGrunnlag?.yrkesskadevurdering?.andelAvNedsettelsen == `0_PROSENT`
            || sykdomGrunnlag?.yrkesskadevurdering?.andelAvNedsettelsen == null
        ) return null

        val matchedeSkader = yrkesSkaderFraEksterntRegister.map { ys ->
            val internsak = yrkesSkaderMedManuelledatoer.firstOrNull { it.referanse == ys.ref }
            val relevant = sykdomGrunnlag.yrkesskadevurdering.relevanteSaker.any { it.referanse == ys.ref }
            val skadedato = ys.skadedato
                ?: internsak?.manuellYrkesskadeDato
            val inntekt = beregning?.vurderinger?.firstOrNull { it.referanse == ys.ref }?.antattÅrligInntekt
            YrkesskadeBeregningBrev.Yrkesskade(
                yrkesskadedato = skadedato,
                arbeidsinntektPaaSkadetidspunktet = inntekt?.verdi,
                relevantForArbeidsevne = relevant,
                diagnose = ys.diagnose,
            )
        }

        return YrkesskadeBeregningBrev(
            yrkesskader = matchedeSkader,
            andelAvNedsettelseSomSkyldesYrkesskade = andelAvNedsettelsen
        )

    }

    private fun hentSykdomsvurdering(behandlingId: BehandlingId): String? {
        val grunnlag = sykdomsvurderingForBrevRepository.hent(behandlingId)
        return grunnlag?.vurdering
    }

    private fun utledGrunnlagBeregning11_9(
        grunnlag: Grunnlag11_19,
        beregningstidspunktVurdering: BeregningstidspunktVurdering?,
        beregningsgrunnlag: Beløp?,
        minstesats: Minstesats?,
    ): GrunnlagBeregning {
        val beregningstidspunkt = beregningstidspunktVurdering?.nedsattArbeidsevneEllerStudieevneDato
        val inntekter = grunnlag.inntekter().grunnlagInntektTilInntektPerÅr()
        return GrunnlagBeregning(
            beregningstidspunkt = beregningstidspunkt,
            inntekterPerÅr = inntekter,
            beregningsgrunnlag = beregningsgrunnlag,
            beregningsutfallKategori = if (Miljø.erDev()) utledBeregningsutfallKategori(grunnlag, minstesats) else null,
            årsakBeregningstidspunkt = beregningstidspunktVurdering?.årsak,
            årsakYtterligereNedsattTidspunkt = beregningstidspunktVurdering?.ytterligereNedsattÅrsak,
        )
    }

    private fun utledGrunnlagBeregningUføre(
        grunnlag: GrunnlagUføre,
        beregningstidspunktVurdering: BeregningstidspunktVurdering?,
        beregningsgrunnlag: Beløp?,
        minstesats: Minstesats?,
    ): GrunnlagBeregning {
        val beregningstidspunkt = utledBeregningstidspunktUføre(grunnlag, beregningstidspunktVurdering)
        val inntekter = utledInntekterPerÅrUføre(grunnlag)
        val vinnende = when (grunnlag.type()) {
            GrunnlagUføre.Type.STANDARD -> grunnlag.underliggende()
            GrunnlagUføre.Type.YTTERLIGERE_NEDSATT -> grunnlag.underliggendeYtterligereNedsatt()
        }
        return GrunnlagBeregning(
            beregningstidspunkt = beregningstidspunkt,
            inntekterPerÅr = inntekter,
            beregningsgrunnlag = beregningsgrunnlag,
            beregningsutfallKategori = if (Miljø.erDev()) utledBeregningsutfallKategori(vinnende, minstesats) else null,
            årsakBeregningstidspunkt = beregningstidspunktVurdering?.årsak,
            årsakYtterligereNedsattTidspunkt = beregningstidspunktVurdering?.ytterligereNedsattÅrsak,
        )
    }

    private fun utledBeregningsutfallKategori(
        grunnlag: Grunnlag11_19,
        minstesats: Minstesats?,
    ): GrunnlagBeregning.BeregningsutfallKategori {
        return when (minstesats) {
            Minstesats.MINSTESATS_OVER_25 -> GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_OVER_25
            Minstesats.MINSTESATS_UNDER_25 -> GrunnlagBeregning.BeregningsutfallKategori.MINSTESATS_UNDER_25
            else -> when {
                grunnlag.erGjennomsnitt() -> GrunnlagBeregning.BeregningsutfallKategori.GJENNOMSNITT
                grunnlag.inntekter().first().er6GBegrenset -> GrunnlagBeregning.BeregningsutfallKategori.INNTEKT_OVER_6G
                else -> GrunnlagBeregning.BeregningsutfallKategori.SISTE_AAR
            }
        }
    }

    private fun utledTilkjentYtelse(behandlingId: BehandlingId, oppslagsDato: LocalDate): TilkjentYtelse? {
        /**
         * Henter data basert på virkningstidspunkt.
         */

        val tilkjentYtelseTidslinje =
            tilkjentYtelseRepository.hentHvisEksisterer(behandlingId) ?: return null
        val underveidGrunnlag = underveisRepository.hent(behandlingId)
        val underveisTidslinje = Tidslinje(underveidGrunnlag.perioder.map { Segment(it.periode, it) })

        // Minste årlige ytelse beløp utledes her fra Grunnbeløp's tilTidslinje() og ikke tilTidslinjeGjennomsnitt().
        // Det gir identisk beløp som nav.no/aap/kalkulator og benytter Grunnbeløp.beløp og ikke Grunnbeløp.gjennomsnittBeløp
        val minsteÅrligYtelseBeløpTidslinje =
            MINSTE_ÅRLIG_YTELSE_TIDSLINJE.innerJoin(Grunnbeløp.tilTidslinje()) { _, minsteÅrligeYtelse, grunnbeløp ->
                minsteÅrligeYtelse.multiplisert(grunnbeløp)
            }

        return tilkjentYtelseTidslinje.innerJoin(underveisTidslinje) { _, tilkjent, underveisperiode ->
            Pair(tilkjent, underveisperiode)
        }.innerJoin(minsteÅrligYtelseBeløpTidslinje) { _, (tilkjent, underveisperiode), minsteÅrligYtelse ->

            /**
             * Gradering tar høyde for fastsatt arbeidsevne, men ikke timer arbeidet (derfor benyttes ikke
             * [no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Tilkjent.graderingGrunnlag.arbeidGradering]).
             * Inkluderer ikke barnetillegg slik som
             * [no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.Tilkjent.redusertDagsats] siden barnetillegg skilles ut
             * i brevet.
             */
            val gradering = Prosent.`100_PROSENT`
                .minus(tilkjent.graderingGrunnlag.samordningGradering)
                .minus(tilkjent.graderingGrunnlag.institusjonGradering)
                .minus(tilkjent.graderingGrunnlag.samordningUføregradering)
                .minus(tilkjent.graderingGrunnlag.samordningArbeidsgiverGradering)
                .minus(underveisperiode.arbeidsgradering.fastsattArbeidsevne)

            /**
             * Dagsats kan variere basert på minste årlig ytelse, alder og grunnbeløp.
             */
            val gradertDagsats =
                Beløp(tilkjent.dagsats.multiplisert(gradering).verdi().setScale(0, RoundingMode.HALF_UP))
            val gradertBarnetillegg =
                Beløp(tilkjent.barnetillegg.multiplisert(gradering).verdi().setScale(0, RoundingMode.HALF_UP))
            val gradertDagsatsInkludertBarnetillegg =
                BeregnTilkjentYtelse.redusertDagsats(
                    dagsats = tilkjent.dagsats,
                    barnetillegg = tilkjent.barnetillegg,
                    barnepensjonDagsats = Beløp(0),
                    gradering = gradering,
                )

            TilkjentYtelse(
                dagsats = tilkjent.dagsats,
                gradertDagsats = gradertDagsats,
                barnetillegg = tilkjent.barnetillegg,
                gradertBarnetillegg = gradertBarnetillegg,
                gradertDagsatsInkludertBarnetillegg = gradertDagsatsInkludertBarnetillegg,
                antallBarn = tilkjent.antallBarn,
                barnetilleggsats = tilkjent.barnetilleggsats,
                minsteÅrligYtelse = minsteÅrligYtelse,
                minsteÅrligYtelseUnder25 = Beløp(minsteÅrligYtelse.toTredjedeler()),
                årligYtelse = tilkjent.dagsats.multiplisert(ANTALL_ÅRLIGE_ARBEIDSDAGER),
                kravdatoUføretrygd = null
            )
        }.segment(oppslagsDato)?.verdi
    }

    private fun utledBeregningstidspunktUføre(
        grunnlag: GrunnlagUføre,
        beregningstidspunktVurdering: BeregningstidspunktVurdering?
    ): LocalDate? {
        return when (grunnlag.type()) {
            GrunnlagUføre.Type.STANDARD -> beregningstidspunktVurdering?.nedsattArbeidsevneEllerStudieevneDato
            GrunnlagUføre.Type.YTTERLIGERE_NEDSATT -> beregningstidspunktVurdering?.ytterligereNedsattArbeidsevneDato
        }
    }

    private fun utledInntekterPerÅrUføre(grunnlag: GrunnlagUføre): List<InntektPerÅr> {
        return when (grunnlag.type()) {
            GrunnlagUføre.Type.STANDARD -> grunnlag.underliggende().inntekter().grunnlagInntektTilInntektPerÅr()
            GrunnlagUføre.Type.YTTERLIGERE_NEDSATT -> grunnlag.uføreInntekterFraForegåendeÅr()
                .uføreInntektTilInntektPerÅr()
        }
    }

    private fun List<GrunnlagInntekt>.grunnlagInntektTilInntektPerÅr(): List<InntektPerÅr> {
        return this.map { InntektPerÅr(it.år, it.inntektIKroner.verdi()) }
    }

    private fun List<UføreInntekt>.uføreInntektTilInntektPerÅr(): List<InntektPerÅr> {
        return this.map { InntektPerÅr(it.år, it.inntektIKroner.verdi()) }
    }

    private fun beregnBeregningsgrunnlagBeløp(grunnlag: Beregningsgrunnlag, dato: LocalDate): Beløp {
        val grunnlaget = grunnlag.grunnlaget()
        val grunnlagetBeløp = grunnlaget.multiplisert(Grunnbeløp.finnGrunnbeløp(dato))
        return Beløp(grunnlagetBeløp.verdi.setScale(0, RoundingMode.HALF_UP))
    }

    private fun harRettighetsType(behandlingId: BehandlingId, rettighetsType: RettighetsType): Boolean {
        return underveisRepository.hentHvisEksisterer(behandlingId)
            ?.perioder
            .orEmpty()
            .any { it.rettighetsType == rettighetsType }
    }

    fun hentForholdTilAndreYtelserForBrev(behandlingId: BehandlingId, vedtak: Vedtak): ForholdTilAndreYtelser? {
        val samordningAndreYtelser = hentSamordningAndreYtelser(behandlingId)
        val samordningUføre = hentSisteSamordningUføre(behandlingId)
        val reduksjonArbeidsgiver = hentReduksjonArbeidsgiver(behandlingId)
        val refusjonskravTjenestepensjon = hentRefusjonskravTjenestepensjon(behandlingId, vedtak)
        val refusjonskravNavKontor = hentRefusjonskravNavKontor(behandlingId, vedtak)
        val sykestipend = hentSykestipend(behandlingId)
        val samordningBarnepensjon = hentSamordningBarnepensjon(behandlingId)
        val fradragAndreYtelser = hentFradragAndreYtelser(behandlingId)

        val harForholdTilAndreYtelser =
            samordningAndreYtelser.isNotEmpty() ||
                    samordningUføre != null ||
                    reduksjonArbeidsgiver.isNotEmpty() ||
                    refusjonskravTjenestepensjon != null ||
                    refusjonskravNavKontor != null ||
                    sykestipend.isNotEmpty() ||
                    samordningBarnepensjon.isNotEmpty() ||
                    fradragAndreYtelser.isNotEmpty()

        if (!harForholdTilAndreYtelser) return null

        return ForholdTilAndreYtelser(
            samordningAndreYtelser = samordningAndreYtelser,
            samordningUføre = listOfNotNull(samordningUføre),
            reduksjonArbeidsgiver = reduksjonArbeidsgiver,
            refusjonskravTjenestepensjon = refusjonskravTjenestepensjon,
            refusjonskravNavKontor = refusjonskravNavKontor,
            sykestipend = sykestipend,
            samordningBarnepensjon = samordningBarnepensjon,
            fradragAndreYtelser = fradragAndreYtelser,
        )
    }

    fun hentBarnVurderingPerioder(behandlingId: BehandlingId): List<VurderingAvForeldreAnsvar> {
        return barnRepository.hentVurderteBarnHvisEksisterer(behandlingId)
            ?.barn
            ?.flatMap { it.vurderinger }
            .orEmpty()
    }

    fun hentMeldepliktVurderingPerioder(behandlingId: BehandlingId): MeldepliktGrunnlag? {
        return meldepliktRepository.hentHvisEksisterer(behandlingId)
    }

    private fun hentSamordningAndreYtelser(behandlingId: BehandlingId): List<SamordningYtelse> {
        return samordningVurderingRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurderinger.flatMap { vurdering ->
                vurdering.vurderingPerioder.map { periode ->
                    SamordningYtelse(
                        ytelseNavn = vurdering.ytelseType.name,
                        fraOgMed = periode.periode.fom,
                        tilOgMed = periode.periode.tom,
                        gradering = periode.gradering?.prosentverdi() ?: 0,
                    )
                }
            }
        } ?: emptyList()
    }

    private fun hentSisteSamordningUføre(behandlingId: BehandlingId): SamordningUføre? {
        return samordningUføreRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurdering.vurderingPerioder
                .maxByOrNull { it.virkningstidspunkt }
                ?.let { periode ->
                    SamordningUføre(
                        virkningstidspunkt = periode.virkningstidspunkt,
                        uføregradProsent = periode.uføregradTilSamordning.prosentverdi(),
                    )
                }
        }
    }

    private fun hentReduksjonArbeidsgiver(behandlingId: BehandlingId): List<ReduksjonArbeidsgiver> {
        return samordningArbeidsgiverRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurdering.perioder.map { periode ->
                ReduksjonArbeidsgiver(
                    fraOgMed = periode.fom,
                    tilOgMed = periode.tom,
                )
            }
        } ?: emptyList()
    }

    private fun hentRefusjonskravTjenestepensjon(
        behandlingId: BehandlingId,
        vedtak: Vedtak,
    ): RefusjonskravTjenestepensjon? {
        val underveis = checkNotNull(underveisRepository.hentHvisEksisterer(behandlingId)) {
            "Vedtak mangler underveis"
        }
        val tpPerioder = tjenestePensjonRepository.hentHvisEksisterer(behandlingId)
            .orEmpty()
            .flatMap { forhold ->
                forhold.ytelser.map { ytelse ->
                    Periode(ytelse.ytelseIverksattFom, ytelse.ytelseIverksattTom ?: Tid.MAKS)
                }
            }

        val harOverlappMedInnvilgetAAP = tpPerioder.any { tpPeriode ->
            underveis.perioder.any {
                it.utfall == Utfall.OPPFYLT && it.periode.overlapper(tpPeriode)
            }
        }

        if (Miljø.erDev()) {

            log.info(
                "TP-overlapp for behandling {}: harOverlapp={}, underveisperioder={}, tpPerioder={}",
                behandlingId,
                harOverlappMedInnvilgetAAP,
                underveis.perioder.map { "${it.periode}: ${it.utfall}" },
                tpPerioder,
            )
        }
        if (!harOverlappMedInnvilgetAAP) return null

        val vurdering = tjenestepensjonRefusjonsKravVurderingRepository.hentHvisEksisterer(behandlingId)
        if (vurdering?.harKrav != true) {
            return RefusjonskravTjenestepensjon(
                skalEtterbetalingHoldesIgjen = false,
                fraOgMed = null,
                tilOgMed = null,
            )
        }

        val fraOgMed = checkNotNull(vedtak.virkningstidspunkt) {
            "Vedtak mangler virkningstidspunkt"
        }
        val tilOgMed =
            vedtak.vedtakstidspunkt.toLocalDate().minusDays(1).coerceAtLeast(fraOgMed)
                .coerceAtMost(underveis.sisteDagMedYtelse())

        return RefusjonskravTjenestepensjon(
            skalEtterbetalingHoldesIgjen = true,
            fraOgMed = fraOgMed,
            tilOgMed = tilOgMed,
        )
    }

    private fun hentRefusjonskravNavKontor(
        behandlingId: BehandlingId,
        vedtak: Vedtak,
    ): RefusjonskravNavKontor? {
        val harRefusjonskrav = refusjonkravRepository
            .hentHvisEksisterer(behandlingId)
            .orEmpty()
            .any { it.harKrav }

        if (!harRefusjonskrav) return null

        val virkningstidspunkt = checkNotNull(vedtak.virkningstidspunkt) {
            "Vedtak mangler virkningstidspunkt"
        }
        val vedtaksdato = vedtak.vedtakstidspunkt.toLocalDate()
        log.info("Logger refusjonskrav: Vedtaksdato: $vedtaksdato, virkningstidspunkt: $virkningstidspunkt")
        if (!virkningstidspunkt.isBefore(vedtaksdato)) return null

        return RefusjonskravNavKontor(
            fraOgMed = virkningstidspunkt,
            tilOgMed = vedtaksdato.minusDays(1),
        )
    }

    private fun hentSykestipend(behandlingId: BehandlingId): List<Sykestipend> {
        return sykestipendRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurdering.perioder.map { periode ->
                Sykestipend(
                    fraOgMed = periode.fom,
                    tilOgMed = periode.tom,
                )
            }
        } ?: emptyList()
    }

    private fun hentSamordningBarnepensjon(behandlingId: BehandlingId): List<SamordningBarnepensjon> {
        return barnepensjonRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurdering.perioder.map { periode ->
                SamordningBarnepensjon(
                    fraOgMed = periode.fom.atDay(1),
                    tilOgMed = periode.tom?.atEndOfMonth(),
                    månedsats = periode.månedsats.verdi,
                )
            }
        } ?: emptyList()
    }

    private fun hentFradragAndreYtelser(behandlingId: BehandlingId): List<FradragYtelse> {
        return samordningAndreStatligeYtelserRepository.hentHvisEksisterer(behandlingId)?.let { grunnlag ->
            grunnlag.vurdering.vurderingPerioder.map { periode ->
                FradragYtelse(
                    ytelseNavn = periode.ytelse.name,
                    fraOgMed = periode.periode.fom,
                    tilOgMed = periode.periode.tom,
                )
            }
        } ?: emptyList()
    }
}
