package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.GradBehov
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import no.nav.aap.tilgang.Rolle
import org.slf4j.LoggerFactory
import java.time.LocalDate
import java.time.LocalDateTime

class Avklaringsbehovene(
    private val repository: AvklaringsbehovOperasjonerRepository,
    private val behandlingId: BehandlingId,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val avklaringsbehovene: List<Avklaringsbehov>
        get() = repository.hent(behandlingId)

    fun løsAvklaringsbehov(
        definisjon: Definisjon,
        begrunnelse: String,
        endretAv: Bruker,
        kreverToTrinn: Boolean? = null
    ) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        if (kreverToTrinn == null) {
            avklaringsbehov.løs(begrunnelse, endretAv = endretAv)
        } else {
            avklaringsbehov.løs(begrunnelse = begrunnelse, endretAv = endretAv, kreverToTrinn = kreverToTrinn)
            repository.kreverToTrinn(avklaringsbehov.id, kreverToTrinn)
        }
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    fun leggTilFrivilligHvisMangler(
        definisjon: Definisjon,
        bruker: Bruker,
        legacyAutomatiskFrivillgeAvklaringsbehov: Set<Definisjon>
    ) {
        if (definisjon.erFrivillig() && definisjon in legacyAutomatiskFrivillgeAvklaringsbehov) {
            if (behovFinnesIkkeEllerHarIngenAktivHistorikk(definisjon)) {
                // Legger til frivillig behov
                leggTil(
                    definisjon = definisjon,
                    funnetISteg = definisjon.løsesISteg,
                    bruker = bruker,
                    perioderVedtaketBehøverVurdering = null,
                    perioderSomIkkeErTilstrekkeligVurdert = null,
                    perioderVilkåretErRelevant = null,
                    gradBehov = null
                )
            }
        }
    }

    fun leggTilOverstyringHvisMangler(definisjon: Definisjon, bruker: Bruker) {
        if (definisjon.erOverstyring()) {
            if (behovFinnesIkkeEllerHarIngenAktivHistorikk(definisjon)) {
                leggTil(
                    definisjon = definisjon,
                    funnetISteg = definisjon.løsesISteg,
                    bruker = bruker,
                    perioderVedtaketBehøverVurdering = null,
                    perioderSomIkkeErTilstrekkeligVurdert = null,
                    perioderVilkåretErRelevant = null,
                    gradBehov = null,
                )
            }
        }
    }

    private fun behovFinnesIkkeEllerHarIngenAktivHistorikk(definisjon: Definisjon): Boolean {
        val avklaringsbehovForDefinisjon = hentBehovForDefinisjon(definisjon)
        return avklaringsbehovForDefinisjon == null || avklaringsbehovForDefinisjon.aktivHistorikk.isEmpty()
    }

    /**
     *  Oppretter nytt avklaringsbehov. Skal ikke kalles hvis det allerede finnes et behov for samme definisjon
     */
    fun opprett(
        definisjon: Definisjon,
        funnetISteg: StegType,
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>?,
        perioderVedtaketBehøverVurdering: Set<Periode>?,
        perioderVilkåretErRelevant: Set<Periode>?,
        frist: LocalDate? = null,
        begrunnelse: String = "",
        grunn: ÅrsakTilSettPåVent? = null,
        bruker: Bruker = SYSTEMBRUKER,
        gradBehov: GradBehov?
    ) {
        val avklaringsbehov = hentBehovForDefinisjon(definisjon)
        require(avklaringsbehov == null) { "Forsøkte å opprette et avklaringsbehov som allerede eksisterte: $avklaringsbehov" }

        repository.opprett(
            behandlingId = behandlingId,
            definisjon = definisjon,
            funnetISteg = funnetISteg,
            frist = utledFrist(definisjon, frist),
            begrunnelse = begrunnelse,
            grunn = grunn,
            perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
            perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
            perioderVilkåretErRelevant = perioderVilkåretErRelevant,
            endretAv = bruker,
            gradBehov = gradBehov
        )
    }

    /**
     * Legger til nye avklaringsbehov.
     *
     * NB! Dersom avklaringsbehovet finnes fra før og er åpent så ignorerer vi det nye behovet, mens dersom det er avsluttet eller avbrutt så reåpner vi det.
     */
    @Deprecated("Bruk mer spesifikke metoder")
    fun leggTil(
        definisjon: Definisjon,
        funnetISteg: StegType,
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>?,
        perioderVedtaketBehøverVurdering: Set<Periode>?,
        perioderVilkåretErRelevant: Set<Periode>?,
        frist: LocalDate? = null,
        begrunnelse: String = "",
        grunn: ÅrsakTilSettPåVent? = null,
        bruker: Bruker = SYSTEMBRUKER,
        gradBehov: GradBehov? = null
    ) {
        log.info("Legger til avklaringsbehov :: {} - {}", definisjon, funnetISteg)
        val avklaringsbehov = hentBehovForDefinisjon(definisjon)
        if (avklaringsbehov != null) {
            if (avklaringsbehov.erAvsluttet()) {
                avklaringsbehov.reåpne(
                    frist = utledFrist(definisjon, frist),
                    begrunnelse = begrunnelse,
                    venteårsak = grunn,
                    bruker = bruker,
                    perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
                    perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
                    perioderVilkåretErRelevant = perioderVilkåretErRelevant,
                    gradBehov = gradBehov
                )
                if (avklaringsbehov.erVentepunkt() || avklaringsbehov.erAutomatisk()) {
                    // TODO: Vurdere om funnet steg bør ligge på endringen...
                    repository.endreVentepunkt(avklaringsbehov.id, avklaringsbehov.historikk.last(), funnetISteg)
                } else {
                    repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
                }
            } else {
                log.info("Forsøkte å legge til et avklaringsbehov som allerede eksisterte")
            }
        } else {
            repository.opprett(
                behandlingId = behandlingId,
                definisjon = definisjon,
                funnetISteg = funnetISteg,
                frist = utledFrist(definisjon, frist),
                begrunnelse = begrunnelse,
                grunn = grunn,
                perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
                perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
                perioderVilkåretErRelevant = perioderVilkåretErRelevant,
                endretAv = bruker,
                gradBehov = gradBehov
            )
        }
    }

    fun leggTilVentebehovForBestillLegeerklæring(
        funnetISteg: StegType,
        bruker: Bruker = SYSTEMBRUKER,
        frist: LocalDate? = null,
    ) {
        val bestillLegeerklæringBehov = hentBehovForDefinisjon(Definisjon.BESTILL_LEGEERKLÆRING)
        if (bestillLegeerklæringBehov == null) {
            repository.opprett(
                behandlingId = behandlingId,
                definisjon = Definisjon.BESTILL_LEGEERKLÆRING,
                funnetISteg = funnetISteg,
                frist = utledFrist(Definisjon.BESTILL_LEGEERKLÆRING, frist),
                grunn = ÅrsakTilSettPåVent.VENTER_PÅ_MEDISINSKE_OPPLYSNINGER,
                endretAv = bruker,
            )
        } else {
            oppdaterEksisterendeBestillLegeerklæringBehov(
                bestillLegeerklæringBehov = bestillLegeerklæringBehov,
                bruker = bruker,
                funnetISteg = funnetISteg,
                frist = frist
            )
        }

    }

    private fun oppdaterEksisterendeBestillLegeerklæringBehov(
        bestillLegeerklæringBehov: Avklaringsbehov,
        bruker: Bruker,
        funnetISteg: StegType,
        frist: LocalDate?
    ) {
        if (bestillLegeerklæringBehov.erAvsluttet()) {
            bestillLegeerklæringBehov.reåpne(
                frist = utledFrist(Definisjon.BESTILL_LEGEERKLÆRING, frist),
                venteårsak = ÅrsakTilSettPåVent.VENTER_PÅ_MEDISINSKE_OPPLYSNINGER,
                bruker = bruker,
            )
            repository.endreVentepunkt(
                bestillLegeerklæringBehov.id,
                bestillLegeerklæringBehov.historikk.last(),
                funnetISteg
            )
        } else {
            val harEndring = bestillLegeerklæringBehov.oppdaterVentebehovHvisFristEndret(
                nyFrist = requireNotNull(utledFrist(Definisjon.BESTILL_LEGEERKLÆRING, frist)) {
                    "Forsøkte å oppdatere ventebehov for bestill legeerklæring uten å angi frist"
                },
                bruker = bruker,
            )
            if (harEndring) {
                repository.endreVentepunkt(
                    bestillLegeerklæringBehov.id,
                    bestillLegeerklæringBehov.historikk.last(),
                    funnetISteg
                )
            }
        }
    }

    private fun utledFrist(definisjon: Definisjon, frist: LocalDate?): LocalDate? {
        if (definisjon.erVentebehov()) {
            return definisjon.utledFrist(frist)
        }
        return null
    }

    fun hentÅpentVentebehovForDefinisjon(definisjon: Definisjon): Avklaringsbehov? {
        return hentBehovForDefinisjon(definisjon)?.takeIf { it.erÅpent() && it.erVentepunkt() }
    }

    fun oppdaterVentebehov(
        avklaringsbehov: Avklaringsbehov,
        frist: LocalDate,
        begrunnelse: String,
        grunn: ÅrsakTilSettPåVent,
        bruker: Bruker = SYSTEMBRUKER
    ) {
        val harEndring = avklaringsbehov.oppdaterVentebehovHvisEndringFinnes(
            nyFrist = frist,
            nyBegrunnelse = begrunnelse,
            nyÅrsak = grunn,
            bruker = bruker
        )
        if (harEndring) {
            repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
        }
    }

    fun vurderTotrinn(
        definisjon: Definisjon,
        godkjent: Boolean,
        begrunnelse: String,
        vurdertAv: Bruker,
        årsakTilRetur: List<ÅrsakTilRetur> = emptyList(),
    ) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        avklaringsbehov.vurderTotrinn(begrunnelse, godkjent, vurdertAv, årsakTilRetur)
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    fun vurderKvalitet(
        definisjon: Definisjon,
        godkjent: Boolean,
        begrunnelse: String,
        vurdertAv: Bruker,
        årsakTilRetur: List<ÅrsakTilRetur> = emptyList(),
    ) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        avklaringsbehov.vurderKvalitet(begrunnelse, godkjent, vurdertAv, årsakTilRetur)
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    internal fun avbryt(definisjon: Definisjon) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        avklaringsbehov.avbryt()
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    /**
     *  Brukes for logikk internt for avklaringsbehov. Fra steg, bruk AvklaringsbehovService / løs-metoden.
     */
    internal fun avslutt(definisjon: Definisjon, begrunnelse: String) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        avklaringsbehov.avslutt(begrunnelse)
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }


    fun reåpneVentebehov(
        definisjon: Definisjon
    ) {
        require(definisjon.erVentebehov()) {
            "Prøvde å reåpne ventebehov for definisjon $definisjon som ikke er et ventebehov"
        }

        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        avklaringsbehov.reåpne(
            frist = avklaringsbehov.frist(),
            venteårsak = avklaringsbehov.venteårsak(),
        )
        // TODO: Bør denne egentlig kalle endreVentepunkt?
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    fun reåpneAvklaringsbehov(
        avklaringsbehov: Avklaringsbehov,
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>?,
        perioderVedtaketBehøverVurdering: Set<Periode>?,
        perioderVilkåretErRelevant: Set<Periode>? = null,
        grunn: ÅrsakTilSettPåVent? = null,
        bruker: Bruker = SYSTEMBRUKER,
        gradBehov: GradBehov?
    ) {
        avklaringsbehov.reåpne(
            venteårsak = grunn,
            bruker = bruker,
            perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
            perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
            perioderVilkåretErRelevant = perioderVilkåretErRelevant,
            gradBehov = gradBehov
        )
        repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
    }

    internal fun oppdaterPerioder(
        definisjon: Definisjon,
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>?,
        perioderVedtaketBehøverVurdering: Set<Periode>?,
        perioderVilkåretErRelevant: Set<Periode>?,
        gradBehov: GradBehov?
    ) {
        val avklaringsbehov = alle().single { it.definisjon == definisjon }
        val harEndring = avklaringsbehov.oppdater(
            perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
            perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
            perioderVilkåretErRelevant = perioderVilkåretErRelevant,
            gradBehov = gradBehov
        )
        if (harEndring) {
            repository.endre(avklaringsbehov.id, avklaringsbehov.historikk.last())
        }
    }


    fun alle(): List<Avklaringsbehov> {
        return avklaringsbehovene
    }

    fun vurderteAvklaringsbehov(): List<Avklaringsbehov> {
        return alle().filter { it.erManueltLøst() }
    }

    /**
     * Alle åpne avklaringsbehov som må løses.
     * Inkluderer ikke frivillige behov som kan løses
     */
    fun måLøses(): List<Avklaringsbehov> {
        return alle().filter { it.måLøses() }.toList()
    }

    fun skalTilbakeføresEtterKvalitetssikring(): Boolean {
        return tilbakeførtFraKvalitetssikrer().isNotEmpty()
    }

    fun tilbakeførtFraKvalitetssikrer(): List<Avklaringsbehov> {
        return alle().filter { it.status() == Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER }.toList()
    }

    fun hentBehovForDefinisjon(definisjon: Definisjon): Avklaringsbehov? {
        return alle().singleOrNull { it.definisjon == definisjon }
    }

    fun hentBehovForDefinisjon(definisjoner: List<Definisjon>): List<Avklaringsbehov> {
        return alle().filter { it.definisjon in definisjoner }.toList()
    }

    fun harVærtInnomSykdom(): Boolean {
        return alle().filter { avklaringsbehov -> avklaringsbehov.erIkkeAvbrutt() }
            .any { it.definisjon == Definisjon.AVKLAR_SYKDOM }
    }

    fun avklaringsbehovLøstAvNay(): List<Avklaringsbehov> {
        return alle().filter { avklaringsbehov -> avklaringsbehov.harLøsning() }
            .filter { it.definisjon.løsesAv == listOf(Rolle.SAKSBEHANDLER_NASJONAL) }
            .filterNot { it.erForeslåttVedtak() || it.erForeslåttVedtakVedtakslengde() }
    }

    fun avklaringsbehovSomKreverKvalitetssikring(): List<Avklaringsbehov> {
        return alle().filter { avklaringsbehov -> avklaringsbehov.kreverKvalitetssikring() && avklaringsbehov.erIkkeAvbrutt() }
    }

    fun avklaringsbehovSomKreverToTrinn() =  alle().filter { it.erTotrinn() && it.aktivHistorikk.any { it.status.erAvsluttet() } }

    fun brukereSomIkkeKanBeslutte(): Set<Bruker> {
        return alle().filter { it.erTotrinn() }.flatMap { it.brukere() }.toSet()
    }
    
    fun harAvklaringsbehovSomKreverToTrinn(): Boolean {
        return avklaringsbehovSomKreverToTrinn().isNotEmpty()
    }

    fun harAvklaringsbehovSomKreverToTrinnMenIkkeErGodkjent(): Boolean {
        return avklaringsbehovSomKreverToTrinn().any{ !it.erTotrinnsVurdert() }
    }

    fun harAvklaringsbehovSomKreverKvalitetssikring(): Boolean {
        return alle()
            .filter { avklaringsbehov -> avklaringsbehov.kreverKvalitetssikring() }
            .any { avklaringsbehov -> avklaringsbehov.erIkkeAvbrutt() }
    }

    fun harAvklaringsbehovSomKreverKvalitetssikringMenIkkeErGodkjent(): Boolean {
        return alle().any { it.erIkkeAvbrutt() && it.kreverKvalitetssikring() && !it.erKvalitetssikret() }
    }

    fun harVærtSendtTilbakeFraBeslutterTidligere(): Boolean {
        return alle().any { avklaringsbehov -> avklaringsbehov.harVærtSendtTilbakeFraBeslutterTidligere() }
    }

    fun erLøstAv(bruker: Bruker, definisjon: Definisjon): Boolean {
        return bruker in hentBehovForDefinisjon(definisjon)?.brukere().orEmpty()
    }

    fun hentNyesteKvalitetssikringGittDefinisjon(definisjon: Definisjon): Endring? {
        return hentBehovForDefinisjon(definisjon)?.historikk?.filter {
            it.status in setOf(
                Status.KVALITETSSIKRET,
                Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER
            )
        }?.maxByOrNull { it.tidsstempel }
    }

    fun hentNyesteBeslutningGittDefinisjon(definisjon: Definisjon): Endring? {
        return hentBehovForDefinisjon(definisjon)?.historikk?.filter {
            it.status in setOf(
                Status.TOTRINNS_VURDERT,
                Status.SENDT_TILBAKE_FRA_BESLUTTER
            )
        }?.maxByOrNull { it.tidsstempel }
    }

    fun validerTilstand(behandling: Behandling, avklaringsbehov: Definisjon? = null) {
        ValiderBehandlingTilstand.validerTilstandBehandling(
            behandling = behandling,
            avklaringsbehov = avklaringsbehov,
            eksisterendeAvklaringsbehov = avklaringsbehovene
        )
    }

    fun validerPlassering(behandling: Behandling) {
        val nesteSteg = behandling.aktivtSteg()
        val behandlingFlyt = behandling.flyt()
        behandlingFlyt.forberedFlyt(nesteSteg)
        val uhåndterteBehov = alle()
            .filter { it.måLøses() }
            .filter { definisjon ->
                behandlingFlyt.erStegFør(
                    definisjon.løsesISteg(),
                    nesteSteg
                )
            }
        if (uhåndterteBehov.isNotEmpty()) {
            throw IllegalStateException("Har uhåndterte behov som skulle vært håndtert før nåværende steg = '$nesteSteg'. Behov: ${uhåndterteBehov.map { it.definisjon }}")
        }
    }

    fun erSattPåVent(): Boolean {
        return alle().any { avklaringsbehov -> avklaringsbehov.erVentepunkt() && avklaringsbehov.erÅpent() }
    }

    fun hentÅpneVentebehov(): List<Avklaringsbehov> {
        return alle().filter { it.erVentepunkt() && it.erÅpent() }
    }

    fun erVurdertTidligereIBehandlingen(definisjon: Definisjon): Boolean {
        val avklaringsbehov = hentBehovForDefinisjon(definisjon)
        return avklaringsbehov != null && avklaringsbehov.harAvsluttetStatusIHistorikken()
    }

    override fun toString(): String {
        return "Behov[${avklaringsbehovene.joinToString { it.toString() }}. For ID $behandlingId.]"
    }

    fun allePlussFrivillige(
        behandling: Behandling,
        legacyAutomatiskFrivillgeAvklaringsbehov: Set<Definisjon>
    ): List<Avklaringsbehov> {
        val eksisterendeBehov = alle()
        val flyt = behandling.flyt()
        val list = flyt.frivilligeAvklaringsbehovRelevantForFlyten(
            behandling.aktivtSteg(),
            legacyAutomatiskFrivillgeAvklaringsbehov
        )
            .filter { definisjon -> eksisterendeBehov.none { behov -> behov.definisjon == definisjon } }
            .map { definisjon ->
                Avklaringsbehov(
                    id = Long.MAX_VALUE,
                    definisjon = definisjon,
                    historikk = mutableListOf(
                        Endring(
                            status = Status.OPPRETTET,
                            tidsstempel = LocalDateTime.now(),
                            begrunnelse = "",
                            endretAv = SYSTEMBRUKER
                        )
                    ),
                    funnetISteg = definisjon.løsesISteg,
                    kreverToTrinn = null,
                )
            }.toMutableList()
        list.addAll(eksisterendeBehov)

        return list.sortedWith(flyt.avklaringsbehovComparator)
    }

    fun erÅpent(definisjon: Definisjon): Boolean {
        return hentBehovForDefinisjon(definisjon)?.erÅpent() == true
    }
}
