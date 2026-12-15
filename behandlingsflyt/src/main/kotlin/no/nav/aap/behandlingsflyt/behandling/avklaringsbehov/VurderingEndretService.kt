package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.ArbeidsevneVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsevne.erFunksjoneltLik
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.ArbeidsopptrappingVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.arbeidsopptrapping.erFunksjoneltLik
import no.nav.aap.bistandsbehov.BistandRepository
import no.nav.aap.bistandsbehov.Bistandsvurdering
import no.nav.aap.bistandsbehov.erFunksjoneltLik
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.EtableringEgenVirksomhetVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.etableringegenvirksomhet.erFunksjoneltLik
import no.nav.aap.meldeplikt.Fritaksvurdering
import no.nav.aap.meldeplikt.MeldepliktRepository
import no.nav.aap.meldeplikt.erFunksjoneltLik
import no.nav.aap.overgangarbeid.OvergangArbeidRepository
import no.nav.aap.overgangarbeid.OvergangArbeidVurdering
import no.nav.aap.overgangarbeid.erFunksjoneltLik
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.OvergangUføreVurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.overgangufore.erFunksjoneltLik
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.SykdomRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.Sykdomsvurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdom.erFunksjoneltLik
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrev
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.sykdomsvurderingbrev.SykdomsvurderingForBrevRepository
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.faktagrunnlag.HistoriskGrunnlag
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDateTime

class VurderingEndretService(repositoryProvider: RepositoryProvider) {
    private val sykdomsvurderingForBrevRepository = repositoryProvider.provide<SykdomsvurderingForBrevRepository>()
    private val sykdomRepository = repositoryProvider.provide<SykdomRepository>()
    private val bistandRepository = repositoryProvider.provide<BistandRepository>()
    private val meldepliktRepository = repositoryProvider.provide<MeldepliktRepository>()
    private val arbeidsopptrappingRepository = repositoryProvider.provide<ArbeidsopptrappingRepository>()
    private val overgangUføreRepository = repositoryProvider.provide<OvergangUføreRepository>()
    private val etableringEgenVirksomhetRepository = repositoryProvider.provide<EtableringEgenVirksomhetRepository>()
    private val arbeidsevneRepository = repositoryProvider.provide<ArbeidsevneRepository>()
    private val overgangArbeidRepository = repositoryProvider.provide<OvergangArbeidRepository>()

    private val kvalitetssikringssjekker: Map<Definisjon, EndretSjekk<*>> = mapOf(
        Definisjon.AVKLAR_SYKDOM to EndretSjekk(
            hentPåTidspunkt = sykdomRepository::hentSykdomsvurderingerPåTidspunkt,
            hentNåværende = { sykdomRepository.hentHvisEksisterer(it)?.sykdomsvurderinger },
            erLik = List<Sykdomsvurdering>::erFunksjoneltLik,
        ),
        Definisjon.AVKLAR_BISTANDSBEHOV to EndretSjekk(
            hentPåTidspunkt = bistandRepository::hentBistandsvurderingPåTidspunkt,
            hentNåværende = { bistandRepository.hentHvisEksisterer(it)?.vurderinger },
            erLik = List<Bistandsvurdering>::erFunksjoneltLik,
        ),
        Definisjon.SKRIV_SYKDOMSVURDERING_BREV to EndretSjekk(
            hentPåTidspunkt = sykdomsvurderingForBrevRepository::hentSykdomsvurderingForBrevPåTidspunkt,
            hentNåværende = sykdomsvurderingForBrevRepository::hent,
            erLik = SykdomsvurderingForBrev::erFunksjoneltLik,
        ),
        Definisjon.FRITAK_MELDEPLIKT to EndretSjekk(
            hentPåTidspunkt = meldepliktRepository::hentFritaksvurderingPåTidspunkt,
            hentNåværende = { meldepliktRepository.hentHvisEksisterer(it)?.vurderinger },
            erLik = List<Fritaksvurdering>::erFunksjoneltLik,
        ),
        Definisjon.ARBEIDSOPPTRAPPING to EndretSjekk(
            hentPåTidspunkt = arbeidsopptrappingRepository::hentArbeidsopptrappingVurderingPåTidspunkt,
            hentNåværende = { arbeidsopptrappingRepository.hentHvisEksisterer(it)?.vurderinger?.ifEmpty { null } },
            erLik = List<ArbeidsopptrappingVurdering>::erFunksjoneltLik,
        ),
        Definisjon.AVKLAR_OVERGANG_UFORE to EndretSjekk(
            hentPåTidspunkt = overgangUføreRepository::hentOvergangUføreVurderingPåTidspunkt,
            hentNåværende = { overgangUføreRepository.hentHvisEksisterer(it)?.vurderinger },
            erLik = List<OvergangUføreVurdering>::erFunksjoneltLik
        ),
        Definisjon.ETABLERING_EGEN_VIRKSOMHET to EndretSjekk(
            hentPåTidspunkt = etableringEgenVirksomhetRepository::hentEtableringEgenVirksomhetVurderingPåTidspunkt,
            hentNåværende = { etableringEgenVirksomhetRepository.hentHvisEksisterer(it)?.vurderinger?.ifEmpty { null } },
            erLik = List<EtableringEgenVirksomhetVurdering>::erFunksjoneltLik
        ),
        Definisjon.FASTSETT_ARBEIDSEVNE to EndretSjekk(
            hentPåTidspunkt = arbeidsevneRepository::hentArbeidsevneVurderingPåTidspunkt,
            hentNåværende = { arbeidsevneRepository.hentHvisEksisterer(it)?.vurderinger },
            erLik = List<ArbeidsevneVurdering>::erFunksjoneltLik
        ),
        Definisjon.AVKLAR_OVERGANG_ARBEID to EndretSjekk(
            hentPåTidspunkt = overgangArbeidRepository::hentOvergangArbeidVurderingPåTidspunkt,
            hentNåværende = { overgangArbeidRepository.hentHvisEksisterer(it)?.vurderinger },
            erLik = List<OvergangArbeidVurdering>::erFunksjoneltLik
        )
    )

    private val øvrigeSjekker by lazy {
        samordningOgBeregningSjekker(repositoryProvider) + vilkårSjekker(repositoryProvider) +
                kravKlageOgAktivitetspliktSjekker(repositoryProvider) +
                barnOgInstitusjonSjekker(repositoryProvider)
    }

    fun endretSidenTidspunkt(
        behandlingId: BehandlingId,
        avklaringsbehov: Avklaringsbehov,
        tidspunkt: LocalDateTime
    ): Boolean? = kvalitetssikringssjekker[avklaringsbehov.definisjon]?.harEndring(behandlingId, tidspunkt)

    fun endretSidenSisteBeslutterrunde(
        behandlingId: BehandlingId,
        avklaringsbehov: Avklaringsbehov,
        sisteBeslutterrunde: LocalDateTime?
    ): Boolean? {
        if (sisteBeslutterrunde == null) return null

        val definisjon = avklaringsbehov.definisjon
        val sjekk = kvalitetssikringssjekker[definisjon] ?: øvrigeSjekker[definisjon] ?: return null
        // Et nytilkommet behov kan ha arvet faglig identisk grunnlag fra forrige behandling.
        val varLøstVedForrigeRunde = avklaringsbehov.historikk
            .filter { it.tidsstempel <= sisteBeslutterrunde }
            .takeLastWhile { it.status != Status.AVBRUTT }
            .any { it.status == Status.AVSLUTTET }
        if (!varLøstVedForrigeRunde && avklaringsbehov.aktivHistorikk.any { it.status == Status.AVSLUTTET }) {
            return true
        }
        return sjekk.harEndring(behandlingId, sisteBeslutterrunde)
    }
}

internal fun <T, F> HistoriskGrunnlag<T>.sjekk(faginnhold: (T?) -> F?): EndretSjekk<F> =
    EndretSjekk(
        hentPåTidspunkt = { id, tidspunkt -> faginnhold(hentGrunnlag(id, tidspunkt)) },
        hentNåværende = { id -> faginnhold(hentHvisEksisterer(id)) },
        erLik = { før, nå -> før == nå }
    )

internal class EndretSjekk<T>(
    val hentPåTidspunkt: (BehandlingId, LocalDateTime) -> T?,
    val hentNåværende: (BehandlingId) -> T?,
    val erLik: (T, T) -> Boolean,
) {
    fun harEndring(behandlingId: BehandlingId, tidspunkt: LocalDateTime): Boolean {
        val aktivPåTidspunkt = hentPåTidspunkt(behandlingId, tidspunkt)
        val aktivVurderingNå = hentNåværende(behandlingId)

        if (aktivVurderingNå == null && aktivPåTidspunkt == null) {
            // vurdering fantes verken sist eller nå -> ingen endring
            return false
        }

        if (aktivVurderingNå == null || aktivPåTidspunkt == null) {
            // vurdering fantes før men ikke nå, eller motsatt -> endring
            return true
        }

        return !erLik(aktivVurderingNå, aktivPåTidspunkt)
    }
}

