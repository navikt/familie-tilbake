package no.nav.tilbakekreving.entities

import io.kotest.matchers.shouldBe
import no.nav.tilbakekreving.brev.Forsendelse
import no.nav.tilbakekreving.brev.Forsendelser
import no.nav.tilbakekreving.brev.Informasjonsbrev
import no.nav.tilbakekreving.brev.Informasjonsbrevtype
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagHistorikk
import no.nav.tilbakekreving.test.juni
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.util.UUID

class InformasjonsbrevEntityTest {
    @Test
    fun `informasjonsbrev om bortfalt krav`() {
        val informasjonsbrev = Informasjonsbrev(
            id = UUID.randomUUID(),
            undertype = Informasjonsbrevtype.BORTFALT_KRAV,
            forsendelser = Forsendelser(
                hovedforsendelse = Forsendelse.TilBruker(UUID.randomUUID(), Forsendelse.Journalpost("informasjonsbrev-jp", "informasjonsbrev-dok"), false),
                tilleggsforsendelse = null,
            ),
            sendtTid = 2.juni(2026),
            opprettet = LocalDateTime.now(),
        )
        val entity = informasjonsbrev.tilEntity("tilbakekreving-id")

        entity.fraEntity(KravgrunnlagHistorikk(mutableListOf())).tilEntity("tilbakekreving-id") shouldBe entity
    }
}
