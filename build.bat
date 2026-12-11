@echo off
rem Compiles every source file into build\classes.
setlocal
cd /d "%~dp0"
if exist build\classes rmdir /s /q build\classes
mkdir build\classes
dir /s /b src\*.java > build\sources.txt
javac -encoding UTF-8 -Xlint:all -d build\classes @build\sources.txt
if errorlevel 1 exit /b 1
echo Build OK
