# SecureNotes

A single-user Spring Boot notebook for a local DevSecOps rehearsal. Notes live in memory and disappear on restart. The homepage lists the routes and polls Actuator health. Prometheus metrics and the API require HTTP Basic authentication.

## Run from PowerShell

Open this folder in VS Code. Use a Java 21 JDK for the reference build and Maven 3.6.3 or newer. Docker Compose builds with Java 21 inside the container, independently of the host JDK.

```powershell
java -version
mvn -version
docker version
git --version
mvn clean verify
```

Verification runs JUnit 5 through Surefire and enforces 70% aggregate line coverage. Reports appear in `target/surefire-reports`, `target/site/jacoco/index.html` and `target/site/jacoco/jacoco.xml`. Test credentials are generated at runtime.

Generate temporary local credentials in your shell. Keep this shell open for the demo.

```powershell
$env:NOTES_USER = 'demo'
$env:NOTES_PASSWORD = [guid]::NewGuid().ToString('N')
docker compose up --build --detach --wait
Start-Process 'http://127.0.0.1:8080/'
.\scripts\demo.ps1
docker compose ps
docker compose down
```

Compose builds the image named `securenotes`. The build runs the full Maven verification before copying the JAR into the runtime image. The container runs as a non-root user with a read-only root filesystem, writable temporary storage, dropped capabilities and limits on memory, CPU and processes. The published port binds to loopback. Docker Desktop must be running in Linux container mode.

For a Maven-only demo, set the same environment variables, run `mvn clean verify`, then use the following commands in that shell.

```powershell
$app = Start-Process java -ArgumentList '-jar','target/securenotes-1.0.0.jar' -PassThru
try {
    $deadline = (Get-Date).AddSeconds(90)
    do {
        if ($app.HasExited) { throw 'SecureNotes exited during startup.' }
        try { $health = Invoke-RestMethod 'http://127.0.0.1:8080/actuator/health' -ErrorAction Stop } catch { $health = $null }
        if ($health.status -eq 'UP') { break }
        Start-Sleep 1
    } while ((Get-Date) -lt $deadline)
    if ($health.status -ne 'UP') { throw 'Timed out waiting for health.' }
    .\scripts\demo.ps1
} finally {
    if (!$app.HasExited) { Stop-Process -Id $app.Id }
}
```

## API contract

| Method | Path | Result |
|---|---|---|
| GET | / | HTML homepage |
| GET | /api/csrf | Returns a CSRF header name and token for the current session |
| GET | /api/notes | 200, array ordered by creation time |
| GET | /api/notes/{id} | 200, note |
| POST | /api/notes | 201, note and Location header |
| PUT | /api/notes/{id} | 200, updated note with original creation time |
| DELETE | /api/notes/{id} | 204 |
| GET | /actuator/health | Public summary |
| GET | /actuator/prometheus | Authenticated scrape |

POST and PUT accept JSON such as `{"title":"Release review","content":"Synthetic example"}`. Both fields are required. Title is limited to 120 characters and content to 4,096. Invalid input returns 400. A missing note returns 404. IDs are UUIDs and creation times are UTC instants.

HTTP Basic credentials may be sent automatically by a browser. All writes therefore require CSRF protection. Authenticate to GET /api/csrf, retain the session cookie and send the returned token in the named header. The PowerShell demo performs this exchange. Protected reads require authentication (401), and writes with a missing or invalid token return 403. The loopback demo uses HTTP. Use TLS before exposing Basic authentication across a network.

## GitHub setup for the next session

Create an empty private repository named SecureNotes in GitHub via **New repository**. Leave the README, license and gitignore initialization unchecked. After local verification succeeds, run these commands from this folder, substituting your GitHub owner.

```powershell
git init -b main
git add .
git diff --cached --stat
git commit -m "feat: add SecureNotes API and verified container build"
git remote add origin https://github.com/YOUR-OWNER/SecureNotes.git
git push -u origin main
git switch -c feat/ci-verification
```

Use feature branches for development and a separate branch such as `security/csrf-demo` for security demonstrations. Use conventional commit types `feat`, `fix`, `test`, `security`, `docs` or `chore`. Keep demonstrations that intentionally fail checks off main. The next session covers GitHub Actions, required checks for main and publication to Docker Hub.

## Dependency baseline

Spring Boot 3.5.16 supplies the JUnit 5 dependency set. Spring identifies this as its last open-source 3.5.x release. Review the supported Spring Boot baseline before publishing an externally accessible service. [Spring release notice](https://spring.io/blog/2026/06/25/spring-boot-3-5-16-available-now/)

### TLS and monitoring

Plain HTTP is for the isolated loopback demo. Real deployments require a trusted TLS certificate matching the service hostname. Spring Boot accepts `SERVER_SSL_ENABLED=true`, `SERVER_SSL_KEY_STORE=file:/path/to/notes.p12`, `SERVER_SSL_KEY_STORE_TYPE=PKCS12`, and `SERVER_SSL_KEY_STORE_PASSWORD` from the deployment environment. Mount the keystore read-only and provide its password through the deployment secret store.

The Docker HTTPS health check connects to localhost. Include localhost in the certificate SANs or override the health check to use the certified service hostname. Set `NOTES_TLS_CA_FILE` to a mounted PEM trust anchor for a private CA. The DAST job generates a short-lived certificate for localhost and securenotes-test. For Prometheus, scrape `/actuator/prometheus` with HTTPS, Basic credentials and the issuing CA in `tls_config.ca_file`. Grafana can query Prometheus as its data source.
