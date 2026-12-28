package app.grilletv.core.catalogue

/** Chaînes du guide espagnol : `identifiant|nom|bouquets supplémentaires`. Les logos viennent du guide. */
internal object SpanishChannels {

    const val TABLE = """
#TDT
La 1 HD|La 1
La 2|La 2
Antena 3 HD|Antena 3
Cuatro HD|Cuatro
Telecinco HD|Telecinco
La Sexta HD|laSexta
Neox
Nova
Mega
Atreseries||CINEMA
Factoría de Ficción|FDF|CINEMA
Energy
Divinity
Be Mad
Clan||KIDS
Boing||KIDS
Teledeporte||SPORT
24 Horas||NEWS
TRECE||CINEMA
DMAX||DISCOVERY
DKISS
Ten|TEN
Veo7
La Séptima
Squirrel TV||CINEMA
Real Madrid TV||SPORT
El Toro TV
Negocios TV||NEWS
Canal RED
#MOVISTAR
Movistar Plus HD|Movistar Plus+
M+ Estrenos HD||CINEMA
M+ Originales HD||CINEMA
M+ Hits HD||CINEMA
M+ Acción HD||CINEMA
M+ Comedia HD||CINEMA
M+ Drama HD||CINEMA
M+ Thriller||CINEMA
M+ Indie HD||CINEMA
M+ Clásicos HD||CINEMA
M+ Cine Español||CINEMA
M+ PopUp||CINEMA
M+ PopUp 2||CINEMA
M+ Navidad||CINEMA
M+ Documentales HD||DISCOVERY
M+ Cero
M+ Vamos HD||SPORT
M+ LaLiga HD||SPORT
M+ Liga de Campeones HD||SPORT
M+ Deportes HD||SPORT
#CINEMA
HBO Max Avances
SkyShowtime
STAR Channel HD
AXN HD
AXN Movies HD
Warner TV HD
Calle 13 HD
SciFi HD|SYFY
Cosmo HD|COSMO
Comedy Central HD
AMC HD
Canal Hollywood HD
TCM HD
Somos
AMC Western
Sundance TV
XTRM
DARK
AMC Crime
AMC Break
AMC Selekt TV
AMC+ Connect
VinTV
BBC Series
Canal FlixOlé 1
Canal FlixOlé 2
BOM Cine
Cines Verdi TV
Cine Feel Good
TR3CE
Squirrel 2
Atrescine
acontra+
Somos Cine
8madrid TV
Dpelis
Cine Friki
AMC Anime
Anime Visión
Anime Visión Classics
Global Telenovelas
tlnovelas
DePelícula
HBO Boxing||SPORT
#SPORT
DAZN 1 HD
DAZN 2 HD
DAZN 3 HD
DAZN 4 HD
DAZN F1 HD
DAZN MotoGP
DAZN LaLiga HD
DAZN LaLiga 2 HD
LaLiga TV Hypermotion HD
Eurosport 1 HD
Eurosport 2
Esport 3||REGIONS
UCL
Garage TV
UBEAT
Primera Federación
Tennis Channel
MyPadel TV
Rugby Challenge Spain
Betis TV
Top Barça
NBA TV
#NEWS
EuroNews|Euronews
CNN en Español||INTERNATIONAL
BBC World News Europe HD|BBC News|INTERNATIONAL
CNN International Europe|CNN International|INTERNATIONAL
France 24 (en Francais)|France 24|INTERNATIONAL
Al Jazeera English HD||INTERNATIONAL
CNBC Europe HD||INTERNATIONAL
Bloomberg TV Europe|Bloomberg TV|INTERNATIONAL
Sky News International||INTERNATIONAL
#KIDS
Disney Channel
Nickelodeon HD
Nick JR|Nick Jr.
Dreamworks HD|DreamWorks
Baby TV
Pocoyó
Mr Bean Animated
Toon Goggles
Lolly Kids
Gametoon
#DISCOVERY
National Geographic HD
Nat Geo Wild HD
Discovery
Historia
Odisea
BBC Earth
BBC History
BBC Top Gear
BBC Lifestyle
BBC Food
Canal Cocina
AMC Living
Caza y Pesca HD
Iberalia TV
Iberalia caza|Iberalia Caza
Iberalia pesca|Iberalia Pesca
Cazavisión
NatureTime
Love the Planet
Historia y Vida
Crimen&Historia
Sangre Fría
Viajes y Sabores
Dviaje
Escapa TV
Love Wine
Vivir con gatos
Vivir con perros
Global Tendencias
CGTN Documentary
Torolé TV
Discovery Turbo
#MUSIC
MTV España
Sol Música
Mezzo
Mezzo Live HD
Classica HD
Stingray Classica
Qello concerts|Qello Concerts
Qwest TV
TRACE Latina|Trace Latina
TRACE Urban|Trace Urban
Concert Channel
Los Conciertos de Radio 3
#REGIONS
Telemadrid
La Otra
TV3
TV3 Catalunya|TV3 (Catalogne)
SX3||KIDS
SX3 Catalunya|SX3 (Catalogne)|KIDS
3CatInfo||NEWS
3CatInfo Catalunya|3CatInfo (Catalogne)|NEWS
El 33 Catalunya|El 33
Esport3 Catalunya|Esport 3 (Catalogne)|SPORT
TV3CAT Catalunya|TV3CAT
Bon Dia TV
À Punt
Canal Sur HD
Canal Sur Andalucía
Andalucía TV
etb1
etb2
etb1ON
etb2ON
etb1 euskera
etb2 euskera
etb1ON euskera
etb2ON euskera
etb1ON TDT euskera
TVG
TVG2
TVG Europa HD
Aragón TV
Aragón TV Internacional
TPA7 Asturias
TPA8 Asturias
CMM TV
La 7 CyL
La Ocho Mediterráneo
Canal Extremadura
Canal Extremadura SAT
La 7 Murcia
IB3 TV Illes Balears|IB3
TV Canaria
Navarra TV
Navarra TV 2
La 7 Rioja
Popular TV Cantabria
Popular TV Región de Murcia
Telemadrid Internacional
La 1 Cataluña|La 1 (Catalogne)
La 2 Cataluña|La 2 (Catalogne)
24 horas Cataluña|24 Horas (Catalogne)|NEWS
La 1 Canarias|La 1 (Canaries)
La 2 Canarias|La 2 (Canaries)
24 horas Canarias|24 Horas (Canaries)|NEWS
#INTERNATIONAL
TVE Internacional Europa
Star TVE
TV5 Monde Europe HD|TV5 Monde
France 2
France 5
M6
Gulli||KIDS
RTP Internacional
Deutsche W|Deutsche Welle
Canal de las Estrellas
Caracol TV
TV Chile
Nuestra Tele Internacional
AZ Corazón
VE PLUS TV
Cubavisión Internacional HD
Telesur HD
CGTN Español
Record
NHK WORLD|NHK World
Arirang TV HD
PRO TV RUMANIA|Pro TV Roumanie
Pro TV
1+1 International
ATV Andorra Televisión|Andorra TV
EWTN
#ADULT
Playboy TV
Dark Rojo
"""

    private val LOCAL = Regex(
        "La [78] (?:Ávila|Bierzo|Burgos|León|Palencia|Salamanca|Segovia|Soria|Valladolid|Zamora)|PTV .*|Canal (?:10 Empordà|Terrassa|Taronja.*|Reus.*|Blau|Terres.*)|Canal21 Ebre|" +
            "TAC12|TV (?:Costa Brava|Berguedà|Girona|Sabadell.*|Melilla)|Televisió .*|EmpordaTV|ETV|tvmataró|Penedès TV|El 9 TV|Cugat Media|Olot TV|VOTV|Lleida TV|Banyoles TV|Vallès Visió|" +
            "Betevé|Levante TV|7teleValencia|Tele Elx|Onda (?:Cádiz|Algeciras) TV|Huelva TV|interalmería TV|Alacantí TV|Información TV|Elche 7 TV|Pirineus TV|TELEVIGO|telemiño|Nós Televisión|" +
            "Radio Televisión Ceuta|Atlántico TV|Mírame TV|Imás TV|Distrito TV|Solidaria TV.*|Punt 3|Onetoro",
    )
    private val SPORT = Regex(
        "(?:M\\+ (?:LaLiga|Liga de Campeones|Deportes|Golf|Vamos|Baloncesto|Wimbledon)|DAZN|LaLiga|Eurosport|FANPLAY|Primera Federación|.*\\(DAZN\\)).*|Replay|Tennis\\+|TRACE Sports Stars|" +
            "MMA TV|Horse TV|Nautical Channel|Surf Channel|Motorvision|Fast&FunBox|FightSports|Fight Box HD|Moto ADV|Fight Time|Náutica TV|Dhípica|Red Bull TV|FIFA\\+|Extreme Channel|DBike|Antena Motor",
    )
    private val AMERICAS_SPORT = Regex("(?:DSPORTS|beIN SPORTS|ESPN|FOX SPORTS|TyC Sports|TUDN|Sky Sports).*")

    /** Bouquets d'une chaîne absente de la table, d'après son nom. */
    fun guess(id: String): List<Theme> = when {
        LOCAL.matches(id) -> listOf(Theme.LOCAL)
        SPORT.matches(id) -> if (id.startsWith("M+")) listOf(Theme.MOVISTAR, Theme.SPORT) else listOf(Theme.SPORT)
        AMERICAS_SPORT.matches(id) -> listOf(Theme.INTERNATIONAL, Theme.SPORT)
        id.startsWith("M+") -> listOf(Theme.MOVISTAR)
        else -> listOf(Theme.ONLINE)
    }

    /** Le guide espagnol contient aussi les chaînes sportives d'autres pays : on les laisse de côté. */
    private val FOREIGN = Regex("^(?:FR ·|PT \\||DE \\||UK \\|).*")
    fun accepts(id: String): Boolean = !FOREIGN.matches(id)
}
