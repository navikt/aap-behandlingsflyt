package no.nav.aap.behandlingsflyt.sakogbehandling.sak.flate

import no.nav.aap.behandlingsflyt.behandling.Resultat
import no.nav.aap.behandlingsflyt.behandling.ResultatUtleder
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.behandling.tilkjentytelse.VirkningstidspunktService
import no.nav.aap.behandlingsflyt.behandling.tilbakekrevingsbehandling.TilbakekrevingBehandlingsstatus
import no.nav.aap.behandlingsflyt.behandling.tilbakekrevingsbehandling.TilbakekrevingRepository
import no.nav.aap.behandlingsflyt.behandling.underveis.RettighetstypeService
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.behandling.TypeBehandling
import no.nav.aap.behandlingsflyt.kontrakt.sak.Saksnummer
import no.nav.aap.behandlingsflyt.kontrakt.statistikk.ResultatKode
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.VurderingsbehovMedPeriode
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.ÅrsakTilOpprettelse
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Sak
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.db.PersonRepository
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.repository.RepositoryProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Tid
import java.time.LocalDate

class SakOgBehandlingService(
    private val resultatUtleder: ResultatUtleder,
    private val trukketSøknadService: TrukketSøknadService,
    private val sakRepository: SakRepository,
    private val behandlingRepository: BehandlingRepository,
    private val tilbakekrevingRepository: TilbakekrevingRepository,
    private val behandlingService: BehandlingService,
    private val personRepository: PersonRepository,
    private val rettighetstypeService: RettighetstypeService,
    private val virkningstidspunktService: VirkningstidspunktService,
) {
    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        resultatUtleder = ResultatUtleder(repositoryProvider, gatewayProvider),
        trukketSøknadService = TrukketSøknadService(repositoryProvider),
        sakRepository = repositoryProvider.provide(),
        behandlingRepository = repositoryProvider.provide(),
        tilbakekrevingRepository = repositoryProvider.provide(),
        behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
        personRepository = repositoryProvider.provide(),
        rettighetstypeService = RettighetstypeService(repositoryProvider, gatewayProvider),
        virkningstidspunktService = VirkningstidspunktService(repositoryProvider, gatewayProvider),
    )

    /** Returnerer saker fra eldste til nyeste, slik at Postmottak kan beholde siste rad per saksnummer. */
    fun finnsSaksInfoTilPostmottak(ident: Ident): List<SaksInfoTilPostmottak> {
        val person = personRepository.finn(ident) ?: return emptyList()

        val saker = sakRepository.finnSakerFor(person.id)
            .sortedWith(compareBy<Sak> { it.opprettetTidspunkt }.thenBy { it.id.toLong() })

        return saker.map { sak ->
            val finnesÅpenBehandling = behandlingService.finnÅpenYtelsesbehandling(sak.id) !== null
            val gjeldendeBehandling = behandlingService.finnGjeldendeYtelsesbehandling(sak.id)

            val harRettNåEllerIFramtiden = gjeldendeBehandling?.let {
                rettighetstypeService.rettighetstypeTidslinjeBakoverkompatibel(it.id)
                    .begrensetTil(Periode(LocalDate.now(), Tid.MAKS))
                    .isNotEmpty()
            }

            SaksInfoTilPostmottak(
                saksnummer = sak.saksnummer.toString(),
                finnesÅpenBehandling = finnesÅpenBehandling,
                periode = sak.rettighetsperiode,
                resultat = utledResultatKode(sak),
                harRettNåEllerIFramtiden = harRettNåEllerIFramtiden
            )
        }
    }

    fun finnSaksinfo(ident: Ident): List<SaksinfoDTO> {
        val person = personRepository.finn(ident) ?: return emptyList()

        return sakRepository.finnSakerFor(person.id).map { sak ->
            SaksinfoDTO(
                saksnummer = sak.saksnummer.toString(),
                opprettetTidspunkt = sak.opprettetTidspunkt,
                periode = sak.rettighetsperiode,
                ident = sak.person.aktivIdent().identifikator,
                resultat = utledResultatKode(sak)
            )
        }
    }

    private fun utledResultatKode(sak: Sak): ResultatKode? {
        val gjeldendeBehandling = behandlingRepository.finnGjeldendeVedtattBehandlingForSak(sak.id)
            ?.let { behandlingRepository.hent(it.behandlingId) }

        val resultat = if (gjeldendeBehandling == null) {
            behandlingRepository.hentAlleFor(sak.id)
                .filter { it.erYtelsesbehandling() }
                .maxByOrNull { it.opprettetTidspunkt }
                ?.let {
                    resultatUtleder.utledResultat(it).takeIf { res -> res == Resultat.TRUKKET }
                }
        } else {
            resultatUtleder.utledResultat(gjeldendeBehandling)
        }

        return when (resultat) {
            Resultat.INNVILGELSE -> ResultatKode.INNVILGET
            Resultat.AVSLAG -> ResultatKode.AVSLAG
            Resultat.TRUKKET -> ResultatKode.TRUKKET
            Resultat.AVBRUTT -> ResultatKode.AVBRUTT
            null -> null
        }
    }

    fun finnSakOgBehandlinger(saksnummer: Saksnummer): SakOgBehandlinger {
        var søknadErTrukket: Boolean? = null
        val sak = sakRepository.hent(saksnummer)

        val alleBehandlinger = behandlingRepository.hentAlleFor(sak.id)
        val behandlingstyper = behandlingService.utledFaktiskBehandlingstyper(alleBehandlinger)

        val gjeldendeYtelsesBehandling =
            behandlingService.finnBehandlingMedSisteFattedeVedtak(sak.id)
        val sisteYtelsesbehandling =
            behandlingService.finnSisteGjeldendeEllerÅpneYtelsesbehandling(sak.id)

        val behandlinger = alleBehandlinger.map { behandling ->
            if (behandling.typeBehandling() == TypeBehandling.Førstegangsbehandling) {
                søknadErTrukket = trukketSøknadService.søknadErTrukket(behandling.id)
            }
            val vurderingsbehov = behandling.vurderingsbehov().map(VurderingsbehovMedPeriode::type)
            BehandlinginfoDTO(
                referanse = behandling.referanse.referanse,
                typeBehandling = behandlingstyper[behandling.id] ?: behandling.typeBehandling(),
                status = behandling.status(),
                vurderingsbehov = vurderingsbehov,
                årsakTilOpprettelse = behandling.årsakTilOpprettelse,
                opprettet = behandling.opprettetTidspunkt,
                erGjeldende = behandling.id == gjeldendeYtelsesBehandling?.id,
                eksternSaksbehandlingsløsningUrl = null,
            )
        }

        val tilbakekrevingsbehandlinger = tilbakekrevingRepository.hent(sak.id).map { tilbakekrevingBehandling ->
            BehandlinginfoDTO(
                referanse = tilbakekrevingBehandling.tilbakekrevingBehandlingId,
                typeBehandling = TypeBehandling.Tilbakekreving,
                status = when (tilbakekrevingBehandling.behandlingsstatus) {
                    TilbakekrevingBehandlingsstatus.OPPRETTET -> Status.OPPRETTET
                    TilbakekrevingBehandlingsstatus.TIL_BEHANDLING -> Status.UTREDES
                    TilbakekrevingBehandlingsstatus.RETUR_FRA_BESLUTTER -> Status.UTREDES
                    TilbakekrevingBehandlingsstatus.TIL_GODKJENNING -> Status.UTREDES
                    TilbakekrevingBehandlingsstatus.TIL_FORHÅNDSVARSEL -> Status.UTREDES
                    TilbakekrevingBehandlingsstatus.TIL_BESLUTTER -> Status.UTREDES
                    TilbakekrevingBehandlingsstatus.AVSLUTTET -> Status.AVSLUTTET
                },
                vurderingsbehov = emptyList(),
                årsakTilOpprettelse = ÅrsakTilOpprettelse.TILBAKEKREVING_HENDELSE,
                opprettet = tilbakekrevingBehandling.sakOpprettet,
                eksternSaksbehandlingsløsningUrl = tilbakekrevingBehandling.saksbehandlingURL.toString(),
            )
        }

        return SakOgBehandlinger(
            sak = sak,
            behandlinger = (behandlinger + tilbakekrevingsbehandlinger).sortedByDescending { it.opprettet },
            søknadErTrukket = søknadErTrukket,
            virkningstidspunkt = sisteYtelsesbehandling?.let(virkningstidspunktService::finnVirkningstidspunkt)
        )
    }

}

data class SakOgBehandlinger(
    val sak: Sak,
    val behandlinger: List<BehandlinginfoDTO>,
    val søknadErTrukket: Boolean?,
    val virkningstidspunkt: LocalDate?
)
