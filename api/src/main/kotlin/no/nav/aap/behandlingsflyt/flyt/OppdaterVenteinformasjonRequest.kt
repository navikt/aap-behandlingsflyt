package no.nav.aap.behandlingsflyt.flyt

import com.fasterxml.jackson.annotation.JsonProperty
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser.ÅrsakTilSettPåVent
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.AvklaringsbehovKode
import java.time.LocalDate

class OppdaterVenteinformasjonRequest(
    @param:JsonProperty(
        value = "behandlingVersjon",
        required = true,
        defaultValue = "0"
    )
    val behandlingVersjon: Long,
    val avklaringsbehovKode: AvklaringsbehovKode,
    val begrunnelse: String,
    val grunn: ÅrsakTilSettPåVent,
    val frist: LocalDate
)
