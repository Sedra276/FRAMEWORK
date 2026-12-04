package app.broker;

/** Le message echange : {"type":"patient.cree","id":12,"date":"2026-12-04T10:15:30"}.
 *  Il ne contient QUE l'id : aucune donnee personnelle ne circule dans le broker. */
public class EvenementPatient {

    private String type;
    private int id;
    private String date;

    public EvenementPatient() {
    }

    public EvenementPatient(String type, int id, String date) {
        this.type = type;
        this.id = id;
        this.date = date;
    }

    public String getType() { return type; }
    public int getId() { return id; }
    public String getDate() { return date; }
}
