package no.nav.aap.behandlingsflyt.sakogbehandling.behandling

import io.opentelemetry.instrumentation.annotations.WithSpan
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.behandling.underveis.UnderveisService
import no.nav.aap.behandlingsflyt.faktagrunnlag.GrunnlagKopierer
import no.nav.aap.behandlingsflyt.faktagrunnlag.GrunnlagKopiererImpl
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.avbrytaktivitetspliktbehandling.AvbrytAktivitetspliktbehandlingService
import no.nav.aap.behandlingsflyt.faktagrunnlag.dokument.MottattDokumentRepository
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.InnsendingType
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.periodisering.FlytKontekstMedPeriodeService.Companion.prioritertType
import no.nav.aap.behandlingsflyt.periodisering.FlytKontekstMedPeriodeService.Companion.vurderingsbehovTilType
import no.nav.aap.behandlingsflyt.prosessering.HåndterUbehandletDokumentJobbUtfører
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.motor.FlytJobbRepository
import org.slf4j.LoggerFactory
import java.time.LocalDateTime

class BehandlingService(
    private val grunnlagKopierer: GrunnlagKopierer,
    private val sakRepository: SakRepository,
    private val behandlingRepository: BehandlingRepository,
    private val trukketSøknadService: TrukketSøknadService,
    private val underveisService: UnderveisService,
    private val avbrytAktivitetspliktbehandlingService: AvbrytAktivitetspliktbehandlingService,
    private val unleashGateway: UnleashGateway,
    private val mottattDokumentRepository: MottattDokumentRepository,
    private val flytJobbRepository: FlytJobbRepository,
) {
    constructor(
        repositoryProvider: RepositoryProvider,
        gatewayProvider: GatewayProvider
    ) : this(
        grunnlagKopierer = GrunnlagKopiererImpl(repositoryProvider),
        sakRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        trukketSøknadService = TrukketSøknadService(repositoryProvider),
        underveisService = UnderveisService(repositoryProvider, gatewayProvider),
        avbrytAktivitetspliktbehandlingService = AvbrytAktivitetspliktbehandlingService(repositoryProvider),
        unleashGateway = gatewayProvider.provide(),
        mottattDokumentRepository = repositoryProvider.provide(),
        flytJobbRepository = repositoryProvider.provide(),
    )

    private val log = LoggerFactory.getLogger(javaClass)

    fun finnSisteGjeldendeEllerÅpneYtelsesbehandling(sakId: SakId): Behandling? {
        return alleYtelsesbehandlinger(sakId).lastOrNull()
    }

    fun finnGjeldendeYtelsesbehandling(sakId: SakId): Behandling? {
        return alleYtelsesbehandlinger(sakId).lastOrNull { it.status().erAvsluttet() }
    }

    fun finnÅpenYtelsesbehandling(sakId: SakId): Behandling? {
        return alleYtelsesbehandlinger(sakId).lastOrNull { it.status().erÅpen() }
    }

    /** Alle ytelsesbehandlinger for sak, sortert basert på behandling.forrigeBehandlingId. */
    fun alleYtelsesbehandlinger(sakId: SakId): List<Behandling> {
        val ytelsesbehandlinger = behandlingRepository.hentAlleIkkeAvbrutteYtelsesbehandlinger(sakId)
        return ytelsesbehandlinger.sortedWith(comparator(ytelsesbehandlinger))
    }

    fun finnBehandlingerSomManglerRedusertDagsats(sakId: SakId): List<BehandlingId> {
        return behandlingRepository.finnBehandlingerSomManglerRedusertDagsats(sakId)
    }

    /** Siste ikke-avbrutte ytelsesbehandling, uavhengig av om den er åpen eller vedtatt.
     *
     * Er du sikker på at du ikke bryr deg om behandlingen du får er siste vedtatte eller en åpen behandling?
     */
    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated(
        """
        Navnet på denne metoden er ikke tydelig på hva du egentlig ser etter. Bytt ut metodekallet med en av følgende:
            - Hvis du ønsker å finne gjeldende, vedtatte ytelsesbehandling: finnGjeldendeYtelsesbehandling 
            - Hvis du ønsker å finne en åpen behandling: finnÅpenYtelsesbehandling 
            - Hvis du ikke bryr deg om du får den gjeldende behandlingen eller en åpen (les: ikke-gjeldende) ytelsesbehandling: finnSisteGjeldendeEllerÅpneYtelsesbehandling
    """
    )
    fun finnSisteYtelsesbehandlingFor(sakId: SakId): Behandling? {
        return alleYtelsesbehandlinger(sakId).lastOrNull()
    }

    fun finnBehandlingMedSisteFattedeVedtak(sakId: SakId): BehandlingMedVedtak? {
        val sak = sakRepository.hent(sakId)
        val alleBehandlingerMedVedtak =
            behandlingRepository.hentAlleMedVedtakFor(sak.id, TypeBehandling.ytelseBehandlingstyper())
        return alleBehandlingerMedVedtak.maxByOrNull { it.vedtakstidspunkt }
    }

    fun utledFaktiskBehandlingstype(behandling: BehandlingId): TypeBehandling {
        return utledFaktiskBehandlingstype(behandlingRepository.hent(behandling))
    }

    @WithSpan
    fun utledFaktiskBehandlingstype(behandling: Behandling): TypeBehandling {
        val harRett = when (behandling.typeBehandling()) {
            TypeBehandling.Revurdering -> underveisService.harRett(
                requireNotNull(behandling.forrigeBehandlingId) { "Revurdering skal alltid ha forrigeBehandling" }
            )

            else -> return behandling.typeBehandling()
        }
        return utledTypeForRevurdering(behandling, harRett)
    }

    fun utledFaktiskBehandlingstyper(behandlinger: List<Behandling>): Map<BehandlingId, TypeBehandling> {
        val forrigeIds = behandlinger
            .filter { it.typeBehandling() == TypeBehandling.Revurdering }
            .mapNotNull { it.forrigeBehandlingId }

        val harRettMap = underveisService.harRettForBehandlinger(forrigeIds)

        return behandlinger.associate { behandling ->
            val type = when (behandling.typeBehandling()) {
                TypeBehandling.Revurdering -> {
                    val forrigeBehandlingId = requireNotNull(behandling.forrigeBehandlingId) {
                        "Revurdering skal alltid ha forrigeBehandling"
                    }
                    utledTypeForRevurdering(behandling, harRettMap[forrigeBehandlingId] ?: false)
                }

                else -> behandling.typeBehandling()
            }
            behandling.id to type
        }
    }

    private fun utledTypeForRevurdering(behandling: Behandling, harRett: Boolean): TypeBehandling {
        val erMigrering = behandling.årsakTilOpprettelse == ÅrsakTilOpprettelse.MIGRERING_FRA_ARENA
        if (erMigrering) {
            // De migrerte sakene er løpende saker.
            return TypeBehandling.Revurdering
        }

        val erAktuellVurderingtype = prioritertType(
            vurderingTyper = behandling.vurderingsbehov().map { vurderingsbehovTilType(it.type) }.toSet(),
            typeBehandling = behandling.typeBehandling()
        ) in listOf(VurderingType.FØRSTEGANGSBEHANDLING, VurderingType.REVURDERING)

        return if (!harRett && erAktuellVurderingtype) TypeBehandling.Førstegangsbehandling
        else TypeBehandling.Revurdering
    }

    sealed interface OpprettetBehandling {
        val åpenBehandling: Behandling?
    }

    /** Dette er en vanlig, åpen behandling og behandlingen kan være åpen over tid, på tvers av
     * transaksjoner. */
    data class Ordinær(override val åpenBehandling: Behandling) : OpprettetBehandling

    /** Det er nå, potensielt, to åpne behandlinger. For at det ikke skal være observerbart, så
     * må denne nye behandlingen være i tilstanden IVERKSETTES eller AVSLUTTET om transaksjonen
     * commites. Hvis det ikke er mulig å avslutte behandlingen i transaksjonen,
     * så må transaksjonen avbrytes.
     *
     * Også hvis det ikke finnes en [åpenBehandling] så må [nyBehandling] avsluttes, ellers
     * vil senere hendelser kunne legge seg på feil behandling.
     *
     * @param nyBehandling Ny-opprettet behandling som må avsluttes (status: IVERKSETTES eller AVSLUTTET) i denne transaksjonen.
     *
     * @param åpenBehandling  Eksisterende åpen behandling.
     *
     * [forrigeBehandling][Behandling.forrigeBehandlingId] i [åpenBehandling] peker på [nyBehandling]. Men det er kaller sitt ansvar å
     * kopiere relevante opplysninger inn i [åpenBehandling] fra [nyBehandling].
     */
    data class MåBehandlesAtomært(
        val nyBehandling: Behandling,
        override val åpenBehandling: Behandling?,
    ) : OpprettetBehandling

    private val fasttrackKandidater = listOf(
        Vurderingsbehov.FRITAK_MELDEPLIKT,
        Vurderingsbehov.MOTTATT_MELDEKORT,
        Vurderingsbehov.UTVID_VEDTAKSLENGDE,
        Vurderingsbehov.MIGRER_RETTIGHETSPERIODE,
        Vurderingsbehov.FASTSATT_PERIODE_PASSERT,
        Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT,
        Vurderingsbehov.EFFEKTUER_AKTIVITETSPLIKT_11_9,
        Vurderingsbehov.BARNETILLEGG_SATS_REGULERING,
        Vurderingsbehov.G_REGULERING,
        Vurderingsbehov.OVERGANG_UFORE_AUTOMATISK_STANS
    )

    fun finnEllerOpprettBehandling(sakId: SakId, vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak): OpprettetBehandling {
        val sisteYtelsesbehandling = finnSisteGjeldendeEllerÅpneYtelsesbehandling(sakId)
        val vurderingsbehov = vurderingsbehovOgÅrsak.vurderingsbehov
        val fasttrackkandidat = vurderingsbehov.isNotEmpty()
                && vurderingsbehov.all { it.type in fasttrackKandidater }

        val mottokKabalHendelse = vurderingsbehov.any { it.type == Vurderingsbehov.MOTTATT_KABAL_HENDELSE }
        val mottokKlage = vurderingsbehov.any { it.type == Vurderingsbehov.MOTATT_KLAGE }

        val mottokOppfølgingsOppgave = vurderingsbehov.any { it.type == Vurderingsbehov.OPPFØLGINGSOPPGAVE }

        val mottokMigreringFraArena = vurderingsbehov.any { it.type == Vurderingsbehov.MIGRERING_FRA_ARENA }

        val mottokSøknadUtenlandsopphold = vurderingsbehov.any { it.type == Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD }

        return when {
            mottokKlage -> Ordinær(opprettKlagebehandling(sisteYtelsesbehandling, vurderingsbehovOgÅrsak))
            mottokKabalHendelse -> Ordinær(
                opprettSvarFraKlageenhetBehandling(
                    sisteYtelsesbehandling,
                    vurderingsbehovOgÅrsak
                )
            )

            mottokOppfølgingsOppgave -> Ordinær(
                opprettOppfølgingsbehandling(
                    sisteYtelsesbehandling!!,
                    vurderingsbehovOgÅrsak
                )
            )

            mottokSøknadUtenlandsopphold -> Ordinær(opprettUtenlandsoppholdBehandling(sakId, vurderingsbehovOgÅrsak))

            mottokMigreringFraArena -> Ordinær(opprettMigreringFraArenaBehandling(sakId, vurderingsbehovOgÅrsak))

            sisteYtelsesbehandling == null ->
                Ordinær(opprettFørstegangsbehandling(sakId, vurderingsbehovOgÅrsak))

            sisteYtelsesbehandling.status().erAvsluttet() ->
                if (fasttrackkandidat)
                    MåBehandlesAtomært(opprettRevurdering(sisteYtelsesbehandling, vurderingsbehovOgÅrsak), null)
                else
                    Ordinær(opprettRevurdering(sisteYtelsesbehandling, vurderingsbehovOgÅrsak))


            sisteYtelsesbehandling.status().erÅpen() ->
                if (fasttrackkandidat && sisteYtelsesbehandling.typeBehandling() != TypeBehandling.Førstegangsbehandling)
                    MåBehandlesAtomært(
                        opprettRevurderingForanÅpenBehandling(sisteYtelsesbehandling, vurderingsbehovOgÅrsak),
                        sisteYtelsesbehandling
                    )
                else
                    Ordinær(oppdaterVurderingsbehovOgÅrsak(sisteYtelsesbehandling, vurderingsbehovOgÅrsak))

            else ->
                error("greier ikke å finne eller opprette behandling, uventet tilstand i saken")
        }
    }

    fun finnEllerOpprettOrdinærBehandling(sakId: SakId, vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak): Behandling {
        return when (val b = finnEllerOpprettBehandling(sakId, vurderingsbehovOgÅrsak)) {
            is MåBehandlesAtomært -> error("skal ikke føre til atomær behandling")
            is Ordinær -> b.åpenBehandling
        }
    }

    fun opprettAktivitetspliktBehandling(
        sakId: SakId,
        årsak: ÅrsakTilOpprettelse,
        vurderingsbehov: Vurderingsbehov,
        opprettet: LocalDateTime = LocalDateTime.now(),
        beskrivelse: String? = null,
    ): Behandling {
        val vurderingsbehovOgÅrsak = VurderingsbehovOgÅrsak(
            vurderingsbehov = listOf(VurderingsbehovMedPeriode(vurderingsbehov)),
            årsak = årsak,
            opprettet = opprettet,
            beskrivelse = beskrivelse
        )

        val behandlingstype = when (vurderingsbehov) {
            Vurderingsbehov.AKTIVITETSPLIKT_11_7 -> TypeBehandling.Aktivitetsplikt
            Vurderingsbehov.AKTIVITETSPLIKT_11_9 -> TypeBehandling.Aktivitetsplikt11_9
            else -> throw UgyldigForespørselException("Kan kun opprette behandling for aktivitetsplikt")
        }

        val førstegangsbehandling = behandlingRepository.finnFørstegangsbehandling(sakId)

        if (!førstegangsbehandling.status().erAvsluttet()) {
            throw UgyldigForespørselException("Førstegangsbehandling må være avsluttet før man kan opprette en aktivitetspliktbehandling")
        }

        val aktivitetspliktBehandlinger = behandlingRepository.hentAlleFor(
            sakId = sakId,
            behandlingstypeFilter = listOf(behandlingstype)
        )

        val åpenAktivitetspliktBehandling = aktivitetspliktBehandlinger.singleOrNull { it.status().erÅpen() }

        if (åpenAktivitetspliktBehandling != null) {
            when (årsak) {
                ÅrsakTilOpprettelse.OMGJØRING_ETTER_KLAGE -> {
                    oppdaterVurderingsbehovOgÅrsak(
                        åpenAktivitetspliktBehandling,
                        vurderingsbehovOgÅrsak
                    )
                    return åpenAktivitetspliktBehandling
                }

                else -> throw UgyldigForespørselException("Finnes allerede en åpen behandling av denne typen")
            }
        }

        val forrige =
            aktivitetspliktBehandlinger.filterNot { avbrytAktivitetspliktbehandlingService.behandlingErAvbrutt(it.id) }
                .firstOrNull()?.id

        return behandlingRepository.opprettBehandling(
            sakId = sakId,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak,
            typeBehandling = behandlingstype,
            forrigeBehandlingId = forrige,
        ).also { behandling ->
            forrige?.let { grunnlagKopierer.overfør(it, behandling.id) }
        }
    }

    private fun opprettKlagebehandling(
        sisteYtelsesbehandling: Behandling?,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): Behandling {
        requireNotNull(sisteYtelsesbehandling) {
            "Mottok klage, men det finnes ingen eksisterende behandling"
        }

        if (unleashGateway.isEnabled(BehandlingsflytFeature.KunEnAktivKlagebehandling)) {
            val åpenKlagebehandling = behandlingRepository
                .hentAlleFor(sisteYtelsesbehandling.sakId, listOf(TypeBehandling.Klage))
                .find { it.status().erÅpen() }

            if (åpenKlagebehandling != null) {
                return åpenKlagebehandling
            }
        }

        return behandlingRepository.opprettBehandling(
            sakId = sisteYtelsesbehandling.sakId,
            typeBehandling = TypeBehandling.Klage,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
        )
    }

    private fun opprettOppfølgingsbehandling(
        sisteYtelsesbehandling: Behandling,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): Behandling {
        return behandlingRepository.opprettBehandling(
            sisteYtelsesbehandling.sakId,
            typeBehandling = TypeBehandling.OppfølgingsBehandling,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
        )
    }

    fun finnÅpenUtenlandsoppholdBehandling(sakId: SakId): Behandling? =
        behandlingRepository.hentAlleFor(sakId, listOf(TypeBehandling.Utenlandsopphold))
            .singleOrNull { it.status().erÅpen() }
    
    fun opprettManuellUtenlandsoppholdBehandling(sakId: SakId, beskrivelse: String): Behandling {
        if (beskrivelse.isBlank()) {
            throw UgyldigForespørselException("Beskrivelse av hvorfor behandlingen opprettes må fylles ut.")
        }
        if (finnÅpenUtenlandsoppholdBehandling(sakId) != null) {
            throw UgyldigForespørselException(
                "Kan ikke opprette behandling for søknad om opphold i utlandet mens en annen er åpen. Fullfør den åpne behandlingen først."
            )
        }
        return opprettUtenlandsoppholdBehandling(
            sakId,
            VurderingsbehovOgÅrsak(
                vurderingsbehov = listOf(VurderingsbehovMedPeriode(Vurderingsbehov.SØKNAD_UTENLANDSOPPHOLD)),
                årsak = ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE,
                beskrivelse = beskrivelse,
            )
        )
    }

    /**
     * Behandlingene for søknad om opphold i utlandet utgjør en egen kjede, uavhengig av ytelsesbehandlingene.
     * Det kan kun være én åpen om gangen. Søknader fra journalpost som kommer inn mens en behandling er åpen, settes i kø av mottak.
     * Ny behandling peker på forrige i kjeden, og grunnlaget kopieres slik at tidligere vurderinger følger med.
     */
    private fun opprettUtenlandsoppholdBehandling(
        sakId: SakId,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): Behandling {
        val tidligereBehandlinger = behandlingRepository.hentAlleFor(sakId, listOf(TypeBehandling.Utenlandsopphold))
        check(tidligereBehandlinger.none { it.status().erÅpen() }) {
            "Det finnes allerede en åpen behandling for søknad om opphold i utlandet på sak $sakId"
        }
        val forrige = tidligereBehandlinger.maxByOrNull { it.opprettetTidspunkt }?.id

        return behandlingRepository.opprettBehandling(
            sakId = sakId,
            typeBehandling = TypeBehandling.Utenlandsopphold,
            forrigeBehandlingId = forrige,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
        ).also { behandling ->
            forrige?.let { grunnlagKopierer.overfør(it, behandling.id) }
        }
    }

    private fun opprettSvarFraKlageenhetBehandling(
        sisteYtelsesbehandling: Behandling?,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling {
        // Kan vurdere en bedre sjekk her, men vi validerer allerede ved mottak at en tilhørende klagebehandling eksisterer
        requireNotNull(sisteYtelsesbehandling) {
            "Mottok kabalehndelse, men det finnes ingen eksisterende behandling"
        }
        return behandlingRepository.opprettBehandling(
            sakId = sisteYtelsesbehandling.sakId,
            typeBehandling = TypeBehandling.SvarFraAndreinstans,
            forrigeBehandlingId = null,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
        )
    }

    private fun opprettFørstegangsbehandling(
        sakId: SakId,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling = behandlingRepository.opprettBehandling(
        sakId = sakId,
        typeBehandling = TypeBehandling.Førstegangsbehandling,
        forrigeBehandlingId = null,
        vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
    )

    private fun opprettMigreringFraArenaBehandling(
        sakId: SakId,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling = behandlingRepository.opprettBehandling(
        sakId = sakId,
        typeBehandling = TypeBehandling.Førstegangsbehandling,
        forrigeBehandlingId = null,
        vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
    )

    private fun opprettRevurdering(
        sisteYtelsesbehandling: Behandling,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling {
        check(!trukketSøknadService.søknadErTrukket(sisteYtelsesbehandling.id)) {
            "ikke lov å opprette revurdering for trukket søknad ${sisteYtelsesbehandling.sakId} " +
                    "(vurderingsbehov=${vurderingsbehovOgÅrsak.vurderingsbehov}, årsak=${vurderingsbehovOgÅrsak.årsak})"
        }
        return behandlingRepository.opprettBehandling(
            sakId = sisteYtelsesbehandling.sakId,
            typeBehandling = TypeBehandling.Revurdering,
            forrigeBehandlingId = sisteYtelsesbehandling.id,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak
        ).also { behandling ->
            grunnlagKopierer.overfør(sisteYtelsesbehandling.id, behandling.id)
        }
    }

    private fun opprettRevurderingForanÅpenBehandling(
        åpenRevurdering: Behandling,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak,
    ): Behandling {
        check(åpenRevurdering.status().erÅpen())
        check(åpenRevurdering.typeBehandling() == TypeBehandling.Revurdering)
        check(!trukketSøknadService.søknadErTrukket(åpenRevurdering.id)) {
            "ikke lov å opprette revurdering (foran forrige) på trukket søknad (revurdering sakId=${åpenRevurdering.sakId})"
        }

        val sisteAvsluttedeYtelsesvurdering = behandlingRepository.hent(åpenRevurdering.forrigeBehandlingId!!)

        return behandlingRepository.opprettBehandling(
            sakId = åpenRevurdering.sakId,
            typeBehandling = TypeBehandling.Revurdering,
            vurderingsbehovOgÅrsak = vurderingsbehovOgÅrsak,
            forrigeBehandlingId = sisteAvsluttedeYtelsesvurdering.id,
        ).also { nyBehandling ->
            grunnlagKopierer.overfør(sisteAvsluttedeYtelsesvurdering.id, nyBehandling.id)
            behandlingRepository.flyttForrigeBehandlingId(åpenRevurdering.id, nyBehandling.id)
            åpenRevurdering.forrigeBehandlingId = nyBehandling.id
        }
    }

    fun oppdaterVurderingsbehovOgÅrsak(
        behandling: Behandling,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): Behandling {
        check(!trukketSøknadService.søknadErTrukket(behandling.id)) {
            "ikke lov å oppdatere behandling for trukket søknad ${behandling.sakId}"
        }
        // Valider at behandlingen står i et sted hvor den kan data
        validerStegStatus(behandling)
        behandlingRepository.oppdaterVurderingsbehovOgÅrsak(behandling, vurderingsbehovOgÅrsak)
        return behandling
    }

    fun finnEllerOpprettBehandling(
        saksnummer: Saksnummer,
        vurderingsbehovOgÅrsak: VurderingsbehovOgÅrsak
    ): OpprettetBehandling {
        val sak = sakRepository.hent(saksnummer)

        return finnEllerOpprettBehandling(sak.id, vurderingsbehovOgÅrsak)
    }

    fun lukkBehandling(behandlingId: BehandlingId) {
        // Valider siste stegstatus behandlingen
        validerAtSisteStegstatusErAvsluttet(behandlingId)

        behandlingRepository.oppdaterBehandlingStatus(
            behandlingId = behandlingId,
            status = Status.AVSLUTTET
        )

        val behandling = behandlingRepository.hent(behandlingId)
        if (behandling.typeBehandling() == TypeBehandling.Utenlandsopphold) {
            startNesteSøknadUtenlandsoppholdIKø(behandling.sakId)
        }
    }
    private fun startNesteSøknadUtenlandsoppholdIKø(sakId: SakId) {
        val nesteSøknad = mottattDokumentRepository
            .hentUbehandledeDokumenterAvType(sakId, InnsendingType.SØKNAD_UTENLANDSOPPHOLD)
            .minByOrNull { it.mottattTidspunkt }
            ?: return

        log.info("Starter behandling av neste søknad om opphold i utlandet i kø for sak $sakId")
        flytJobbRepository.leggTil(HåndterUbehandletDokumentJobbUtfører.nyJobb(sakId, nesteSøknad.referanse))
    }

    private fun validerAtSisteStegstatusErAvsluttet(behandlingId: BehandlingId) {
        val oppdatertBehandling = behandlingRepository.hent(behandlingId)
        val aktivtSteg = oppdatertBehandling.aktivtStegTilstand()
        require(aktivtSteg.status() == StegStatus.AVSLUTTER) {
            "Aktivt steg ${aktivtSteg.steg()} har status ${aktivtSteg.status()}, men forventet status ${StegStatus.AVSLUTTER}"
        }
    }


    private fun validerStegStatus(behandling: Behandling) {
        val flyt = behandling.flyt()
        if (!flyt.skalOppdatereFaktagrunnlag()) {
            throw IllegalStateException("Behandlingen[${behandling.referanse}] kan ikke motta opplysinger nå, avventer fullføring av steg som ligger etter at oppdatering av faktagrunnlag opphører.")
        }
    }

    /** Antagelse som kaller må ivareta: ingen avbrutte behandlinger finnes i [ytelsesbehandlinger]. */
    private fun comparator(ytelsesbehandlinger: List<Behandling>): Comparator<Behandling> {
        /* Finn siste ytelsesbehandling basert på `forrigeBehandlingId`-kjeden.
         * Behandlingene er i praksis en singly-linked list. Pekerne går "feil vei",
         * så vi regner ut bakover-pekerne.
        **/

        val nesteId = mutableMapOf<BehandlingId, BehandlingId>()
        for (behandling in ytelsesbehandlinger) {
            nesteId[behandling.forrigeBehandlingId ?: continue] = behandling.id
        }

        val sortedListOfBehandlingId = mutableListOf<BehandlingId>()
        var currentBehandlingId = ytelsesbehandlinger.find { it.forrigeBehandlingId == null }?.id
        while (currentBehandlingId != null) {
            sortedListOfBehandlingId.add(currentBehandlingId)
            currentBehandlingId = nesteId[currentBehandlingId]
        }

        return Comparator { b1, b2 ->
            val indexB1 = sortedListOfBehandlingId.indexOf(b1.id)
            val indexB2 = sortedListOfBehandlingId.indexOf(b2.id)
            indexB1.compareTo(indexB2)
        }
    }
}
