package no.nav.aap.behandlingsflyt.behandling.behandlerdialog

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class MeldingerResponse(
    val meldinger: List<MeldingMedDokumenterDto>,
    val avbruttePåminnelser: List<AvbruttPåminnelseDto>,
    val kommendeMeldinger: List<KommendeMeldingDto>
)

data class MeldingMedDokumenterDto(
    val melding: MeldingDto,
    val dokumentIdListe: List<DokumentInfoDto>,
)

data class KommendeMeldingDto(
    val bestillingId: UUID,
    val behandlerNavn: String,
    val påminnelseErAvbrutt: Boolean,
    val påminnelseDato: LocalDate
)

data class AvbruttPåminnelseDto(
    val avbruttAv: String,
    val avbruttTidspunkt: LocalDateTime,
    val navnBehandler: String,
    val tidspunktOpprinneligForespørsel: LocalDateTime,
    val bestillingId: UUID,
    val behandlingsReferanse: UUID
)