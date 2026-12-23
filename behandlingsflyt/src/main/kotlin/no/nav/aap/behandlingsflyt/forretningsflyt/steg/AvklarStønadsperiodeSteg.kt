package no.nav.aap.behandlingsflyt.forretningsflyt.steg

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderinger
import no.nav.aap.behandlingsflyt.behandling.vilkår.TidligereVurderingerImpl
import no.nav.aap.behandlingsflyt.erSystembruker
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.arena.ArenaMaksdato
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.arena.ArenaMaksdatoGrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.arena.ArenaMaksdatoRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.arena.kravVedOvergangFraArena
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.KravRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantMigrertKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.krav.RelevantSøknadKrav
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.KantIKantMedArena
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.KantIKantUtfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.RelevantKravType
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.saksbehandler.stønadsperiode.StønadsperiodeVurdering
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.VurderingType
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakService
import no.nav.aap.behandlingsflyt.unleash.BehandlingsflytFeature
import no.nav.aap.behandlingsflyt.unleash.UnleashGateway
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.verdityper.Tid
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory
import java.time.Instant

class AvklarStønadsperiodeSteg(
    private val unleashGateway: UnleashGateway,
    private val kravRepository: KravRepository,
    private val stønadsperiodeRepository: StønadsperiodeRepository,
    private val arenaMaksdatoRepository: ArenaMaksdatoRepository,
    private val sakService: SakService,
    private val tidligereVurderinger: TidligereVurderinger,
) : BehandlingSteg {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        if (tidligereVurderinger.girIngenBehandlingsgrunnlag(kontekst, type())) {
            return Fullført
        }

        when (kontekst.vurderingType) {
            VurderingType.FØRSTEGANGSBEHANDLING,
            VurderingType.REVURDERING,
            VurderingType.MIGRER_RETTIGHETSPERIODE,
            VurderingType.MIGERING_FRA_ARENA -> vurderAutomatisk(kontekst)

            VurderingType.MELDEKORT,
            VurderingType.UTVID_VEDTAKSLENGDE,
            VurderingType.AUTOMATISK_BREV,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT,
            VurderingType.EFFEKTUER_AKTIVITETSPLIKT_11_9,
            VurderingType.G_REGULERING,
            VurderingType.OVERGANG_UFORE_STANS,
            VurderingType.IKKE_RELEVANT -> {
                // Beholder stønadsperiodene som er kopiert fra forrige behandling
            }
        }

        return Fullført
    }

    private fun vurderAutomatisk(kontekst: FlytKontekstMedPerioder) {
        val gjeldendeRelevanteKrav =
            kravRepository.hentHvisEksisterer(kontekst.behandlingId)?.gjeldendeRelevanteKravInkludertMigrerteKrav().orEmpty()
        val gjeldendeSøknadKrav = gjeldendeRelevanteKrav.filterIsInstance<RelevantSøknadKrav>().toSet()
        val vedtattGrunnlag = kontekst.forrigeBehandlingId?.let(stønadsperiodeRepository::hentHvisEksisterer)
        val vedtatteVurderinger = vedtattGrunnlag?.gjeldendeVurderinger().orEmpty().associateBy { it.referanse }
        val arenaMaksdatoGrunnlag = hentArenaMaksdatoGrunnlag(kontekst)
        val kantIKantKrav = kravVedOvergangFraArena(gjeldendeSøknadKrav, arenaMaksdatoGrunnlag?.arenaMaksdato)
        if (kantIKantKrav != null) {
            sjekkAtIngenKravFørKantIKantKrav(kantIKantKrav, gjeldendeSøknadKrav)
        }

        val nyeVurderinger = gjeldendeRelevanteKrav
            .map { krav ->
                when (krav) {
                    is RelevantSøknadKrav -> vurderStønadsperiode(krav, kantIKantKrav, arenaMaksdatoGrunnlag, kontekst)
                    is RelevantMigrertKrav -> migrertStønadsperiode(krav, kontekst)
                }
            }
            .filter { trengerNyVurdering(vedtatteVurderinger[it.referanse], it) }

        // Svarer på om forrige lagrede vurdering var kant-i-kant. Må hentes før nye vurderinger lagres.
        val forrigeVurderingVarKantIKant = erKantIKant(kontekst.behandlingId)
        stønadsperiodeRepository.lagre(kontekst.behandlingId, vedtattGrunnlag?.vurderinger.orEmpty() + nyeVurderinger)
        oppdaterRettighetsperiodeVedKantIKant(kontekst, forrigeVurderingVarKantIKant, arenaMaksdatoGrunnlag?.arenaMaksdato)
    }

    private fun erKantIKant(behandlingId: BehandlingId): Boolean =
        stønadsperiodeRepository.hentHvisEksisterer(behandlingId)
            ?.gjeldendeVurderinger().orEmpty()
            .any { it.erKantIKantMedArena }

    /**
     *
     * Setter fom i rettighetsperioden lik tidligste startdato i stønadsperioden når saken er kant i kant,
     * eller når forrige vurdering i behandlingen var kant i kant (tilbakestilling). Saker som verken er
     * eller var kant i kant røres ikke. Med toggle av skjer verken overstyring eller tilbakestilling.
     */
    private fun oppdaterRettighetsperiodeVedKantIKant(
        kontekst: FlytKontekstMedPerioder,
        forrigeVurderingVarKantIKant: Boolean,
        arenaMaksdato: ArenaMaksdato?,
    ) {
        // Rettighetsperioden ligger på saken. Vedtatte saker skal ikke få den flyttet med tilbakevirkning.
        if (kontekst.forrigeBehandlingId != null) return
        if (!unleashGateway.isEnabled(BehandlingsflytFeature.HandtereMaksdatoForKantTilKant)) return

        val vurderinger = stønadsperiodeRepository.hentHvisEksisterer(kontekst.behandlingId)
            ?.gjeldendeVurderinger().orEmpty()
        val erKantIKant = vurderinger.any { it.erKantIKantMedArena }
        if (!erKantIKant && !forrigeVurderingVarKantIKant) return

        val nyFom = vurderinger.minOfOrNull { it.startDato } ?: return
        val sak = sakService.hent(kontekst.sakId)
        val gjeldendeFom = sak.rettighetsperiode.fom
        if (nyFom == gjeldendeFom) return

        log.info(
            "Endrer fom i rettighetsperioden for sak ${sak.saksnummer} fra $gjeldendeFom til $nyFom. " +
                    "Årsak: ${årsakTilEndring(erKantIKant, arenaMaksdato)}"
        )
        sakService.overstyrRettighetsperioden(sak, nyFom, Tid.MAKS)
    }

    private fun årsakTilEndring(erKantIKant: Boolean, arenaMaksdato: ArenaMaksdato?): String =
        if (erKantIKant) "kant i kant med Arena-sak ${arenaMaksdato?.arenaSaksnummer}"
        else "tilbakestilt, ikke lenger kant i kant (Arena-sak ${arenaMaksdato?.arenaSaksnummer})"

    private fun trengerNyVurdering(vedtatt: StønadsperiodeVurdering?, forslag: StønadsperiodeVurdering) =
        vedtatt == null || (vedtatt.vurdertAv.erSystembruker() && vedtatt.startDato != forslag.startDato)

    private fun hentArenaMaksdatoGrunnlag(kontekst: FlytKontekstMedPerioder): ArenaMaksdatoGrunnlag? {
        if (!unleashGateway.isEnabled(BehandlingsflytFeature.HandtereMaksdatoForKantTilKant)) return null
        return arenaMaksdatoRepository.hentHvisEksisterer(kontekst.behandlingId)
    }

    private fun migrertStønadsperiode(
        krav: RelevantMigrertKrav,
        kontekst: FlytKontekstMedPerioder,
    ) = StønadsperiodeVurdering(
        referanse = krav.referanse,
        opprettet = Instant.now(),
        vurdertIBehandling = kontekst.behandlingId,
        vurdertAv = SYSTEMBRUKER,
        begrunnelse = "Migrert stønadsperiode fra Arenasak ${krav.arenaSaksnummer}",
        harHattOrdinærSiste52Uker = false,
        harGjenværendeKvote = false,
        relevantKravType = RelevantKravType.MIGRERT_STØNADSPERIODE,
        startDato = krav.muligRettFra
    )

    private fun vurderStønadsperiode(
        krav: RelevantSøknadKrav,
        kantIKantKrav: RelevantKrav?,
        arenaMaksdatoGrunnlag: ArenaMaksdatoGrunnlag?,
        kontekst: FlytKontekstMedPerioder,
    ): StønadsperiodeVurdering {
        val kantIKant = vurderKantIKant(krav, kantIKantKrav, arenaMaksdatoGrunnlag)
        val arenaMaksdato = arenaMaksdatoGrunnlag?.arenaMaksdato
        if (kantIKant.erKantIKant && arenaMaksdato?.maksdato != null) {
            val dagenEtterMaksdato = arenaMaksdato.maksdato.plusDays(1)
            // Kant i kant skal ikke tilbakedatere kravet: krav fra mandag etter maksdato fredag starter mandag.
            val kravKomEtterDagenEtterMaksdato = krav.muligRettFra.isAfter(dagenEtterMaksdato)
            return StønadsperiodeVurdering(
                referanse = krav.referanse,
                opprettet = Instant.now(),
                vurdertIBehandling = kontekst.behandlingId,
                vurdertAv = SYSTEMBRUKER,
                begrunnelse = if (kravKomEtterDagenEtterMaksdato) {
                    "Kravet kom senest første virkedag etter tilstøtende Arena-sak ${arenaMaksdato.arenaSaksnummer}"
                } else {
                    "Startdatoen er dagen etter siste dag med rett til AAP i tilstøtende " +
                            "Arena-sak ${arenaMaksdato.arenaSaksnummer}"
                },
                harHattOrdinærSiste52Uker = true,
                harGjenværendeKvote = false,
                relevantKravType = RelevantKravType.NY_STØNADSPERIODE,
                startDato = if (kravKomEtterDagenEtterMaksdato) krav.muligRettFra else dagenEtterMaksdato,
                kantIKant = kantIKant,
            )
        }

        // TODO: Antar ny stønadsperiode enn så lenge
        return StønadsperiodeVurdering(
            referanse = krav.referanse,
            opprettet = Instant.now(),
            vurdertIBehandling = kontekst.behandlingId,
            vurdertAv = SYSTEMBRUKER,
            begrunnelse = "Automatisk vurdering",
            harHattOrdinærSiste52Uker = false,
            harGjenværendeKvote = false,
            relevantKravType = RelevantKravType.NY_STØNADSPERIODE,
            startDato = krav.muligRettFra, // Dum heuristikk på at stønadsperiode start = kravdato start
            kantIKant = kantIKant,
        )
    }

    private fun vurderKantIKant(
        krav: RelevantKrav,
        kantIKantKrav: RelevantKrav?,
        arenaMaksdatoGrunnlag: ArenaMaksdatoGrunnlag?,
    ): KantIKantMedArena {
        val arenaMaksdatoId = arenaMaksdatoGrunnlag?.arenaMaksdatoId
        val utfall = when {
            arenaMaksdatoGrunnlag == null -> KantIKantUtfall.IKKE_VURDERT
            arenaMaksdatoGrunnlag.arenaMaksdato == null -> KantIKantUtfall.INGEN_ARENASAK
            arenaMaksdatoGrunnlag.arenaMaksdato.maksdato == null -> KantIKantUtfall.INGEN_MAKSDATO
            kantIKantKrav == null -> KantIKantUtfall.OPPHOLD_ETTER_MAKSDATO
            kantIKantKrav.referanse == krav.referanse -> KantIKantUtfall.KANT_I_KANT
            else -> KantIKantUtfall.ANNET_KRAV_ER_KANT_I_KANT
        }
        return KantIKantMedArena(utfall, arenaMaksdatoId)
    }

    /**
     * Midlertidig sperre. Det er ikke avklart hvordan tidligere krav skal håndteres når et senere krav
     * er kant i kant med Arena, og flyten støtter ikke manuell vurdering av stønadsperiode ennå.
     * Vi stopper derfor heller enn å lagre en automatisk vurdering vi ikke er trygge på.
     */
    private fun sjekkAtIngenKravFørKantIKantKrav(
        kantIKantKrav: RelevantKrav,
        gjeldendeSøknadKrav: Set<RelevantSøknadKrav>,
    ) {
        val harTidligereKrav = gjeldendeSøknadKrav.any { it.muligRettFra.isBefore(kantIKantKrav.muligRettFra) }
        check(!harTidligereKrav) {
            "Støtter ikke kant i kant med Arena når saken har relevante krav før kravet " +
                    "${kantIKantKrav.referanse.verdi}, som dekker overgangen fra Arena."
        }
    }

    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): BehandlingSteg {
            return AvklarStønadsperiodeSteg(
                unleashGateway = gatewayProvider.provide(),
                kravRepository = repositoryProvider.provide(),
                stønadsperiodeRepository = repositoryProvider.provide(),
                arenaMaksdatoRepository = repositoryProvider.provide(),
                sakService = SakService(repositoryProvider, gatewayProvider),
                tidligereVurderinger = TidligereVurderingerImpl(repositoryProvider, gatewayProvider),
            )
        }

        override fun type(): StegType {
            return StegType.AVKLAR_STØNADSPERIODE
        }
    }

}
