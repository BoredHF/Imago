package host.muspelheim.imageapi.url;

import host.muspelheim.imageapi.config.AppProperties;
import host.muspelheim.imageapi.error.ApiException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Fetches a remote image for the GET ?url= path, with an SSRF guard.
 * Letting users pass an arbitrary URL is a classic way to make your server hit
 * internal addresses (localhost, 169.254.x cloud metadata, private ranges), so
 * we resolve the host and reject anything that isn't a public address.
 */
@Service
public class UrlFetcher {

    private final AppProperties props;
    private final HttpClient client;

    public UrlFetcher(AppProperties props, HttpClient httpClient) {
        this.props = props;
        this.client = httpClient;
    }

    public byte[] fetch(String rawUrl) {
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Malformed url.");
        }

        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equals("http") || scheme.equals("https"))) {
            throw ApiException.badRequest("url must be http or https.");
        }
        String host = uri.getHost();
        if (host == null) {
            throw ApiException.badRequest("url has no host.");
        }

        // Resolve and reject private / loopback / link-local / multicast targets.
        try {
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (isBlocked(addr)) {
                    throw ApiException.forbidden("url resolves to a disallowed address.");
                }
            }
        } catch (UnknownHostException e) {
            throw ApiException.badRequest("Could not resolve url host.");
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "muspelheim-image-api/0.1")
                .GET()
                .build();

        HttpResponse<InputStream> response;
        try {
            // HttpClient is configured with Redirect.NEVER, so a 3xx to an internal
            // host cannot sneak past the check above.
            response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            throw ApiException.badGateway("Could not fetch url: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.badGateway("Interrupted while fetching url.");
        }

        if (response.statusCode() / 100 != 2) {
            throw ApiException.badRequest("Source returned HTTP " + response.statusCode() + ".");
        }

        try (InputStream body = response.body()) {
            return readCapped(body, props.maxInputBytes());
        } catch (IOException e) {
            throw ApiException.badGateway("Error reading url body: " + e.getMessage());
        }
    }

    private boolean isBlocked(InetAddress a) {
        return a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress();
    }

    private byte[] readCapped(InputStream in, long max) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        long total = 0;
        int n;
        while ((n = in.read(chunk)) != -1) {
            total += n;
            if (total > max) {
                throw ApiException.payloadTooLarge("Remote image exceeds max of " + max + " bytes.");
            }
            buf.write(chunk, 0, n);
        }
        return buf.toByteArray();
    }
}
