@echo off
:: --- Lab 2.1 GUI launcher ---------------------------------------------------
:: Compiles main sources with JDK 21 and launches the Swing GUI application.
:: Usage: run.cmd [optional application args]

setlocal enabledelayedexpansion
cd /d "%~dp0"

:: --- Configuration ----------------------------------------------------------

set "SRC_DIR=src\main\java"
set "OUT_DIR=target\classes"
set "SOURCES_LIST=target\sources.txt"
set "MAIN_CLASS=ru.ulstu.sspr.main.Application"

:: --- Compile ----------------------------------------------------------------

if not exist "%OUT_DIR%" mkdir "%OUT_DIR%"

(for /r "%SRC_DIR%" %%F in (*.java) do (
    set "REL=%%F"
    set "REL=!REL:%CD%\=!"
    echo "!REL:\=/!"
)) > "%SOURCES_LIST%"

javac --release 21 -encoding UTF-8 -d "%OUT_DIR%" @"%SOURCES_LIST%"
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    exit /b 1
)

:: --- Launch -----------------------------------------------------------------

if /i "%~1"=="--compile-only" (
    endlocal
    exit /b 0
)

java -Dfile.encoding=UTF-8 -cp "%OUT_DIR%" %MAIN_CLASS% %*
endlocal
