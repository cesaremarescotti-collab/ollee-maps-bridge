package it.marescotti.olleemaps

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Everything needed to use the bridge, kept with the app rather than in a chat. */
class HelpActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_help)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Come funziona"
        findViewById<TextView>(R.id.helpText).text = TEXT
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private val TEXT = """
            IN BREVE

            Quando avvii una navigazione su Google Maps, questa app legge la
            notifica che Maps tiene in corso, ne ricava la prossima manovra e
            la manda all'orologio via Bluetooth. Il quadrante navmaps, sullo
            slot Forge A, la mostra al polso.

            L'app lavora in sottofondo: si apre solo per configurarla o per
            guardare il diario.


            LE TRE IMPOSTAZIONI

            1. Lettura notifiche. Senza questa l'app non vede niente. Se
            l'interruttore è grigio e dice "gestita tramite impostazioni con
            restrizioni", è una protezione di Android per le app installate
            fuori dagli store: vai in Impostazioni, App, Ollee Maps, i tre
            puntini in alto, "Consenti impostazioni con restrizioni", e poi
            torna ad attivarlo. Va rifatto dopo ogni aggiornamento dell'app.

            2. Orologio. Fa una scansione Bluetooth e mostra i dispositivi
            vicini con la potenza del segnale. L'Ollee Watch non compare fra
            gli accoppiati del telefono: va preso dalla scansione.

            3. Prova. Manda una svolta finta all'orologio. Serve a verificare
            il Bluetooth senza scomodare Maps.

            Il quarto pulsante prova l'allarme di svolta vicina, anche con
            l'orologio su un altro quadrante.


            COME SI LEGGE IL QUADRANTE

            Esempio: R 250 vuol dire svolta a destra fra 250 metri.

            I simboli sono L sinistra, R destra, S dritto, U inversione,
            E uscita o rotatoria, A arrivato. Il punto interrogativo vuol
            dire manovra non riconosciuta: succede se Maps usa una frase
            nuova, e si corregge.

            La distanza è in metri fino a 9999. Oltre i 10 km passa ai
            chilometri e si accende PM per dirtelo: R 12-5 con PM acceso
            sono 12,5 km. Il trattino fa da virgola, perché il punto su
            questo display è illeggibile.

            Le due cifre in alto a destra sono i minuti che mancano a
            destinazione, mostrati solo fino a 39: la prima cifra di quella
            posizione non ha tutti i segmenti.

            HR acceso vuol dire navigazione in corso. LAP acceso vuol dire
            svolta vicina. Attenzione: su questo quadrante LAP non indica
            più il Bluetooth.

            Quando la navigazione finisce il display torna a ----.


            GLI AVVISI

            Sono due, e si regolano sulla velocità. Il quadrante la calcola
            da solo guardando quanto cala la distanza fra un aggiornamento e
            l'altro, quindi gli avvisi arrivano sempre con lo stesso anticipo
            di tempo, non di spazio.

            Circa 30 secondi prima: due beep. In autostrada scatta intorno al
            chilometro, in città intorno ai 400 metri.

            Circa 9 secondi prima: tre secondi di beep con la
            retroilluminazione che lampeggia. La luce serve in moto, dove il
            suono si perde nel vento.

            All'arrivo: quattro beep e un lampeggio.

            Qualunque tasto dell'orologio zittisce un allarme in corso.


            I TASTI DELL'OROLOGIO

            MODE passa da un quadrante all'altro.
            A mostra per cinque secondi i minuti alla destinazione, con una t
            iniziale.
            A tenuto premuto fa scorrere le cifre da 0 a 9 in tutte le
            posizioni: serve a controllare il display, non alla navigazione.
            L pulisce il display.


            PERCHÉ FUNZIONI

            Il Bluetooth dell'orologio va lasciato sempre acceso nelle
            impostazioni dell'app Ollee ufficiale, altrimenti si spegne da
            solo dopo ogni sincronizzazione.

            L'app Ollee ufficiale va chiusa mentre navighi: l'orologio
            accetta una connessione alla volta.

            Su Maps bisogna premere Avvia. Impostare la destinazione e
            guardare il percorso in anteprima non basta: la notifica nasce
            solo quando la navigazione parte davvero.

            Il primo collegamento richiede qualche secondo. Il primo
            messaggio non va perso, resta in coda.


            SE QUALCOSA NON VA

            Il diario nella schermata principale tiene traccia di tutto:
            quando l'app si collega, quando trova il servizio Forge, cosa ha
            ricevuto da Maps e cosa ne ha capito.

            Le righe che iniziano con N sono messaggi partiti verso
            l'orologio. Le righe "non interpretata" contengono il testo
            esatto che Maps ha scritto e che l'app non ha saputo leggere:
            sono quelle da segnalare per far correggere il riconoscimento.

            Tieni premuto il diario per svuotarlo.
        """.trimIndent()
    }
}
