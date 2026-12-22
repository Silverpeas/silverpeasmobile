# Consultation hors connexion dans SPMobile

## Utilisation

Se connecter en HTTPS avec le maintien de session activé et le cache autorisé (`maintain.session=true`, `nocache=false`). Laisser le temps au navigateur de terminer l’installation du service worker. À la première ouverture après mise à jour, les anciennes copies communes sont supprimées. Consulter à nouveau en ligne les contenus souhaités.

Le titre d’une publication sur l’accueil ne suffit pas pour lire son contenu sans réseau. Ouvrir la publication en ligne au moins une fois. Le message « Hors connexion · Copie du … » indique la date d’enregistrement de la réponse locale, qui peut différer de la dernière modification du contenu sur le serveur.

Pour une lecture absente du cache, utiliser « Réessayer » ou rétablir le réseau en laissant le message ouvert. La dernière lecture proposée est relancée une fois. Fermer le message ou changer de page annule la reprise. Aucune contribution n’est mise en attente.

## Stockage et limites

- Le service worker conserve les fichiers statiques et une page de démarrage préparée sans jeton, identifiant de session ni champs de connexion issus des cookies. Les paramètres de navigation restent dans la barre d’adresse. Les ressources d’un ancien déploiement sont remplacées à l’activation du nouveau worker.
- Le navigateur stocke les lectures autorisées dans un cache distinct par domaine, utilisateur et génération de connexion. Il conserve les URL exactes des requêtes métier. Les fichiers téléchargés sont conservés dans la mesure du possible pour les réponses complètes. Les images intégrées, lecteurs externes, URL temporaires et fichiers partiels ne sont pas garantis hors connexion.
- Les erreurs réseau donnent accès à la dernière copie locale disponible. Un refus HTTP ne déclenche pas ce repli. La révocation des droits ne peut pas être détectée sans connexion. La déconnexion locale purge les copies privées même en cas d’échec de la requête de déconnexion serveur. Hors réseau, elle ne peut pas invalider immédiatement une session distante.
- Le navigateur peut refuser ou supprimer le stockage. Il n’existe pas de fonction de conservation garantie, de synchronisation des modifications ni de saisie différée dans ce lot.

## Recette

1. Dans une installation vierge, se connecter, attendre le chargement complet, passer en mode avion et relancer depuis l’icône. Vérifier l’accueil et la date de copie.
2. Choisir une publication jamais ouverte. Vérifier le message et le bouton de reprise, puis remettre le réseau sans naviguer. Vérifier l’ouverture de la publication.
3. Repasser en mode avion, fermer puis rouvrir l’application. Relire le texte de la publication. Vérifier aussi une ouverture avec le paramètre de langue.
4. Se déconnecter hors ligne. Relancer et vérifier qu’aucune donnée du compte précédent n’est accessible. Tester ensuite un autre compte en ligne.
5. Contrôler séparément sur Android et iOS les PDF téléchargeables, l’interruption d’un téléchargement, la saturation du stockage et le changement de version.

Tests automatisés avec Node 18 ou ultérieur et Maven

```sh
node --test tests/offline.test.js tests/web-push.test.js
mvn package
```
