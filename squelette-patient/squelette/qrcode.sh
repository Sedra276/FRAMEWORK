#!/bin/bash
# Programme autonome de rattrapage : cree le QR code JPG des patients qui n'en ont pas encore
# (chaque nouveau patient recoit deja le sien automatiquement a sa creation).
#   ./qrcode.sh <login> <motDePasse>          (compte MEDECIN)
#   (par defaut le QR contient http://localhost/patient/[id] ; QR_BASE_URL=auto pour l'IP du reseau, ex. pour un telephone)
set -e
cd "$(dirname "$0")"

for j in gson core javase; do
    ls lib/$j*.jar >/dev/null 2>&1 || { echo "ERREUR : lib/$j*.jar manquant (voir lib/LISEZMOI.txt)"; exit 1; }
done

rm -rf build/qrcode
mkdir -p build/qrcode

javac -encoding UTF-8 -cp "lib/*" -d build/qrcode \
    src/main/java/app/model/Patient.java \
    src/main/java/app/util/Cdn.java \
    src/main/java/app/util/QrRegles.java \
    src/main/java/app/util/QrCodeGenerateur.java \
    src/tools/java/app/qrcode/QrCodeMain.java

java -cp "build/qrcode:lib/*" app.qrcode.QrCodeMain "$@"
