package no.nav.tilbakekreving.entities

import io.kotest.matchers.shouldBe
import no.nav.tilbakekreving.brev.Forsendelse
import no.nav.tilbakekreving.brev.Forsendelser
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagHistorikk
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class VedtaksbrevEntityTest {
    @Test
    fun `ordinær vedtaksbrev blir lagret`() {
        val vedtaksbrevFørLagring = Vedtaksbrev(
            id = UUID.randomUUID(),
            forsendelser = Forsendelser(
                hovedforsendelse = Forsendelse.TilBruker(UUID.randomUUID(), Forsendelse.Journalpost("journalpostId", "dokumentInfoId"), false),
                tilleggsforsendelse = null,
            ),
            sendtTid = LocalDate.now(),
            opprettet = LocalDateTime.now(),
            vedtaksbrevType = Vedtaksbrev.Vedtaksbrevtype.FØRSTEGANG,
        )

        val entity = vedtaksbrevFørLagring.tilEntity("no-needed")

        entity.fraEntity(KravgrunnlagHistorikk(mutableListOf())).tilEntity("no-needed") shouldBe entity
    }

    @Test
    fun `revurdering vedtaksbrev blir lagret`() {
        val vedtaksbrevFørLagring = Vedtaksbrev(
            id = UUID.randomUUID(),
            forsendelser = Forsendelser(
                hovedforsendelse = Forsendelse.TilBruker(UUID.randomUUID(), Forsendelse.Journalpost("journalpostId", "dokumentInfoId"), false),
                tilleggsforsendelse = null,
            ),
            sendtTid = LocalDate.now(),
            opprettet = LocalDateTime.now(),
            vedtaksbrevType = Vedtaksbrev.Vedtaksbrevtype.REVURDERING,
        )

        val entity = vedtaksbrevFørLagring.tilEntity("no-needed")

        entity.fraEntity(KravgrunnlagHistorikk(mutableListOf())).tilEntity("no-needed") shouldBe entity
    }
}
