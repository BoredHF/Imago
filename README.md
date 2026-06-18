# Imago

A small, fast image optimization API. Send it an image and get back a resized
or converted one (WebP, AVIF, JPEG, PNG). Built with **Spring Boot (Java 21)**
as a thin layer over **libvips**, the engine behind `sharp`.

## Highlights

- **Java 21 virtual threads:** blocking image work without a hand-tuned thread pool.
- **libvips** does the processing: fast and low-memory, so the Java side stays thin.
- **Stateless:** no database in the request path.
- **Hardened by default:** API-key auth, input size and dimension limits,
  per-request timeouts, a concurrency cap and SSRF protection on URL fetches.

## Prerequisites

- **Java 21+**
- **libvips CLI** on the machine that runs the app:
  - Debian/Ubuntu: `sudo apt install libvips-tools`
  - Arch: `sudo pacman -S libvips`
  - macOS: `brew install vips`
  - Check it works: `vips --version`
- **AVIF output** needs a libvips built with libheif + an AV1 encoder (aom/rav1e).
  WebP/JPEG/PNG work everywhere; if `format=avif` fails, your libvips lacks AVIF.

## Run it

```bash
# generate the Gradle wrapper once (or use your own gradle):
gradle wrapper

./gradlew bootRun
# app on http://localhost:8080
```

The seed API key is in `application.yml` (`demo-free-key-change-me`). Change it.

## Endpoints

Both require an `X-API-Key` header.

### Upload (multipart)
```bash
curl -X POST http://localhost:8080/v1/optimize \
  -H "X-API-Key: demo-free-key-change-me" \
  -F "file=@photo.jpg" \
  -F "width=800" -F "format=webp" -F "quality=80" \
  --output out.webp
```

### From a URL
```bash
curl "http://localhost:8080/v1/optimize?url=https://example.com/photo.jpg&width=800&format=webp" \
  -H "X-API-Key: demo-free-key-change-me" \
  --output out.webp
```

### Parameters
| param     | values                          | default | notes                                  |
|-----------|---------------------------------|---------|----------------------------------------|
| `width`   | 1..max-dimension                | —       | omit to keep aspect from height        |
| `height`  | 1..max-dimension                | —       | omit to keep aspect from width         |
| `format`  | `webp` `avif` `jpeg` `png`      | `webp`  |                                        |
| `quality` | 1..100                          | `80`    | ignored for png (lossless)             |
| `fit`     | `contain` `cover`               | contain | `cover` crops to fill; needs both dims |

Omitting both `width` and `height` converts the format without resizing.

## What's built in

- **API-key auth + monthly quota metering** (`X-API-Key`), with rate-limit
  response headers. In-memory for v1 — behind an interface so you can swap in
  Postgres later without touching the rest of the app.
- **Concurrency cap** (a semaphore) so a burst of requests can't OOM the box —
  excess requests get a `503` instead of taking the server down.
- **Per-request timeout** that kills a hung vips process.
- **Input size + dimension limits** (DoS / memory guard).
- **SSRF protection** on the `url=` path: rejects loopback/private/link-local
  targets and never follows redirects.

## Project layout

```
src/main/java/host/muspelheim/imageapi/
  ImageApiApplication.java      app entrypoint
  config/   AppProperties       all tunables (bound from application.yml)
            AppConfig           semaphore + HttpClient beans
  web/      OptimizeController  the two endpoints
            OptimizeParams      validated request params
            ApiExceptionHandler JSON error responses
  image/    ImageService        builds + runs the libvips command
            Format / Fit        output format + fit enums
            ProcessedImage      result (bytes + content type)
  url/      UrlFetcher          fetch-by-URL with SSRF guard
  apikey/   ApiKeyFilter        auth + metering per request
            ApiKeyService       interface (swap for a DB-backed impl)
            InMemoryApiKeyService / ApiKeyRecord
  error/    ApiException        status + message
```

## Deploy

1. `./gradlew bootJar` builds `build/libs/image-api-0.1.0.jar`.
2. Run it as a systemd service or in a small Docker image, with libvips installed.
3. Put a reverse proxy such as Caddy in front for HTTPS.

## Tests

```bash
./gradlew test
```
