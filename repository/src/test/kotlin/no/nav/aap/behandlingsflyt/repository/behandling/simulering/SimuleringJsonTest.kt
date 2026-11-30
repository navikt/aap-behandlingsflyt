package no.nav.aap.behandlingsflyt.repository.behandling.simulering

import com.fasterxml.jackson.databind.JsonNode
import no.nav.aap.komponenter.json.DefaultJsonMapper
import no.nav.aap.utbetal.simuleringv2.InfoDto
import no.nav.aap.utbetal.simuleringv2.PosteringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringDto
import no.nav.aap.utbetal.simuleringv2.SimuleringStatus
import no.nav.aap.utbetal.simuleringv2.SimuleringsperiodeDto
import no.nav.aap.utbetal.simuleringv2.SimuleringsresponseDto
import no.nav.aap.utbetal.simuleringv2.SimulertUtbetalingDto
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.time.LocalDate

class SimuleringJsonTest {
    @Test
    fun `simuleringsrespons med utbetalinger og posteringer kan leses tilbake`() {
        val fom = LocalDate.of(2024, 1, 1)
        val tom = LocalDate.of(2024, 1, 14)
        val respons = SimuleringDto(
            listOf(
                SimuleringsperiodeDto(
                    fom = fom,
                    tom = tom,
                    utbetalinger = listOf(
                        SimulertUtbetalingDto(
                            fagsystem = "AAP",
                            sakId = "sak",
                            utbetalesTil = "mottaker",
                            stønadstype = "AAP",
                            tidligereUtbetalt = 100,
                            nyttBeløp = 200,
                            posteringer = listOf(PosteringDto(fom, tom, 100, "utbetaling", "kode"))
                        )
                    )
                )
            )
        )

        assertTurRetur(respons, "simulering")
    }

    @ParameterizedTest
    @EnumSource(SimuleringStatus::class)
    fun `informasjonsrespons kan leses tilbake`(status: SimuleringStatus) {
        assertTurRetur(InfoDto(status, "AAP", "melding"), "info")
    }

    private fun assertTurRetur(respons: SimuleringsresponseDto, type: String) {
        val json = DefaultJsonMapper.toJson(respons)
        assertThat(DefaultJsonMapper.fromJson<JsonNode>(json).get("type").asText()).isEqualTo(type)
        assertThat(DefaultJsonMapper.fromJson<SimuleringsresponseDto>(json)).isEqualTo(respons)
    }
}
