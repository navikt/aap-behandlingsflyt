package no.nav.aap.behandlingsflyt.prosessering

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class OpprettJobbForTriggBarnetilleggSatsJobbUtførerTest {

    @Test
    fun `første hverdag etter nyttår hopper over helg`() {
        val førsteHverdag = OpprettJobbForTriggBarnetilleggSatsJobbUtfører.Companion::førsteHverdagEtterNyttår
        assertThat(førsteHverdag(2026)).isEqualTo(LocalDate.of(2026, 1, 2)) // fredag
        assertThat(førsteHverdag(2027)).isEqualTo(LocalDate.of(2027, 1, 4)) // 2. og 3. er lørdag og søndag
        assertThat(førsteHverdag(2028)).isEqualTo(LocalDate.of(2028, 1, 3)) // 2. er søndag
    }

    @Test
    fun `kjøredato følger første hverdag etter nyttår for året`() {
        val opprinnelig = OpprettJobbForTriggBarnetilleggSatsJobbUtfører.klokke
        try {
            OpprettJobbForTriggBarnetilleggSatsJobbUtfører.klokke =
                Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC)
            assertThat(OpprettJobbForTriggBarnetilleggSatsJobbUtfører.kjøreDatoForÅrligSatsendringsjobb()).isEqualTo(LocalDate.of(2026, 1, 2))

            OpprettJobbForTriggBarnetilleggSatsJobbUtfører.klokke =
                Clock.fixed(Instant.parse("2027-01-04T09:00:00Z"), ZoneOffset.UTC)
            assertThat(OpprettJobbForTriggBarnetilleggSatsJobbUtfører.kjøreDatoForÅrligSatsendringsjobb()).isEqualTo(LocalDate.of(2027, 1, 4))
        } finally {
            OpprettJobbForTriggBarnetilleggSatsJobbUtfører.klokke = opprinnelig
        }
    }
}
