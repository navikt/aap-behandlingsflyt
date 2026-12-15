package no.nav.aap.behandlingsflyt.repository

import java.time.LocalDateTime

/** Velg grunnlagsraden før eventuell join til vurderinger: én grunnlagsversjon kan ha flere vurderinger. */
internal fun grunnlagsutvalg(tabell: String, tidspunkt: LocalDateTime?, tidskolonne: String = "opprettet_tid"): String =
    if (tidspunkt == null) {
        "(SELECT * FROM $tabell WHERE behandling_id = ? AND aktiv)"
    } else {
        "(SELECT * FROM $tabell WHERE behandling_id = ? AND $tidskolonne <= ? ORDER BY $tidskolonne DESC, id DESC LIMIT 1)"
    }
