package no.nav.aap.behandlingsflyt.prosessering

import no.nav.aap.behandlingsflyt.behandling.vedtakslengde.VedtakslengdeService
import no.nav.aap.behandlingsflyt.behandling.vedtakslengde.VedtakslengdeUtvidelse
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakId
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.motor.FlytJobbRepository
import no.nav.aap.motor.JobbInput
import no.nav.aap.motor.JobbUtfører
import no.nav.aap.motor.Prioritet
import no.nav.aap.motor.ProvidersJobbSpesifikasjon
import no.nav.aap.motor.cron.CronExpression
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDate.now

/**
 * Forlenger vedtaket på alle saker som har oppfylt ett år med rettighetstype bistandsbehov fra forrige sluttdato.
 * På sikt vil denne jobben også utvide andre vedtak hvor utvidelsen kan automatiseres slik som overgang alder,
 * utløp av kvote osv.
 */
class OpprettJobbUtvidVedtakslengdeJobbUtfører(
    private val behandlingService: BehandlingService,
    private val vedtakslengdeService: VedtakslengdeService,
    private val flytJobbRepository: FlytJobbRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) : JobbUtfører {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun utfør(input: JobbInput) {
        // Forlenger saker når det er 28 dager igjen til sluttdato (Tilsvarende Arena)
        val datoForUtvidelse = now(clock).plusDays(VedtakslengdeService.ANTALL_DAGER_FØR_UTVIDELSE)
        val saker = hentKandidaterForUtvidelseAvVedtakslengde(datoForUtvidelse)

        log.info("Fant ${saker.size} kandidater for utvidelse av vedtakslengde per $datoForUtvidelse")

        val (sakerSomHarEksisterendeJobb, sakerSomIkkeHarEksisterendeJobb) = saker.partition { finnesAlleredeUtvidVedtakslengdeJobbForSak(it) }

        if (sakerSomHarEksisterendeJobb.isNotEmpty()) {
            log.info("Filtrerer bort ${sakerSomHarEksisterendeJobb.size} saker som allerede har ventende utvidVedtakslengde-jobb. Saker: $sakerSomHarEksisterendeJobb")
        }

        sakerSomIkkeHarEksisterendeJobb
            .also { log.info("Oppretter jobber for ${it.size} saker som er aktuelle kandidator for utvidelse av vedtakslengde. Saker: $it") }
            .forEach {
                flytJobbRepository.leggTil(JobbInput(OpprettBehandlingUtvidVedtakslengdeJobbUtfører).forSak(it.toLong()).medPrioritet(Prioritet.BAKGRUNN))
            }
    }

    // TODO: Må filtrere vekk saker der saksbehandler bekreftet steget uten å legge inn en vurdering.
    //  De har ingen beholdt sluttdato, og er derfor fortsatt kandidater.
    private fun hentKandidaterForUtvidelseAvVedtakslengde(datoForUtvidelse: LocalDate): Set<SakId> {
        val alleSaker = vedtakslengdeService.hentSakerAktuelleForUtvidelseAvVedtakslengde(datoForUtvidelse)
        val (sakerMedÅpenUtvidelse, sakerUtenÅpenUtvidelse) = alleSaker.partition { harÅpenUtvidVedtakslengdeBehandling(it) }

        if (sakerMedÅpenUtvidelse.isNotEmpty()) {
            log.info("Filtrerer vekk ${sakerMedÅpenUtvidelse.size} saker som allerede har en åpen behandling med årsak UTVID_VEDTAKSLENGDE. Saker: $sakerMedÅpenUtvidelse")
        }

        val kandidater = sakerUtenÅpenUtvidelse
            .fold(KategoriserteKandidater()) { acc, sakId ->
                val utvidelse = vurderUtvidelseBehov(sakId)
                // Sikrer at nye typer i VedtakslengdeUtvidelse må håndteres
                when (utvidelse) {
                    is VedtakslengdeUtvidelse.Automatisk -> acc.copy(automatiske = acc.automatiske + sakId)
                    is VedtakslengdeUtvidelse.Manuell -> acc.copy(manuelle = acc.manuelle + sakId)
                    is VedtakslengdeUtvidelse.IngenFremtidigBistandsbehovRettighet -> acc.copy(ingenRettighet = acc.ingenRettighet + sakId)
                    is VedtakslengdeUtvidelse.SluttdatoBeholdt -> acc.copy(sluttdatoBeholdt = acc.sluttdatoBeholdt + sakId)
                    null -> acc.copy(ingenBehandling = acc.ingenBehandling + sakId)
                }
            }

        if (kandidater.ingenBehandling.isNotEmpty()) {
            log.info("Følgende saker har ingen gjeldende vedtatt behandling. Saker: ${kandidater.ingenBehandling}")
        }
        if (kandidater.ingenRettighet.isNotEmpty()) {
            log.info("Følgende saker har ingen fremtidig bistandsbehovrettighet. Saker: ${kandidater.ingenRettighet}")
        }
        if (kandidater.sluttdatoBeholdt.isNotEmpty()) {
            log.info("I følgende saker har saksbehandler valgt å beholde sluttdatoen. Saker: ${kandidater.sluttdatoBeholdt}")
        }
        if (kandidater.manuelle.isNotEmpty()) {
            log.info("Følgende saker trenger manuell utvidelse av vedtakslengde. Saker: ${kandidater.manuelle}")
        }
        if (kandidater.automatiske.isNotEmpty()) {
            log.info("Følgende saker får automatisk utvidet vedtakslengde. Saker: ${kandidater.automatiske}")
        }
        return kandidater.automatiske + kandidater.manuelle
    }

    private fun harÅpenUtvidVedtakslengdeBehandling(sakId: SakId): Boolean {
        val sisteBehandling = behandlingService.finnSisteGjeldendeEllerÅpneYtelsesbehandling(sakId) ?: return false
        return sisteBehandling.årsakTilOpprettelse == ÅrsakTilOpprettelse.UTVID_VEDTAKSLENGDE && sisteBehandling.status().erÅpen()
    }

    private fun vurderUtvidelseBehov(sakId: SakId): VedtakslengdeUtvidelse? {
        val sisteGjeldendeBehandling = behandlingService.finnBehandlingMedSisteFattedeVedtak(sakId)
            ?: return null

        // Bruker sisteGjeldendeBehandling.id både for behandlingId og forrigeBehandlingId fordi vi ser på gjeldende behandling
        return vedtakslengdeService.hentNesteVedtakslengdeUtvidelse(
            behandlingId = sisteGjeldendeBehandling.id,
            forrigeBehandlingId = sisteGjeldendeBehandling.id,
        )
    }

    private fun finnesAlleredeUtvidVedtakslengdeJobbForSak(sakId: SakId): Boolean =
        flytJobbRepository.hentJobberForSak(sakId.toLong())
            .any { it.type() == OpprettBehandlingUtvidVedtakslengdeJobbUtfører.type }

    private data class KategoriserteKandidater(
        val automatiske: Set<SakId> = emptySet(),
        val manuelle: Set<SakId> = emptySet(),
        val ingenRettighet: Set<SakId> = emptySet(),
        val sluttdatoBeholdt: Set<SakId> = emptySet(),
        val ingenBehandling: Set<SakId> = emptySet(),
    )

    companion object : ProvidersJobbSpesifikasjon {
        override fun konstruer(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider): JobbUtfører {
            return OpprettJobbUtvidVedtakslengdeJobbUtfører(
                behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
                vedtakslengdeService = VedtakslengdeService(repositoryProvider, gatewayProvider),
                flytJobbRepository = repositoryProvider.provide(),
            )
        }

        override val type = "batch.OpprettJobbUtvidVedtakslengde"
        override val navn = "Opprett jobber for å utvide vedtakslengde for saker"
        override val beskrivelse = "Skal opprette jobber for å utvide vedtakslengde for saker"

        /**
         * Kjøres hver dag kl 05:00
         */
        override val cron = CronExpression.createWithoutSeconds("0 5 * * *")
    }
}