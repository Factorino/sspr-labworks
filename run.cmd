@echo off
:: --- Lab 2.3 Java Concurrency CLI launcher ----------------------------------
:: Compiles main sources with JDK 21 and runs the console benchmark.
:: Usage: run.cmd [--size 2000 | --rows 50000 --cols 1001] [--threads 4]

setlocal enabledelayedexpansion
chcp 65001 >nul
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

java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "%OUT_DIR%" %MAIN_CLASS% %*
endlocal
