package no.nav.aap.behandlingsflyt

import java.time.Clock

/**
 * Kun en søm for flyttester. I produksjon brukes alltid systemklokka. Klokka leses bare ved konstruksjon av steg.
 */
object Klokke {
    @Volatile
    var gjeldende: Clock = Clock.systemDefaultZone()
        internal set
}
