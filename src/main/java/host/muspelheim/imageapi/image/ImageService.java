package host.muspelheim.imageapi.image;

import host.muspelheim.imageapi.config.AppProperties;
import host.muspelheim.imageapi.error.ApiException;
import host.muspelheim.imageapi.web.OptimizeParams;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * The core: hand the heavy lifting to libvips and stream the result back.
 * The Spring app stays a thin wrapper, which is what keeps this maintainable.
 */
@Service
public class ImageService {

    private final AppProperties props;
    private final Semaphore semaphore;

    public ImageService(AppProperties props, Semaphore imageSemaphore) {
        this.props = props;
        this.semaphore = imageSemaphore;
    }

    public ProcessedImage optimize(byte[] input, OptimizeParams params) {
        if (input.length == 0) {
            throw ApiException.badRequest("Empty image input.");
        }
        if (input.length > props.maxInputBytes()) {
            throw ApiException.payloadTooLarge("Input exceeds max of " + props.maxInputBytes() + " bytes.");
        }

        boolean acquired;
        try {
            acquired = semaphore.tryAcquire(props.acquireTimeoutSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.serviceBusy("Interrupted while waiting for a processing slot.");
        }
        if (!acquired) {
            throw ApiException.serviceBusy("Server busy, try again shortly.");
        }

        Path in = null;
        Path out = null;
        try {
            in = Files.createTempFile("img-in-", ".bin");
            out = Files.createTempFile("img-out-", "." + params.format().extension());
            Files.write(in, input);

            runProcess(buildCommand(in, out, params));

            byte[] result = Files.readAllBytes(out);
            if (result.length == 0) {
                throw ApiException.badGateway("Image processor returned empty output.");
            }
            return new ProcessedImage(result, params.format().contentType());
        } catch (IOException e) {
            throw ApiException.badGateway("I/O error during processing: " + e.getMessage());
        } finally {
            semaphore.release();
            deleteQuietly(in);
            deleteQuietly(out);
        }
    }

    private List<String> buildCommand(Path in, Path out, OptimizeParams p) {
        String input = in.toAbsolutePath().toString();
        String target = out.toAbsolutePath() + p.format().saveOptions(p.quality());

        // No dimensions requested -> just convert the format.
        if (p.width() == null && p.height() == null) {
            return List.of(props.vipsBinary(), "copy", input, target);
        }

        // Resize (and optionally crop) with `vips thumbnail`.
        int big = props.maxDimension();
        int w = p.width()  != null ? p.width()  : big;
        int h = p.height() != null ? p.height() : big;

        List<String> cmd = new ArrayList<>();
        cmd.add(props.vipsBinary());
        cmd.add("thumbnail");
        cmd.add(input);
        cmd.add(target);
        cmd.add(String.valueOf(w));
        cmd.add("--height");
        cmd.add(String.valueOf(h));
        cmd.add("--size");
        cmd.add("down"); // never upscale past the original
        if (p.fit() == Fit.COVER) {
            // Fill the box and crop the overflow. "centre" is predictable;
            // swap for "attention" to let libvips pick the interesting region.
            cmd.add("--crop");
            cmd.add("centre");
        }
        return cmd;
    }

    private void runProcess(List<String> cmd) {
        // No shell is used: args are passed as a list and every user-supplied value
        // (dimensions, quality) is a validated int or enum, so there is no injection surface.
        Process proc;
        try {
            proc = new ProcessBuilder(cmd).start();
        } catch (IOException e) {
            throw ApiException.badGateway(
                    "Could not start the image processor. Is libvips installed and on PATH? " + e.getMessage());
        }

        // Drain stderr on a separate thread so a full pipe buffer can't deadlock us.
        ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
        Thread drain = new Thread(() -> copyQuietly(proc.getErrorStream(), errBuf));
        drain.setDaemon(true);
        drain.start();

        boolean finished;
        try {
            finished = proc.waitFor(props.processTimeoutSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            proc.destroyForcibly();
            throw ApiException.badGateway("Interrupted while processing image.");
        }

        if (!finished) {
            proc.destroyForcibly();
            throw ApiException.badGateway("Image processing timed out.");
        }

        try {
            drain.join(1000);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        if (proc.exitValue() != 0) {
            // After validation, a non-zero exit almost always means an unsupported
            // or corrupt input image -> treat as a client error.
            String msg = firstLine(errBuf.toString().trim());
            throw ApiException.badRequest("Could not process image" + (msg.isEmpty() ? "." : ": " + msg));
        }
    }

    private static String firstLine(String s) {
        int nl = s.indexOf('\n');
        return nl >= 0 ? s.substring(0, nl) : s;
    }

    private static void copyQuietly(InputStream in, ByteArrayOutputStream out) {
        try (in) {
            in.transferTo(out);
        } catch (IOException ignored) {
            // best effort
        }
    }

    private static void deleteQuietly(Path p) {
        if (p == null) return;
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // best effort
        }
    }
}
