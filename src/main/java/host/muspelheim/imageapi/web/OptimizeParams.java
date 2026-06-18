package host.muspelheim.imageapi.web;

import host.muspelheim.imageapi.config.AppProperties;
import host.muspelheim.imageapi.error.ApiException;
import host.muspelheim.imageapi.image.Fit;
import host.muspelheim.imageapi.image.Format;

/** Validated, normalized request parameters. */
public record OptimizeParams(Integer width, Integer height, Format format, int quality, Fit fit) {

    public static OptimizeParams of(Integer width, Integer height, String format,
                                    Integer quality, String fit, AppProperties props) {
        Format fmt = Format.from(format);
        Fit fitMode = Fit.from(fit);

        if (width != null)  checkDimension("width", width, props);
        if (height != null) checkDimension("height", height, props);

        if (fitMode == Fit.COVER && (width == null || height == null)) {
            throw ApiException.badRequest("fit=cover requires both width and height.");
        }

        int q = (quality == null) ? 80 : quality;
        if (q < 1 || q > 100) {
            throw ApiException.badRequest("quality must be between 1 and 100.");
        }

        return new OptimizeParams(width, height, fmt, q, fitMode);
    }

    private static void checkDimension(String name, int value, AppProperties props) {
        if (value < props.minDimension() || value > props.maxDimension()) {
            throw ApiException.badRequest(name + " must be between "
                    + props.minDimension() + " and " + props.maxDimension() + ".");
        }
    }
}
