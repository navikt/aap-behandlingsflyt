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
import no.nav.aap.utenlandsopphold.NyeOpphold
import no.nav.aap.utenlandsopphold.NyttOpphold
import no.nav.aap.utenlandsopphold.SøknadUtenlandsoppholdUtfall
import java.time.LocalDate

/**
 * Nye opphold som er vurdert i denne behandlingen. Vedtatte opphold sendes ikke med og kan ikke endres.
 * Utfallet og begrunnelsen gjelder hele vurderingen i behandlingen.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonTypeName(value = VURDER_SØKNAD_UTENLANDSOPPHOLD_KODE)
class SøknadUtenlandsoppholdLøsning(
    @param:JsonProperty("nyeGodkjente", required = true) val nyeGodkjente: List<UtenlandsoppholdDto>,
    @param:JsonProperty("nyeUnderkjente", required = true) val nyeUnderkjente: List<UtenlandsoppholdDto>,
    @param:JsonProperty("utfall", required = true) val utfall: SøknadUtenlandsoppholdUtfall,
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

    fun nyeOpphold(): NyeOpphold = NyeOpphold(
        godkjente = nyeGodkjente.map { it.tilNyttOpphold() },
        underkjente = nyeUnderkjente.map { it.tilNyttOpphold() },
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
