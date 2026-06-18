package host.muspelheim.imageapi.image;

/** The optimized bytes plus the MIME type to return them as. */
public record ProcessedImage(byte[] data, String contentType) {}
