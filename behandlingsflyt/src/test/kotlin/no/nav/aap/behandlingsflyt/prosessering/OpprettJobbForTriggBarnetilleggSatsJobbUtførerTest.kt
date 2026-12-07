package no.nav.aap.behandlingsflyt.prosessering

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class OpprettJobbForTriggBarnetilleggSatsJobbUtførerTest {

    @Test
    fun `første hverdag etter nyttår hopper over helg`() {
        val førsteHverdag = OpprettJobbForTriggBarnetilleggSatsJobbUtfører.Companion::førsteHverdagEtterNyttår
        assertThat(førsteHverdag(2026)).isEqualTo(LocalDate.of(2026, 1, 2)) // fredag
        assertThat(førsteHverdag(2027)).isEqualTo(LocalDate.of(2027, 1, 4)) // 2. og 3. er lørdag og søndag
        assertThat(førsteHverdag(2028)).isEqualTo(LocalDate.of(2028, 1, 3)) // 2. er søndag
    }
}
