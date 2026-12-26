@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (
  echo.
  echo FEHLER - mach einen Screenshot davon und schick ihn Claude.
) else (
  echo.
  echo FERTIG! Die Mod liegt im Ordner build\libs
)
pause
