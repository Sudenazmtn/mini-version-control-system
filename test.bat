@echo off
rem Compiles the program and runs all tests.
cd /d "%~dp0"
call build.bat
if errorlevel 1 exit /b 1
if not exist build\test mkdir build\test
javac -encoding UTF-8 -cp build\classes -d build\test test\minivcs\SelfTest.java
if errorlevel 1 exit /b 1
java -cp build\classes;build\test minivcs.SelfTest
