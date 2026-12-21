# Espaces communautaires dans SPMobile — 14189

Ajouter `community` à `apps.supported` si la configuration locale surcharge cette propriété. Conserver les restrictions `spaces.allowed`, `spaces.excluded` et `apps.exclude.intances`. Déployer le WAR mobile et son JAR de configuration avec le module Communauté de Silverpeas.

L’accueil mobile de l’espace contient la présentation et la gestion de l’adhésion. L’application technique reste masquée dans la liste. La vue membre utilise la navigation mobile standard. La validation des demandes reste disponible dans le client web.

Le service `/silverpeas/services/mobile/community/{instanceId}` utilise l’identité de session. GET fournit la présentation, la charte éventuelle, l’état courant et les motifs de départ si l’utilisateur peut quitter la communauté. NONE indique l’absence d’adhésion active ou en attente. Les POST /join et /leave retournent 204. Recharger ensuite les données de l’espace. La charte est vérifiée par son URL, sans enregistrement d’une preuve d’acceptation. Le rôle et le mode de validation proviennent du serveur.

## Recette sur une instance locale isolée

Node 18 ou ultérieur. Utiliser un compte de test du domaine 0, sans rôle initial, une communauté ouverte et une communauté modérée sans charte. Le test modifie les adhésions et déclenche les notifications. Utiliser un collecteur de courriels local. La demande modérée reste en attente. Pour vérifier le premier envoi de notification, choisir un compte sans demande existante.

```bash
export SP_PORT=18000 SP_LOGIN=mobile14189
export SP_OPEN=community14189 SP_MODERATED=community14190
export SP_CHARTER=http://localhost:18000/weblib/charte-14189.html
read -rsp 'Mot de passe de recette ' SP_PASSWORD
export SP_PASSWORD
node tests/community.test.js
unset SP_PASSWORD
```

Omettre SP_CHARTER si la communauté ouverte ne demande aucune charte. Vérifier aussi sur mobile le blocage avant acceptation, le rafraîchissement après adhésion, le formulaire de départ et la persistance du statut en attente après actualisation.
