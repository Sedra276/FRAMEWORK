package app.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.file.Path;
import java.util.Collections;

/**
 * LES REGLES DU QR CODE PATIENT - un seul endroit, ne changent jamais :
 *
 *   1. un patient = UN QR code, cree une seule fois a la creation du patient ;
 *   2. contenu du QR  : <base>/patient/<id>        ex. http://localhost/patient/12
 *   3. fichier du QR  : /usr/local/cdn/patient/<id>/qrcode/<id>-qrcode.jpg
 *   4. un QR existant n'est JAMAIS recree ni ecrase (l'id d'un patient ne change pas,
 *      donc son QR non plus : un QR deja imprime reste valable).
 *
 * Reglages (variables d'environnement, valeurs par defaut ci-dessous) :
 *   QR_BASE_URL  http://localhost   ("auto" = IP de la machine sur le reseau)
 *   QR_CHEMIN    /patient           (nom du dossier du site PHP dans htdocs)
 *   CDN_DIR      /usr/local/cdn     (voir Cdn.java)
 */
public class QrRegles {

    private QrRegles() {
    }

    /** Ce que le QR code contient (l'adresse de la fiche du patient). */
    public static String url(int patientId) {

        return base() + chemin() + "/" + patientId;
    }

    /** Ou le JPG est range. */
    public static Path fichier(int patientId) {

        return Cdn.qrCode(patientId);
    }

    public static String base() {

        String base = sansSlashFinal(env("QR_BASE_URL", "http://localhost"));

        if (base.equals("auto")) {

            String ip = adresseReseau();

            return ip == null ? "http://localhost" : "http://" + ip;
        }

        return base;
    }

    public static String chemin() {

        String chemin = env("QR_CHEMIN", "/patient");

        if (!chemin.startsWith("/")) {
            chemin = "/" + chemin;
        }

        return sansSlashFinal(chemin);
    }

    /**
     * Adresse IPv4 de cette machine sur le reseau local (wifi ou cable).
     * Ignore localhost, docker, machines virtuelles. null si aucune.
     */
    public static String adresseReseau() {

        String autre = null;

        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {

                String nom = ni.getName();

                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()
                        || nom.startsWith("docker") || nom.startsWith("veth")
                        || nom.startsWith("br-") || nom.startsWith("virbr")
                        || nom.startsWith("tun") || nom.startsWith("tap")) {
                    continue;
                }

                for (InetAddress a : Collections.list(ni.getInetAddresses())) {

                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress() || a.isLinkLocalAddress()) {
                        continue;
                    }

                    if (a.isSiteLocalAddress()) {
                        return a.getHostAddress();      // 192.168.x.x, 10.x.x.x, 172.16-31.x.x
                    }

                    if (autre == null) {
                        autre = a.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            // interfaces illisibles : on retombe sur localhost
        }

        return autre;
    }

    private static String env(String nom, String defaut) {

        String v = System.getenv(nom);

        return v == null || v.trim().isEmpty() ? defaut : v.trim();
    }

    private static String sansSlashFinal(String s) {

        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
