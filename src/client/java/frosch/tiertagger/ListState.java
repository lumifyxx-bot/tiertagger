package frosch.tiertagger;

/** Ladezustand einer Tierliste; wird von Hintergrund-Threads gesetzt und vom Fenster gelesen. */
public final class ListState {
    public enum Status { LOADING, READY, NOT_FOUND, ERROR }

    private volatile Status status = Status.LOADING;
    private volatile ListData data;
    private volatile String message = "";

    public Status status() {
        return status;
    }

    public ListData data() {
        return data;
    }

    public String message() {
        return message;
    }

    void ready(ListData d) {
        data = d;
        status = Status.READY;
    }

    void notFound() {
        status = Status.NOT_FOUND;
    }

    void fail(String msg) {
        message = msg;
        status = Status.ERROR;
    }
}
