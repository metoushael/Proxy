# ProxyShare

Application Android qui partage la connexion (VPN compris, selon l’appareil) avec les appareils du hotspot, via un proxy HTTP/HTTPS sur le port 8080.

## Utilisation
1. Activez le VPN puis le hotspot.
2. Démarrez le partage.
3. Sur l’autre appareil, réglez un proxy manuel avec l’adresse et le port affichés.

Le mot de passe (authentification Basic) n’est pas chiffré sur le réseau local : protégez aussi le hotspot.

## Structure
- `ui` : écran principal
- `service` : service de premier plan
- `proxy` : serveur proxy (Java pur)
- `util` : adresse IP et identifiants

## Compilation
JDK 17, Gradle 9.9.4, Android Gradle Plugin 9.5.3, SDK 37. Android 6.0 ou plus.
