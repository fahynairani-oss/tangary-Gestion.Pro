@echo off
setlocal
cd /d "%~dp0"

echo ============================================================
echo   TANGARY GESTION.PRO - TANGARY OWNER LICENSE TOOL (Windows)
echo ============================================================
echo.

where java >nul 2>nul
if errorlevel 1 (
    echo [ERREUR] Java JDK 11+ introuvable dans le PATH Windows.
    echo Installez JDK 17 ou JDK 21 ^(ex: Eclipse Temurin^) puis reessayez.
    pause
    exit /b 1
)

where gradle >nul 2>nul
if errorlevel 1 (
    echo [ERREUR] Gradle est introuvable dans le PATH Windows.
    echo Installez Gradle ^(8.x/9.x^) et ajoutez son dossier bin au PATH.
    pause
    exit /b 1
)

echo Lancement de TANGARY OWNER LICENSE TOOL...
call gradle run
if errorlevel 1 (
    echo.
    echo [ERREUR] Echec du lancement. Verifiez Java JDK 11+ et Gradle.
    pause
    exit /b 1
)
endlocal
