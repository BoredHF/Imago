package host.muspelheim.imageapi.apikey;

import java.util.concurrent.atomic.AtomicLong;

/** One API key plus its plan and a running usage counter. */
public class ApiKeyRecord {

    private final String key;
    private final String plan;
    private final long monthlyLimit;   // <= 0 means unlimited
    private final AtomicLong used = new AtomicLong(0);

    public ApiKeyRecord(String key, String plan, long monthlyLimit) {
        this.key = key;
        this.plan = plan;
        this.monthlyLimit = monthlyLimit;
    }

    public String key()        { return key; }
    public String plan()       { return plan; }
    public long monthlyLimit() { return monthlyLimit; }
    public long used()         { return used.get(); }

    /** Increments usage; returns false if that would exceed the monthly limit. */
    public boolean tryConsume() {
        if (monthlyLimit <= 0) {
            used.incrementAndGet();
            return true;
        }
        long now = used.incrementAndGet();
        if (now > monthlyLimit) {
            used.decrementAndGet();
            return false;
        }
        return true;
    }

    public void resetUsage() {
        used.set(0);
    }
}
