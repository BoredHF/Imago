package host.muspelheim.imageapi.web;

import host.muspelheim.imageapi.config.AppProperties;
import host.muspelheim.imageapi.error.ApiException;
import host.muspelheim.imageapi.image.ImageService;
import host.muspelheim.imageapi.image.ProcessedImage;
import host.muspelheim.imageapi.url.UrlFetcher;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/v1")
public class OptimizeController {

    private final ImageService imageService;
    private final UrlFetcher urlFetcher;
    private final AppProperties props;

    public OptimizeController(ImageService imageService, UrlFetcher urlFetcher, AppProperties props) {
        this.imageService = imageService;
        this.urlFetcher = urlFetcher;
        this.props = props;
    }

    /** Upload an image as multipart form-data under the "file" field. */
    @PostMapping(value = "/optimize", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> optimizeUpload(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(required = false) Integer width,
            @RequestParam(required = false) Integer height,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) Integer quality,
            @RequestParam(required = false) String fit) {

        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("No file provided under the 'file' field.");
        }
        byte[] input;
        try {
            input = file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("Could not read uploaded file.");
        }

        OptimizeParams params = OptimizeParams.of(width, height, format, quality, fit, props);
        return respond(imageService.optimize(input, params));
    }

    /** Or point at a public image URL: GET /v1/optimize?url=https://...&width=800 */
    @GetMapping("/optimize")
    public ResponseEntity<byte[]> optimizeUrl(
            @RequestParam String url,
            @RequestParam(required = false) Integer width,
            @RequestParam(required = false) Integer height,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) Integer quality,
            @RequestParam(required = false) String fit) {

        OptimizeParams params = OptimizeParams.of(width, height, format, quality, fit, props);
        byte[] input = urlFetcher.fetch(url);
        return respond(imageService.optimize(input, params));
    }

    private ResponseEntity<byte[]> respond(ProcessedImage image) {
        return ResponseEntity.ok()
                .header("Content-Type", image.contentType())
                .header("Cache-Control", "public, max-age=31536000, immutable")
                .body(image.data());
    }
}
