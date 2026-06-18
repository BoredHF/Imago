package host.muspelheim.imageapi.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Semaphore;

@Configuration
public class AppConfig {

    /**
     * Bounds concurrent heavy image operations. Image processing is memory-hungry
     * per request, so we cap parallelism rather than let a burst OOM the machine.
     * This single semaphore is most of the production reliability story.
     */
    @Bean
    public Semaphore imageSemaphore(AppProperties props) {
        return new Semaphore(Math.max(1, props.concurrencyPermits()), true);
    }

    /**
     * NEVER follow redirects: a redirect to an internal address would bypass the
     * SSRF guard in UrlFetcher.
     */
    @Bean
    public HttpClient httpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }
}
