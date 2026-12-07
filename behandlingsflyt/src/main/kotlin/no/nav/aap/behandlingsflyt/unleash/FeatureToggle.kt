package no.nav.aap.behandlingsflyt.unleash

interface FeatureToggle {
    fun key(): String

    /** Hva feature skal være, hvis unleash er utilgjengelig. */
    val default: Boolean
}

enum class BehandlingsflytFeature(
    override val default: Boolean = false,
): FeatureToggle {
    // Se: https://aap-unleash-web.iap.nav.cloud.nais.io/projects/default
    IngenValidering,
    BrevtyperTilNyBrevbygger,
    Under18,
    VisIkkeRelevantPeriode,
    MigrerStansOgOpphor,
    GReguleringUtplukkJobb,
    BackfillStansOpphor,
    VentStatusForTilbakekrevingIBehandlingsflyt,
    IkkeSjekkInformasjonskravLovvalgMedlemsskapGrunnlag,
    SynkroniserArenaMeldeperiodesyklus,
    HandtereMaksdatoForKantTilKant,
    NykantIkantForvaltningsmelding,
    MaksdatoSykepenger,
    ForvaltningsmeldingBrevbygger,

    // --- Krav ---
    KravSteg, // Visning
    KravManuellVurdering,
    NyttKravPeriodiserteAvklaringsbehov,
    NyttKravEtterAvslag11_27, // Per sak, variant «saksnummer». Støtter flere krav etter avslag på § 11-27

    // --- Utbetaling ---
    SimuleringStegForNyttUtbetalingsgrensesnitt,

    // --- Migrering ---
    MigererSykdomFraArenaAutomatisk,
    MigrerRefusjonskravFraArenaAutomatisk,
    MigrererKravFraArenaAutomatisk,
    MigrererOppholdskravFraArenaAutomatisk,
    MigrererForutgaaendeMedlemskapFraArenaAutomatisk,
    MigrererVedtakslengdeFraArenaAutomatisk,
    MigrererBeregningstidspunktFraArenaAutomatisk,

    // ------
    Avslag11_27,
    BosattStatsborgerskapGjennomslipp,
    KanVurdereRefusjonIRevurdering,
    KunEnAktivKlagebehandling,
    KlagePaaTilbakekreving,
    DatadelingBehandlingVisning,
    OvergangUfoereBrevbygger,
    BackfillRedusertDagsats,
    VedtaksperiodeBeslutter,
    VilkaarsoppsummeringForeslaaVedtak,

    // -- Lovvalg
    HentInnLovvalgRegisterdataForNyesteAktuelleKrav,
    ;

    override fun key(): String = name
}
