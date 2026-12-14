package no.nav.aap.behandlingsflyt.behandling.vedtak

import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.StegStatus
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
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
     * brukeren kunne melde seg for. Behandlinger som bare gjelder mottatt meldekort, er ikke reelle vedtak om rett
     * og tas ikke med.
     */
    fun vedtakshistorikkForMeldeplikt(sak: Sak): List<VedtakMedRett> {
        return behandlingRepository.hentAlleMedVedtakFor(sak.id, TypeBehandling.ytelseBehandlingstyper())
            .filterNot { behandling ->
                // Meldekort-behandlinger filtreres bort for å unngå å loope igjennom unødig mange behandlinger
                behandling.vurderingsbehov.isNotEmpty() &&
                        behandling.vurderingsbehov.all { it == Vurderingsbehov.MOTTATT_MELDEKORT }
            }
            .map { behandling ->
                VedtakMedRett(
                    vedtakstidspunkt = behandling.vedtakstidspunkt,
                    perioderMedRett = underveisRepository.hentHvisEksisterer(behandling.id)
                        ?.somTidslinje()
                        ?.mapValue { it.rettighetsType != null }
                        ?.filter { it.verdi }
                        ?.komprimer()
                        ?.segmenter()
                        ?.map { it.periode }
                        .orEmpty(),
                )
            }
            .sortedBy { it.vedtakstidspunkt }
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
