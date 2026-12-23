package no.nav.aap.behandlingsflyt.forretningsflyt.steg.aktivitetsplikt

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.Avklaringsbehov
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovRepository
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovService
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.behandling.brev.ForhåndsvarselBruddAktivitetsplikt
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Brevbestilling
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingService
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Status
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Varsel
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Vurdering
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.avbrytaktivitetspliktbehandling.AvbrytAktivitetspliktbehandlingService
import no.nav.aap.behandlingsflyt.flyt.steg.BehandlingSteg
import no.nav.aap.behandlingsflyt.flyt.steg.FantVentebehov
import no.nav.aap.behandlingsflyt.flyt.steg.FlytSteg
import no.nav.aap.behandlingsflyt.flyt.steg.Fullført
import no.nav.aap.behandlingsflyt.flyt.steg.StegResultat
import no.nav.aap.behandlingsflyt.flyt.steg.Ventebehov
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status.AVSLUTTET
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.FlytKontekstMedPerioder
import no.nav.aap.behandlingsflyt.sakogbehandling.flyt.Vurderingsbehov
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class VurderAktivitetsplikt11_7Steg(
    private val avklaringsbehovRepository: AvklaringsbehovRepository,
    private val aktivitetsplikt11_7Repository: Aktivitetsplikt11_7Repository,
    private val behandlingRepository: BehandlingRepository,
    private val brevbestillingService: BrevbestillingService,
    private val avklaringsbehovService: AvklaringsbehovService,
    private val avbrytAktivitetspliktbehandlingService: AvbrytAktivitetspliktbehandlingService
) : BehandlingSteg {
    private val brevBehov = ForhåndsvarselBruddAktivitetsplikt
    override fun utfør(kontekst: FlytKontekstMedPerioder): StegResultat {
        val avklaringsbehovene = avklaringsbehovRepository.hentAvklaringsbehovene(kontekst.behandlingId)
        val vurderingForBehandling =
            aktivitetsplikt11_7Repository.hentHvisEksisterer(kontekst.behandlingId)?.vurderinger?.firstOrNull { it.vurdertIBehandling == kontekst.behandlingId }
        val venteBehov =
            avklaringsbehovene.hentBehovForDefinisjon(Definisjon.VENTE_PÅ_FRIST_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT)
        val varsel = aktivitetsplikt11_7Repository.hentVarselHvisEksisterer(kontekst.behandlingId)
        val skrivForhåndsvarsel = Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV
        val brevbehov = avklaringsbehovene.hentBehovForDefinisjon(skrivForhåndsvarsel)
        val manueltAvbrutt = vurderingForBehandling != null &&
            brevbehov != null && brevbehov.status() == AVSLUTTET &&
            hentBrevbestilling(kontekst.behandlingId)?.status == Status.AVBRUTT &&
            brevbehov.erManueltLøst(etter = LocalDateTime.ofInstant(vurderingForBehandling.opprettet, ZoneId.of("Europe/Oslo")))

        avklaringsbehovService.oppdaterAvklaringsbehov(
            definisjon = Definisjon.VURDER_BRUDD_11_7,
            vedtakBehøverVurdering = { vedtakBehøver11_7Vurdering(kontekst) },
            erTilstrekkeligVurdert = { er11_7TilstrekkeligVurdert(kontekst, vurderingForBehandling, venteBehov, varsel) },
            tilbakestillGrunnlag = { },
            kontekst = kontekst
        )

        avklaringsbehovService.oppdaterAvklaringsbehov(
            definisjon = skrivForhåndsvarsel,
            vedtakBehøverVurdering = {
                vedtakBehøverForhåndsvarselVurdering(vurderingForBehandling, kontekst, manueltAvbrutt)
            },
            erTilstrekkeligVurdert = { manueltAvbrutt || erForhåndsvarselTilstrekkeligVurdert(kontekst) },
            tilbakestillGrunnlag = { avbrytBrevbestilling(kontekst.behandlingId) },
            kontekst = kontekst
        )

        if (skalVentePåFristFraForhåndsvarsel(kontekst, varsel, vurderingForBehandling, venteBehov)) {
            return FantVentebehov(opprettVentebehov(varsel))

        }

        return Fullført
    }

    private fun opprettVentebehov(varsel: Aktivitetsplikt11_7Varsel?): Ventebehov = Ventebehov(
        definisjon = Definisjon.VENTE_PÅ_FRIST_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT,
        grunn = ÅrsakTilSettPåVent.VENTER_PÅ_SVAR_FRA_BRUKER,
        frist = varsel?.svarfrist ?: error("Mangler svarfrist i varsel"),
    )

    private fun skalVentePåFristFraForhåndsvarsel(
        kontekst: FlytKontekstMedPerioder,
        varsel: Aktivitetsplikt11_7Varsel?,
        vurderingForBehandling: Aktivitetsplikt11_7Vurdering?,
        venteBehov: Avklaringsbehov?
    ): Boolean {
        val brevbestilling = hentBrevbestilling(kontekst.behandlingId)
        return erForhåndsvarselSendt(brevbestilling)
                && venterPåVarselFrist(varsel, vurderingForBehandling)
                && harÅpentVentebehov(venteBehov, varsel)

    }

    private fun erForhåndsvarselTilstrekkeligVurdert(kontekst: FlytKontekstMedPerioder): Boolean {
        val brevbestilling = hentBrevbestilling(kontekst.behandlingId)
        return erForhåndsvarselSendt(brevbestilling)

    }

    private fun erForhåndsvarselSendt(brevbestilling: Brevbestilling?): Boolean =
        brevbestilling?.let { it.status in listOf(Status.SENDT, Status.FULLFØRT) } ?: false

    private fun vedtakBehøver11_7Vurdering(kontekst: FlytKontekstMedPerioder): Boolean {
        return Vurderingsbehov.AKTIVITETSPLIKT_11_7 in kontekst.vurderingsbehovRelevanteForSteg && !avbrytAktivitetspliktbehandlingService.behandlingErAvbrutt(kontekst.behandlingId)
    }

    private fun vedtakBehøverForhåndsvarselVurdering(
        vurderingForBehandling: Aktivitetsplikt11_7Vurdering?,
        kontekst: FlytKontekstMedPerioder,
        manueltAvbrutt: Boolean
    ): Boolean {
        if (vurderingForBehandling == null || vurderingForBehandling.erOppfylt || avbrytAktivitetspliktbehandlingService.behandlingErAvbrutt(kontekst.behandlingId)) {
            return false
        } else {
            if (!manueltAvbrutt) bestillEllerGjenopprettBrev(kontekst)
            return true
        }
    }

    private fun bestillEllerGjenopprettBrev(kontekst: FlytKontekstMedPerioder) {
        /**
         * Bestill forhåndsvarsel eller reaktiver forhåndsvarsel dersom det er deaktivert
         */
        val brevbestilling = hentBrevbestilling(kontekst.behandlingId)
        if (brevbestilling == null) {
            val brevReferanse = bestillForhåndsvarselBrev(kontekst.behandlingId)
            aktivitetsplikt11_7Repository.lagreVarsel(kontekst.behandlingId, brevReferanse)
        } else if (brevbestilling.status == Status.AVBRUTT) {
            brevbestillingService.gjenopptaBestilling(kontekst.behandlingId, brevbestilling.referanse)
        }
    }

    private fun er11_7TilstrekkeligVurdert(
        kontekst: FlytKontekstMedPerioder,
        vurderingForBehandling: Aktivitetsplikt11_7Vurdering?,
        venteBehov: Avklaringsbehov?,
        varsel: Aktivitetsplikt11_7Varsel?
    ): Boolean {
        if (vurderingForBehandling == null) {
            return false
        } else if (vurderingForBehandling.erOppfylt) {
            return true
        } else if (erForhåndsvarselTilstrekkeligVurdert(kontekst)  && erTattAvVentFørFristenPåForhåndsvarsel(kontekst, vurderingForBehandling, venteBehov)) {
            return false
        } else if (erForhåndsvarselTilstrekkeligVurdert(kontekst) && skalVentePåFristFraForhåndsvarsel(kontekst, varsel, vurderingForBehandling, venteBehov )) {
            return false
        }
        return true

    }

    private fun erTattAvVentFørFristenPåForhåndsvarsel(
        kontekst: FlytKontekstMedPerioder,
        vurderingForBehandling: Aktivitetsplikt11_7Vurdering,
        venteBehov: Avklaringsbehov?
    ): Boolean {
        val varsel = aktivitetsplikt11_7Repository.hentVarselHvisEksisterer(kontekst.behandlingId)
        return varsel?.let {
            venterPåVarselFrist(varsel, vurderingForBehandling) && !harÅpentVentebehov(venteBehov, varsel)
        } ?: false
    }

    private fun venterPåVarselFrist(
        varsel: Aktivitetsplikt11_7Varsel?,
        vurderingForBehandling: Aktivitetsplikt11_7Vurdering?
    ): Boolean {
        val frist = varsel?.svarfrist ?: throw IllegalStateException("Fant ikke frist")
        return LocalDate.now() <= frist && vurderingForBehandling?.skalIgnorereVarselFrist != true
    }


    private fun harÅpentVentebehov(venteBehov: Avklaringsbehov?, varsel: Aktivitetsplikt11_7Varsel?): Boolean {
        if (venteBehov == null) {
            return true
        }
        val varselDato = varsel?.sendtDato ?: throw IllegalStateException("Fant ikke varslingstidspunkt")

        val erSisteVarselTattAvVent =
            venteBehov.historikk.any { it.status == AVSLUTTET && it.tidsstempel > varselDato.atStartOfDay() }
        return !erSisteVarselTattAvVent
    }

    private fun avbrytBrevbestilling(behandlingId: BehandlingId) {
        brevbestillingService.hentBestillinger(behandlingId, brevBehov.typeBrev)
            .filter { it.status == Status.FORHÅNDSVISNING_KLAR }
            .forEach { brevbestillingService.avbryt(behandlingId, it.referanse) }
    }

    private fun hentBrevbestilling(behandlingId: BehandlingId): Brevbestilling? {
        return brevbestillingService.hentBestillinger(behandlingId, brevBehov.typeBrev)
            .maxByOrNull { it.opprettet }
    }

    private fun bestillForhåndsvarselBrev(behandlingId: BehandlingId): BrevbestillingReferanse {
        val referanse = behandlingRepository.hentReferanse(behandlingId)
        val vårReferanse = "$referanse-${brevBehov.typeBrev}"

        val brevReferanse = brevbestillingService.bestill(
            behandlingId,
            brevBehov = brevBehov,
            unikReferanse = vårReferanse,
            ferdigstillAutomatisk = false
        )

        return BrevbestillingReferanse(brevReferanse)

    }


    companion object : FlytSteg {
        override fun konstruer(
            repositoryProvider: RepositoryProvider,
            gatewayProvider: GatewayProvider
        ): VurderAktivitetsplikt11_7Steg {
            return VurderAktivitetsplikt11_7Steg(
                avklaringsbehovRepository = repositoryProvider.provide(),
                aktivitetsplikt11_7Repository = repositoryProvider.provide(),
                behandlingRepository = repositoryProvider.provide(),
                brevbestillingService = BrevbestillingService(repositoryProvider, gatewayProvider),
                avklaringsbehovService = AvklaringsbehovService(repositoryProvider, gatewayProvider),
                avbrytAktivitetspliktbehandlingService = AvbrytAktivitetspliktbehandlingService(repositoryProvider),
                )
        }

        override fun type(): StegType {
            return StegType.VURDER_AKTIVITETSPLIKT_11_7
        }
    }
}