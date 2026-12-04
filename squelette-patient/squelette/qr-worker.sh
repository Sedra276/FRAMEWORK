#!/bin/bash
# Programme autonome des QR codes : ecoute RabbitMQ et fabrique le QR de chaque patient cree.
#   ./qr-worker.sh                (demande les mots de passe s'ils ne sont pas dans l'environnement)
#   QR_SERVICE_PASSWORD=... RABBITMQ_PASSWORD=... ./qr-worker.sh
# Autres reglages : QR_API_URL, QR_BASE_URL, CDN_DIR, RABBITMQ_HOST ... (voir README)
set -e
cd "$(dirname "$0")"

for j in framework gson amqp-client slf4j-api core javase; do
    ls lib/$j*.jar >/dev/null 2>&1 || { echo "ERREUR : lib/$j*.jar manquant (voir lib/LISEZMOI.txt)"; exit 1; }
done

if [ -z "$QR_SERVICE_PASSWORD" ]; then read -r -s -p "Mot de passe du compte technique (qrbot) : " QR_SERVICE_PASSWORD; echo; fi
if [ -z "$RABBITMQ_PASSWORD" ];   then read -r -s -p "Mot de passe RabbitMQ (utilisateur patients) : " RABBITMQ_PASSWORD; echo; fi
export QR_SERVICE_PASSWORD RABBITMQ_PASSWORD

rm -rf build/worker
mkdir -p build/worker

javac -encoding UTF-8 -cp "lib/*" -d build/worker \
    src/main/java/app/util/Cdn.java \
    src/main/java/app/broker/Canaux.java \
    src/main/java/app/broker/EvenementPatient.java \
    src/main/java/app/broker/BrokerConfig.java \
    src/worker/java/app/qrcode/*.java

exec java -cp "build/worker:lib/*" app.qrcode.QrWorker
