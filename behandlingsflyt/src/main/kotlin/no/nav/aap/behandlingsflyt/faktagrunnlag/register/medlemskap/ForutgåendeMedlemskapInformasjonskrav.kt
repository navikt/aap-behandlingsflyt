package no.nav.aap.behandlingsflyt.faktagrunnlag.register.medlemskap

import no.nav.aap.behandlingsflyt.behandling.lovvalg.ArbeidINorgeGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.EnhetGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.ForutgåendeMedlemskapRegisterGrunnlag
import no.nav.aap.behandlingsflyt.behandling.lovvalg.InntekterForKrav
import no.nav.aap.behandlingsflyt.behandling.lovvalg.InntekterINorgeRegisterGrunnlag
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.informasjonskravExecutor
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.IKKE_ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravInput
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravNavn
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravOppdatert
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravRegisterdata
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskravkonstruktør
import no.nav.aap.behandlingsflyt.faktagrunnlag.ikkeKjørtSisteKalenderdagForBehandling
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aaregisteret.ArbeidsforholdGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aaregisteret.ArbeidsforholdRequest
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.ArbeidsInntektMåned
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.InntektkomponentenGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.tilDomene
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.ereg.EnhetsregisteretGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.ereg.Organisasjonsnummer
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.behandlingsflyt.utils.withMdc
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.CompletableFuture

class ForutgåendeMedlemskapInformasjonskrav private constructor(
    private val sakService: SakService,
    private val medlemskapUnntakForutgåendeRepository: MedlemskapUnntakForutgåendeRepository,
    private val grunnlagRepository: ForutgåendeMedlemskapRepository,
    private val tidligereVurderinger: TidligereVurderinger,
    private val medlemskapGateway: MedlemskapGateway,
    private val arbeidsforholdGateway: ArbeidsforholdGateway,
    private val inntektkomponentenGateway: InntektkomponentenGateway,
    private val enhetsregisteretGateway: EnhetsregisteretGateway,
    private val unleashGateway: UnleashGateway,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
    private val kravRepository: KravRepository,
) : Informasjonskrav<ForutgåendeMedlemskapInformasjonskrav.MedlemsskapInput, ForutgåendeMedlemskapInformasjonskrav.MedlemsskapReggisterdata> {

    override val navn = Companion.navn

    override fun erRelevant(
        kontekst: FlytKontekstMedPerioder,
        steg: StegType,
        oppdatert: InformasjonskravOppdatert?
    ): Boolean {
        val fellesRegler = kontekst.erFørstegangsbehandlingEllerRevurdering()
                && !tidligereVurderinger.girAvslagEllerIngenBehandlingsgrunnlag(kontekst, steg)

        if (fellesRegler && unleashGateway.isEnabled(BehandlingsflytFeature.IkkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag) && oppdatert != null) {
            return false
        }

        return fellesRegler
                && (oppdatert.ikkeKjørtSisteKalenderdagForBehandling(kontekst.behandlingId) || kontekst.rettighetsperiode != oppdatert?.rettighetsperiode)
    }

    /** Inntekt hentes for femårsvinduet [dato - 5 år, dato] til hver av [datoerSomInntektSkalHentesIForholdTil]. */
    data class MedlemsskapInput(
        val sak: Sak,
        val kravViKreverVurderingFor: List<StønadsperiodeVurdering>,
        val datoerSomInntektSkalHentesIForholdTil: Set<LocalDate>,
        val eksisterendeData: ForutgåendeMedlemskapGrunnlag?,
    ) : InformasjonskravInput {
        init {
            require(kravViKreverVurderingFor.isNotEmpty()) { "Må ha minst ett krav å vurdere forutgående medlemskap for" }
        }

        /** Ett sammenhengende vindu som dekker femårsvinduet til alle kravene. Brukes kun for MEDL. */
        val registerperiode: Periode
            get() = Periode(
                kravViKreverVurderingFor.minOf { it.startDato }.minusYears(5),
                kravViKreverVurderingFor.maxOf { it.startDato }
            )
    }

    data class MedlemsskapReggisterdata(
        val medlemskapPerioder: List<MedlemskapDataIntern>,
        val arbeidGrunnlag: List<ArbeidINorgeGrunnlag>,
        val inntektPerDato: Map<LocalDate, List<ArbeidsInntektMåned>>,
        val enhetGrunnlag: List<EnhetGrunnlag>
    ) : InformasjonskravRegisterdata

    override fun klargjør(kontekst: FlytKontekstMedPerioder): MedlemsskapInput {
        val stønadsperiodeGrunnlag = stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)
        val kravGrunnlag = kravRepository.hentHvisEksisterer(kontekst.behandlingId)
        requireNotNull(stønadsperiodeGrunnlag)
        requireNotNull(kravGrunnlag)

        val relevanteKrav = stønadsperiodeGrunnlag
            .gjeldendeVurderingerForGjeldendeKrav(kravGrunnlag)
            .filter {
                it.relevantKravType in setOf(
                    RelevantKravType.NY_STØNADSPERIODE,
                    RelevantKravType.MIGRERT_STØNADSPERIODE,
                )
            }

        val eksisterendeData = grunnlagRepository.hentHvisEksisterer(kontekst.behandlingId)

        return MedlemsskapInput(
            sak = sakService.hent(kontekst.sakId),
            kravViKreverVurderingFor = relevanteKrav,
            datoerSomInntektSkalHentesIForholdTil = utledDatoerDetSkalInnhentesNyRegisterdataFor(
                eksisterendeData?.registerGrunnlag?.inntekterINorgeGrunnlag?.inntekterForKrav,
                relevanteKrav
            ),
            eksisterendeData = eksisterendeData
        )
    }

    private fun utledDatoerDetSkalInnhentesNyRegisterdataFor(
        eksisterendeInntekter: Set<InntekterForKrav>?,
        kravViKreverVurderingFor: List<StønadsperiodeVurdering>
    ): Set<LocalDate> {
        val datoerViHar = eksisterendeInntekter?.map { it.relevantDato }?.toSet().orEmpty()
        val nyeDatoer = kravViKreverVurderingFor.map { it.startDato }.toSet() - datoerViHar

        // Vi henter alltid inn siste uansett
        val siste = kravViKreverVurderingFor.maxOf { it.startDato }

        return nyeDatoer + siste
    }

    override fun hentData(input: MedlemsskapInput): MedlemsskapReggisterdata {
        val sak = input.sak
        val registerperiode = input.registerperiode
        val executor = informasjonskravExecutor
        val medlemskapPerioderFuture = CompletableFuture.supplyAsync(withMdc {
            medlemskapGateway.innhent(sak.person, registerperiode)
        }, executor)
        val arbeidGrunnlagFuture =
            CompletableFuture.supplyAsync(withMdc { innhentAARegisterGrunnlag5år(sak) }, executor)
        val inntektGrunnlagFutures = input.datoerSomInntektSkalHentesIForholdTil.map { dato ->
            dato to CompletableFuture.supplyAsync(withMdc { innhentAInntekt5år(sak, dato) }, executor)
        }

        val medlemskapPerioder = medlemskapPerioderFuture.get()
        val arbeidGrunnlag = arbeidGrunnlagFuture.get()
        val inntektPerDato = inntektGrunnlagFutures.associate { (dato, future) -> dato to future.get() }
        val enhetGrunnlag = innhentEREGGrunnlag(inntektPerDato.values.flatten(), arbeidGrunnlag)

        return MedlemsskapReggisterdata(
            medlemskapPerioder, arbeidGrunnlag, inntektPerDato, enhetGrunnlag
        )
    }

    override fun oppdater(
        input: MedlemsskapInput,
        registerdata: MedlemsskapReggisterdata,
        kontekst: FlytKontekstMedPerioder
    ): Informasjonskrav.Endret {
        val (medlemskapPerioder, arbeidGrunnlag, inntektPerDato, enhetGrunnlag) = registerdata
        val eksisterendeData = input.eksisterendeData

        val datoerViKreverVurderingFor = input.kravViKreverVurderingFor.map { it.startDato }
        val eksisterendeRelevanteInntekter =
            eksisterendeData?.registerGrunnlag?.inntekterINorgeGrunnlag?.inntekterForKrav.orEmpty()
                .filter { it.relevantDato in datoerViKreverVurderingFor }
                .filterNot { it.relevantDato in input.datoerSomInntektSkalHentesIForholdTil }
                .toSet()
        val gjeldendeInntekter = eksisterendeRelevanteInntekter + inntektPerDato.tilDomene(enhetGrunnlag)

        val nyRegisterdata = ForutgåendeMedlemskapRegisterGrunnlag(
            medlemskapUnntakGrunnlag = medlemskapPerioder
                .takeIf { it.isNotEmpty() }
                ?.let { MedlemskapUnntakGrunnlag(it.tilDomene()) },
            inntekterINorgeGrunnlag = InntekterINorgeRegisterGrunnlag(gjeldendeInntekter),
            arbeiderINorgeGrunnlag = arbeidGrunnlag.map { arbeid ->
                arbeid.copy(organisasjonsNavn = enhetGrunnlag.firstOrNull { it.orgnummer == arbeid.identifikator }?.orgNavn)
            }
        )

        if (nyRegisterdata.erLik(eksisterendeData?.registerGrunnlag)) {
            return IKKE_ENDRET
        }

        lagre(kontekst.behandlingId, medlemskapPerioder, arbeidGrunnlag, gjeldendeInntekter, enhetGrunnlag)

        return ENDRET
    }

    // Rekkefølgen på arbeidsforhold har ingen betydning
    private fun ForutgåendeMedlemskapRegisterGrunnlag.erLik(annen: ForutgåendeMedlemskapRegisterGrunnlag?): Boolean {
        return annen != null
                && medlemskapUnntakGrunnlag == annen.medlemskapUnntakGrunnlag
                && inntekterINorgeGrunnlag == annen.inntekterINorgeGrunnlag
                && arbeiderINorgeGrunnlag.size == annen.arbeiderINorgeGrunnlag.size
                && arbeiderINorgeGrunnlag.toSet() == annen.arbeiderINorgeGrunnlag.toSet()
    }

    private fun innhentAARegisterGrunnlag5år(sak: Sak): List<ArbeidINorgeGrunnlag> {
        val request = ArbeidsforholdRequest(
            arbeidstakerId = sak.person.aktivIdent().identifikator,
            historikk = true
        )
        return arbeidsforholdGateway.hentAARegisterData(request)
    }

    private fun innhentAInntekt5år(sak: Sak, dato: LocalDate): List<ArbeidsInntektMåned> {
        return inntektkomponentenGateway.hentAInntekt(
            sak.person.aktivIdent().identifikator,
            YearMonth.from(dato.minusYears(5)),
            YearMonth.from(dato)
        ).arbeidsInntektMåned
    }

    private fun innhentEREGGrunnlag(
        inntektGrunnlag: List<ArbeidsInntektMåned>,
        aaregGrunnlag: List<ArbeidINorgeGrunnlag>
    ): List<EnhetGrunnlag> {
        if (inntektGrunnlag.isEmpty() && aaregGrunnlag.isEmpty()) return emptyList()

        val orgnumreInntekt = inntektGrunnlag.flatMap {
            it.arbeidsInntektInformasjon.inntektListe.map { inntekt ->
                inntekt.virksomhet.identifikator
            }
        }.toSet()
        val orgnumreAareg = aaregGrunnlag.map { it.identifikator }.toSet()
        val orgnumre = orgnumreInntekt + orgnumreAareg

        // EREG har ikke batch-oppslag
        val futures = orgnumre.map { orgnummer ->
            CompletableFuture.supplyAsync(withMdc {
                val response = enhetsregisteretGateway.hentEREGData(Organisasjonsnummer(orgnummer))
                response?.let {
                    EnhetGrunnlag(
                        orgnummer = it.organisasjonsnummer,
                        orgNavn = it.navn.sammensattnavn
                    )
                }
            }, informasjonskravExecutor)
        }
        return futures.mapNotNull { it.get() }
    }

    private fun lagre(
        behandlingId: BehandlingId,
        medlemskapGrunnlag: List<MedlemskapDataIntern>,
        arbeidGrunnlag: List<ArbeidINorgeGrunnlag>,
        inntekterForKrav: Set<InntekterForKrav>,
        enhetGrunnlag: List<EnhetGrunnlag>
    ) {
        val medlId = if (medlemskapGrunnlag.isNotEmpty()) medlemskapUnntakForutgåendeRepository.lagreUnntakMedlemskap(
            behandlingId,
            medlemskapGrunnlag
        ) else null
        grunnlagRepository.lagreArbeidsforholdOgInntektINorge(
            behandlingId,
            arbeidGrunnlag,
            inntekterForKrav,
            medlId,
            enhetGrunnlag
        )
    }

    companion object : Informasjonskravkonstruktør {
        override val navn = InformasjonskravNavn.FORUTGÅENDE_MEDLEMSKAP

        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): ForutgåendeMedlemskapInformasjonskrav {
            val grunnlagRepository = repositoryProvider.provide<ForutgåendeMedlemskapRepository>()
            return ForutgåendeMedlemskapInformasjonskrav(
                sakService = SakService(repositoryProvider, gatewayProvider),
                medlemskapUnntakForutgåendeRepository = repositoryProvider.provide(),
                grunnlagRepository = grunnlagRepository,
                tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
                medlemskapGateway = gatewayProvider.provide(),
                arbeidsforholdGateway = gatewayProvider.provide(),
                inntektkomponentenGateway = gatewayProvider.provide(),
                enhetsregisteretGateway = gatewayProvider.provide(),
                unleashGateway = gatewayProvider.provide(),
                stønadsperiodeRepository = repositoryProvider.provide(),
                kravRepository = repositoryProvider.provide(),
            )
        }
    }
}
