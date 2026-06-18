package host.muspelheim.imageapi.image;

import host.muspelheim.imageapi.error.ApiException;

/** How the image fills the requested box. */
public enum Fit {
    CONTAIN, // shrink to fit inside width x height, preserving aspect
    COVER;   // fill width x height exactly, cropping the overflow

    public static Fit from(String raw) {
        if (raw == null || raw.isBlank()) return CONTAIN;
        return switch (raw.trim().toLowerCase()) {
            case "contain", "fit"  -> CONTAIN;
            case "cover", "crop"   -> COVER;
            default -> throw ApiException.badRequest(
                    "Unsupported fit '" + raw + "'. Use contain or cover.");
        };
    }
}
