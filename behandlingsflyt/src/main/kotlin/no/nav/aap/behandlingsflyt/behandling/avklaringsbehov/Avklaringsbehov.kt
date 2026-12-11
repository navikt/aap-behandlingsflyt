package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov

import no.nav.aap.behandlingsflyt.SYSTEMBRUKER
import no.nav.aap.behandlingsflyt.erSystembruker
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.GradBehov
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Status
import no.nav.aap.behandlingsflyt.kontrakt.steg.StegType
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDate
import java.time.LocalDateTime

class Avklaringsbehov(
    val id: Long,
    val definisjon: Definisjon,
    historikk: List<Endring> = emptyList(),
    val funnetISteg: StegType,
    var kreverToTrinn: Boolean?
) {

    val historikk: List<Endring>
        field = historikk.ifEmpty {
            mutableListOf(
                Endring(
                    status = Status.OPPRETTET,
                    begrunnelse = "",
                    endretAv = SYSTEMBRUKER
                )
            )
        }.toMutableList()

    val aktivHistorikk: List<Endring>
        get() = historikk.takeLastWhile {
            it.status != Status.AVBRUTT
        }

    val perioderVedtaketBehøverVurdering: List<Periode>?
        get() = aktivHistorikk
            .lastOrNull { it.status.erÅpent() }
            ?.perioderVedtaketBehøverVurdering
            ?.sorted()

    fun erTotrinn(): Boolean {
        if (definisjon.kreverToTrinn) {
            return true
        }
        return kreverToTrinn == true
    }

    fun brukere(): List<Bruker> {
        return historikk.filter { it.status == Status.AVSLUTTET }.map { it.endretAv }
    }

    fun erTotrinnsVurdert(): Boolean {
        return Status.TOTRINNS_VURDERT == aktivHistorikk.maxOfOrNull { it }?.status
    }

    fun erKvalitetssikret(): Boolean {
        return Status.KVALITETSSIKRET == aktivHistorikk.maxOfOrNull { it }?.status
    }

    fun harBlittKvalitetssikretTidligere(): Boolean {
        return Status.KVALITETSSIKRET == aktivHistorikk.filter {
            it.status in setOf(
                Status.KVALITETSSIKRET, Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER
            )
        }.maxOfOrNull { it }?.status
    }

    internal fun vurderTotrinn(
        begrunnelse: String,
        godkjent: Boolean,
        vurdertAv: Bruker,
        årsakTilRetur: List<ÅrsakTilRetur>,
    ) {
        require(definisjon.kreverToTrinn)
        val status = if (godkjent) {
            Status.TOTRINNS_VURDERT
        } else {
            Status.SENDT_TILBAKE_FRA_BESLUTTER
        }
        val sisteEndring = sisteÅpneEndring()
        historikk += sisteEndring.copy(
            status = status,
            begrunnelse = begrunnelse,
            endretAv = vurdertAv,
            årsakTilRetur = årsakTilRetur,
            tidsstempel = LocalDateTime.now()
        )
    }

    internal fun vurderKvalitet(
        begrunnelse: String,
        godkjent: Boolean,
        vurdertAv: Bruker,
        årsakTilRetur: List<ÅrsakTilRetur>,
    ) {
        require(definisjon.kvalitetssikres)
        val status = if (godkjent) {
            Status.KVALITETSSIKRET
        } else {
            Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER
        }
        val sisteEndring = sisteÅpneEndring()
        historikk += sisteEndring.copy(
            status = status,
            begrunnelse = begrunnelse,
            endretAv = vurdertAv,
            årsakTilRetur = årsakTilRetur,
            tidsstempel = LocalDateTime.now()
        )
    }

    private fun sisteÅpneEndring(): Endring {
        return checkNotNull(aktivHistorikk.lastOrNull { it.status.erÅpent() }) {
            "Prøver å totrinnsvurdere avklaringsbehov $definisjon (id=$id) som ikke har noen åpne endringer i aktiv historikk. " +
                    "Aktive statuser: ${aktivHistorikk.map { it.status }}."
        }
    }

    internal fun reåpne(
        frist: LocalDate? = null,
        begrunnelse: String = "",
        venteårsak: ÅrsakTilSettPåVent? = null,
        bruker: Bruker = SYSTEMBRUKER,
        perioderVedtaketBehøverVurdering: Set<Periode>? = null,
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>? = null,
        perioderVilkåretErRelevant: Set<Periode>? = null,
        gradBehov: GradBehov? = null
    ) {
        require(historikk.last().status.erAvsluttet()) { "Krever at status er avsluttet for å reåpne. Var: ${historikk.last().status}." }
        if (definisjon.erVentebehov()) {
            requireNotNull(frist)
            requireNotNull(venteårsak)
        }
        historikk += Endring(
            status = Status.OPPRETTET,
            begrunnelse = begrunnelse,
            grunn = venteårsak,
            frist = frist,
            endretAv = bruker,
            perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
            perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
            perioderVilkåretErRelevant = perioderVilkåretErRelevant,
            gradBehov = gradBehov,
        )
    }

    internal fun oppdater(
        perioderSomIkkeErTilstrekkeligVurdert: Set<Periode>?,
        perioderVedtaketBehøverVurdering: Set<Periode>?,
        perioderVilkåretErRelevant: Set<Periode>?,
        gradBehov: GradBehov?,
    ): Boolean {
        val siste = historikk.last()
        require(siste.status.erÅpent()) {
            "Prøvde å oppdatere perioder på et lukket avklaringsbehov"
        }
        if (perioderSomIkkeErTilstrekkeligVurdert != siste.perioderSomIkkeErTilstrekkeligVurdert
            || perioderVedtaketBehøverVurdering != siste.perioderVedtaketBehøverVurdering
            || perioderVilkåretErRelevant != siste.perioderVilkåretErRelevant
            || gradBehov != siste.gradBehov
        ) {
            historikk += siste.copy(
                perioderSomIkkeErTilstrekkeligVurdert = perioderSomIkkeErTilstrekkeligVurdert,
                perioderVedtaketBehøverVurdering = perioderVedtaketBehøverVurdering,
                perioderVilkåretErRelevant = perioderVilkåretErRelevant,
                gradBehov = gradBehov,
                tidsstempel = LocalDateTime.now()
            )
            return true
        }
        return false
    }

    internal fun oppdaterVentebehovHvisFristEndret(
        nyFrist: LocalDate,
        bruker: Bruker,
    ): Boolean {
        require(definisjon.erVentebehov()) {
            "Kan ikke oppdatere frist for et behov som ikke er ventebehov"
        }
        val siste = historikk.last()
        require(siste.status.erÅpent()) {
            "Prøvde å oppdatere et lukket ventebehov"
        }
        if (nyFrist != siste.frist) {
            historikk += siste.copy(
                frist = nyFrist,
                endretAv = bruker,
                tidsstempel = LocalDateTime.now()
            )
            return true
        }
        return false
    }

    internal fun oppdaterVentebehovHvisEndringFinnes(
        nyFrist: LocalDate,
        nyÅrsak: ÅrsakTilSettPåVent,
        nyBegrunnelse: String,
        bruker: Bruker,
    ): Boolean {
        require(definisjon.erVentebehov()) {
            "Kan ikke oppdatere venteinformasjon for et behov som ikke er ventebehov"
        }
        val siste = historikk.last()
        require(siste.status.erÅpent()) {
            "Prøvde å oppdatere et lukket ventebehov"
        }
        if (nyFrist != siste.frist || nyÅrsak != siste.grunn || nyBegrunnelse != siste.begrunnelse) {
            historikk += siste.copy(
                frist = nyFrist,
                grunn = nyÅrsak,
                begrunnelse = nyBegrunnelse,
                endretAv = bruker,
                tidsstempel = LocalDateTime.now()
            )
            return true
        }
        return false
    }

    /**
     * Avklaringsbehovet er opprettet eller returnert.
     * For å ekskludere frivillige behov, bruk [måLøses]
     */
    fun erÅpent(): Boolean {
        return status().erÅpent()
    }

    fun måLøses(): Boolean {
        return erÅpent() && when (definisjon.type) {
            Definisjon.BehovType.MANUELT_FRIVILLIG -> {
                return gradBehov() == null || gradBehov() == GradBehov.PÅKREVD || status() in listOf(
                    Status.SENDT_TILBAKE_FRA_BESLUTTER,
                    Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER
                )
            }

            Definisjon.BehovType.MANUELT_PÅKREVD,
            Definisjon.BehovType.VENTEPUNKT,
            Definisjon.BehovType.OVERSTYR,
            Definisjon.BehovType.BREV,
            Definisjon.BehovType.BREV_VENTEPUNKT,
                -> true
        }
    }

    fun skalStoppeHer(stegType: StegType): Boolean {
        return definisjon.skalLøsesISteg(stegType, funnetISteg) && måLøses()
    }

    internal fun løs(begrunnelse: String, endretAv: Bruker) {
        løs(begrunnelse, endretAv, definisjon.kreverToTrinn)
    }

    internal fun løs(begrunnelse: String, endretAv: Bruker, kreverToTrinn: Boolean) {
        if (this.kreverToTrinn != true) {
            this.kreverToTrinn = kreverToTrinn
        }
        historikk.add(
            Endring(
                status = Status.AVSLUTTET, begrunnelse = begrunnelse, endretAv = endretAv
            )
        )
    }

    internal fun avbryt() {
        historikk += Endring(
            status = Status.AVBRUTT, begrunnelse = "", endretAv = SYSTEMBRUKER
        )
    }

    internal fun avslutt(begrunnelse: String) {
        check(historikk.any { it.status == Status.AVSLUTTET }) {
            "Et steg burde vel ha vært løst minst en gang for å kunne regnes som avsluttet?"
        }

        historikk += Endring(
            status = Status.AVSLUTTET, begrunnelse = begrunnelse, endretAv = SYSTEMBRUKER
        )
    }

    fun erIkkeAvbrutt(): Boolean {
        return Status.AVBRUTT != status()
    }

    fun erAvsluttet(): Boolean {
        return status().erAvsluttet()
    }

    fun harAvsluttetStatusIHistorikken(): Boolean {
        return historikk.any { it.status == Status.AVSLUTTET }
    }

    fun harLøsning(): Boolean {
        return aktivHistorikk.any { it.status == Status.AVSLUTTET }
    }

    fun erManueltLøst(): Boolean {
        return !definisjon.erVentebehov() &&
                aktivHistorikk.any { it.status == Status.AVSLUTTET && !it.endretAv.erSystembruker() }
    }

    fun sistAvsluttet(): LocalDateTime {
        return historikk.filter { it.status == Status.AVSLUTTET }.maxOf { it.tidsstempel }
    }

    fun sistAvsluttetOrNull(): LocalDateTime? {
        return historikk.filter { it.status == Status.AVSLUTTET }.maxOfOrNull { it.tidsstempel }
    }

    fun status(): Status {
        return historikk.maxOf { it }.status
    }

    fun gradBehov(): GradBehov? {
        return historikk.maxOf { it }.gradBehov
    }

    fun begrunnelse(): String = historikk.maxOf { it }.begrunnelse
    fun venteårsak(): ÅrsakTilSettPåVent? = historikk.filter { it.status == Status.OPPRETTET }.maxOf { it }.grunn
    fun endretAv(): Bruker = historikk.maxOf { it }.endretAv
    fun årsakTilRetur(): List<ÅrsakTilRetur> = historikk.maxOf { it }.årsakTilRetur

    fun skalLøsesISteg(type: StegType): Boolean {
        return definisjon.skalLøsesISteg(type, funnetISteg)
    }

    fun erForeslåttVedtak(): Boolean {
        return definisjon == Definisjon.FORESLÅ_VEDTAK
    }

    fun erForeslåttVedtakVedtakslengde(): Boolean {
        return definisjon == Definisjon.FORESLÅ_VEDTAK_VEDTAKSLENGDE
    }

    fun erLovvalgOgMedlemskap(): Boolean {
        return definisjon == Definisjon.AVKLAR_LOVVALG_MEDLEMSKAP
    }

    fun harVærtSendtTilbakeFraBeslutterTidligere(): Boolean {
        return aktivHistorikk.any { it.status == Status.SENDT_TILBAKE_FRA_BESLUTTER }
    }

    fun harVærtSendtTilbakeFraKvalitetssikrerTidligere(): Boolean {
        return aktivHistorikk.any { it.status == Status.SENDT_TILBAKE_FRA_KVALITETSSIKRER }
    }

    fun løsesISteg(): StegType {
        if (definisjon.løsesISteg == StegType.UDEFINERT) {
            return funnetISteg
        }
        return definisjon.løsesISteg
    }

    fun erVentepunkt(): Boolean {
        return definisjon.type == Definisjon.BehovType.VENTEPUNKT
    }

    fun frist(): LocalDate {
        return requireNotNull(historikk.last { it.status == Status.OPPRETTET && it.frist != null }.frist)
        { "Prøvde å finne frist, men historikk er tom. Definisjon $definisjon. Funnet i steg $funnetISteg. ID: $id. Historikk: $historikk." }
    }

    fun fristUtløpt(): Boolean {
        return frist().isBefore(LocalDate.now()) || frist().isEqual(LocalDate.now())
    }

    fun kreverKvalitetssikring(): Boolean {
        return definisjon.kvalitetssikres
    }

    fun erAutomatisk(): Boolean {
        return definisjon.erAutomatisk()
    }

    fun sistEndret(): LocalDateTime {
        return historikk.last().tidsstempel
    }

    fun perioderVedtaketBehøverVurdering(): Set<Periode>? {
        return perioderVedtaketBehøverVurdering?.toSet()
    }

    fun perioderSomIkkeErTilstrekkeligVurdert(): Set<Periode>? {
        return aktivHistorikk.filter { it.status.erÅpent() }.maxOfOrNull { it }?.perioderSomIkkeErTilstrekkeligVurdert
    }

    fun perioderVilkåretErRelevant(): Set<Periode>? {
        return aktivHistorikk.filter { it.status.erÅpent() }.maxOfOrNull { it }?.perioderVilkåretErRelevant
    }

    override fun toString(): String {
        return "Avklaringsbehov(definisjon=$definisjon, status=${status()}, løsesISteg=${løsesISteg()})"
    }
}