package android.content;

import sim.Sim;

/** All preference files share one map in {@link Sim#prefs}, so tests can look into it. */
final class SimPreferences implements SharedPreferences, SharedPreferences.Editor {
    @Override
    public String getString(String key, String fallback) {
        Object v = Sim.prefs.get(key);
        return v == null ? fallback : (String) v;
    }

    @Override
    public int getInt(String key, int fallback) {
        Object v = Sim.prefs.get(key);
        return v == null ? fallback : (Integer) v;
    }

    @Override
    public boolean getBoolean(String key, boolean fallback) {
        Object v = Sim.prefs.get(key);
        return v == null ? fallback : (Boolean) v;
    }

    @Override
    public Editor edit() {
        return this;
    }

    @Override
    public Editor putString(String key, String value) {
        if (value == null) Sim.prefs.remove(key);
        else Sim.prefs.put(key, value);
        return this;
    }

    @Override
    public Editor putInt(String key, int value) {
        Sim.prefs.put(key, value);
        return this;
    }

    @Override
    public Editor putBoolean(String key, boolean value) {
        Sim.prefs.put(key, value);
        return this;
    }

    @Override
    public Editor clear() {
        Sim.prefs.clear();
        return this;
    }

    @Override
    public void apply() {}
}
