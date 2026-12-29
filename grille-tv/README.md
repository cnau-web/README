# Grille TV

Application Android qui réunit les programmes de **toutes les chaînes françaises et espagnoles** : TNT, Canal+, beIN,
RMC Sport, Movistar Plus+, DAZN, chaînes régionales, chaînes thématiques et chaînes gratuites en ligne
(Samsung TV Plus, Pluto TV, Plex). Environ 2 000 chaînes et 230 000 programmes, sur 6 à 10 jours.

L'application ne diffuse aucune chaîne : elle affiche leur programmation.

## Les menus

| Menu | Contenu |
|---|---|
| **Guide** | La grille complète. Quatre affichages : grille horaire, en direct (liste), mosaïque, colonnes. Trois densités. Filtres par pays, par bouquet et par thème, favoris. |
| **Ce soir** | Les films, séries, matchs et émissions les plus intéressants de la soirée, en grandes affiches. |
| **À venir** | Les temps forts des prochaines soirées, puis les nouveautés annoncées pour les semaines et les mois suivants. |
| **Streaming** | Nouveautés, succès et sorties à venir sur Netflix, Prime Video, Disney+, HBO Max, Apple TV+, Paramount+, SkyShowtime, Canal+, Movistar Plus+… |
| **Recherche** | Un titre, un acteur, une équipe, une chaîne : dans le guide et sur les plateformes. |

Chaque fiche donne le résumé, l'année, la durée, les notes, les acteurs principaux, l'équipe technique, les
bandes-annonces, les plateformes où voir le titre et ses autres diffusions. Une fiche peut être ajoutée à l'agenda ou partagée.

## D'où viennent les données

| Données | Source | Publication |
|---|---|---|
| Guide français | [AGENCE-BUZZLE/epg](https://github.com/AGENCE-BUZZLE/epg) | toutes les 3 heures environ |
| Guide espagnol | [davidmuma/EPG_dobleM](https://github.com/davidmuma/EPG_dobleM) | environ 4 fois par jour |
| Chaînes gratuites en ligne (Espagne) | [matthuisman/i.mjh.nz](https://github.com/matthuisman/i.mjh.nz) | plusieurs fois par jour |
| Affiches, notes, acteurs, plateformes | [JustWatch](https://www.justwatch.com) | en continu |
| Séries annoncées | [TVmaze](https://www.tvmaze.com) (CC BY-SA) | en continu |

L'application vérifie les guides toutes les 5 minutes lorsqu'elle est ouverte et toutes les heures en arrière-plan. Elle ne
télécharge un guide que s'il a changé. En arrière-plan, elle attend le Wi-Fi ; à l'ouverture, elle utilise aussi les données
mobiles, sauf réglage contraire. Hors connexion, le dernier guide reste consultable.

L'interface de JustWatch n'est pas destinée à un usage commercial : cette application est prévue pour un usage personnel.

## Limites connues

- Le guide s'arrête là où s'arrêtent les diffuseurs : environ 6 jours en Espagne, 8 à 10 en France. Au-delà, le menu
  « À venir » s'appuie sur les annonces des plateformes et des chaînes.
- Certaines chaînes réservent une case sans dire quel film elles passeront. L'application l'indique.
- Le guide français ne signale pas les directs sportifs.
- Une fiche dépend de la reconnaissance du titre : presque tous les films et séries mis en avant, peu de documentaires.

## Organisation

- `core` : Kotlin pur, sans Android. Lecture des guides XMLTV, enregistrement compact, catalogue des chaînes, sélection des
  programmes, JustWatch et TVmaze. C'est là que se trouvent la plupart des tests.
- `app` : l'application, en Jetpack Compose. Android 8.0 ou plus récent.

## Compiler

Il faut un JDK 21 et le SDK Android 36.

```bash
./gradlew :core:test            # tests du moteur
./gradlew :app:assembleRelease  # app/build/outputs/apk/release/app-release.apk
```

La clé de signature n'est pas dans le dépôt. Pour signer une version à distribuer, créer `keystore.properties` à côté de ce
fichier :

```properties
storeFile=/chemin/vers/grille-tv.jks
storePassword=…
keyAlias=grille-tv
keyPassword=…
```

Sans ce fichier, l'APK est signé avec la clé de débogage. Android n'accepte de mettre à jour une application installée que si
la nouvelle version porte la même signature : il faut donc conserver la clé.

Les tests de rendu dessinent chaque écran avec de vrais guides. Ils sont ignorés sans l'option `-Pguides=/dossier`.

## Licences

Les polices Bricolage Grotesque et Inter sont sous licence SIL Open Font. Les textes complets figurent dans
`app/src/main/assets/licences.txt` et dans les réglages de l'application.
