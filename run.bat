@echo off
title Advanced Library Management System - Backend Server
echo ==========================================================
echo    Starting Advanced Library Management System...
echo ==========================================================

if "%JAVA_HOME%" == "" (
    if exist "C:\Program Files\Java\jdk-27.0.1.0.3" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-27.0.1.0.3"
    ) else if exist "C:\Program Files\Java\latest" (
        set "JAVA_HOME=C:\Program Files\Java\latest"
    )
)

echo [*] JAVA_HOME set to: %JAVA_HOME%
echo [*] Web Portal ^& API: http://localhost:8080
echo [*] Swagger UI:       http://localhost:8080/swagger-ui.html
echo.
echo Default Credentials:
echo   ADMIN:     admin@library.edu     / Admin@Library2026!
echo   LIBRARIAN: librarian@library.edu / Librarian@2026!
echo.
echo [*] Compiling and starting Spring Boot server in backend\...

pushd "%~dp0backend"
call "%~dp0mvn.cmd" spring-boot:run
popd
pause
