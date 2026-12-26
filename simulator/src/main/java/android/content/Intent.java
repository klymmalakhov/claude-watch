package android.content;

import java.util.HashMap;
import java.util.Map;

public class Intent {
    final Class<?> component;
    private final Map<String, Object> extras = new HashMap<>();
    private String action;

    public Intent(Context context, Class<?> component) {
        this.component = component;
    }

    public Intent setAction(String action) {
        this.action = action;
        return this;
    }

    public String getAction() {
        return action;
    }

    public Intent putExtra(String name, int value) {
        extras.put(name, value);
        return this;
    }

    public int getIntExtra(String name, int fallback) {
        Object v = extras.get(name);
        return v == null ? fallback : (Integer) v;
    }
}
