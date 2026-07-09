# ADR 0002 : Choix du FusedLocationProviderClient

## 1. Contexte

Le projet nécessite la collecte en arrière-plan et de manière continue (haute fréquence : 5 secondes) des coordonnées GPS de l'utilisateur afin de simuler le comportement d'un bracelet connecté.
Il fallait déterminer quelle API Android native utiliser pour la récupération de ces données.

## 2. Alternatives considérées

*   **LocationManager (Framework Android classique)** : C'est l'API de base du système Android. Elle permet d'écouter manuellement le provider GPS ou Network.
*   **FusedLocationProviderClient (Google Play Services)** : API fournie par Google qui fusionne intelligemment les différents signaux (GPS, Wi-Fi, réseaux cellulaires, capteurs).

## 3. Justification de la décision

Nous avons choisi **FusedLocationProviderClient** pour les raisons suivantes :

1.  **Optimisation de la batterie** : L'algorithme de Google Play Services gère automatiquement les bascules entre les fournisseurs en fonction de la priorité demandée, ce qui limite considérably la consommation énergétique comparé à l'utilisation brute de la puce GPS via `LocationManager`.
2.  **Facilité d'utilisation (Nouvelle API)** : L'utilisation de `LocationRequest.Builder` permet de configurer très facilement la fréquence (`setIntervalMillis`), la priorité (`PRIORITY_HIGH_ACCURACY`), et la distance minimale (`setMinUpdateDistanceMeters`) sans réinventer la roue.
3.  **Fiabilité** : En intérieur comme en extérieur, l'API croise les données (Bluetooth, Wi-Fi) pour assurer un positionnement plus stable, ce qui est crucial pour un POC voulant tester la viabilité du suivi continu.

## 4. Conséquences

*   **Dépendance à Google Play Services** : L'application ne fonctionnera pas sur des appareils dénués des services Google (par ex. certains appareils Huawei récents ou des ROMs customs sans GApps), ce qui est un compromis acceptable pour ce PoC.
*   **Permissions dynamiques nécessaires** : Cette API exige l'obtention explicite des permissions `ACCESS_FINE_LOCATION` et `ACCESS_BACKGROUND_LOCATION`, implémentées temporairement dans `MainActivity` pour valider le moteur natif.
