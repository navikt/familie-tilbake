package no.nav.tilbakekreving.behov

interface BehovObservatør {
    fun håndter(
        behov: FagsysteminfoBehov,
    )

    fun håndter(
        behov: BrukerinfoBehov,
    )

    fun håndter(behov: IverksettelseBehov)

    fun håndter(behov: JournalførBrevBehov<*>)

    fun håndter(behov: DistribuerJournalpostBehov)

    fun håndter(behov: KravgrunnlagForRevurderingBehov)
}
