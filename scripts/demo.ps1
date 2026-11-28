$ErrorActionPreference = 'Stop'
if (!$env:NOTES_USER -or !$env:NOTES_PASSWORD) { throw 'Set NOTES_USER and NOTES_PASSWORD first.' }
$base = 'http://127.0.0.1:8080'
$pair = "$($env:NOTES_USER):$($env:NOTES_PASSWORD)"
$headers = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($pair)) }
Invoke-RestMethod "$base/actuator/health"
$token = Invoke-RestMethod "$base/api/csrf" -Headers $headers -SessionVariable session
$headers[$token.headerName] = $token.token
$request = @{ Headers = $headers; WebSession = $session; ContentType = 'application/json' }
$draft = @{ title = 'Demo'; content = 'Synthetic release rehearsal' }
$note = Invoke-RestMethod "$base/api/notes" -Method Post @request -Body ($draft | ConvertTo-Json)
$uri = "$base/api/notes/$($note.id)"
Invoke-RestMethod "$base/api/notes" @request
Invoke-RestMethod $uri @request
$draft.content = 'Rehearsal completed'
Invoke-RestMethod $uri -Method Put @request -Body ($draft | ConvertTo-Json)
Invoke-RestMethod $uri -Method Delete @request
Write-Output 'Demo note deleted.'
