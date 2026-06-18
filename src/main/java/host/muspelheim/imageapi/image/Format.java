package host.muspelheim.imageapi.image;

import host.muspelheim.imageapi.error.ApiException;

/** Output formats we support, with the libvips save options for each. */
public enum Format {
    WEBP("webp", "image/webp"),
    AVIF("avif", "image/avif"),
    JPEG("jpg",  "image/jpeg"),
    PNG("png",   "image/png");

    private final String extension;
    private final String contentType;

    Format(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String extension()   { return extension; }
    public String contentType() { return contentType; }

    /** Appended to the libvips target filename, e.g. ".webp[Q=80,strip]". */
    public String saveOptions(int quality) {
        return switch (this) {
            case WEBP -> "[Q=" + quality + ",strip]";
            case AVIF -> "[Q=" + quality + ",strip]";
            case JPEG -> "[Q=" + quality + ",strip,optimize_coding]";
            case PNG  -> "[strip,compression=9]"; // PNG is lossless; quality is ignored
        };
    }

    public static Format from(String raw) {
        if (raw == null || raw.isBlank()) return WEBP; // sensible default
        return switch (raw.trim().toLowerCase()) {
            case "webp"        -> WEBP;
            case "avif"        -> AVIF;
            case "jpg", "jpeg" -> JPEG;
            case "png"         -> PNG;
            default -> throw ApiException.badRequest(
                    "Unsupported format '" + raw + "'. Use webp, avif, jpeg, or png.");
        };
    }
}
