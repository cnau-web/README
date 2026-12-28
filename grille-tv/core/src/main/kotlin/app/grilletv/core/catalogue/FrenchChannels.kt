package app.grilletv.core.catalogue

/**
 * Chaînes du guide français : `identifiant|nom|logo|bouquets supplémentaires`.
 * Le logo est un nom de fichier du projet tv-logo/tv-logos, dessiné pour les fonds sombres.
 * Un nom vide reprend celui du guide.
 */
internal object FrenchChannels {

    const val TABLE = """
#TNT
TF1.fr|TF1|tf1
France2.fr|France 2|france-2
France3.fr|France 3|france-3
France4.fr|France 4|france-4|KIDS
France5.fr|France 5|france-5
M6.fr|M6|m6
Arte.fr|Arte|arte
LaChaineParlementaire.fr|LCP - Public Sénat|lcp|NEWS
W9.fr|W9|w9
TMC.fr|TMC|tmc
NT1.fr|TFX|tfx
Gulli.fr|Gulli|gulli|KIDS
BFMTV.fr|BFMTV|bfm-tv|NEWS
CNews.fr|CNews|c-news|NEWS
LCI.fr|LCI|lci|NEWS
FranceInfo.fr|franceinfo|franceinfo|NEWS
CStar.fr|CStar|c-star|MUSIC
T18.fr|T18|t18
NOVO19.fr|NOVO19|novo19
TF1SeriesFilms.fr|TF1 Séries Films|tf1-series-films|CINEMA
LEquipe21.fr|L’Équipe|lequipe|SPORT
6ter.fr|6ter|6ter
Numero23.fr|RMC Story|rmc-story
RMCDecouverte.fr|RMC Découverte|rmc-decouverte|DISCOVERY
Cherie25.fr|RMC Life|rmc-life
ParisPremiere.fr|Paris Première|paris-premiere|CINEMA
#CANAL_PLUS
CanalPlus.fr|Canal+|canal-plus|CINEMA
CanalPlusCinema.fr|Canal+ Cinéma(s)|canal-plus-cinemas|CINEMA
CanalPlusBoxOffice.fr|Canal+ Box Office|canal-plus-box-office|CINEMA
CanalPlusGrandEcran.fr|Canal+ Grand Écran|canal-plus-grand-ecran|CINEMA
CanalPlusSeries.fr|Canal+ Séries|canal-plus-series|CINEMA
CinePlusPremier.fr|Ciné+ OCS|cine-plus-ocs|CINEMA
CinePlusFrisson.fr|Ciné+ Frisson|cine-plus-frisson|CINEMA
CinePlusEmotion.fr|Ciné+ Émotion|cine-plus-emotion|CINEMA
CinePlusFamiz.fr|Ciné+ Family|cine-plus-family|CINEMA
CinePlusClub.fr|Ciné+ Festival|cine-plus-festival|CINEMA
CinePlusClassic.fr|Ciné+ Classic|cine-plus-classic|CINEMA
CanalPlusSport.fr|Canal+ Sport|canal-plus-sport|SPORT
CanalPlusSport360.fr|Canal+ Sport 360|canal-plus-sport-360|SPORT
CanalPlusFoot.fr|Canal+ Foot|canal-plus-foot|SPORT
CanalPlusPremierLeague.fr|Canal+ Premier League|canal-plus-premier-league|SPORT
CanalPlusLigue1.fr|Canal+ Ligue 1|canal-plus-ligue1|SPORT
CanalPlusDocs.fr|Canal+ Docs|canal-plus-docs|DISCOVERY
CanalPlusKIDS.fr|Canal+ Kids|canal-plus-kids|KIDS
CANAL+.UHD.HDR.fr|Canal+ UHD|canal-plus-4k-uhd
PolarPlus.fr|Polar+|polar-plus|CINEMA
ComediePlus.fr|Comédie+|comedie-plus|CINEMA
PlanetePlus.fr|Planète+|planete-plus|DISCOVERY
PlaneteAction.fr|Planète+ Aventure|planete-plus-aventure|DISCOVERY
PLANETEJustice.fr|Planète+ Crime|planete-plus-crime|DISCOVERY
PIWI.fr|Piwi+|piwi-plus|KIDS
TeleToonPlus.fr|Télétoon+|teletoon-plus|KIDS
TeleTOONplus1.fr|Télétoon+1|teletoon-plus-1|KIDS
GolfPlus.fr|Golf+|golf-plus|SPORT
InfosportPlus.fr|Infosport+|infosport-plus|SPORT
SportPlus.fr|Sport+||SPORT
CanalPlusLive1.fr|Canal+ Live 1||SPORT
CanalPlusLive2.fr|Canal+ Live 2||SPORT
CanalPlusLive3.fr|Canal+ Live 3||SPORT
CanalPlusLive4.fr|Canal+ Live 4||SPORT
CanalPlusLive5.fr|Canal+ Live 5||SPORT
CanalPlusLive6.fr|Canal+ Live 6||SPORT
CanalPlusLive7.fr|Canal+ Live 7||SPORT
CanalPlusLive8.fr|Canal+ Live 8||SPORT
CanalPlusLive9.fr|Canal+ Live 9||SPORT
CanalPlusLive10.fr|Canal+ Live 10||SPORT
CanalPlusLive11.fr|Canal+ Live 11||SPORT
CanalPlusLive12.fr|Canal+ Live 12||SPORT
CanalPlusLive13.fr|Canal+ Live 13||SPORT
CanalPlusLive14.fr|Canal+ Live 14||SPORT
CanalPlusLive15.fr|Canal+ Live 15||SPORT
CanalPlusLive16.fr|Canal+ Live 16||SPORT
CanalPlusLive17.fr|Canal+ Live 17||SPORT
CanalPlusLive18.fr|Canal+ Live 18||SPORT
CanalPlusLive19.fr|Canal+ Live 19||SPORT
#CINEMA
WarnerTV.fr|Warner TV|warner-tv
Toonami.fr|Warner TV Next|warner-tv-next
13eRue.fr|13e Rue|
Syfy.fr|Syfy|
serieclub.fr|Série Club|serie-club
Teva.fr|Téva|teva
TvBreizh.fr|TV Breizh|tv-breizh
RTL9.fr|RTL9|rtl9
AB1.fr|AB1|ab1
Action.fr|Action|action
TCM.fr|TCM Cinéma|tcm-cinema
CineWestern.fr|Ciné Western|
FranceTVSeries.fr|France TV Séries|
ComedyCentral.fr|Comedy Central|
AdultSwim.fr|Adult Swim|
Mangas.fr|Mangas|mangas
EEntertainment.fr|Bravo|
MTV.fr|MTV|
MCM.fr|MCM|mcm
Eurochannel.fr|Eurochannel|
FilmBox.Arthouse.fr|FilmBox Arthouse|
Drive.in.movie.channel.fr|Drive-In Movie Channel|drive-in-movie-channel
NovelasTV.fr|Novelas TV|novelas-tv
NinaNovelas.fr|Nina Novelas|
FrequenceNovelas.fr|Fréquence Novelas|
NollywoodTV.fr|Nollywood TV|
A+.fr|A+|
BEIN.MOVIES.fr|beIN Movies|
DisneyPlus.fr|Disney+|
SonyOneFavoris.fr|Sony One Favoris|
SonyOneHitsAction.fr|Sony One Hits Action|
SonyOneHitsComedy.fr|Sony One Hits Comédie|
SonyOneSeriesComedy.fr|Sony One Séries Comédie|
SonyOneSeriesThriller.fr|Sony One Séries Thriller|
#SPORT
beINSPORTS1.fr|beIN Sports 1|bein-sports-1-french
beINSPORTS2.fr|beIN Sports 2|bein-sports-2-french
beINSPORTS3.fr|beIN Sports 3|bein-sports-3-french
Ligue1Plus.fr|Ligue 1+|ligue-1plus
Ligue1Plus2.fr|Ligue 1+ 2|ligue-1plus-2
Ligue1Plus3.fr|Ligue 1+ 3|ligue-1plus-3
Ligue1Plus4.fr|Ligue 1+ 4|ligue-1plus-4
Ligue1Plus5.fr|Ligue 1+ 5|ligue-1plus-5
Ligue1Plus6.fr|Ligue 1+ 6|ligue-1plus-6
Ligue1Plus7.fr|Ligue 1+ 7|ligue-1plus-7
Ligue1Plus8.fr|Ligue 1+ 8|ligue-1plus-8
Ligue1Plus9.fr|Ligue 1+ 9|ligue-1plus-9
Ligue1Plus10.fr|Ligue 1+ 10|ligue-1plus-10
Eurosport1.fr|Eurosport 1|eurosport-1
Eurosport2.fr|Eurosport 2|eurosport-2
RMCSport1.fr|RMC Sport 1|rmc-sport-1
RMCSport2.fr|RMC Sport 2|rmc-sport-2
RMCSport3.fr|RMC Sport Live 3|rmc-sport-3
RMCSport4.fr|RMC Sport Live 4|rmc-sport-4
RMCSportAccess1.fr|RMC Sport Access|rmc-sport-access-1
DAZN.fr|DAZN 1|
EvenementsSports4KUHD.fr|Événements Sport 4K|
Equidia.fr|Equidia|equidia
SportEnFrance.fr|Sport en France|sport-en-france
ABMoteurs.fr|Automoto|automoto-la-chaine
MotorVisionTV.fr|Motorvision TV|motorvision-tv
AutoPlusTV.fr|Auto Plus TV|
Journal.du.Golf.TV.fr|Journal du Golf TV|
OLTV.fr|OL Play|ol-tv
REAL.MADRID.TV.fr|Real Madrid TV|
Benfica.TV.fr|Benfica TV||INTERNATIONAL
OlympiaTV.fr|Olympia TV|olympia-tv
FightSports.fr|Fight Sports|
TRACESportStars.fr|Trace Sport Stars|trace-sport-stars
AFTER.FOOT.TV.fr|After Foot TV|
RMCTalkSport.fr|RMC Talk Sport|
ES1.fr|MGG TV|mgg-tv
Ginx.fr|Ginx eSports TV|
FuelTV.fr|Fuel TV|
NauticalChannel.fr|Nautical Channel|
ChevalTV.fr|Cheval TV|
LuckyJack.fr|Lucky Jack|
beINSPORTSMAX4.fr|beIN Sports Max 4|
beINSPORTSMAX5.fr|beIN Sports Max 5|
beINSPORTSMAX6.fr|beIN Sports Max 6|
beINSPORTSMAX7.fr|beIN Sports Max 7|
beINSPORTSMAX8.fr|beIN Sports Max 8|
beINSPORTSMAX9.fr|beIN Sports Max 9|
beINSPORTSMAX10.fr|beIN Sports Max 10|
#NEWS
France24.fr|France 24|france-24
Euronews.fr|Euronews|
BFM2.fr|BFM2|
BFMBusiness.fr|BFM Business|bfm-business
BFMGrandsReportages.fr|BFM Grands Reportages||DISCOVERY
RMCTalkInfo.fr|RMC Talk Info|
CNewsPrime.fr|CNews Prime|c-news-prime
Europe1TV.fr|Europe 1 TV|
LaChaineMeteo.fr|La Chaîne Météo|la-chaine-meteo
TV5MondeInfo.fr|TV5 Monde Info|
I24news.fr|i24NEWS|
Mieux.fr|Mieux|
01TV.fr|Tech & Co|
CGTN.fr|CGTN Français||INTERNATIONAL
France.24.Anglais.fr|France 24 (anglais)||INTERNATIONAL
France.24.Espanol.fr|France 24 (espagnol)||INTERNATIONAL
CNN.International.fr|CNN International||INTERNATIONAL
BBC.NEWS.fr|BBC News||INTERNATIONAL
Al.Jazeera.English.fr|Al Jazeera English||INTERNATIONAL
Al.Jazeera.fr|Al Jazeera||INTERNATIONAL
CNBC.Europe.fr|CNBC Europe||INTERNATIONAL
Bloomberg.PAN-European.fr|Bloomberg||INTERNATIONAL
DW-TV.fr|Deutsche Welle||INTERNATIONAL
i24.News.Anglais.fr|i24NEWS (anglais)||INTERNATIONAL
i24.News.Arabe.fr|i24NEWS (arabe)||INTERNATIONAL
#KIDS
DisneyChannel.fr|Disney Channel|disney-channel
DisneyChannelPlus1.fr|Disney Channel +1|
DisneyJunior.fr|Disney Junior|disney-jr
DisneyXD.fr|Disney XD|
CanalJ.fr|Canal J|canal-j
TIJI.fr|Tiji|tiji
CartoonNetwork.fr|Cartoon Network|cartoon-network
Boing.fr|Cartoonito|
Boomerang.fr|Boomerang|boomerang
Boomerangplus1.fr|Boomerang +1|
Nickelodeon.fr|Nickelodeon|nickelodeon
NickelodeonPlus1.fr|Nickelodeon +1|
NickelodeonJunior.fr|Nickelodeon Junior|nickelodeon-junior
Nickelodeon4Teen.fr|Nickelodeon Teen|nickelodeon-teen
DREAMWORKS.fr|DreamWorks|
BabyTV.fr|BabyTV|
TVPitchoun.fr|TV Pitchoun|pitchoun-tv
Tivi5.fr|Tivi5 Monde|
TraceToca.fr|Trace Toca|
TinyTeen.fr|Tiny Teen|
Fix.and.Foxi.fr|Fix & Foxi|
Lingo.Toons.fr|Lingo Toons|
Lang.Lab.fr|Lang Lab|
Gong.fr|Gong|
GongMax.fr|Gong Max|
#DISCOVERY
NationalGeographic.fr|National Geographic|
NatGeoWild.fr|Nat Geo Wild|
DiscoveryChannel.fr|Discovery Channel|
DiscoveryInvestigation.fr|Discovery Investigation|
DiscoveryScience.fr|TLC|tlc
UshuaiaTV.fr|Ushuaïa TV|ushuaia-tv
Histoire.fr|Histoire TV|histoire-tv
TouteHistoire.fr|Toute l’Histoire|toute-lhistoire
ScienceEtVieTV.fr|Science & Vie TV|science-and-vie-tv
Animaux.fr|Animaux|animaux
Trek.fr|Trek|trek
Seasons.fr|Seasons|seasons
ChasseEtPeche.fr|Chasse et Pêche|chasse-et-peche
BBCEarth.fr|BBC Earth|
CrimeDistrict.fr|Crime District|crime-district
FranceTVDocs.fr|France TV Docs|
RMCMystere.fr|RMC Mystère|
RMCMecanic.fr|RMC Mécanic|
RMCAlerteSecours.fr|RMC Alerte Secours|
RMCWOW.fr|RMC Wow|
BFMJiraiDormirChezVous.fr|J’irai dormir chez vous|
Museum.fr|Museum TV||MUSIC
INA70s.fr|INA 70|
TV5MondeVoyage.fr|TV5 Monde Voyage|
MyZenTV.fr|MyZen TV|
MaisonEtTravaux.fr|Maison & Travaux TV|
MarmitonTV.fr|Marmiton TV|
TopSanteTV.fr|Top Santé TV|
MensUpTV.fr|Men’s Up TV|
DogCatTV.fr|Dog & Cat TV|
KTO.fr|KTO|kto
LuxeTV.fr|Luxe TV|
FashionTV.fr|Fashion TV|
FashionBox.HD.fr|FashionBox|
DocuBox.HD.fr|DocuBox|
SouvenirsFromEarth.fr|Souvenirs from Earth|
AstroCenter.fr|Astrocenter TV|
DemainTV.fr|Demain TV|
ChaineEvenement.fr|Chaîne événement|
#MUSIC
M6Music.fr|M6 Music|m6-music
NRJHits.fr|NRJ Hits|nrj-hits
MCMTop.fr|MCM Top|mcm-top
RFMTV.fr|RFM TV|rfm-tv
CStarHitsFrance.fr|CStar Hits France|
MFMTV.fr|MFM TV|
RTL2.fr|RTL2|
Melody.fr|Melody|melody
Mezzo.fr|Mezzo|mezzo
MezzoLive.fr|Mezzo Live|mezzo-live
StingrayClassica.fr|Stingray Classica|
StingrayDjazz.fr|Stingray DJAZZ|stingray-djazz
StingrayFestival.fr|Stingray Festival|
StingrayiConcerts.fr|Stingray iConcerts|
TraceUrban.fr|Trace Urban|trace-urban
TraceLatina.fr|Trace Latina|trace-latina
TraceCaribbean.fr|Trace Caribbean|trace-caribbean
TraceAfrica.fr|Trace Africa|
TraceTropical.fr|Trace Tropical|
Trace.Gospel.fr|Trace Gospel|
BBlack.fr|BBlack|
BBlackClassik.fr|BBlack Classik|
BBlackCaribbean.fr|BBlack Caribbean|
Melody.d'Afrique.fr|Melody d’Afrique|
ClubbingTV.fr|Clubbing TV|
Puissance.TV.fr|Puissance TV|
#REGIONS
France3ParisIdF.fr|France 3 Paris Île-de-France|france-3
France3NordPasDeCalais.fr|France 3 Nord Pas-de-Calais|france-3
France3Picardie.fr|France 3 Picardie|france-3
France3ChampagneArdenne.fr|France 3 Champagne-Ardenne|france-3
France3Lorraine.fr|France 3 Lorraine|france-3
France3Alsace.fr|France 3 Alsace|france-3
France3FrancheComte.fr|France 3 Franche-Comté|france-3
France3Bourgogne.fr|France 3 Bourgogne|france-3
France3RhoneAlpes.fr|France 3 Rhône-Alpes|france-3
France3Alpes.fr|France 3 Alpes|france-3
France3Auvergne.fr|France 3 Auvergne|france-3
France3ProvenceAlpes.fr|France 3 Provence-Alpes|france-3
France3CotedAzur.fr|France 3 Côte d’Azur|france-3
France3CorseViaStella.fr|France 3 Corse ViaStella|france-3
France3Languedoc.fr|France 3 Languedoc|france-3
France3MidiPyrenees.fr|France 3 Midi-Pyrénées|france-3
France3NouvelleAquitaine.fr|France 3 NoA|france-3
France3Aquitaine.fr|France 3 Aquitaine|france-3
France3Limousin.fr|France 3 Limousin|france-3
France3PoitouCharentes.fr|France 3 Poitou-Charentes|france-3
France3Centre.fr|France 3 Centre-Val de Loire|france-3
France3PaysDeLaLoire.fr|France 3 Pays de la Loire|france-3
France3Bretagne.fr|France 3 Bretagne|france-3
France3BasseNormandie.fr|France 3 Basse-Normandie|france-3
France3HauteNormandie.fr|France 3 Haute-Normandie|france-3
#LOCAL
ViaGrandParis.fr|Le Figaro TV|
CanalpartageTNTIDF.fr|Canal partagé Île-de-France|
IDF1.fr|20 Minutes TV|
BFMGrandLille.fr|BFM Grand Lille|bfm-grand-lille
BFMGrandLittoral.fr|BFM Grand Littoral|bfm-grand-littoral
TeleLyonMetropole.fr|BFM Lyon|bfm-lyon
Alsace20.fr|BFM Alsace|
LaChaineNormande.fr|BFM Normandie|
AzurTV.fr|BFM Nice Côte d’Azur|
ProvenceAzur.fr|BFM Marseille Provence|
VarAzur.fr|BFM Toulon Var|
DiciTvAlpes.fr|BFM DICI Alpes du Sud|
DiciTvProvence.fr|BFM DICI Haute-Provence|
LyonTV.fr|Lyon Capitale TV|
TeleGrenobleIsere.fr|TéléGrenoble|
8MontBlanc.fr|8 Mont-Blanc|
MaurienneTV.fr|Maurienne TV|
TL7SaintEtienne.fr|TL7|
7ALimoges.fr|7ALimoges|
TV7Bordeaux.fr|TV7 Bordeaux|
TVPI.fr|TVPI|
KANALDUDE.fr|Kanaldude|
ViaOccitanie.fr|ViàOccitanie|
TVSUDNimes.fr|TV Sud Nîmes|
Telenantes.fr|Télénantes|
TVVendee.fr|TV Vendée|
LMTVSarthe.fr|LMtv Sarthe|
TVTours.fr|TV Tours|
Val.de.Loire.TV.fr|Val de Loire TV|
BipTV.fr|BIP TV|
TVRennes35Bretagne.fr|TV Rennes 35|
Tebeo.fr|Tébéo|
TebeSud.fr|TébéSud|
Canal32.fr|Canal 32|
Canal21.fr|Canal 21|
TV78.fr|TV78|
VosgesTV.fr|Vosges TV|
MirabelleTV.fr|Moselle TV|
Mosaik.fr|Mosaïk Cristal|
TV8MoselleEst.fr|TV8 Moselle-Est|
MaritimaTV.fr|Maritima TV|
epgshare01.Cannes.Lérins.TV.fr|Cannes Lérins TV|
TelePaese.fr|Télé Paese|
NATV.fr|NA TV|
#OVERSEAS
epgshare01.La.1ère.fr|La 1ère|
ATVGuadeloupe.fr|ATV Guadeloupe|
ATVMartinique.fr|ATV Martinique|
ATVGuyane.fr|ATV Guyane|
viaATV.fr|ViàATV|
viaMaTele.fr|Vià MaTélé|
AntenneReunion.fr|Antenne Réunion|
AntenneReunionRadio.fr|Antenne Réunion Radio|
ExoTV.fr|Exo TV||MUSIC
#FRANCOPHONE
LaUne.be|La Une|
LaDeux.be|Tipik|
LaTrois.be|La Trois|
RTLTVI.be|RTL TVI|
ClubRTL.be|Club RTL|
PlugRTL.be|Plug RTL|
Arte.be|Arte Belgique|arte
AB3.fr|AB3|ab3|CINEMA
ABXploreFR.fr|ABXplore|abx
BelRTL.be|Bel RTL|
ElleGirl.fr|Elle Girl|
MaTele.be|MAtélé|
BRF.be|BRF|
BRFTV.ne|BRF TV|
Canvas.fr|Canvas|
RTSUn.ch|RTS 1|
RTSDeux.ch|RTS 2|
RougeTV.ch|Carac 1|
Canal9.fr|Canal 9|
TVMonaco.fr|TV Monaco|
TV5Monde.fr|TV5 Monde|tv5-monde
VISION.ca|Vision|
#ADULT
DorcelTV.fr|Dorcel TV|
DorcelXXX.fr|Dorcel XXX|
XXL.fr|XXL|
PlayboyTV.fr|Playboy TV|
BrazzersTV.fr|Brazzers TV|
UnionTV.fr|Union TV|
PinkTV.fr|Pink TV|
ManX.fr|Man-X|
"""

    /** Chaînes présentes deux fois dans le guide : la seconde ne sert que si la première est vide. */
    val DUPLICATES = mapOf(
        "TV.MONACO.fr" to "TVMonaco.fr",
        "LCP-AN-PS.fr" to "LaChaineParlementaire.fr",
        "L'Equipe.fr" to "LEquipe21.fr",
        "Maison.and.Travaux.TV.fr" to "MaisonEtTravaux.fr",
        "J'irai.dormir.chez.vous.fr" to "BFMJiraiDormirChezVous.fr",
        "epgshare01.Canal+.Cinéma(s).fr" to "CanalPlusCinema.fr",
        "epgshare01.France.TV.Séries.fr" to "FranceTVSeries.fr",
        "France.3.-.Via.Stella.fr" to "France3CorseViaStella.fr",
        "RMC.Sport.Live.2.fr" to "RMCSport2.fr",
        "RMC.Sport.Live.4.fr" to "RMCSport4.fr",
        "epglat.Automotolachaine.fr@SD" to "ABMoteurs.fr",
        "NHK.WORLD-JAPAN.fr" to "NHK.World.Premium.fr",
    )

    val HIDDEN = setOf("TEST2.fr")
}
