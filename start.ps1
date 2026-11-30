# Advanced Library Management System - Startup Script
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "   Starting Advanced Library Management System...         " -ForegroundColor Green
Write-Host "==========================================================" -ForegroundColor Cyan

if (-not $env:JAVA_HOME) {
    if (Test-Path "C:\Program Files\Java\jdk-27.0.1.0.3") {
        $env:JAVA_HOME = "C:\Program Files\Java\jdk-27.0.1.0.3"
    } elseif (Test-Path "C:\Program Files\Java\latest") {
        $env:JAVA_HOME = "C:\Program Files\Java\latest"
    }
}

Write-Host "[*] JAVA_HOME set to: $env:JAVA_HOME" -ForegroundColor Yellow

# Check Maven wrapper
$mvnCmd = "$PSScriptRoot\mvn.cmd"
if (-not (Test-Path $mvnCmd)) {
    $mvnCmd = "$PSScriptRoot\.maven\apache-maven-3.9.9\bin\mvn.cmd"
}

Write-Host "[*] Web Portal will be available at: http://localhost:8080" -ForegroundColor Cyan
Write-Host "[*] Swagger Documentation: http://localhost:8080/swagger-ui.html" -ForegroundColor Cyan
Write-Host ""
Write-Host "Default Login Credentials:" -ForegroundColor Yellow
Write-Host "  ADMIN:     admin@library.edu     / Admin@Library2026!" -ForegroundColor White
Write-Host "  LIBRARIAN: librarian@library.edu / Librarian@2026!" -ForegroundColor White
Write-Host "  STUDENT:   Register from the portal or admin/librarian registers" -ForegroundColor White
Write-Host ""
Write-Host "[*] Launching Spring Boot server..." -ForegroundColor Green

& $mvnCmd spring-boot:run
