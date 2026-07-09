# ADR-001 : Choix d'un Foreground Service pour le suivi de géolocalisation en arrière-plan

* **Statut** : Accepté
* **Date** : 2026-07-07
* **Auteur** : Antigravity (Senior Software Engineer)

---

## 1. Contexte et Problématique
Le moteur de géolocalisation du projet CamerTrack (simulé ici par notre prototype Flutter) doit être capable de récupérer périodiquement la position GPS de l'utilisateur de manière fiable et continue. 

Ce suivi doit fonctionner :
- Lorsque l'application est en arrière-plan (UI fermée ou réduite).
- Lorsque l'écran est éteint et verrouillé.
- En veille prolongée (Doze Mode).
- Avec une précision élevée pour simuler le comportement d'un bracelet connecté.

Le système d'exploitation Android applique des restrictions d'exécution d'arrière-plan de plus en plus drastiques d'une version à l'autre (notamment à partir d'Android 8.0/API 26 jusqu'à Android 14/API 34) afin de préserver la batterie et la vie privée. Il nous faut choisir le mécanisme système Android le plus adapté pour répondre à ces exigences.

---

## 2. Décision
Nous décidons d'implémenter un **Foreground Service (Service de premier plan)** natif Android en Kotlin. 

Ce service :
1. Sera déclaré avec le type `android:foregroundServiceType="location"` dans le manifeste (obligatoire sous Android 14+).
2. Affichera une notification persistante dans la barre d'état système pour informer l'utilisateur de l'acquisition active du GPS.
3. Sera lié à l'activité principale (`MainActivity`) pour être démarré/arrêté, puis communiquera directement avec Flutter.

---

## 3. Alternatives Étudiées

### A. Service d'arrière-plan classique (Background Service)
* **Description** : Un service standard lancé par l'application qui s'exécute de façon invisible en arrière-plan.
* **Pourquoi rejeté** : Depuis Android 8.0 (API 26), le système tue automatiquement et sans préavis tout service d'arrière-plan classique quelques secondes (généralement moins de 60 secondes) après le passage de l'application parente en arrière-plan. Il est donc impossible de réaliser un suivi GPS continu avec cette méthode.

### B. WorkManager
* **Description** : L'API recommandée par Google pour planifier des tâches de fond différées, uniques ou périodiques, s'adaptant aux contraintes système (batterie, réseau).
* **Pourquoi rejeté** : 
  - L'intervalle de répétition minimal autorisé par `WorkManager` est de **15 minutes**. Un suivi GPS périodique toutes les 10 à 60 secondes est impossible.
  - `WorkManager` n'exécute pas les tâches en temps réel ; il les regroupe pour optimiser l'énergie et peut les retarder indéfiniment si l'appareil est en veille ou en Doze Mode.

### C. AlarmManager & JobScheduler
* **Description** : APIs permettant de planifier des réveils du CPU à des moments précis (AlarmManager) ou sous certaines conditions (JobScheduler).
* **Pourquoi rejeté** :
  - `JobScheduler` souffre des mêmes limitations que `WorkManager` (pas de temps réel, report des tâches).
  - L'utilisation répétée d'alarme haute fréquence (`AlarmManager.setExactAndAllowWhileIdle`) pour réveiller le GPS toutes les minutes est sévèrement restreinte par Android pour éviter le gaspillage de batterie, et peut conduire au bannissement temporaire ou définitif de l'exécution en arrière-plan de l'application.

---

## 4. Raisons du Choix du Foreground Service

1. **Priorité d'exécution maximale** : En affichant une notification active, le Foreground Service est considéré par le système comme ayant une importance similaire à l'activité au premier plan. Le score de priorité du processus (`oom_adj`) reste bas, ce qui le protège contre la destruction par le gestionnaire de mémoire d'Android (*Low Memory Killer*).
2. **Accès continu aux capteurs** : C'est le seul mécanisme officiel d'Android qui permet d'accéder au GPS de manière continue lorsque l'application n'est pas active à l'écran.
3. **Robustesse et prévisibilité** : Le Foreground Service peut continuer à s'exécuter après la fermeture de l'interface utilisateur (swipe-out), sous réserve des politiques du système Android et des optimisations appliquées par le constructeur.

---

## 5. Conséquences et Limites de ce Choix

- **Visibilité utilisateur** : L'affichage d'une notification non supprimable dans la barre d'état est requis. Bien que cela puisse être perçu comme intrusif, c'est un gage de transparence sur l'utilisation des capteurs et de la batterie.
- **Réglementations Google Play Store** : Google analyse strictement les applications publiées utilisant les Foreground Services de type `location`. Nous devrons justifier de manière détaillée la légitimité de ce suivi en arrière-plan.
- **Impact énergétique** : Le GPS matériel restera sollicité. Il sera impératif d'intégrer des stratégies de filtrage et d'optimisation (utilisation de `FusedLocationProviderClient`, batching, détection d'immobilité) pour ne pas vider la batterie de l'utilisateur.
- **Restrictions des constructeurs (OEMs)** : Certains fabricants (Xiaomi, Samsung, Tecno, Infinix) intègrent des surcouches avec des politiques d'économie d'énergie agressives qui peuvent tuer même les Foreground Services. Il faudra guider l'utilisateur pour désactiver les optimisations de batterie pour cette application.
