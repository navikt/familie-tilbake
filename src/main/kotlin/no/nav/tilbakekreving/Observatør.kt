package no.nav.tilbakekreving

import no.nav.tilbakekreving.behov.Behov
import no.nav.tilbakekreving.behov.BehovObservatør
import no.nav.tilbakekreving.behov.BrukerinfoBehov
import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.FagsysteminfoBehov
import no.nav.tilbakekreving.behov.IverksettelseBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.behov.KravgrunnlagForRevurderingBehov

class Observatør() : BehovObservatør {
    private val behovListe = mutableListOf<Behov>()

    fun harUbesvarteBehov() = behovListe.isNotEmpty()

    fun nesteBehov() = behovListe.removeAt(0)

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
}
