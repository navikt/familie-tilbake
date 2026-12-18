package no.nav.tilbakekreving.entities

import no.nav.tilbakekreving.brev.Informasjonsbrev
import no.nav.tilbakekreving.brev.Informasjonsbrevtype
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class InformasjonsbrevEntity(
    val id: UUID,
    val type: Informasjonsbrevtype,
    val forsendelser: ForsendelserEntity,
    val sendtTid: LocalDate,
) {
    fun fraEntity(id: UUID, opprettet: LocalDateTime) = Informasjonsbrev(
        id = id,
        undertype = type,
        forsendelser = forsendelser.fraEntity(),
        sendtTid = sendtTid,
        opprettet = opprettet,
    )
}
