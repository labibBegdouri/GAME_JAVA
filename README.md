# JEU D'AVENTURE (IMAG DUNGEON)

## Présentation du projet

Ce projet est un jeu d'aventure développé en Java orienté objet, selon une architecture **MVC** (Modèle / Vue / Contrôleur). Le joueur se réveille dans une maison inconnue et hostile. Son objectif est d'explorer les différentes salles, de gérer son inventaire, d'affronter les monstres, de recruter des alliés, de récupérer le trésor et de s'échapper par la sortie.

Le jeu propose deux modes :

* **Interface graphique 2D (mode par défaut)** : écran de configuration, exploration fluide, combat animé et écran de fin (Swing).
* **Mode console** : version textuelle d'origine, avec carte ASCII et radar (option `--console`, ou automatique si aucun écran n'est disponible).

## Compilation et exécution

Le projet se compile et s'exécute à l'aide du `Makefile` fourni à la racine :

* **Compiler le projet :**

  ```
  make
  ```

* **Lancer le jeu (interface graphique) :**

  ```
  make run
  ```

* **Lancer le jeu en mode console :**

  ```
  make console
  ```

* **Nettoyer les fichiers compilés :**

  ```
  make clean
  ```

> La compilation copie le dossier `assets/` dans `bin/` : les images sont chargées depuis le classpath. Les cartes (`maisons/`) sont lues depuis la racine du projet, le jeu doit donc être lancé depuis ce dossier.

## Commandes principales

| Contexte | Commandes |
|---|---|
| Déplacement (GUI) | `Z` `Q` `S` `D`, flèches du clavier, ou clic maintenu à la souris |
| Actions (GUI et console) | `H` ramasser, `K` manger, `P` déposer, `L` voir le sac, `J` voir les alliés |
| Combat (GUI) | `1` attaquer, `2` changer d'arme, `3` manger, `0`-`9` choisir une cible (ou clic sur l'ennemi), `Echap` annuler, `Entrée` continuer |

Le détail complet (règles, radar, combat, alliés traîtres, format des cartes) est dans la documentation utilisateur.

## Documentation

* `documentation_jeu.pdf` : manuel utilisateur (règles du jeu, interface graphique et console, système de combat et d'alliance, format des fichiers de carte).
* `rapport_projet_poo.pdf` : rapport de conception du projet.

## Structure de l'archive

```
GAME_JAVA/
├── EntryPoint.java
├── Makefile
├── README.md
├── documentation_jeu.pdf
├── rapport_projet_poo.pdf
├── assets/images/        (sprites PNG)
├── maisons/              (cartes de jeu .txt)
├── model/                (Modèle)
├── vue/                  (Vues)
└── controleur/           (Contrôleurs)
```

* `EntryPoint.java` : point d'entrée (`main`). Lance l'interface graphique par défaut, ou le mode console avec `--console`.
* `Makefile` : compilation, lancement (`run`, `console`) et nettoyage (`clean`).

### assets/images/ (Sprites de l'interface graphique)

* Personnages : `hero.png`, `allie.png`, `monstre_goblin.png`, `monstre_orc.png`, `monstre_minotaur.png`.
* Objets : `arme.png`, `cle.png`, `tresor.png`, `food_pomme.png`, `food_pain.png`, `food_viande.png`, `food_ration.png`.
* Décor : `sol.png`, `mur.png`, `sortie.png`, `porte_ouverte.png`, `porte_verrouillee.png`, `porte_scellee.png`.

### maisons/ (Cartes de jeu)

* `MaisonFacile.txt` : petite carte, 2 monstres, un allié loyal.
* `MaisonMoyenne.txt` : carte standard, 2 monstres, un allié loyal, une clé à trouver.
* `MaisonDifficile.txt` : labyrinthe, 3 monstres, un allié traître, une clé à trouver.
* Une carte personnalisée au même format peut être chargée via l'option « Maison au choix ».

### model/ (Modèle : logique du jeu, sans affichage)

* `Model.java` : état de la partie (héros, maison), déplacements, ramassage, dépôt, consommation, radar.
* `CombatModel.java` : moteur de combat au tour par tour (attaque du héros, assistance de l'allié, riposte ennemie).

#### model/maps/ (Environnement et carte)

* `Direction.java` : énumération des directions (HAUT, BAS, GAUCHE, DROITE).
* `LecteurMaison.java` : chargement de la carte depuis un fichier texte.
* `Maison.java` : représentation globale de la maison et de ses salles.
* `Porte.java` : modélisation des portes (ouverte/fermée, serrure à clé, porte de sortie scellée par le trésor).
* `Salle.java` : modélisation d'une salle (dimensions, portes, objets et personnages).

#### model/position/

* `Position.java` : coordonnées bidimensionnelles (x, y).

#### model/personnages/ (Entités vivantes)

* `Personnage.java` : classe mère abstraite commune à tous les personnages.
* `Heros.java` : personnage principal (points de vie, sac, groupe d'alliés).
* `Monstre.java` : ennemis, avec leur arme et des points de vie communs.
* `Allie.java` : personnages secondaires et statut de trahison.

#### model/sac/ (Objets et inventaire)

* `Item.java` : classe mère abstraite commune à tous les objets.
* `Arme.java` : armes (dégâts d'attaque).
* `Cle.java` : clés associées à un identifiant de serrure.
* `Food.java` : nourriture restaurant des points de vie.
* `Tresor.java` : objet unique nécessaire pour ouvrir la porte de sortie.
* `Sac.java` : inventaire du héros (capacité et encombrement).

### vue/ (Vues : affichage)

* Interface graphique (Swing) :
  * `FenetreJeu.java` : fenêtre principale (écrans Setup, Exploration, Combat, Fin), HUD, radar, sac, alliés, journal et gestion du clavier.
  * `PanneauSetup.java` : écran de configuration (choix de la maison, PV héros et monstres, capacité du sac).
  * `PanneauExploration2D.java` : exploration 2D fluide sans quadrillage, déplacement clavier ou souris.
  * `PanneauCombat.java` : arène de combat animée et menu d'actions.
  * `SpriteManager.java` : chargement et mise en cache des images.
  * `WeaponVisuals.java` : rendu stylisé des armes et des arcs de frappe.
  * `ThemeDungeon.java` : thème graphique (couleurs, polices, bordures, boutons).
* Mode console :
  * `VueConsole.java` : rendu console (carte, radar, informations de salle).
  * `VueCombat.java` : affichage console du combat.
  * `VueSetup.java` : affichage console de la configuration.

### controleur/ (Contrôleurs : interactions joueur)

* `SetupController.java` : configuration de la partie (mode console) et création du `Model`.
* `GameController.java` : boucle de jeu du mode console.
* `CombatController.java` : déroulement des combats en mode console.
* `GuiGameController.java` : orchestration de l'interface graphique (configuration, exploration, combat, fin de partie, nouvelle partie).
