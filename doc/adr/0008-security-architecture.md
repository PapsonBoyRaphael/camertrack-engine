# ADR 008 : Sécurité, Intégrité et Authentification (Offline-First)

## Contexte
Le moteur de localisation (BackgroundLocationService) collecte des données sensibles (GPS, SOS) et doit les transmettre de manière sécurisée à un backend distant.
Il doit également pouvoir survivre à l'expiration de son token d'authentification sans interrompre le suivi GPS, et sans demander d'intervention à Flutter (qui peut être fermé).
Le besoin fondamental est de s'assurer que **le moteur garantit qu'aucune donnée GPS ou SOS n'est perdue lorsqu'une authentification expire. Les données restent en PENDING tant qu'une authentification valide n'a pas été obtenue.**

## Décision
Nous avons opté pour une architecture de sécurité en 3 couches, totalement transparente pour les autres composants du moteur (comme le SynchronizationEngine) :

1. **Le Stockage (TokenStore)**
   - Une interface `TokenStore` est utilisée pour masquer l'implémentation sous-jacente.
   - Nous utilisons `androidx.security:security-crypto` (`EncryptedSharedPreferences`) pour stocker l'AccessToken et le RefreshToken de manière chiffrée avec le Keystore matériel du téléphone.
   - En cas d'échec du Keystore (sur certains terminaux modifiés), un fallback en mémoire (`InMemoryTokenStore`) peut être injecté.

2. **La gestion de l'État (TokenState et Mutex)**
   - L'`AuthenticationManager` maintient l'état du token (`TokenState` : VALID, EXPIRED, MISSING, REFRESHING).
   - Les appels de rafraîchissement (`refreshToken()`) sont protégés par un **Mutex** (coroutine). Cela empêche qu'un envoi de SOS et un batch GPS déclenchent simultanément 4 ou 5 appels de rafraîchissement parallèles si le token vient d'expirer.

3. **L'Interception Réseau (OkHttp)**
   - `AuthInterceptor` : Ajoute silencieusement le header `Authorization: Bearer <token>` à toutes les requêtes (sauf celles allant vers `/auth/`).
   - `NetworkAuthenticator` : Si le serveur répond avec un `401 Unauthorized`, cet authentificateur est réveillé. Il met en pause la requête HTTP initiale, invoque `AuthenticationManager.refreshToken()`, puis **rejoue la requête originale** avec le nouveau token. Le `SynchronizationEngine` ne voit jamais l'erreur 401.

## Conséquences
- **Offline-First Respecté** : Si le refresh échoue totalement (plus de réseau, refresh token expiré), le NetworkAuthenticator abandonne. La synchronisation échoue proprement et les événements retournent à l'état `PENDING`. Ils seront rejoués lors du prochain cycle de synchronisation (grâce à `PendingSyncRepository`), garantissant zéro perte de données.
- **Découplage strict** : L'interface UI (Flutter) n'a jamais accès aux identifiants. Elle se contente d'afficher l'état de la sécurité via l'écoute de nouveaux événements (`AUTHENTICATION_REQUIRED`, `TOKEN_REFRESH_STARTED`).
- **Préparation Production** : L'utilisation exclusive de HTTPS est forcée, et l'architecture est prête à recevoir le véritable backend.
