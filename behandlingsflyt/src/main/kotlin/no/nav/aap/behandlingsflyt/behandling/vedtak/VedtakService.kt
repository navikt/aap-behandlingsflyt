package no.nav.aap.behandlingsflyt.behandling.vedtak

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.meldeplikt.VedtakMedRett
import java.time.LocalDate
import java.time.LocalDateTime

class VedtakService(
    private val vedtakRepository: VedtakRepository,
    private val behandlingRepository: BehandlingRepository,
    private val underveisRepository: UnderveisRepository,
) {
    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        vedtakRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide(),
    )

    fun lagreVedtak(behandlingId: BehandlingId, vedtakstidspunkt: LocalDateTime, virkningstidspunkt: LocalDate?) {
        vedtakRepository.lagre(behandlingId, vedtakstidspunkt, virkningstidspunkt)
    }

    fun vedtakstidspunktFørsteInnvilgelse(sak: Sak): LocalDateTime? {
        /* Denne  koden er ikke laget for å håndtere tilfeller der man omgjør en innvilgelse til avslag, og så senere innvilger igjen. */
        return behandlingRepository.hentAlleMedVedtakFor(sak.id, TypeBehandling.ytelseBehandlingstyper())
            .sortedBy { it.vedtakstidspunkt }
            .firstOrNull { underveisRepository.hentHvisEksisterer(it.id)?.harRett() == true }
            ?.vedtakstidspunkt
    }

    /**
     * Fattede vedtak i saken med periodene brukeren fikk rett i, brukt til å avgjøre hvilke meldeperioder
     * brukeren kunne melde seg for.
     *
     * Bare behandlinger som endret periodene med rett, regnes som vedtak om rett. Mange behandlinger fattes uten
     * å være reelle vedtak om rett (meldekort, G-regulering m.m.), og hvilke det er, kan ikke leses sikkert ut av
     * vurderingsbehov eller avklaringsbehov. Automatisk utvidet vedtakslengde endrer rett uten manuell behandling
     * og må telles. En behandling som ikke endrer rett, kan uansett ikke endre meldeplikten.
     */
    fun vedtakshistorikkForMeldeplikt(sak: Sak): List<VedtakMedRett> {
        val behandlinger = behandlingRepository.hentAlleMedVedtakFor(sak.id, TypeBehandling.ytelseBehandlingstyper())
        val underveisgrunnlag = underveisRepository.hentBulk(behandlinger.map { it.id })
        return behandlinger
            .sortedBy { it.vedtakstidspunkt }
            .map { behandling ->
                VedtakMedRett(
                    vedtakstidspunkt = behandling.vedtakstidspunkt,
                    perioderMedRett = underveisgrunnlag[behandling.id]
                        ?.somTidslinje()
                        ?.mapValue { it.rettighetsType != null }
                        ?.filter { it.verdi }
                        ?.komprimer()
                        ?.segmenter()
                        ?.map { it.periode }
                        .orEmpty(),
                )
            }
            .fold(emptyList()) { vedtakSomEndretRett, vedtak ->
                val gjeldendeRett = vedtakSomEndretRett.lastOrNull()?.perioderMedRett.orEmpty()
                if (vedtak.perioderMedRett == gjeldendeRett) vedtakSomEndretRett else vedtakSomEndretRett + vedtak
            }
    }

    fun hentVedtak(behandlingId: BehandlingId): Vedtak? {
        return vedtakRepository.hent(behandlingId)
    }

    fun vedtakstidspunkt(behandling: Behandling): LocalDateTime? {
        return when (behandling.typeBehandling()) {
            TypeBehandling.Klage -> {
                behandlingRepository.hentStegHistorikk(behandling.id)
                    .find { it.steg() == StegType.FATTE_VEDTAK && it.status() == StegStatus.AVSLUTTER }?.tidspunkt()
            }
            TypeBehandling.SvarFraAndreinstans -> null
            else -> vedtakRepository.hent(behandling.id)?.vedtakstidspunkt
        }
    }
}
