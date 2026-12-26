package android.net;

public class Uri {
    private final String scheme;
    private final String part;

    private Uri(String scheme, String part) {
        this.scheme = scheme;
        this.part = part;
    }

    public static Uri fromParts(String scheme, String part, String fragment) {
        return new Uri(scheme, part);
    }

    public static Uri parse(String uri) {
        int colon = uri.indexOf(':');
        return new Uri(uri.substring(0, colon), uri.substring(colon + 1));
    }

    public String getSchemeSpecificPart() {
        return part;
    }

    @Override
    public String toString() {
        return scheme + ":" + part;
    }
}
