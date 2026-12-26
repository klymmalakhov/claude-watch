package android.os;

import java.util.HashMap;
import java.util.Map;

public class Bundle {
    private final Map<String, Object> values = new HashMap<>();

    public Bundle() {}

    public Bundle(Bundle other) {
        values.putAll(other.values);
    }

    public void putInt(String key, int value) {
        values.put(key, value);
    }

    public void putBoolean(String key, boolean value) {
        values.put(key, value);
    }

    public void putBundle(String key, Bundle value) {
        values.put(key, value);
    }

    public int getInt(String key, int fallback) {
        Object v = values.get(key);
        return v == null ? fallback : (Integer) v;
    }

    public boolean getBoolean(String key, boolean fallback) {
        Object v = values.get(key);
        return v == null ? fallback : (Boolean) v;
    }

    public Bundle getBundle(String key) {
        return (Bundle) values.get(key);
    }

    public boolean containsKey(String key) {
        return values.containsKey(key);
    }
}
