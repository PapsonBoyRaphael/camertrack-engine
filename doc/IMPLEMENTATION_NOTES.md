# Notes d'Implémentation - Sprint 2 : Foreground Service Android

* **Sprint** : 2
* **Temps passé** : ~1.5 h

---

## 1. Difficultés Rencontrées / Contraintes Techniques
- **Android 14 (API 34+) et type de service** : Obligation d'ajouter l'attribut `android:foregroundServiceType="location"` dans le manifeste pour que le service soit autorisé par le système.
- **Permissions spécifiques sous Android 14** : Obligation de déclarer la permission `FOREGROUND_SERVICE_LOCATION`. Sans cela, le démarrage du service déclenche une `SecurityException`.
- **Notification obligatoire et permission de runtime** : Depuis Android 13 (API 33), le système bloque par défaut les notifications. Il a fallu implémenter la demande dynamique de permission `POST_NOTIFICATIONS` au lancement du `MainActivity` pour garantir la visibilité de la notification persistante du Foreground Service.
- **OEM Agressifs (Tâche tueuse)** : Les surcouches constructeurs (notamment sur les téléphones Tecno, Xiaomi/HyperOS, Infinix) peuvent détruire le service même s'il est au premier plan si l'utilisateur glisse l'application hors de l'écran des tâches récentes.

---

## 2. Décisions prises
- **Pas de WakeLock initial** : Nous choisissons de ne pas acquérir de `WakeLock` CPU pour ce premier jet. Nous faisons l'hypothèse que la réception des localisations (au Sprint 3) gérée par Google Play Services réveillera le processeur de manière autonome, évitant ainsi une surconsommation de batterie.
- **Pas de WorkManager** : Exclu car la latence minimale (15 minutes) et l'absence de garantie de temps réel ne conviennent pas pour un prototype simulant un bracelet connecté à haute fréquence.
- **Logger natif dédié** : Utilisation d'une classe Kotlin utilitaire `Logger` pour uniformiser les logs via Logcat avec un tag centralisé `LocationEngine` facilitant les filtres de débogage.

---

## 3. Risques Restants
- **Comportement sur téléphones de marques spécifiques** : Le maintien du service après fermeture de l'UI (swipe-out) dépendra fortement des marques.
  * **Xiaomi / Infinix / Tecno** : Risque important d'arrêt brutal du service si l'optimisation de la batterie n'est pas manuellement désactivée par l'utilisateur ou si l'application n'est pas "cadenassée" dans le gestionnaire de tâches.
  * **Samsung** : Risque de mise en veille prolongée (App Standby) au bout de quelques jours si l'application n'est pas activement lancée.

---

# Notes d'Implémentation - Sprint 2B : Acquisition GPS Native

* **Sprint** : 2B
* **Temps passé** : ~1.5 h

---

## 1. Difficultés Rencontrées / Contraintes Techniques
- **Lancement du service sans permission** : Essayer de lancer les updates GPS sans permissions déclenche une `SecurityException`.
- **API Dépréciée** : L'ancienne méthode `LocationRequest.create()` est dépréciée. La contrainte était de basculer sur `LocationRequest.Builder(...)`.

---

## 2. Décisions prises
- **LocationConfig** : Création d'un objet central pour éviter les magic numbers (intervalles, tag de log, priorité).
- **LocationProcessor** : Séparation du `LocationCallback` et de la logique de traitement GPS, permettant de préparer l'ajout futur d'une BDD SQLite ou de filtres.
- **LocationProvider** : Création d'une interface d'abstraction avec `FusedLocationProvider` comme implémentation principale.
- **Gestion stricte des permissions** : `MainActivity` demande les permissions de localisation et bloque le démarrage du service si elles sont refusées, ce qui valide complètement le comportement du moteur au niveau natif, bien que cette logique ait vocation à être portée dans Flutter.

---

## 3. Risques Restants
- L'intervalle à 5 secondes pourrait tout de même vider rapidement la batterie sur le long terme. Les prochains sprints devront valider la réelle autonomie de l'appareil.

---

# Notes d'Implémentation - Sprint 3 : Persistance Locale & Pipeline de Données

* **Sprint** : 3
* **Temps passé** : ~1.5 h

---

## 1. Difficultés Rencontrées / Contraintes Techniques
- **KSP et versions Kotlin** : Assurer la parfaite correspondance entre la version du plugin KSP et la version de Kotlin du projet (2.1.0) pour que la génération de code Room réussisse.
- **Gestion des erreurs asynchrones** : Éviter que l'échec d'une insertion en base de données n'affecte le `LocationProcessor` principal, nécessitant l'utilisation d'un `CoroutineScope` dédié avec un `SupervisorJob()`.

---

## 2. Décisions prises
- **Entities étendues** : Ajout systématique des champs `sessionId`, `syncState` (PENDING, SYNCED, FAILED) et `createdAt` dans `LocationEntity` et `EventEntity`.
- **Notion de TrackingSession** : Introduction de la table `TrackingSessionEntity` pour lier les points GPS à des sessions temporelles, un pré-requis vital pour l'exploitation des données côté PostGIS.
- **Repository Pattern strict** : Le `LocationProcessor` ne manipule plus directement les DAO. `LocationRepository` et `EventRepository` font l'intermédiaire, validant l'agnosticisme du moteur natif vis-à-vis du choix de Room.
- **Fusion des Loggers** : Création d'un `LocationEngineLogger` unique qui écrit simultanément dans le Logcat natif Android et en base de données de manière asynchrone pour tracer l'historique complet des événements du moteur.

---

## 3. Risques Restants
- **Croissance de la base SQLite** : Sans mécanisme de nettoyage automatique ou de rotation, le fichier `.db` peut croître de manière non contrôlée avant même la synchronisation.
- **Migrations Room futures** : Toute modification future des entités Room demandera une stratégie explicite de migration pour prévenir la perte des historiques non synchronisés.
