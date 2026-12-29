@echo off
rem Compiles the program and prints the measurement table.
cd /d "%~dp0"
call build.bat
if errorlevel 1 exit /b 1
if not exist build\bench mkdir build\bench
javac -encoding UTF-8 -cp build\classes -d build\bench bench\minivcs\Benchmark.java
if errorlevel 1 exit /b 1
java -cp build\classes;build\bench minivcs.Benchmark
