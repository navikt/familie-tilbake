package no.nav.tilbakekreving.brev

import io.kotest.inspectors.forSingle
import io.kotest.matchers.shouldBe
import no.nav.tilbakekreving.breeeev.mottaker.Addresse
import no.nav.tilbakekreving.breeeev.mottaker.Brevmottakere
import no.nav.tilbakekreving.breeeev.mottaker.BrevmottakereForDistribusjon
import no.nav.tilbakekreving.breeeev.mottaker.Hovedmottaker
import no.nav.tilbakekreving.breeeev.mottaker.Tilleggsmottaker
import no.nav.tilbakekreving.feil.Sporing
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import org.junit.jupiter.api.Test
import java.util.UUID

class ForsendelserTest {
    private val sporing = Sporing("fagsak", "behandling")

    @Test
    fun `forsendelse kun til verge`() {
        val verge = Tilleggsmottaker.VergeMedManuellAddresse("Verge Vergesen", Addresse.Norsk(UUID.randomUUID(), "Vergeveien 1", "0150"))
        val brevmottakere = Brevmottakere(Hovedmottaker.FolkeregistrertAddresse, verge)
        val forsendelser = BrevmottakereForDistribusjon(sendesTilMottaker = false, sendesTilTilleggsmottaker = true).opprettForsendelser()

        forsendelser.gjenståendeJournalføringer(brevmottakere, sporing).forSingle {
            it.mottaker shouldBe verge
        }
    }

    @Test
    fun `overstyrt adresse`() {
        val adresse = Addresse.Norsk(UUID.randomUUID(), "Gate 1", "0150")
        val brevmottakere = Brevmottakere(adresse, null)
        val forsendelser = BrevmottakereForDistribusjon(sendesTilMottaker = true, sendesTilTilleggsmottaker = false).opprettForsendelser()

        forsendelser.gjenståendeJournalføringer(brevmottakere, sporing).forSingle {
            it.mottaker shouldBe adresse
        }
    }

    @Test
    fun `en forsendelse er journalført`() {
        val verge = Tilleggsmottaker.VergeMedManuellAddresse("Verge Vergesen", Addresse.Norsk(UUID.randomUUID(), "Vergeveien 1", "0150"))
        val brevmottakere = Brevmottakere(Hovedmottaker.FolkeregistrertAddresse, verge)
        val forsendelser = BrevmottakereForDistribusjon(sendesTilMottaker = true, sendesTilTilleggsmottaker = true).opprettForsendelser()
        val (første, andre) = forsendelser.gjenståendeJournalføringer(brevmottakere, sporing)

        val alleJournalført = forsendelser.journalført(
            JournalførBrevHendelse(
                behandlingId = UUID.randomUUID(),
                brevId = UUID.randomUUID(),
                brevtype = Brevtype.VEDTAKSBREV,
                forsendelser = listOf(JournalførBrevHendelse.Forsendelse(første.forsendelseId, "journalpost-1", "dokument-1")),
            ),
            sporing,
        )

        alleJournalført shouldBe false
        forsendelser.gjenståendeJournalføringer(brevmottakere, sporing).forSingle {
            it.forsendelseId shouldBe andre.forsendelseId
        }
    }

    @Test
    fun `flere brevmottakere`() {
        val verge = Tilleggsmottaker.VergeMedManuellAddresse("Verge Vergesen", Addresse.Norsk(UUID.randomUUID(), "Vergeveien 1", "0150"))
        val brevmottakere = Brevmottakere(Hovedmottaker.FolkeregistrertAddresse, verge)

        val forsendelser = brevmottakere.tilAlleMottakere().opprettForsendelser()

        forsendelser.gjenståendeJournalføringer(brevmottakere, sporing)[0].mottaker shouldBe Hovedmottaker.FolkeregistrertAddresse
        forsendelser.gjenståendeJournalføringer(brevmottakere, sporing)[1].mottaker shouldBe verge
    }
}
