# Recipy — Refonte du dialogue « Ajouter une recette »

## Mission
Refondre uniquement le dialogue existant en respectant l'univers féerique violet, rose et doré de Recipy. Conserver la logique métier, les callbacks, la navigation et la charte globale. Inspecter le projet avant toute modification : le framework n'est pas confirmé. Adapter les styles à la technologie existante (CSS si web, styles natifs sinon). Ne pas introduire de dépendance sans nécessité.

## Référence visuelle
- `wireframes/03-wireframe-cible.png` : cible prioritaire, avec les deux calendriers corrigés.
- `wireframes/02-maquette-inspiration.png` : rendu dans le contexte de l'application, avec croix anciennes à ne pas reproduire.
- `wireframes/01-existant.jpg` : état initial.
Les maquettes sont des références visuelles, jamais des fonds d'écran à rendre interactifs. Les PNG décoratifs sont des recréations proches de la maquette.

## Structure et comportement
1. Dialogue centré, overlay sombre, titre « Ajouter une recette », médaillon de toque au-dessus, croix de fermeture en haut à droite.
2. Section Jour : grille de 4 colonnes, Lun Mar Mer Jeu / Ven Sam Dim calendrier. Sélection unique parmi huit options. Le calendrier signifie aucun jour défini.
3. Section Repas : quatre boutons (petit-déjeuner, déjeuner, dîner, calendrier). Sélection unique. Le calendrier signifie aucun repas défini. Les deux valeurs sont indépendantes ; conserver les règles métier existantes.
4. Bouton principal « Choisir la recette » et bouton secondaire « Annuler ». Conserver leurs actions actuelles. La croix supérieure ferme le dialogue ; elle ne doit pas être remplacée.
5. Dim et dîner sélectionnés sur la maquette à titre d'exemple uniquement ; ne pas coder ces valeurs en dur. Conserver les valeurs initiales actuelles.

## Tokens visuels proposés
| Élément | Valeur |
|---|---|
| Largeur | 92 % écran, max 440 px |
| Padding | 20 px, ajustable petits écrans |
| Rayon dialogue | 28 px |
| Fond | #FFF9FC → #F4E2FA |
| Bordure | 2 px violet lumineux, touches dorées |
| Overlay | noir 55 % |
| Titre | 26 px, serif élégante, #51137C |
| Sections | 20 px, semi-gras |
| Grille | 4 colonnes égales, gap 8 px |
| Jour | min-height 48 px, rayon 14 px, texte 18 px gras |
| Repas | min-height 64 px, icônes 52 px |
| Non sélectionné | #FBEBFF → #E9C9F3, bordure #DCB5EC |
| Sélectionné | #D75ADC → #A321C1 → #68038C, texte blanc, contour #F478E8, halo et coche |
| CTA | hauteur min. 52 px, rayon 28 px, #E660BE → #A82EB4 → #65088B |
| Annuler | fond transparent, contour violet, texte violet |

## PNG fournis (fond transparent)
| Fichier dans assets/ | Usage | Taille d'affichage indicative |
|---|---|---|
| petit-dejeuner.png | Repas matin | 52×52 px |
| dejeuner.png | Repas midi | 52×52 px |
| diner.png | Repas soir | 52×52 px |
| a-planifier.png | Jour et repas non définis | 40 px jour / 52 px repas |
| toque-medallion.png | Sommet du dialogue | 85×70 px |
| feuillage-angle.png | Haut gauche | 80 px |
| feuillage-angle-oppose.png | Bas droite | 80 px |
| separateur-orne.png | Sous le titre | 90 % largeur |
| etincelles.png | Accents décoratifs | 100×40 px |

Utiliser contain sans déformer les PNG. Tous les boutons, textes, fonds, dégradés, bordures et ombres restent des éléments natifs/CSS. Coche et croix via SVG ou composant d'icône existant. Séparateur intermédiaire possible en CSS. Décorations en position absolue, sans interception des interactions, exclues de l'arbre d'accessibilité. Garder les décorations en arrière-plan des contrôles.

## Responsive et accessibilité
- Aucun débordement horizontal ; permettre le défilement interne sur écran court, respecter les safe areas et les tailles de police système.
- Cibles tactiles au moins 48×48 dp si possible ; focus visible et contraste suffisant. Les quatre colonnes doivent rester utilisables sur petit écran.
- Libellés accessibles explicites pour chaque icône, notamment « Aucun jour défini » et « Aucun repas défini ». Exposer l'état sélectionné (aria-pressed ou rôle radio, équivalent natif). Les décorations ne sont pas annoncées.
- Respecter le mécanisme de dialogue existant : focus, fermeture, bouton Retour, etc. Ne pas modifier le comportement sans raison.

## Implémentation
Consulter `styles-reference.css` comme guide, pas comme fichier à importer aveuglément. Réutiliser les tokens existants lorsqu'ils sont compatibles. Créer un composant commun de dialogue féerique si cela s'intègre sans refonte hors périmètre. Vérifier la lisibilité et l'alignement des images à leur taille réelle.

## Critères d'acceptation
- Rendu proche de la cible, avec les quatre PNG repas approuvés et les deux calendriers à la place des croix de choix.
- Les 8 choix de jour et 4 choix de repas sont interactifs, et les sélections se mettent à jour indépendamment.
- Une seule sélection par section ; coche visible et fond sélectionné cohérent.
- CTA, annulation et fermeture fonctionnent comme avant ; aucune régression métier.
- Aucun texte ni contrôle interactif intégré dans un PNG de fond.
- Vérifier les tests existants et ajouter des tests de sélection si l'infrastructure le permet. Présenter les fichiers modifiés et les limites éventuelles.
