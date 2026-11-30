@REM ----------------------------------------------------------------------------
@REM Maven wrapper script for Library Management System
@REM ----------------------------------------------------------------------------
@echo off
if "%JAVA_HOME%" == "" (
    if exist "C:\Program Files\Java\jdk-27.0.1.0.3" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-27.0.1.0.3"
    ) else if exist "C:\Program Files\Java\latest" (
        set "JAVA_HOME=C:\Program Files\Java\latest"
    )
)
"%~dp0.maven\apache-maven-3.9.9\bin\mvn.cmd" %*
