package no.nav.aap.behandlingsflyt.flyt

import com.papsign.ktor.openapigen.route.path.normal.NormalOpenAPIRoute
import com.papsign.ktor.openapigen.route.response.respond
import com.papsign.ktor.openapigen.route.response.respondWithStatus
import com.papsign.ktor.openapigen.route.route
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import no.nav.aap.behandlingsflyt.behandling.Resultat
import no.nav.aap.behandlingsflyt.behandling.ResultatUtleder
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovOrkestrator
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehovene
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.BehandlingTilstandValidator
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.avbrytaktivitetspliktbehandling.AvbrytAktivitetspliktbehandlingService
import no.nav.aap.behandlingsflyt.flyt.flate.visning.DynamiskStegGruppeVisningService
import no.nav.aap.behandlingsflyt.flyt.flate.visning.ProsesseringStatus
import no.nav.aap.behandlingsflyt.flyt.flate.visning.Visning
import no.nav.aap.behandlingsflyt.hendelse.mottak.BehandlingSattPåVent
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.behandling.BehandlingReferanse
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.ResultatKode
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegGruppe
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.mdc.LogKontekst
import no.nav.aap.behandlingsflyt.mdc.LoggingKontekst
import no.nav.aap.behandlingsflyt.prosessering.ProsesserBehandlingJobbUtfører
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.lås.TaSkriveLåsRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.tilgang.TilgangGateway
import no.nav.aap.behandlingsflyt.tilgang.relevanteIdenterForBehandlingResolver
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.dbconnect.transaction
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.IkkeTillattException
import no.nav.aap.komponenter.httpklient.httpclient.tokenprovider.OidcToken
import no.nav.aap.komponenter.repository.RepositoryRegistry
import no.nav.aap.komponenter.server.auth.bruker
import no.nav.aap.komponenter.server.auth.token
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.motor.FlytJobbRepository
import no.nav.aap.motor.JobbInput
import no.nav.aap.motor.JobbStatus
import no.nav.aap.motor.api.JobbInfoDto
import no.nav.aap.tilgang.AuthorizationParamPathConfig
import no.nav.aap.tilgang.BehandlingPathParam
import no.nav.aap.tilgang.Operasjon
import no.nav.aap.tilgang.RelevanteIdenter
import no.nav.aap.tilgang.authorizedGet
import no.nav.aap.tilgang.authorizedPost
import org.slf4j.LoggerFactory
import java.util.UUID
import javax.sql.DataSource

private val log = LoggerFactory.getLogger("flytApi")

fun NormalOpenAPIRoute.flytApi(
    dataSource: DataSource,
    repositoryRegistry: RepositoryRegistry,
    gatewayProvider: GatewayProvider,
) {
    val unleashGateway = gatewayProvider.provide<UnleashGateway>()
    val tilgangGateway = gatewayProvider.provide<TilgangGateway>()

    route("/api/behandling") {
        route("/{referanse}/flyt") {
            authorizedGet<BehandlingReferanse, BehandlingFlytOgTilstandDto>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam("referanse")
                )
            ) { req ->
                val dto = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val sakRepository = repositoryProvider.provide<SakRepository>()
                    val resultatUtleder = ResultatUtleder(repositoryProvider, gatewayProvider)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val avklaringsbehovRepository =
                        repositoryProvider.provide<AvklaringsbehovRepository>()

                    var behandling = BehandlingReferanseService(behandlingRepository).behandling(req)
                    val sak = sakRepository.hent(behandling.sakId)
                    val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                    val flytJobbRepository = repositoryProvider.provide<FlytJobbRepository>()
                    val gruppeVisningService = DynamiskStegGruppeVisningService(repositoryProvider, gatewayProvider)
                    val avbrytAktivitetspliktbehandlingService =
                        AvbrytAktivitetspliktbehandlingService(repositoryProvider)

                    val jobber = flytJobbRepository.hentJobberForBehandling(behandling.id.toLong())
                        .filter { it.type() == ProsesserBehandlingJobbUtfører.type }

                    val prosessering = lagProsessering(jobber, flytJobbRepository)

                    // Henter denne ut etter status er utledet for å være sikker på at dataene er i rett tilstand
                    behandling = BehandlingReferanseService(behandlingRepository).behandling(req)
                    val flyt = behandling.flyt()

                    val skalViseKravSteg =
                        unleashGateway.isEnabled(BehandlingsflytFeature.KravSteg)
                    val skalViseAvslag11_27 = unleashGateway.isEnabled(BehandlingsflytFeature.KravManuellVurdering)

                    val stegGrupper =
                        flyt.stegene().groupBy { steg -> steg.gruppe }
                            .filter { it.key != StegGruppe.KRAV || skalViseKravSteg }
                            .filter { it.key != StegGruppe.AVSLAG_11_27 || skalViseAvslag11_27 }
                    val aktivtSteg = behandling.aktivtSteg()
                    val aktivtStegDefinisjon = Definisjon.fraStegType(aktivtSteg)
                    var erFullført = true

                    val vurdertStegPair =
                        utledVurdertGruppe(prosessering, aktivtSteg, flyt, avklaringsbehovene)

                    val legacyFrivillige = Definisjon.legacyAutomatiskFrivillgeAvklaringsbehov

                    val alleAvklaringsbehov = avklaringsbehovene.allePlussFrivillige(behandling, legacyFrivillige)
                    val resultatKode = when {
                        ((behandling.typeBehandling() == TypeBehandling.Revurdering) && (resultatUtleder.utledResultatRevurderingsBehandling(
                            behandling
                        ) == Resultat.AVBRUTT)) -> ResultatKode.AVBRUTT

                        ((behandling.typeBehandling() == TypeBehandling.Aktivitetsplikt || behandling.typeBehandling() == TypeBehandling.Aktivitetsplikt11_9) && (avbrytAktivitetspliktbehandlingService.behandlingErAvbrutt(
                            behandling.id
                        ))) -> ResultatKode.AVBRUTT

                        else -> null
                    }


                    BehandlingFlytOgTilstandDto(
                        flyt = stegGrupper.map { (gruppe, steg) ->
                            erFullført = erFullført && erStegGruppeFullført(gruppe, aktivtSteg, behandling)
                            FlytGruppe(
                                stegGruppe = gruppe,
                                skalVises = gruppeVisningService.skalVises(gruppe, behandling.id),
                                erFullført = erFullført,
                                steg = steg.map { stegType ->
                                    FlytSteg(
                                        stegType = stegType,
                                        avklaringsbehov = alleAvklaringsbehov
                                            .filter { avklaringsbehov ->
                                                avklaringsbehov.skalLøsesISteg(stegType)
                                            }
                                            .map { behov ->
                                                AvklaringsbehovDTO(
                                                    avklaringsbehov = behov,
                                                    kravdato = sak.rettighetsperiode.fom,
                                                )
                                            },
                                    )
                                }
                            )
                        },
                        aktivtSteg = aktivtSteg,
                        aktivtStegDefinisjon = aktivtStegDefinisjon,
                        aktivGruppe = aktivtSteg.gruppe,
                        vurdertSteg = vurdertStegPair?.second,
                        vurdertGruppe = vurdertStegPair?.first,
                        behandlingVersjon = behandling.versjon,
                        prosessering = prosessering,
                        visning = utledVisning(
                            aktivtSteg = aktivtSteg,
                            flyt = flyt,
                            avklaringsbehovene = avklaringsbehovene,
                            status = prosessering.status,
                            typeBehandling = behandling.typeBehandling(),
                            bruker = bruker(),
                            behandlingStatus = behandling.status(),
                            unleashGateway = unleashGateway,
                            resultatKode
                        )
                    )
                }
                respond(dto)
            }
        }

        route("/{referanse}/flyt/prosessering") {
            authorizedGet<BehandlingReferanse, Prosessering>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam("referanse")
                )
            ) { req ->
                val prosessering = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()

                    val behandlingId = BehandlingReferanseService(behandlingRepository).behandling(req).id

                    val flytJobbRepository = repositoryProvider.provide<FlytJobbRepository>()

                    val jobber = flytJobbRepository.hentJobberForBehandling(behandlingId.toLong())
                        .filter { it.type() == ProsesserBehandlingJobbUtfører.type }

                    lagProsessering(jobber, flytJobbRepository)

                }
                respond(prosessering)
            }
        }

        route("/{referanse}/sett-på-vent") {
            authorizedPost<BehandlingReferanse, BehandlingResultatDto, SettPåVentRequest>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    operasjon = Operasjon.SAKSBEHANDLE,
                    behandlingPathParam = BehandlingPathParam("referanse"),
                    påkrevdRolle = Definisjon.MANUELT_SATT_PÅ_VENT.løsesAv
                )
            ) { request, body ->
                val (åpentAvklaringsbehov, relevanteIdenter) = dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()
                    val behandling = BehandlingReferanseService(behandlingRepository).behandling(request)
                    val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                    val avklaringsbehovSomMåLøses = avklaringsbehovene.måLøses().filterNot { it.erVentepunkt() }
                        .sortedWith(behandling.flyt().avklaringsbehovComparator).first().definisjon
                    val relevanteIdenter = runBlocking {
                        relevanteIdenterForBehandlingResolver(
                            repositoryRegistry,
                            dataSource
                        ).resolve(request.referanse.toString())
                    }
                    Pair(avklaringsbehovSomMåLøses, relevanteIdenter)
                }
                sjekkTilgangTilSettPåVent(
                    åpentAvklaringsbehov = åpentAvklaringsbehov,
                    tilgangGateway = tilgangGateway,
                    token = token(),
                    behandlingsreferanse = request.referanse,
                    relevanteIdenter = relevanteIdenter,
                )

                dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    LoggingKontekst(
                        repositoryProvider.provide(),
                        LogKontekst(referanse = BehandlingReferanse(request.referanse))
                    ).use {
                        val behandlingRepository =
                            repositoryProvider.provide<BehandlingRepository>()
                        val flytJobbRepository = repositoryProvider.provide<FlytJobbRepository>()
                        BehandlingTilstandValidator(
                            BehandlingReferanseService(behandlingRepository),
                            flytJobbRepository
                        ).validerTilstand(
                            request,
                            body.behandlingVersjon
                        )
                        val taSkriveLåsRepository =
                            repositoryProvider.provide<TaSkriveLåsRepository>()
                        val lås = taSkriveLåsRepository.lås(request.referanse)
                        AvklaringsbehovOrkestrator(repositoryProvider, gatewayProvider)
                            .settBehandlingPåVent(
                                lås.behandlingSkrivelås.id, BehandlingSattPåVent(
                                    frist = body.frist,
                                    begrunnelse = body.begrunnelse,
                                    behandlingVersjon = body.behandlingVersjon,
                                    grunn = body.grunn,
                                    bruker = bruker()
                                )
                            )
                        taSkriveLåsRepository.verifiserSkrivelås(lås)
                    }
                }
                respondWithStatus(HttpStatusCode.NoContent)
            }
        }

        route("/{referanse}/oppdater-venteinformasjon") {
            authorizedPost<BehandlingReferanse, BehandlingResultatDto, OppdaterVenteinformasjonRequest>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    operasjon = Operasjon.SAKSBEHANDLE,
                    behandlingPathParam = BehandlingPathParam("referanse"),
                    påkrevdRolle = Definisjon.MANUELT_SATT_PÅ_VENT.løsesAv
                )
            ) { request, body ->
                val (åpentAvklaringsbehov, relevanteIdenter) = dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val avklaringsbehovRepository = repositoryProvider.provide<AvklaringsbehovRepository>()
                    val behandling = BehandlingReferanseService(behandlingRepository).behandling(request)
                    val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)
                    val avklaringsbehovSomMåLøses =
                        requireNotNull(avklaringsbehovene.måLøses().filterNot { it.erVentepunkt() }
                            .sortedWith(behandling.flyt().avklaringsbehovComparator).firstOrNull()?.definisjon) {
                            "Prøver å endre på ventbehov i behandling[${behandling.referanse}] som ikke har et åpent avklaringsbehov utenom ventebehovet."
                        }
                    val relevanteIdenter = runBlocking {
                        relevanteIdenterForBehandlingResolver(
                            repositoryRegistry,
                            dataSource
                        ).resolve(request.referanse.toString())
                    }
                    Pair(avklaringsbehovSomMåLøses, relevanteIdenter)
                }
                sjekkTilgangTilSettPåVent(
                    åpentAvklaringsbehov = åpentAvklaringsbehov,
                    tilgangGateway = tilgangGateway,
                    token = token(),
                    behandlingsreferanse = request.referanse,
                    relevanteIdenter = relevanteIdenter,
                )

                dataSource.transaction { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    LoggingKontekst(
                        repositoryProvider.provide(),
                        LogKontekst(referanse = BehandlingReferanse(request.referanse))
                    ).use {
                        val behandlingRepository =
                            repositoryProvider.provide<BehandlingRepository>()
                        val flytJobbRepository = repositoryProvider.provide<FlytJobbRepository>()
                        BehandlingTilstandValidator(
                            BehandlingReferanseService(behandlingRepository),
                            flytJobbRepository
                        ).validerTilstand(
                            request,
                            body.behandlingVersjon
                        )
                        val taSkriveLåsRepository =
                            repositoryProvider.provide<TaSkriveLåsRepository>()
                        val lås = taSkriveLåsRepository.lås(request.referanse)
                        AvklaringsbehovOrkestrator(repositoryProvider, gatewayProvider)
                            .oppdaterVentebehovForBehandling(
                                behandlingId = lås.behandlingSkrivelås.id,
                                avklaringsbehovKode = body.avklaringsbehovKode,
                                hendelse = BehandlingSattPåVent(
                                    frist = body.frist,
                                    begrunnelse = body.begrunnelse,
                                    behandlingVersjon = body.behandlingVersjon,
                                    grunn = body.grunn,
                                    bruker = bruker()
                                )
                            )
                        taSkriveLåsRepository.verifiserSkrivelås(lås)
                    }
                }
                respondWithStatus(HttpStatusCode.NoContent)
            }
        }
        route("/{referanse}/vente-informasjon") {
            authorizedGet<BehandlingReferanse, Venteinformasjon>(
                AuthorizationParamPathConfig(
                    relevanteIdenterResolver = relevanteIdenterForBehandlingResolver(repositoryRegistry, dataSource),
                    behandlingPathParam = BehandlingPathParam(
                        "referanse"
                    )
                )
            ) { request ->
                val dto = dataSource.transaction(readOnly = true) { connection ->
                    val repositoryProvider = repositoryRegistry.provider(connection)
                    val behandlingRepository = repositoryProvider.provide<BehandlingRepository>()
                    val avklaringsbehovRepository =
                        repositoryProvider.provide<AvklaringsbehovRepository>()

                    val behandling = BehandlingReferanseService(behandlingRepository).behandling(request)
                    val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(behandling.id)

                    val ventepunkter = avklaringsbehovene.hentÅpneVentebehov()
                    if (avklaringsbehovene.erSattPåVent()) {
                        val avklaringsbehov = ventepunkter.first()
                        Venteinformasjon(
                            avklaringsbehov.definisjon,
                            avklaringsbehov.frist(),
                            avklaringsbehov.begrunnelse(),
                            requireNotNull(avklaringsbehov.venteårsak())
                        )
                    } else {
                        null
                    }
                }
                if (dto == null) {
                    respondWithStatus(HttpStatusCode.NoContent)
                } else {
                    respond(dto)
                }
            }
        }
    }
}

private fun erStegGruppeFullført(
    gruppe: StegGruppe,
    aktivtSteg: StegType,
    behandling: Behandling
): Boolean {
    if (gruppe == aktivtSteg.gruppe) {
        return behandling.aktivtStegTilstand().status() == StegStatus.AVSLUTTER
    }
    return true
}

private suspend fun sjekkTilgangTilSettPåVent(
    åpentAvklaringsbehov: Definisjon,
    tilgangGateway: TilgangGateway,
    token: OidcToken,
    behandlingsreferanse: UUID,
    relevanteIdenter: RelevanteIdenter
) {
    val harTilgang =
        tilgangGateway.sjekkTilgangTilBehandling(
            behandlingsreferanse,
            åpentAvklaringsbehov,
            token,
            relevanteIdenter
        )

    if (!harTilgang) {
        throw IkkeTillattException("Ikke tilgang til å sette behandlingen på vent.")
    }
}

// Utleder hvilken visningsgruppe frontend skal rute til for kvalitetsikring / totrinn
private fun utledVurdertGruppe(
    prosessering: Prosessering,
    aktivtSteg: StegType,
    flyt: BehandlingFlyt,
    avklaringsbehovene: Avklaringsbehovene
): Pair<StegGruppe, StegType>? {
    if (prosessering.status == ProsesseringStatus.FERDIG) {
        if (aktivtSteg == StegType.KVALITETSSIKRING) {
            val relevanteBehov = avklaringsbehovene.alle().filter { it.kreverKvalitetssikring() }
                .filter { avklaringsbehov -> avklaringsbehov.erIkkeAvbrutt() }

            val stegType = requireNotNull(flyt.skalTilStegForBehov(relevanteBehov)) {
                "Kunne ikke utlede skalTilStegForBehov med relevante behov: $relevanteBehov"
            }

            return stegType.gruppe to stegType
        } else if (aktivtSteg == StegType.FATTE_VEDTAK) {
            val relevanteBehov = avklaringsbehovene.alle().filter { it.erTotrinn() }
                .filter { avklaringsbehov -> avklaringsbehov.erIkkeAvbrutt() }
                .filter { avklaringsbehov -> !avklaringsbehov.erTotrinnsVurdert() }

            val stegType = requireNotNull(flyt.skalTilStegForBehov(relevanteBehov)) {
                "Kunne ikke utlede skalTilStegForBehov med relevante behov: $relevanteBehov"
            }

            return stegType.gruppe to stegType
        }
    }
    return null
}

private fun hentFeilmeldingHvisBehov(
    status: JobbStatus,
    jobbId: Long,
    flytJobbRepository: FlytJobbRepository
): String? {
    if (status == JobbStatus.FEILET) {
        return flytJobbRepository.hentFeilmeldingForOppgave(jobbId)
    }
    return null
}

private fun utledStatus(jobber: List<JobbInput>): ProsesseringStatus {
    if (jobber.isEmpty()) {
        return ProsesseringStatus.FERDIG
    }
    if (jobber.any { it.status() == JobbStatus.FEILET }) {
        return ProsesseringStatus.FEILET
    }

    log.info("Har følgende jobber som ikke er utført: ${jobber.joinToString(", ") { it.navn() }}")
    return ProsesseringStatus.JOBBER
}

private fun lagProsessering(
    jobber: List<JobbInput>,
    flytJobbRepository: FlytJobbRepository
): Prosessering = Prosessering(
    utledStatus(jobber),
    jobber.map {
        JobbInfoDto(
            id = it.jobbId(),
            type = it.type(),
            status = it.status(),
            planlagtKjøretidspunkt = it.nesteKjøring(),
            metadata = emptyMap(),
            antallFeilendeForsøk = it.antallRetriesForsøkt(),
            feilmelding = hentFeilmeldingHvisBehov(
                it.status(),
                it.jobbId(),
                flytJobbRepository
            ),
            beskrivelse = it.beskrivelse(),
            navn = it.navn(),
            opprettetTidspunkt = it.opprettetTidspunkt(),
        )
    })

internal fun utledVisning(
    aktivtSteg: StegType,
    flyt: BehandlingFlyt,
    avklaringsbehovene: Avklaringsbehovene,
    status: ProsesseringStatus,
    typeBehandling: TypeBehandling,
    bruker: Bruker,
    behandlingStatus: Status,
    unleashGateway: UnleashGateway,
    resultatKode: ResultatKode?
): Visning {
    val brukerHarIngenValidering = unleashGateway.isEnabled(BehandlingsflytFeature.IngenValidering, bruker)

    val brukerHarKvalitetssikret = avklaringsbehovene.erLøstAv(bruker, Definisjon.KVALITETSSIKRING)
    val brukerHarBesluttet = avklaringsbehovene.erLøstAv(bruker, Definisjon.FATTE_VEDTAK)

    val jobberEllerFeilet = status in listOf(ProsesseringStatus.JOBBER, ProsesseringStatus.FEILET)
    val påVent = avklaringsbehovene.erSattPåVent()
    val beslutterReadOnly = aktivtSteg != StegType.FATTE_VEDTAK
    val erTilKvalitetssikring =
        avklaringsbehovene.erÅpent(Definisjon.KVALITETSSIKRING) && aktivtSteg == StegType.KVALITETSSIKRING

    val saksbehandlerReadOnly = erTilKvalitetssikring ||
            // Trenger denne i tilfelle det skjer feil i flyten innen vi når IVERKSETTES-status
            erEtterBeslutterstegetHvisEksisterer(flyt, aktivtSteg) ||
            // Trenger denne for flyter som ikke har beslutter-steg
            behandlingStatus.erVedtatt() ||
            (!brukerHarIngenValidering && (brukerHarKvalitetssikret || brukerHarBesluttet))

    val visBeslutterKort =
        !beslutterReadOnly || (!saksbehandlerReadOnly && avklaringsbehovene.harVærtSendtTilbakeFraBeslutterTidligere())
    val visKvalitetssikringKort = utledVisningAvKvalitetsikrerKort(avklaringsbehovene)
    val kvalitetssikringReadOnly = visKvalitetssikringKort && flyt.erStegFør(aktivtSteg, StegType.KVALITETSSIKRING)
    val visBrevkort = avklaringsbehovene.erÅpent(Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV)
            || avklaringsbehovene.erÅpent(Definisjon.SKRIV_FORHÅNDSVARSEL_KLAGE_FORMKRAV_BREV)

    if (jobberEllerFeilet) {
        return Visning(
            saksbehandlerReadOnly = true,
            beslutterReadOnly = true,
            kvalitetssikringReadOnly = true,
            visBeslutterKort = visBeslutterKort,
            visKvalitetssikringKort = visKvalitetssikringKort,
            visVentekort = påVent,
            visBrevkort = false,
            typeBehandling = typeBehandling,
            brukerHarBesluttet = brukerHarBesluttet,
            brukerHarKvalitetssikret = brukerHarKvalitetssikret,
            resultatKode = resultatKode
        )
    } else {
        return Visning(
            saksbehandlerReadOnly = påVent || saksbehandlerReadOnly,
            beslutterReadOnly = påVent || beslutterReadOnly,
            kvalitetssikringReadOnly = påVent || kvalitetssikringReadOnly,
            visBeslutterKort = visBeslutterKort,
            visKvalitetssikringKort = visKvalitetssikringKort,
            visVentekort = påVent,
            visBrevkort = visBrevkort,
            typeBehandling = typeBehandling,
            brukerHarBesluttet = if (brukerHarIngenValidering) {
                false
            } else {
                brukerHarBesluttet
            },
            brukerHarKvalitetssikret = if (brukerHarIngenValidering) {
                false
            } else {
                brukerHarKvalitetssikret
            },
            resultatKode = resultatKode
        )
    }
}

private fun utledVisningAvKvalitetsikrerKort(
    avklaringsbehovene: Avklaringsbehovene
): Boolean {
    if (avklaringsbehovene.skalTilbakeføresEtterKvalitetssikring()) {
        return true
    }
    if (avklaringsbehovene.erÅpent(Definisjon.KVALITETSSIKRING)) {
        return true
    }
    return false
}

private fun erEtterBeslutterstegetHvisEksisterer(flyt: BehandlingFlyt, aktivtSteg: StegType): Boolean {
    return flyt.stegene().contains(StegType.FATTE_VEDTAK) && !flyt.erStegFør(
        aktivtSteg,
        StegType.FATTE_VEDTAK
    )
}
