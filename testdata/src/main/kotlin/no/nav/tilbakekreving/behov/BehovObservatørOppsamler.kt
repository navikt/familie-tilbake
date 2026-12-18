package no.nav.tilbakekreving.behov

import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.brev.Forsendelse
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse

class BehovObservatørOppsamler() : BehovObservatør {
    val behovListe = mutableListOf<Behov>()

    override fun håndter(
        behov: FagsysteminfoBehov,
    ) {
        behovListe.add(behov)
    }

    override fun håndter(
        behov: BrukerinfoBehov,
    ) {
        behovListe.add(behov)
    }

    override fun håndter(behov: IverksettelseBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: JournalførBrevBehov<*>) {
        behovListe.add(behov)
    }

    override fun håndter(behov: DistribuerJournalpostBehov) {
        behovListe.add(behov)
    }

    override fun håndter(behov: KravgrunnlagForRevurderingBehov) {
        behovListe.add(behov)
    }

    fun journalføringBehov(brevtype: Brevtype): List<JournalførBrevBehov<*>> {
        return behovListe.filterIsInstance<JournalførBrevBehov<*>>().filter { it.brevtype == brevtype }
    }

    fun journalføringEventFor(journalpostId: String = "", dokumentInfoId: String = "") = journalføringEventFor(journalpostId to dokumentInfoId)

    fun journalføringEventFor(vararg journalposter: Pair<String, String>): JournalførBrevHendelse {
        return behovListe.filterIsInstance<JournalførBrevBehov<*>>().last().let {
            JournalførBrevHendelse(
                behandlingId = it.behandlingId,
                forsendelser = it.forsendelser.zip(journalposter).map { (forsendelse, journalpost) ->
                    val (journalpostId, dokumentInfoId) = journalpost
                    JournalførBrevHendelse.Forsendelse(forsendelse.forsendelseId, journalpostId, dokumentInfoId)
                },
                brevId = it.brevId,
                brevtype = it.brevtype,
            )
        }
    }

    fun distribuerHendelseFor(vararg journalpostIder: String): DistribuerJournalpostHendelse {
        return behovListe.filterIsInstance<DistribuerJournalpostBehov>().last().let {
            DistribuerJournalpostHendelse(
                forsendelser = it.forsendelser
                    .filter { forsendelse -> journalpostIder.isEmpty() || forsendelse.journalpostId in journalpostIder }
                    .map { forsendelse ->
                        DistribuerJournalpostHendelse.Forsendelse(forsendelse.forsendelseId, forsendelse.journalpostId, forsendelse.dokumentInfoId)
                    },
                brevId = it.brevId,
                brevtype = it.brevtype,
            )
        }
    }
}
