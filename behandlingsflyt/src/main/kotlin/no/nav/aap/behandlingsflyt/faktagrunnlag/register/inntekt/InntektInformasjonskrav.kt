package no.nav.aap.behandlingsflyt.faktagrunnlag.register.inntekt

import no.nav.aap.behandlingsflyt.behandling.beregning.Månedsinntekt
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskrav.Endret.IKKE_ENDRET
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravInput
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravNavn
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravOppdatert
import no.nav.aap.behandlingsflyt.faktagrunnlag.InformasjonskravRegisterdata
import no.nav.aap.behandlingsflyt.faktagrunnlag.Informasjonskravkonstruktør
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.ikkeKjørtSisteKalenderdagForBehandling
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.InntektkomponentenGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.aordning.InntektskomponentData
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.beregning.BeregningVurderingRepository
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType.REVURDERING
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.verdityper.Beløp
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Year
import java.time.YearMonth

class InntektInformasjonskrav(
    private val sakService: SakService,
    private val inntektGrunnlagRepository: InntektGrunnlagRepository,
    private val manuellInntektGrunnlagRepository: ManuellInntektGrunnlagRepository,
    private val underveisRepository: UnderveisRepository,
    private val beregningVurderingRepository: BeregningVurderingRepository,
    private val inntektRegisterGateway: InntektRegisterGateway,
    private val inntektkomponentenGateway: InntektkomponentenGateway,
    private val tidligereVurderinger: TidligereVurderinger,
    private val unleashGateway: UnleashGateway,
) : Informasjonskrav<InntektInformasjonskrav.InntektInput, InntektInformasjonskrav.InntektRegisterdata> {

    private val log = LoggerFactory.getLogger(javaClass)

    override val navn = Companion.navn

    override fun erRelevant(
        kontekst: FlytKontekstMedPerioder,
        steg: StegType,
        oppdatert: InformasjonskravOppdatert?
    ): Boolean {
        return erRelevant(kontekst, steg, oppdatert, Clock.systemDefaultZone())
    }

    fun erRelevant(
        kontekst: FlytKontekstMedPerioder,
        steg: StegType,
        oppdatert: InformasjonskravOppdatert?,
        clock: Clock,
    ): Boolean {
        return erRelevant(
            behandlingId = kontekst.behandlingId,
            vurderingType = kontekst.vurderingType,
            fårAvslagEllerIngenBehandlingsgrunnlag = lazy {
                tidligereVurderinger.girAvslagEllerIngenBehandlingsgrunnlag(
                    kontekst,
                    steg
                )
            },
            beregningGrunnlag = lazy { beregningVurderingRepository.hentHvisEksisterer(kontekst.behandlingId) },
            inntektGrunnlag = lazy { inntektGrunnlagRepository.hentHvisEksisterer(kontekst.behandlingId) },
            ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag = unleashGateway.isEnabled(BehandlingsflytFeature.IkkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag),
            sistOppdatert = oppdatert,
            forrigeUnderveisGrunnlag = lazy {
                kontekst.forrigeBehandlingId?.let {
                    underveisRepository.hentHvisEksisterer(
                        it
                    )
                }
            },
            forrigeManuellInntektGrunnlag = lazy {
                kontekst.forrigeBehandlingId?.let {
                    manuellInntektGrunnlagRepository.hentHvisEksisterer(it)
                }
            },
            clock = clock,
        )
    }

    data class InntektRegisterdata(
        val inntekter: Set<InntektPerÅrFraRegister>,
        val inntektsperioder: Set<Månedsinntekt>
    ) : InformasjonskravRegisterdata

    data class InntektInput(
        val person: Person,
        val relevanteÅr: Set<Year>,
        val relevanteÅrUføre: Set<Year>,
    ) : InformasjonskravInput

    override fun klargjør(kontekst: FlytKontekstMedPerioder): InntektInput {
        val sak = sakService.hent(kontekst.sakId)
        val beregningGrunnlag = beregningVurderingRepository.hentHvisEksisterer(kontekst.behandlingId)

        return InntektInput(
            person = sak.person,
            relevanteÅr = beregningGrunnlag?.utledAlleRelevanteÅr().orEmpty(),
            relevanteÅrUføre = beregningGrunnlag?.utledRelevanteYtterligereNedsattÅr().orEmpty()
        )
    }

    override fun hentData(input: InntektInput): InntektRegisterdata {
        val (person, relevanteÅr, relevanteÅrUføre) = input
        val oppdaterteInntekter = inntektRegisterGateway.innhent(person, relevanteÅr)
        val tidligsteMuligeInntektÅr = YearMonth.of(2015, 1)

        val fom = relevanteÅrUføre.minOfOrNull { it.atMonth(1) }
            ?.coerceAtLeast(tidligsteMuligeInntektÅr)
        val tom = relevanteÅrUføre.maxOfOrNull { it.atMonth(12) }
            ?.coerceAtLeast(tidligsteMuligeInntektÅr)
        val inntekter = if (fom != null && tom != null) inntektkomponentenGateway.hentAInntekt(
            person.aktivIdent().identifikator,
            fom,
            tom
        ) else InntektskomponentData(emptyList())

        val inntektPerMåned = summerArbeidsinntektPerMåned(inntekter)

        return InntektRegisterdata(oppdaterteInntekter, inntektPerMåned)
    }

    private fun summerArbeidsinntektPerMåned(inntekter: InntektskomponentData): Set<Månedsinntekt> {
        return inntekter.arbeidsInntektMåned
            .groupBy({ it.årMåned }, { it.arbeidsInntektInformasjon.inntektListe })
            .mapValues { (årMåned, value) ->
                value.flatten()
                    .also {
                        if (it.size < 12) {
                            log.info("Fant færre enn 12 inntekter for år ${årMåned.year}. Fant ${it.size}.")
                        }
                    }
                    .sumOf { it.beløp }
            }
            .map { (årMåned, beløp) ->
                Månedsinntekt(
                    årMåned = årMåned,
                    beløp = Beløp(beløp.toBigDecimal())
                )
            }
            .toSet()
    }

    override fun oppdater(
        input: InntektInput,
        registerdata: InntektRegisterdata,
        kontekst: FlytKontekstMedPerioder
    ): Informasjonskrav.Endret {
        val behandlingId = kontekst.behandlingId

        val inntektGrunnlag = inntektGrunnlagRepository.hentHvisEksisterer(behandlingId)
        val (oppdaterteInntekter, inntektPerMåned) = registerdata

        val inntekterPerÅrFraRegister = oppdaterteInntekter.map { it.tilInntektPerÅr() }.toSet()

        if (inntektGrunnlag?.inntekter == inntekterPerÅrFraRegister
            && inntektGrunnlag.inntektPerMåned == inntektPerMåned
        ) {
            return IKKE_ENDRET
        } else {
            inntektGrunnlagRepository.lagre(
                behandlingId,
                inntekterPerÅrFraRegister,
                inntektPerMåned
            )
            return ENDRET
        }
    }

    companion object : Informasjonskravkonstruktør {
        override val navn = InformasjonskravNavn.INNTEKT

        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): InntektInformasjonskrav {
            val beregningVurderingRepository = repositoryProvider.provide<BeregningVurderingRepository>()

            return InntektInformasjonskrav(
                sakService = SakService(repositoryProvider, gatewayProvider),
                inntektGrunnlagRepository = repositoryProvider.provide(),
                manuellInntektGrunnlagRepository = repositoryProvider.provide(),
                underveisRepository = repositoryProvider.provide(),
                beregningVurderingRepository = beregningVurderingRepository,
                inntektRegisterGateway = gatewayProvider.provide(),
                inntektkomponentenGateway = gatewayProvider.provide(),
                tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
                unleashGateway = gatewayProvider.provide(),
            )
        }

        /** Bruker lazy for de verdiene som må hentes fra databasen, fordi ved f.eks. meldekort-behandlinger,
          * så ønsker vi  ikke at noen av database-kallene gjøres. Ved å bruke lazy, får vi samlet logikken i én metode
          * samtidig som vi unngår overhead på meldekortbehandlinger.
          */
        internal fun erRelevant(
            behandlingId: BehandlingId,
            vurderingType: VurderingType,
            fårAvslagEllerIngenBehandlingsgrunnlag: Lazy<Boolean>,
            beregningGrunnlag: Lazy<BeregningGrunnlag?>,
            inntektGrunnlag: Lazy<InntektGrunnlag?>,
            forrigeUnderveisGrunnlag: Lazy<UnderveisGrunnlag?>,
            forrigeManuellInntektGrunnlag: Lazy<ManuellInntektGrunnlag?>,
            ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag: Boolean,
            sistOppdatert: InformasjonskravOppdatert?,
            clock: Clock = Clock.systemDefaultZone(),
        ): Boolean {
            if (!vurderingType.erFørstegangsbehandlingEllerRevurdering()) {
                return false
            }

            if (fårAvslagEllerIngenBehandlingsgrunnlag.value) {
                return false
            }

            val beregningGrunnlag = beregningGrunnlag.value

            // Avhengig av å vite hvilke år vi skal hente inntekt for
            if (beregningGrunnlag == null) {
                return false
            } else if (!beregningGrunnlag.harFastsattNedsattArbeidsevneEllerStudieevneDato()) {
                return false
            }

            // Ved tidligere innvilgelse med manuelt fastsatt inntekt beholder vi det lagrede grunnlaget,
            // så lenge relevante år er uendret
            if (harVidereførbartManueltFastsattGrunnlag(
                    forrigeManuellInntektGrunnlag.value,
                    forrigeUnderveisGrunnlag.value,
                    beregningGrunnlag,
                    inntektGrunnlag.value,
                )
            ) {
                return false
            }

            // Vi må oppdatere om vi mangler opplysninger, uavhengig av om det er revurdering eller ikke
            if (inntektGrunnlagDekkerBehov(inntektGrunnlag.value, beregningGrunnlag)) {
                return true
            }

            // Vi henter i ikke fra POPP i revurderinger (unntak er tilfeller hvor det returneres true over).
            if (vurderingType == REVURDERING) {
                return false
            }

            // Vi støtter bare ett beregningsgrunnlag for øyeblikket.
            // I en sak som allerede har vedtatt rett, så henter vi ikke fra POPP selv
            // om vi mottar en søknad.
            if (forrigeUnderveisGrunnlag.value?.harRett() == true) {
                return false
            }

            // Når f.eks. digdir eller andre har problemer, så har vi støtte for å lempe på kravet om å ha dags-ferske opplysninger
            if (ikkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag && sistOppdatert != null) {
                return false
            } else {
                // Oppdaterer inntekt uavhengig av om relevante år har endret seg en gang i døgnet / hvis ikke hver gang relevante år endrer seg
                return sistOppdatert.ikkeKjørtSisteKalenderdagForBehandling(behandlingId, clock)
            }
        }

        private fun harVidereførbartManueltFastsattGrunnlag(
            forrigeManuellInntektGrunnlag: ManuellInntektGrunnlag?,
            forrigeUnderveisGrunnlag: UnderveisGrunnlag?,
            beregningGrunnlag: BeregningGrunnlag?,
            inntektGrunnlag: InntektGrunnlag?,
        ): Boolean {
            val erInnvilget = forrigeUnderveisGrunnlag?.harRett() == true
            if (!erInnvilget) {
                return false
            }

            val harManuellInntekt = forrigeManuellInntektGrunnlag
                ?.manuelleInntekter
                .orEmpty()
                .isNotEmpty()

            if (!harManuellInntekt) {
                return false
            }

            val relevanteÅr = beregningGrunnlag?.utledAlleRelevanteÅr().orEmpty()
            val lagredeÅr = inntektGrunnlag?.årMedLignetInntekt().orEmpty()

            return lagredeÅr == relevanteÅr
        }

        private fun inntektGrunnlagDekkerBehov(
            inntektGrunnlag: InntektGrunnlag?,
            beregningGrunnlag: BeregningGrunnlag?,
        ): Boolean {
            val relevanteÅrEksisterendeGrunnlag = inntektGrunnlag?.årMedLignetInntekt().orEmpty()
            val relevanteÅrFraGjeldendeInntektsbehov = beregningGrunnlag?.utledAlleRelevanteÅr().orEmpty()

            val inntektsÅrUføre = inntektGrunnlag?.årMedRapportertMånedsinntekt().orEmpty()
            val relevanteUføreInntektÅr = beregningGrunnlag?.utledRelevanteYtterligereNedsattÅr().orEmpty()

            return (relevanteÅrEksisterendeGrunnlag != relevanteÅrFraGjeldendeInntektsbehov) || (inntektsÅrUføre != relevanteUføreInntektÅr)
        }
    }
}
