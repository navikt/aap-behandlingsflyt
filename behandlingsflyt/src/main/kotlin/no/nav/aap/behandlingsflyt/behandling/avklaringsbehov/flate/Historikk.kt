package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.flate

import no.nav.aap.behandlingsflyt.erSystembruker
import no.nav.aap.komponenter.verdityper.Bruker
import java.time.LocalDateTime

class Historikk(val aksjon: Aksjon, val tidspunkt: LocalDateTime, val avIdent: Bruker) : Comparable<Historikk> {
    fun erManuellBeslutning(): Boolean =
        (aksjon == Aksjon.RETURNERT_FRA_BESLUTTER || aksjon == Aksjon.FATTET_VEDTAK) && !avIdent.erSystembruker()

    override fun compareTo(other: Historikk): Int {
        return tidspunkt.compareTo(other.tidspunkt)
    }

    override fun toString(): String {
        return "Historikk(aksjon=$aksjon, tidspunkt=$tidspunkt, avIdent='$avIdent')"
    }
}
