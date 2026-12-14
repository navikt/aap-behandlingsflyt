package no.nav.aap.behandlingsflyt.behandling.vilkaarsoppsummering

import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.PersoninfoBulkGateway

/**
 * Fyller inn navn og fødselsdato på barn som er vurdert med ident, men uten navn fra vurderingen.
 * Alle barna slås opp i ett kall. Feiler oppslaget, vises barnet med ident alene.
 */
internal fun List<AvklaringsbehovVurderinger>.medBarnePersoninfo(gateway: PersoninfoBulkGateway): List<AvklaringsbehovVurderinger> {
    val manglerNavn = flatMap { behov -> behov.vurderinger }
        .flatMap { periode -> listOf(periode.innhold) + periode.tidligereVurderinger.map { it.innhold } }
        .filterIsInstance<BarnetilleggInnhold>()
        .filter { it.ident != null && (it.navn == null || it.fødselsdato == null) }
        .mapNotNull { it.ident }
        .distinct()
    if (manglerNavn.isEmpty()) return this

    val personinfo = try {
        gateway.hentPersoninfoForIdenter(manglerNavn.map { Ident(it) }).associateBy { it.ident.identifikator }
    } catch (_: Exception) {
        return this
    }

    fun VurderingInnhold.beriket(): VurderingInnhold {
        if (this !is BarnetilleggInnhold || ident == null) return this
        val info = personinfo[ident] ?: return this
        return copy(
            navn = navn ?: info.fulltNavn().takeIf { it != "Ukjent" },
            fødselsdato = fødselsdato ?: info.fødselsdato,
        )
    }

    return map { behov ->
        behov.copy(vurderinger = behov.vurderinger.map { periode ->
            periode.copy(
                innhold = periode.innhold.beriket(),
                tidligereVurderinger = periode.tidligereVurderinger.map { it.copy(innhold = it.innhold.beriket()) }
            )
        })
    }
}
