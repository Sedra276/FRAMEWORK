# Squelette patient : framework.jar + message broker (RabbitMQ)

Le framework n'est plus dans les sources : le projet se compile CONTRE `lib/framework.jar`
(@Controller, @UrlMapping, @RestAPI, @Auth, @Singleton, ModelAndView, MapSession, ObjectBinder...).
Le jar fourni est celui qui contient @Singleton (framework_1.jar, renomme framework.jar) : les controleurs sans etat sont @Singleton.
Rien dans le framework, dans la persistance (Db, PatientDao) ni dans la table `patient` n'a ete modifie.

## Architecture en tiers (processus separes)

```
 Navigateur / telephone  --scan du QR-->  http://localhost/patient/{id}

 [1 PRESENTATION]  Apache + PHP        htdocs/patient/           affiche la fiche (aucune regle metier)
        | HTTP  GET /api/patients/fiche?id=12   (+ cookie de session si la personne est connectee)
        v
 [2 APPLICATION]   Tomcat + framework.jar      back-office JSP + API ; decide qui voit quoi
        |  SQL (persistance inchangee)          |  message {"type":"patient.cree","id":12}
        v                                       v
 [5 DONNEES]  PostgreSQL               [3 MESSAGERIE]  RabbitMQ : exchange "patients" -> file "qrcode"
                                                |
                                                v
                                       [4 PROGRAMME AUTONOME]  ./qr-worker.sh
                                          - verifie "ce patient existe ?" par l'API INTERNE (compte SERVICE)
                                          - fabrique le JPG : /usr/local/cdn/patient/{id}/qrcode/{id}-qrcode.jpg
```
Le programme autonome ne touche JAMAIS la base : il ne connait que le message (l'id) et l'API interne.
Le site ne fabrique plus le QR : il enregistre le patient PUIS envoie le message (`PatientService`).

## Regles du QR code (fixes, `src/worker/java/app/qrcode/QrRegles.java`)
1. un patient = UN QR code, cree a la reception du message `patient.cree` ;
2. contenu : `http://localhost/patient/{id}` ; fichier : `/usr/local/cdn/patient/{id}/qrcode/{id}-qrcode.jpg` ;
3. un QR existant n'est JAMAIS recree ni modifie ;
4. rattrapage au demarrage du programme : les patients sans QR (message rate, programme arrete) sont completes.
Reglages : `QR_BASE_URL` (defaut `http://localhost`, `auto` = IP du wifi), `QR_CHEMIN`, `QR_INTERFACE`, `CDN_DIR`.

## Securite
| Element | Protection |
|---|---|
| API interne `/api/interne/...` | role `SERVICE` seulement (compte `qrbot`) ; ne rend que des id et "existe oui/non" ; ce compte n'ouvre aucune autre page |
| API `/api/patients` (tout) | role `MEDECIN` |
| API `/api/patients/fiche?id=` (page PHP) | publique, mais ne rend que ce que l'appelant a le droit de voir (public : etat civil ; medecin / patient lui-meme : tout) |
| Messages du broker | ne contiennent que l'id ; le programme verifie l'existence avant d'agir (un faux message ne cree rien) |
| RabbitMQ | utilisateur dedie `patients`, droits limites a l'exchange `patients` et la file `qrcode`, pas de compte `guest`, mot de passe obligatoire (aucune valeur par defaut) |
| Compte `qrbot` | pas livre dans schema.sql : cree par `./creer-service.sh` (mot de passe demande, jamais ecrit dans un fichier) |
Roles : ADMIN, USER (modules de demonstration), MEDECIN, PATIENT, SERVICE. Visiteur non connecte = PUBLIC.
Comptes de demonstration : `medecin/medecin123`, `patient1/patient123` (fiche 1), `admin/admin123`, `user/user123` -> a changer hors demo.

## Mise en route
1. **Dossier des QR** : `sudo mkdir -p /usr/local/cdn && sudo chown -R $USER:$USER /usr/local/cdn`
   (le programme y ecrit ; Tomcat n'a besoin que de le lire : `chmod -R a+rX /usr/local/cdn`)
2. **Jars** dans `lib/` : voir `lib/LISEZMOI.txt` (framework.jar + gson + postgresql + amqp-client + slf4j-api ; ZXing pour le programme).
3. **RabbitMQ** :
   ```
   sudo apt install rabbitmq-server
   sudo rabbitmqctl add_user patients 'UN_BON_MOT_DE_PASSE'
   sudo rabbitmqctl set_permissions -p / patients '^(patients|qrcode)$' '^(patients|qrcode)$' '^(patients|qrcode)$'
   sudo rabbitmqctl delete_user guest
   ```
4. **Base** : `psql -d appdb -f sql/schema.sql` (recree les tables), puis `./creer-service.sh` (compte `qrbot`).
5. **Site** : mettre le mot de passe RabbitMQ dans `src/main/xml/web.xml` (`broker-password`), puis `./deploy.sh`
   (backend : http://localhost:8080/app).
6. **Page PHP** : copier `htdocs/patient/` dans le `htdocs` d'Apache.
7. **Programme autonome** : `./qr-worker.sh` (demande le mot de passe de `qrbot` et celui de RabbitMQ ; ou variables
   `QR_SERVICE_PASSWORD` et `RABBITMQ_PASSWORD`). Autres : `QR_API_URL` (defaut `http://localhost:8080/app`), `RABBITMQ_HOST`...
8. Creer un patient (menu Patients) : le message part, le QR apparait sur sa fiche en 1 ou 2 secondes ;
   ouvrir `http://localhost/patient/{id}`.

## Comportements verifies
- patient cree -> message -> QR cree ; message pour un patient inconnu ou illisible -> ignore, aucun QR ;
- RabbitMQ arrete pendant la creation : le patient est quand meme enregistre, un avertissement s'affiche, le QR est cree au prochain demarrage du programme ;
- programme eteint : le message attend dans la file (persistante) et est traite au redemarrage ;
- site arrete : le message est remis dans la file et retente toutes les 5 s.

## Limites connues
- framework.jar n'a pas de variables de chemin (/patient/{id}) : l'id passe en `?id=` cote Java ; l'URL propre `/patient/12` est faite par la page PHP (.htaccess).
- les controleurs @Singleton sont partages entre tous les utilisateurs : aucun champ propre a un utilisateur dedans (les services utilises sont sans etat).
- un message qui echoue toujours (ex. droits du dossier) est retente sans fin et bloque la file derriere lui : corriger la cause.
- un seul programme autonome a la fois est prevu (plusieurs marcheraient : RabbitMQ repartit les messages).
- le mot de passe RabbitMQ est dans web.xml : pour la production, le mettre dans l'environnement de Tomcat (`RABBITMQ_PASSWORD`).
