#!/bin/bash
# Cree (ou change le mot de passe du) compte technique "qrbot" (role SERVICE) du programme autonome.
# Le mot de passe est demande, jamais ecrit dans un fichier ni dans la liste des processus.
#   ./creer-service.sh            (base appdb, utilisateur postgres, serveur localhost)
#   DB=appdb DBUSER=postgres DBHOST=localhost ./creer-service.sh
set -e
DB="${DB:-appdb}"; DBUSER="${DBUSER:-postgres}"; DBHOST="${DBHOST:-localhost}"

read -r -s -p "Mot de passe du compte technique qrbot (8 caracteres minimum) : " QR_PASS; echo
[ "${#QR_PASS}" -ge 8 ] || { echo "Trop court."; exit 1; }
export QR_PASS

psql -h "$DBHOST" -U "$DBUSER" -d "$DB" -v ON_ERROR_STOP=1 <<'SQL'
\getenv mdp QR_PASS
INSERT INTO utilisateur (login, mot_de_passe, nom, role)
VALUES ('qrbot', encode(sha256(convert_to(:'mdp','UTF8')),'hex'), 'Programme QR', 'SERVICE')
ON CONFLICT (login) DO UPDATE SET mot_de_passe = EXCLUDED.mot_de_passe, role = 'SERVICE';
SQL
echo "Compte qrbot (SERVICE) pret."
