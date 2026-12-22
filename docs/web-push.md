# Notifications Web Push de SPMobile

## Installation

SPMobile utilise les API Web Push et VAPID. Le relais est choisi par le navigateur. Chrome peut fournir une adresse Google sans exiger de projet Firebase. Les relais HTTPS autorisés sont web.push.apple.com, fcm.googleapis.com et updates.push.services.mozilla.com. Autoriser les sorties nécessaires depuis le serveur.

Dans mobileSettings.properties, adapter les deux paramètres à l’instance.

```properties
push.notification.enabled=true
push.notification.contact=
```

Le réglage est désactivé par défaut. Le contact VAPID est facultatif. Déployer la configuration mobile, la migration 003 et le WAR ensemble. La migration crée st_webpush_subscription et conserve les jetons Firebase historiques sans les utiliser. Un jeton Firebase ne permet pas de reconstruire un abonnement Web Push.

Au démarrage, le serveur activé crée et conserve sa clé privée dans `$SILVERPEAS_DATA_HOME/spmobile/vapid.pk8`. Pour migrer une instance existante, déplacer avant le redémarrage la clé de `$JBOSS_HOME/standalone/configuration/spmobile/` vers ce répertoire sans écraser de clé existante. Le répertoire de données doit autoriser la génération du fichier avec droits POSIX 0600. Sur un autre système, provisionner sous le même nom une clé EC P-256 PKCS#8 DER avec les ACL appropriées. Sauvegarder cette clé, la partager entre les nœuds de la même instance et la conserver aux mises à jour. Ne jamais la placer dans mobileSettings.properties ou dans le WAR. Un changement de clé ou d’origine implique une nouvelle inscription.

Web Push utilise Bouncy Castle. Si un autre déploiement enregistre déjà le fournisseur BC dans WildFly, les deux applications doivent utiliser le même module. Sur features-mobiles, le prototype sp-push utilise le module du serveur. Le manifeste du WAR Silverpeas assemblé comporte donc `Dependencies: org.bouncycastle.bcprov`. Vérifier cet attribut après reconstruction complète de la distribution. Le manifeste du composant mobile seul ne pilote pas le déploiement final.

## Utilisation

Ouvrir SPMobile sur une origine HTTPS approuvée. À partir d’iOS 16.4, installer SPMobile sur l’écran d’accueil et lancer son icône. Se connecter puis choisir **Configuration → Notifications → Activer les notifications**. L’autorisation nécessite une action utilisateur. Chaque installation de SPMobile doit être inscrite, même si le prototype indépendant SP Push fonctionnait déjà.

Le bouton de test envoie un push à l’abonnement courant uniquement. Une réponse positive indique l’acceptation par le relais. Vérifier la notification système sur le téléphone. À la déconnexion, SPMobile demande le retrait côté serveur et se désabonne dans le navigateur. En cas de coupure, un enregistrement obsolète peut subsister et sera retiré sur un retour 404 ou 410 du relais.

## Recette

1. Vérifier l’activation et le test immédiat en français et anglais. Refuser les notifications sur un second navigateur et vérifier les indications.
2. Depuis un autre compte, déclencher une notification interne Silvermail. Vérifier une seule notification par appareil actif, y compris application fermée. Le texte de la notification reste générique sur l’écran verrouillé.
3. Vérifier que le clic marque le message comme lu et ouvre le permalien local ou la boîte de réception. Essayer aussi après expiration de session.
4. Sur iOS, comparer la pastille au nombre de non-lus après réception, lecture, suppression et retour au premier plan. Android contrôle son propre badge.
5. Avec deux appareils, désactiver le premier puis vérifier la réception sur le second. Refaire le test après déconnexion et changement de compte.

Tests locaux : `mvn test` pour la préparation VAPID et le stockage H2, `node --test tests/web-push.test.js` pour les parcours navigateur simulés.

## Exploitation

Au démarrage, SPMobile utilise en priorité `push.notification.contact` (par exemple `mailto:admin@example.org` ou une URL HTTPS). Une surcharge invalide empêche l’initialisation. Si la propriété est absente ou vide, SPMobile utilise l’adresse e-mail de l’administrateur principal de Silverpeas, puis à défaut l’URL HTTPS de son domaine. Sans valeur exploitable, le jeton VAPID ne contient pas de champ `sub`.

Le contact est communiqué aux relais push, jamais dans les paramètres envoyés au navigateur. Pour éviter de communiquer une adresse personnelle, configurer une adresse fonctionnelle. Une modification nécessite un redémarrage, sans changement de clé ni réabonnement.

Les installations neuves en version 003 créent les tables des statistiques de connexion et des abonnements. Lors d’une mise à niveau depuis 002, vérifier que `sc_spmobil_loginevents` existe déjà. Si elle manque, appliquer le script `up001/update_table.sql` adapté au moteur avant la migration 003.

Au lancement et au retour au premier plan, SPMobile vérifie l’abonnement du navigateur. Un abonnement renouvelé est synchronisé pour le même compte. Si l’abonnement a disparu, si la clé a changé ou si un autre compte se connecte, utiliser de nouveau **Activer les notifications**. La limite est de 20 abonnements par utilisateur.

Les erreurs réseau et les réponses 429 ou 5xx donnent lieu à deux nouvelles tentatives au maximum, après au moins une puis deux minutes. Le serveur respecte `Retry-After` en secondes ou en date HTTP et abandonne si l’attente atteint une heure. Ces tâches en mémoire sont perdues au redémarrage. Un test manuel ne déclenche aucune nouvelle tentative. Les réponses 404 et 410 retirent uniquement l’abonnement concerné.
