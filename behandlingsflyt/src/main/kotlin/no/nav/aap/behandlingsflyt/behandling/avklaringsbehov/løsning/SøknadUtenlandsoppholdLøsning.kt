package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonTypeName
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.LøsningsResultat
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.SøknadUtenlandsoppholdLøser
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.VURDER_SØKNAD_UTENLANDSOPPHOLD_KODE
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import no.nav.aap.utenlandsopphold.InnsendteUtenlandsoppholdVurderinger
import no.nav.aap.utenlandsopphold.NyeOpphold
import no.nav.aap.utenlandsopphold.NyttOpphold
import no.nav.aap.utenlandsopphold.OppholdNøkkel
import no.nav.aap.utenlandsopphold.SøknadOmUtenlandsoppholdUtfall
import java.time.LocalDate

/**
 * Det som er nytt eller slettet i denne behandlingen. Vedtatte opphold som ikke endres, sendes ikke med.
 * Et vedtatt opphold endres ved å slette det og sende den nye versjonen blant de nye.
 * Utfallet styrer hvilke lister av nye opphold som kan fylles ut. Begrunnelsen gjelder hele vurderingen.
 *
 * @param slettede vedtatte opphold som fjernes, identifisert ved status, land og periode
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonTypeName(value = VURDER_SØKNAD_UTENLANDSOPPHOLD_KODE)
class SøknadUtenlandsoppholdLøsning(
    @param:JsonProperty("nyeGodkjente", required = true) val nyeGodkjente: List<UtenlandsoppholdDto>,
    @param:JsonProperty("nyeUnderkjente", required = true) val nyeUnderkjente: List<UtenlandsoppholdDto>,
    @param:JsonProperty("slettede") val slettede: List<SlettetUtenlandsoppholdDto> = emptyList(),
    @param:JsonProperty("utfall", required = true) val utfall: SøknadOmUtenlandsoppholdUtfall,
    @param:JsonProperty("begrunnelse", required = true) val begrunnelse: String,
    @param:JsonProperty(
        "behovstype",
        required = true,
        defaultValue = VURDER_SØKNAD_UTENLANDSOPPHOLD_KODE
    ) val behovstype: AvklaringsbehovKode = AvklaringsbehovKode.`4401`
) : EnkeltAvklaringsbehovLøsning {
    override fun løs(
        repositoryProvider: RepositoryProvider,
        kontekst: AvklaringsbehovKontekst,
        gatewayProvider: GatewayProvider
    ): LøsningsResultat {
        return SøknadUtenlandsoppholdLøser(repositoryProvider).løs(kontekst, this)
    }

    fun innsendteVurderinger(): InnsendteUtenlandsoppholdVurderinger = InnsendteUtenlandsoppholdVurderinger(
        nye = NyeOpphold(
            godkjente = nyeGodkjente.map { it.tilNyttOpphold() },
            underkjente = nyeUnderkjente.map { it.tilNyttOpphold() },
        ),
        slettede = slettede.map { it.tilNøkkel() },
    )
}

/** @param land landkode etter ISO 3166-1 alfa-3 */
data class UtenlandsoppholdDto(
    val land: String,
    val fom: LocalDate,
    val tom: LocalDate,
) {
    fun tilNyttOpphold(): NyttOpphold {
        if (tom.isBefore(fom)) {
            throw UgyldigForespørselException("Til og med-dato kan ikke være før fra og med-dato for opphold i $land.")
        }
        return NyttOpphold(land = land, periode = Periode(fom, tom))
    }
}

/** @param godkjent om det vedtatte oppholdet ligger blant de godkjente (`true`) eller underkjente (`false`) */
data class SlettetUtenlandsoppholdDto(
    val godkjent: Boolean,
    val land: String,
    val fom: LocalDate,
    val tom: LocalDate,
) {
    fun tilNøkkel() = OppholdNøkkel(godkjent, land, Periode(fom, tom))
}
