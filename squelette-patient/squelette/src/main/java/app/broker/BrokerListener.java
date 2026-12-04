package app.broker;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

/** Ferme proprement la connexion RabbitMQ quand l'application s'arrete (declare dans web.xml). */
public class BrokerListener implements ServletContextListener {

    @Override
    public void contextDestroyed(ServletContextEvent evenement) {
        PatientEvenements.fermer();
    }
}
