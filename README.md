# Ollee Maps

Porta le indicazioni di Google Maps sul quadrante Forge `navmaps` di un Ollee Watch.

L'app legge la notifica di navigazione che Google Maps tiene in corso, ne ricava
la prossima manovra e la scrive sul servizio BLE di Forge dell'orologio.

    telefono: notifica Maps -> app -> BLE -> orologio: quadrante navmaps

## Il protocollo

Messaggi di testo, al massimo 20 byte per scrittura, sulla caratteristica
`C6FB0002-A37D-40AC-89BE-887D25E1F5B3` del servizio
`C6FB0001-A37D-40AC-89BE-887D25E1F5B3`.

    N<simbolo>|<metri>|<minuti>     esempio: NL|250|12
    X                               navigazione finita

Simboli: `L` sinistra, `R` destra, `S` dritto, `U` inversione,
`E` uscita o rotatoria, `A` arrivato, `?` non riconosciuta.
Un campo a `-1` significa sconosciuto.

## Installazione

1. Scarica l'APK dall'ultima esecuzione di "Compila APK" nella scheda Actions.
2. Installalo sul telefono (Android chiederà di autorizzare l'installazione
   da questa fonte: è normale per un'app non passata dal Play Store).
3. Apri l'app e segui i tre pulsanti in ordine: autorizza la lettura delle
   notifiche, scegli l'orologio fra i dispositivi accoppiati, manda la prova.

## Perché c'è un diario

Google Maps scrive quella notifica per un essere umano, nella lingua del
telefono, e cambia il testo fra una versione e l'altra. L'app mostra sempre il
testo grezzo che ha ricevuto accanto a quello che ha capito, così quando una
frase non viene interpretata si vede esattamente cosa correggere in
`NavParser.kt`.

## Da sapere

Il Bluetooth dell'Ollee Watch si spegne da solo dopo ogni sessione con l'app
ufficiale. Perché il ponte funzioni durante un viaggio va lasciato sempre
acceso dalle impostazioni dell'orologio, al prezzo di un po' di batteria.
