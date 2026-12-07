package no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovForSak
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovOperasjonerRepository
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadRepository
import no.nav.aap.behandlingsflyt.hendelse.oppgavestyring.MarkeringForBehandling
import no.nav.aap.behandlingsflyt.hendelse.oppgavestyring.MarkeringHendelseType
import no.nav.aap.behandlingsflyt.hendelse.oppgavestyring.OppgavestyringGateway
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status.SENDT_TILBAKE_FRA_BESLUTTER
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.flate.BehandlingReferanseService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryProvider

class SaksHistorikkService(
    private val behandlingRepository: BehandlingRepository,
    private val avklaringsbehovOperasjonerRepository: AvklaringsbehovOperasjonerRepository,
    private val trukketSøknadRepository: TrukketSøknadRepository,
    private val oppgavestyringGateway: OppgavestyringGateway,
) {
    constructor(
        repositoryProvider: RepositoryProvider,
        gatewayProvider: GatewayProvider
    ) : this(
        behandlingRepository = repositoryProvider.provide(),
        avklaringsbehovOperasjonerRepository = repositoryProvider.provide(),
        trukketSøknadRepository = repositoryProvider.provide(),
        oppgavestyringGateway = gatewayProvider.provide()
    )

    fun utledSaksHistorikk(sak: Sak): List<BehandlingHistorikkDTO> {
        val alleBehandlinger = behandlingRepository.hentAlleFor(sak.id)
        val behandlingerMedBehov = avklaringsbehovOperasjonerRepository
            .hentAlleAvklaringsbehovForSak(alleBehandlinger.map { it.id })

        val opprettelsesHendelser = utledOpprettelseHendelser(alleBehandlinger)
        val behandlingHendelser = utledBehandlingHendelser(behandlingerMedBehov)
        val returerMedÅrsakHendelser = utledReturerMedÅrsak(behandlingerMedBehov)
        val markeringerHendelser = utledMarkeringerHendelser(sak.saksnummer)

        return (opprettelsesHendelser + behandlingHendelser + returerMedÅrsakHendelser + markeringerHendelser)
            .groupBy { it.behandlingId }
            .map { (_, behandlingData) ->
                val samlet = behandlingData
                    .flatMap { it.hendelser }
                    .sortedByDescending { it.tidspunkt }
                BehandlingHistorikkDTO(samlet)
            }
    }

    private fun utledBehandlingHendelser(
        behandlingerMedBehov: List<AvklaringsbehovForSak>
    ): List<BehandlingHistorikkInternal> {
        val relevanteDefinisjoner = setOf(
            Definisjon.FATTE_VEDTAK,
            Definisjon.FORESLÅ_VEDTAK,
            Definisjon.SKRIV_VEDTAKSBREV,
            Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER,
            Definisjon.BESTILL_LEGEERKLÆRING,
            Definisjon.MANUELT_SATT_PÅ_VENT,
            Definisjon.KVALITETSSIKRING,
            Definisjon.VURDER_TREKK_AV_SØKNAD
        )

        val avklaringsbehovene = behandlingerMedBehov.flatMap { it.avklaringsbehov }
        val erVedtatt =
            avklaringsbehovene.filter { it.erIkkeAvbrutt() && it.erTotrinn() }.all { it.erTotrinnsVurdert() }
        val alleBehovErKvalitetssikret =
            avklaringsbehovene.filter { it.erIkkeAvbrutt() && it.kreverKvalitetssikring() }
                .all { it.erKvalitetssikret() }

        return behandlingerMedBehov.mapNotNull { behandling ->
            val hendelser = behandling.avklaringsbehov
                .filter { it.definisjon in relevanteDefinisjoner }
                .flatMap { avklaringsbehov ->

                    when (avklaringsbehov.definisjon) {
                        Definisjon.FATTE_VEDTAK -> {
                            if (erVedtatt) {
                                avklaringsbehov.historikk
                                    .filter { it.status == Status.AVSLUTTET }
                                    .maxByOrNull { it.tidsstempel }
                                    ?.let {
                                        listOf(
                                            BehandlingHendelseDTO(
                                                hendelse = BehandlingHendelseType.VEDTAK_FATTET,
                                                tidspunkt = it.tidsstempel,
                                                utførtAv = it.endretAv.ident,
                                            )
                                        )
                                    }
                                    .orEmpty()
                            } else emptyList()
                        }

                        Definisjon.MANUELT_SATT_PÅ_VENT -> {
                            avklaringsbehov.historikk.map { h ->
                                val type = if (h.status == Status.AVSLUTTET) {
                                    BehandlingHendelseType.TATT_AV_VENT
                                } else {
                                    BehandlingHendelseType.SATT_PÅ_VENT
                                }

                                BehandlingHendelseDTO(
                                    hendelse = type,
                                    tidspunkt = h.tidsstempel,
                                    utførtAv = h.endretAv.ident,
                                    årsakTilSattPåVent = h.grunn,
                                    begrunnelse = h.begrunnelse
                                )
                            }
                        }

                        Definisjon.FORESLÅ_VEDTAK -> {
                            avklaringsbehov.historikk
                                .filter { it.status == Status.AVSLUTTET }
                                .map { h ->
                                    BehandlingHendelseDTO(
                                        hendelse = BehandlingHendelseType.SENDT_TIL_BESLUTTER,
                                        tidspunkt = h.tidsstempel,
                                        utførtAv = h.endretAv.ident,
                                    )
                                }
                        }

                        Definisjon.SKRIV_VEDTAKSBREV, Definisjon.SKRIV_VEDTAKSBREV_SAKSBEHANDLER -> {
                            avklaringsbehov.historikk
                                .filter { it.status == Status.AVSLUTTET }
                                .map { h ->
                                    BehandlingHendelseDTO(
                                        hendelse = BehandlingHendelseType.BREV_SENDT,
                                        tidspunkt = h.tidsstempel,
                                        utførtAv = h.endretAv.ident,
                                        begrunnelse = h.begrunnelse
                                    )
                                }
                        }

                        Definisjon.KVALITETSSIKRING -> {
                            val sendtTilKvalitetssikrer = avklaringsbehov
                                .historikk
                                .filter { it.status != Status.AVSLUTTET }
                                .map { h ->
                                    BehandlingHendelseDTO(
                                        hendelse = BehandlingHendelseType.SENDT_TIL_KVALITETSSIKRER,
                                        tidspunkt = h.tidsstempel,
                                        utførtAv = h.endretAv.ident,
                                        begrunnelse = h.begrunnelse
                                    )
                                }

                            val kvalitetssikretTidligere = if (alleBehovErKvalitetssikret) {
                                avklaringsbehov.historikk.filter { it.status == Status.AVSLUTTET }
                                    .maxByOrNull { it.tidsstempel }
                                    ?.let {
                                        listOf(
                                            BehandlingHendelseDTO(
                                                hendelse = BehandlingHendelseType.KVALITETSSIKRET,
                                                tidspunkt = it.tidsstempel,
                                                utførtAv = it.endretAv.ident,
                                            )
                                        )
                                    }.orEmpty()
                            } else emptyList()

                            sendtTilKvalitetssikrer.plus(kvalitetssikretTidligere)
                        }

                        Definisjon.BESTILL_LEGEERKLÆRING -> {
                            avklaringsbehov.historikk
                                .filter { it.status != Status.AVSLUTTET }
                                .map { h ->
                                    BehandlingHendelseDTO(
                                        hendelse = BehandlingHendelseType.BESTILT_LEGEERKLÆRING,
                                        tidspunkt = h.tidsstempel,
                                        utførtAv = h.endretAv.ident,
                                        begrunnelse = h.begrunnelse
                                    )
                                }
                        }

                        Definisjon.VURDER_TREKK_AV_SØKNAD -> {
                            val nyesteVurdering = trukketSøknadRepository
                                .hentTrukketSøknadVurderinger(behandling.behandlingId)
                                .maxByOrNull { it.vurdert }

                            if (nyesteVurdering?.skalTrekkes == true) {
                                avklaringsbehov.historikk
                                    .filter { it.status == Status.AVSLUTTET }
                                    .map { h ->
                                        BehandlingHendelseDTO(
                                            hendelse = BehandlingHendelseType.SØKNAD_TRUKKET,
                                            tidspunkt = h.tidsstempel,
                                            utførtAv = h.endretAv.ident,
                                        )
                                    }
                            } else emptyList()
                        }

                        else -> emptyList()
                    }
                }

            if (hendelser.isNotEmpty()) {
                BehandlingHistorikkInternal(behandling.behandlingId, hendelser)
            } else null
        }
    }

    private fun utledReturerMedÅrsak(
        behandlingerMedBehov: List<AvklaringsbehovForSak>
    ): List<BehandlingHistorikkInternal> {
        val returStatuser = listOf(
            SENDT_TILBAKE_FRA_KVALITETSSIKRER,
            SENDT_TILBAKE_FRA_BESLUTTER
        )

        return behandlingerMedBehov.mapNotNull { behandling ->
            val mapped = behandling.avklaringsbehov
                .flatMap { behov ->
                    behov.historikk
                        .filter { it.status in returStatuser }
                        .map { hendelse ->
                            val typeRetur = if (hendelse.status == SENDT_TILBAKE_FRA_KVALITETSSIKRER) {
                                BehandlingHendelseType.RETUR_FRA_KVALITETSSIKRER
                            } else {
                                BehandlingHendelseType.RETUR_FRA_BESLUTTER
                            }

                            BehandlingHendelseDTO(
                                hendelse = typeRetur,
                                tidspunkt = hendelse.tidsstempel,
                                utførtAv = hendelse.endretAv.ident,
                                årsakerTilRetur = hendelse.årsakTilRetur,
                                begrunnelse = hendelse.begrunnelse,
                            )
                        }
                }

            if (mapped.isNotEmpty()) {
                BehandlingHistorikkInternal(
                    behandling.behandlingId,
                    mapped
                )
            } else {
                null
            }
        }
    }

    private fun utledOpprettelseHendelser(alleBehandlinger: List<Behandling>): List<BehandlingHistorikkInternal> {
        return alleBehandlinger.map { behandling ->

            val hendelseType = when (behandling.årsakTilOpprettelse) {
                ÅrsakTilOpprettelse.SØKNAD -> BehandlingHendelseType.FØRSTEGANGSBEHANDLING_OPPRETTET
                ÅrsakTilOpprettelse.MANUELL_OPPRETTELSE -> BehandlingHendelseType.REVURDERING_OPPRETTET
                ÅrsakTilOpprettelse.KLAGE -> BehandlingHendelseType.KLAGE_OPPRETTET

                // Kan legge til flere hendelsestyper her, defaulter enn så lenge
                else -> {
                    BehandlingHendelseType.REVURDERING_OPPRETTET
                }
            }

            BehandlingHistorikkInternal(
                behandling.id,
                listOf(
                    BehandlingHendelseDTO(
                        hendelse = hendelseType,
                        årsakerTilOpprettelse = behandling.vurderingsbehov().map { it.type },
                        tidspunkt = behandling.opprettetTidspunkt
                    )
                )
            )
        }
    }

    private fun utledMarkeringerHendelser(saksnummer: Saksnummer): List<BehandlingHistorikkInternal> {
        val markeringer = oppgavestyringGateway.hentMarkeringerOgHistorikk(saksnummer)

        return markeringer.groupBy { it.behandlingRef }.mapNotNull { (behandlingRef, markeringer) ->
            val hendelser = markeringer.mapNotNull { markering ->
                val hendelseType = when (markering.hendelseType) {
                    MarkeringHendelseType.OPPRETTET -> when (markering.markeringType) {
                        MarkeringForBehandling.HASTER -> BehandlingHendelseType.MARKERING_HASTER_OPPRETTET
                        MarkeringForBehandling.AVSLAG_11_5 -> BehandlingHendelseType.MARKERING_AVSLAG_SYKDOM_OPPRETTET
                        MarkeringForBehandling.KLAR_TIL_BEHANDLING -> BehandlingHendelseType.MARKERING_KLAR_TIL_BEHANDLING_OPPRETTET
                    }
                    MarkeringHendelseType.FJERNET -> when (markering.markeringType) {
                        MarkeringForBehandling.HASTER -> BehandlingHendelseType.MARKERING_HASTER_FJERNET
                        MarkeringForBehandling.AVSLAG_11_5 -> BehandlingHendelseType.MARKERING_AVSLAG_SYKDOM_FJERNET
                        MarkeringForBehandling.KLAR_TIL_BEHANDLING -> BehandlingHendelseType.MARKERING_KLAR_TIL_BEHANDLING_FJERNET
                    }
                    else -> null
                } ?: return@mapNotNull null

                BehandlingHendelseDTO(
                    hendelse = hendelseType,
                    tidspunkt = markering.opprettetTidspunkt,
                    utførtAv = markering.opprettetAv,
                    begrunnelse = markering.begrunnelse,
                    resultat = markering.markeringType.name
                )
            }
            if (hendelser.isNotEmpty()) {
                val behandling = BehandlingReferanseService(behandlingRepository).behandling(behandlingRef)
                BehandlingHistorikkInternal(behandling.id, hendelser)
            } else null
        }
    }

    private data class BehandlingHistorikkInternal(
        val behandlingId: BehandlingId,
        val hendelser: List<BehandlingHendelseDTO> = emptyList()
    )
}

