$baseUrl = "http://localhost:8080"

Write-Host "Generating SecureNotes HTTP traffic..." `
  -ForegroundColor Cyan

for ($i = 1; $i -le 300; $i++) {

    try {
        Invoke-WebRequest `
          -Uri "$baseUrl/" `
          -UseBasicParsing `
          -TimeoutSec 5 | Out-Null

        Invoke-WebRequest `
          -Uri "$baseUrl/actuator/health" `
          -UseBasicParsing `
          -TimeoutSec 5 | Out-Null

        Write-Host "Request batch $i successful" `
          -ForegroundColor Green
    }
    catch {
        Write-Host "Request failed" `
          -ForegroundColor Red
    }

    Start-Sleep -Milliseconds 500
}

Write-Host "Traffic generation completed."