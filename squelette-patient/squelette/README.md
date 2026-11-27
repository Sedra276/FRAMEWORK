# Squelette d'application web sur le mini framework mg.itu

Le framework (`src/main/java/mg/itu`) est celui de ton zip, avec **une seule extension** : les variables de chemin `/patient/{id}` (nouveau fichier `util/PathMatcher.java` + 3 petits changements dans `FrontControllerServlet`). Tout le reste est inchangé.
L'application est dans `src/main/java/app` : un login + un module exemple (CRUD complet) à dupliquer.

## Projet patients + QR code
```
Scan / ouverture du QR  ->  http://localhost/patient/{id}   (Apache, dossier htdocs/patient/)
                                          |  GET /api/patients/{id}  (+ cookie de session si connecte)
                                          v
                                      backend Java (mini framework)  http://localhost:8080/app   (deploy.sh)
                                          -> "public" (etat civil) ou "complet" (+ telephone, adresse) selon QUI appelle

./qrcode.sh <login> <mdp>  -> programme autonome (rattrapage) : login medecin -> GET /api/patients (PatientController.getAll)
                              -> cree le QR des patients qui n'en ont pas -> /usr/local/cdn/patient/{id}/qrcode/{id}-qrcode.jpg
                              -> le QR contient http://localhost/patient/{id} (option : QR_BASE_URL=auto = IP du reseau, pour un telephone)
```
Les droits (qui voit quoi) sont decides UNE seule fois, dans le backend Java (`PatientService.peutVoirDossier`) ;
la page PHP affiche simplement ce que l'API lui renvoie.

| Qui | Peut faire |
|---|---|
| PUBLIC (non connecte, scan du QR) | voir l'etat civil sur `/patient/{id}` (pas le telephone ni l'adresse) |
| PATIENT | voir sa propre fiche complete (PHP et Java) + son QR code |
| MEDECIN | liste, creation (avec compte patient optionnel), modification, suppression, API `/api/patients` |
| ADMIN / USER | modules de demonstration (Exemple, Outils) seulement ; ADMIN seul pour Exemple |

Comptes de depart : `medecin/medecin123`, `patient1/patient123` (fiche n°1), `admin/admin123`, `user/user123`.

Regles du QR code (fixes, definies dans `util/QrRegles.java`) :
1. chaque patient recoit son QR code **automatiquement a sa creation** (`PatientService.enregistrer`) ;
2. contenu : `http://localhost/patient/{id}` ; fichier : `/usr/local/cdn/patient/{id}/qrcode/{id}-qrcode.jpg` ;
3. un QR existant n'est **jamais** recree ni modifie (modifier un patient ne change pas son QR) ;
4. `./qrcode.sh` ne sert qu'a rattraper les patients sans QR (il ne touche pas aux autres).

Mise en route :
1. dossier des QR (une seule fois, `/usr/local` appartient a root) :
   `sudo mkdir -p /usr/local/cdn && sudo chown -R $USER:$USER /usr/local/cdn`
   (si Tomcat tourne avec un autre utilisateur, voir `ps -o user= -C java`, et faire `sudo chmod -R a+rwX /usr/local/cdn`)
2. mettre `gson`, `postgresql`, `core-*.jar` et `javase-*.jar` (ZXing) dans `lib/`
3. `psql -d appdb -f sql/schema.sql`  (recree les tables)
4. `./deploy.sh`  (backend Java : http://localhost:8080/app)
5. copier le dossier `htdocs/patient/` dans le `htdocs` d'Apache (XAMPP : `/opt/lampp/htdocs/patient`) ; si le backend n'est pas sur `http://localhost:8080/app`, changer `config.php`
6. creer un patient dans le backend (menu Patients) : son QR apparait sur sa fiche ; ouvrir `http://localhost/patient/{id}` dans un autre navigateur
   (pour les patients deja existants : `./qrcode.sh medecin medecin123`)
   Variables : `QR_BASE_URL` defaut `http://localhost` (`auto` = IP du reseau, ou `http://192.168.1.20`), `QR_CHEMIN` defaut `/patient`, `CDN_DIR` defaut `/usr/local/cdn`, `QR_API_URL` defaut `http://localhost:8080/app`

Dossier `htdocs/patient/` (meme esprit MVC) : `index.php` (routeur) -> `src/PatientController.php` -> `src/BackendClient.php` (acces au backend) -> `views/*.php`.

## Structure
```
squelette/
├── deploy.sh                 compile (javac -parameters) + déploie dans /opt/tomcat
├── lib/                      gson, postgresql (servlet-api vient de Tomcat)
├── sql/schema.sql            utilisateur (login) + exemple
└── src/main/
    ├── java/
    │   ├── mg/itu/           FRAMEWORK (ne pas toucher)
    │   └── app/
    │       ├── controller/   Home, Auth, Dashboard, Exemple, Api, Outils, CompteurSingleton
    │       ├── service/      AuthService, ExempleService   (règles métier)
    │       ├── dao/          UtilisateurDao, ExempleDao    (SQL seulement)
    │       ├── model/        Utilisateur, Exemple
    │       └── util/         Db, Html, Vues, Roles, Securite, MetierException
    ├── webapp/css/style.css
    ├── webapp/WEB-INF/views/ login, dashboard, redirect, includes/, exemple/, outils/
    └── xml/web.xml           base-package, view-prefix, clés de session, upload, base de données
```

## Ajouter un module (ex: Produit) = dupliquer "Exemple"
1. `sql/schema.sql` : copier la table `exemple`, renommer, changer les colonnes.
2. `model/Produit` : un attribut + getter/setter par colonne (dates en `String`).
3. `dao/ProduitDao` : requêtes SQL (garder le motif `SELECT` + `map`).
4. `service/ProduitService` : `valider(...)` + `enregistrer`, `supprimer`.
5. `controller/ProduitController` : changer le nom, les URLs (`/produit/...`) et les vues.
6. `views/produit/liste.jsp` et `form.jsp` : changer les champs.
7. `includes/header.jsp` : ajouter le lien du menu.
Rien à modifier dans le framework ni dans `web.xml`.

## Ce que tu changes pour un nouveau projet
| Où | Quoi |
|---|---|
| `web.xml` | `base-package` (si tu renommes `app`), `db-url`, `db-user`, `db-password`, `upload-path` |
| `deploy.sh` | `APP=app` (nom du dossier dans webapps) |
| `util/Roles.java` | tes rôles |
| `sql/schema.sql` | tes tables + comptes de départ |

## Chemin d'une requête
Formulaire -> FrontControllerServlet -> Controller (mince) -> Service (règles) -> Dao (SQL)
-> `ModelAndView("dossier/page")` -> `WEB-INF/views/dossier/page.jsp`

## Où voir chaque sprint
| Sprint | Où |
|---|---|
| @Controller, @UrlMapping, GET/POST | tous les contrôleurs (`/login` en GET et en POST) |
| ModelAndView + JSP | toutes les pages, `view-prefix`/`view-suffix` dans web.xml |
| 6 @RestAPI | `ApiController` |
| 7/8 binding objet | `ExempleController.enregistrer(Exemple exemple, ...)` : champs `exemple.nom` |
| 8 upload MapFile + config | champ `fichier`, `upload-path` lu par `FrameworkConfig` |
| 9 MapSession | `AuthController`, `/outils/session` (2 navigateurs) |
| 10 / 10 bis @Auth | classe ou méthode, `@Auth(roles = {...})`, clés lues dans web.xml |
| 12 variables de chemin | `PatientController.fiche` : `@UrlMapping(url = "/patient/{id}")` + `int id` |
| 11 @Singleton | contrôleurs CRUD, démo `/outils/compteur-singleton` vs `/outils/compteur-requete` |

## Règles d'or (déduites du code du framework)
- `javac -parameters` obligatoire (sinon `arg0`, `arg1`...) : `deploy.sh` le fait.
- Classes de l'app dans `WEB-INF/classes` (le scan lit un dossier, pas un jar).
- URL **exacte** : pas de `/produit/{id}` -> `?id=3`. Seuls GET et POST existent (suppression = POST).
- **Pas de Date dans le binding** : dates en `String` "AAAA-MM-JJ", le SQL fait `?::date`.
- Paramètre absent : `int` = 0, `String`/objet/`MapFile` = null.
- Redirection après un POST réussi : `Vues.redirect(...)` (le framework n'en a pas).
- Contrôleur normal = nouvelle instance par requête ; `@Singleton` = une instance partagée (pas d'état utilisateur : utiliser MapSession).
- Constructeur sans argument obligatoire ; services et DAO créés avec `new`.
- `@RestAPI` : JSON, et 401 (pas de redirection) si non connecté.
- Les JSP affichent seulement ; toujours `Html.e(...)` pour du texte saisi.

Comptes : `admin/admin123`, `user/user123`. Tomcat 10+ requis (jakarta.servlet).
