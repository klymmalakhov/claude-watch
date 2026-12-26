package android.content;

import java.util.HashMap;
import java.util.Map;

public class ContentValues {
    private final Map<String, String> values = new HashMap<>();

    public void put(String key, String value) {
        values.put(key, value);
    }

    public String getAsString(String key) {
        return values.get(key);
    }
}
