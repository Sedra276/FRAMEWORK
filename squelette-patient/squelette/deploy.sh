#!/bin/bash
# Compile l'application CONTRE lib/framework.jar (le framework n'est plus dans les sources),
# construit le WAR eclate et le deploie dans Tomcat.
#   ./deploy.sh              -> deploie dans /opt/tomcat
#   TOMCAT=/autre ./deploy.sh
#   APP=ROOT ./deploy.sh    -> site a la racine (http://localhost:8080/ sans /app)
set -e
cd "$(dirname "$0")"

TOMCAT="${TOMCAT:-/opt/tomcat}"
APP="${APP:-app}"
OUT="build/$APP"

[ -d "$TOMCAT/lib" ] || { echo "Tomcat introuvable : $TOMCAT"; exit 1; }

# le framework utilise jakarta.servlet.* -> Tomcat 10 ou plus
if ! unzip -l "$TOMCAT"/lib/servlet-api.jar 2>/dev/null | grep -q "jakarta/servlet"; then
    echo "ERREUR : Tomcat 10+ requis (jakarta.servlet). Version trouvee incompatible."
    exit 1
fi

for j in framework gson postgresql amqp-client slf4j-api; do
    ls lib/$j*.jar >/dev/null 2>&1 || { echo "ERREUR : lib/$j*.jar manquant (voir lib/LISEZMOI.txt)"; exit 1; }
done

rm -rf build
mkdir -p "$OUT/WEB-INF/classes" "$OUT/WEB-INF/lib"

echo ">> Compilation (javac -parameters : indispensable pour le binding par nom)"
find src/main/java -name '*.java' > build/sources.txt
javac -parameters -encoding UTF-8 -cp "lib/*:$TOMCAT/lib/*" -d "$OUT/WEB-INF/classes" @build/sources.txt

echo ">> Assemblage"
cp -r src/main/webapp/. "$OUT/"
cp src/main/xml/web.xml "$OUT/WEB-INF/web.xml"
# dans le WAR : framework, gson, driver PostgreSQL, client RabbitMQ (ZXing reste cote programme autonome)
cp lib/framework*.jar lib/gson*.jar lib/postgresql*.jar lib/amqp-client*.jar lib/slf4j-api*.jar "$OUT/WEB-INF/lib/"

echo ">> Deploiement dans $TOMCAT/webapps/$APP"
"$TOMCAT/bin/shutdown.sh" >/dev/null 2>&1 || true
sleep 2

# on garde les photos deja envoyees
UP="$TOMCAT/webapps/$APP/uploads"
TMP="$(mktemp -d)"
[ -d "$UP" ] && cp -r "$UP/." "$TMP/"

rm -rf "$TOMCAT/webapps/$APP" "$TOMCAT/work/Catalina/localhost/$APP"
mkdir -p "$TOMCAT/webapps/$APP"
cp -r "$OUT/." "$TOMCAT/webapps/$APP/"
mkdir -p "$UP"
cp -r "$TMP/." "$UP/" 2>/dev/null || true
rm -rf "$TMP"

"$TOMCAT/bin/startup.sh"
if [ "$APP" = "ROOT" ]; then echo ">> Termine : http://localhost:8080/"; else echo ">> Termine : http://localhost:8080/$APP/"; fi
